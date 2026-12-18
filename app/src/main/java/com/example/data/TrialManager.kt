package com.example.data

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class TrialState(
    val initialized: Boolean = false,
    val installTimeMs: Long = 0L,
    val trialEndsAtMs: Long = 0L,
    val isInSevenDayTrial: Boolean = true,
    val trialRemainingMs: Long = 0L,
    val trialRemainingDays: Int = 7,
    val trialRemainingHours: Int = 0,
    val postTrialConversionsUsed: Int = 0,
    val postTrialConversionsRemaining: Int = 2,
    val isPro: Boolean = false,
    val clockTampered: Boolean = false,
    val restoredFromAnchor: Boolean = false,
    val deviceCode: String = "",
) {
    val hasProAccess: Boolean
        get() = isPro || isInSevenDayTrial

    val canPerformConversion: Boolean
        get() = isPro || isInSevenDayTrial || (!clockTampered && postTrialConversionsRemaining > 0)
}

private val Context.trialDataStore: DataStore<Preferences> by preferencesDataStore(name = "tabdilyar_trial_store")

/**
 * Manages the 7-day full Pro trial, 2-conversion post-trial limit, anti-clock-rollback,
 * and multi-anchor persistence (DataStore + AutoBackup SharedPreferences + MediaStore Downloads anchor)
 * so clearing app data or reinstalling does NOT grant a fresh 7-day trial.
 */
class TrialManager(private val context: Context) {

    companion object {
        const val TRIAL_DURATION_MS = 7L * 24L * 60L * 60L * 1000L
        const val MAX_POST_TRIAL_FREE_CONVERSIONS = 2
        private const val ANCHOR_PREFS_NAME = "tabdilyar_trial_anchor"
        private const val ANCHOR_PREF_KEY = "signed_payload"
        private const val MEDIA_ANCHOR_FILENAME = "tabdilyar_license_anchor.tby"
        private const val APP_SALT = "TBY_9f3c7e1a_OFFLINE_GUARD_2026"
        private val DS_KEY = stringPreferencesKey("signed_trial_payload")
    }

    private data class SignedRecord(
        val installMs: Long,
        val lastSeenMs: Long,
        val postTrialUsed: Int,
        val isPro: Boolean,
        val clockTampered: Boolean,
        val proKey: String,
    )

    private val _state = MutableStateFlow(TrialState())
    val state: StateFlow<TrialState> = _state.asStateFlow()

    @SuppressLint("HardwareIds")
    private fun getDeviceFingerprint(): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()
        return "$androidId|${Build.BOARD}|${Build.BRAND}|${Build.MODEL}|${context.packageName}"
    }

    fun getDeviceCode(): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((getDeviceFingerprint() + APP_SALT).toByteArray())
        val hex = digest.joinToString("") { "%02X".format(it) }
        return "${hex.substring(0, 4)}-${hex.substring(4, 8)}"
    }

    fun computeExpectedProCode(deviceCode: String = getDeviceCode()): String {
        val mac = hmacSha256("PRO_UNLOCK:$deviceCode", APP_SALT)
        val clean = mac.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }
        val p1 = clean.take(4).padEnd(4, 'X')
        val p2 = clean.drop(4).take(4).padEnd(4, '9')
        return "TBY-$p1-$p2"
    }

    suspend fun initialize() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val dsPayload = runCatching { context.trialDataStore.data.first()[DS_KEY] }.getOrNull()
        val spPayload = context.getSharedPreferences(ANCHOR_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(ANCHOR_PREF_KEY, null)
        val mediaPayload = readMediaStoreAnchor()
        val internalAnchorPayload = readInternalAnchor()

        val validRecords = listOfNotNull(
            dsPayload?.let { decodeAndVerify(it) },
            spPayload?.let { decodeAndVerify(it) },
            mediaPayload?.let { decodeAndVerify(it) },
            internalAnchorPayload?.let { decodeAndVerify(it) },
        )

        val restoredFromExternal = dsPayload == null && validRecords.isNotEmpty()

        val merged = if (validRecords.isEmpty()) {
            SignedRecord(
                installMs = now,
                lastSeenMs = now,
                postTrialUsed = 0,
                isPro = false,
                clockTampered = false,
                proKey = "",
            )
        } else {
            val earliestInstall = validRecords.minOf { it.installMs }
            val maxLastSeen = validRecords.maxOf { it.lastSeenMs }
            val maxUsed = validRecords.maxOf { it.postTrialUsed }
            val anyPro = validRecords.any { it.isPro }
            val proKey = validRecords.firstOrNull { it.proKey.isNotBlank() }?.proKey.orEmpty()
            val previouslyTampered = validRecords.any { it.clockTampered }
            // Detect backward clock rollback > 2 minutes
            val rolledBack = (now + 120_000L) < maxLastSeen
            SignedRecord(
                installMs = earliestInstall,
                lastSeenMs = maxOf(maxLastSeen, now),
                postTrialUsed = maxUsed,
                isPro = anyPro,
                clockTampered = previouslyTampered || rolledBack,
                proKey = proKey,
            )
        }

        persistAllAnchors(merged)
        publishState(merged, restoredFromExternal, now)
    }

    suspend fun refreshStatus() = withContext(Dispatchers.IO) {
        val current = loadCurrentOrInit()
        val now = System.currentTimeMillis()
        val rolledBack = (now + 120_000L) < current.lastSeenMs
        val updated = current.copy(
            lastSeenMs = maxOf(current.lastSeenMs, now),
            clockTampered = current.clockTampered || rolledBack,
        )
        persistAllAnchors(updated)
        publishState(updated, _state.value.restoredFromAnchor, now)
    }

    suspend fun recordSuccessfulConversion(): Boolean = withContext(Dispatchers.IO) {
        val current = loadCurrentOrInit()
        val now = System.currentTimeMillis()
        val trialEnds = current.installMs + TRIAL_DURATION_MS
        val inTrial = !current.clockTampered && now < trialEnds

        if (current.isPro || inTrial) {
            val updated = current.copy(lastSeenMs = maxOf(current.lastSeenMs, now))
            persistAllAnchors(updated)
            publishState(updated, _state.value.restoredFromAnchor, now)
            return@withContext true
        }

        if (current.clockTampered || current.postTrialUsed >= MAX_POST_TRIAL_FREE_CONVERSIONS) {
            publishState(current, _state.value.restoredFromAnchor, now)
            return@withContext false
        }

        val updated = current.copy(
            lastSeenMs = maxOf(current.lastSeenMs, now),
            postTrialUsed = current.postTrialUsed + 1,
        )
        persistAllAnchors(updated)
        publishState(updated, _state.value.restoredFromAnchor, now)
        true
    }

    suspend fun activateWithLicenseCode(inputCode: String): Result<Unit> = withContext(Dispatchers.IO) {
        val normalized = inputCode.trim().uppercase()
        val expected = computeExpectedProCode()
        if (normalized != expected) {
            return@withContext Result.failure(IllegalArgumentException("کد لایسنس وارد شده برای این دستگاه معتبر نیست."))
        }
        val current = loadCurrentOrInit()
        val now = System.currentTimeMillis()
        val updated = current.copy(
            isPro = true,
            proKey = normalized,
            lastSeenMs = maxOf(current.lastSeenMs, now),
        )
        persistAllAnchors(updated)
        publishState(updated, _state.value.restoredFromAnchor, now)
        Result.success(Unit)
    }

    private suspend fun loadCurrentOrInit(): SignedRecord {
        if (!_state.value.initialized) {
            initialize()
        }
        val dsPayload = runCatching { context.trialDataStore.data.first()[DS_KEY] }.getOrNull()
        val spPayload = context.getSharedPreferences(ANCHOR_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(ANCHOR_PREF_KEY, null)
        return (dsPayload?.let { decodeAndVerify(it) }
            ?: spPayload?.let { decodeAndVerify(it) }
            ?: SignedRecord(
                installMs = System.currentTimeMillis(),
                lastSeenMs = System.currentTimeMillis(),
                postTrialUsed = 0,
                isPro = false,
                clockTampered = false,
                proKey = "",
            ))
    }

    private fun publishState(record: SignedRecord, restoredFromAnchor: Boolean, now: Long) {
        val trialEnds = record.installMs + TRIAL_DURATION_MS
        val remainingMs = (trialEnds - now).coerceAtLeast(0L)
        val inTrial = !record.clockTampered && remainingMs > 0L
        val days = (remainingMs / (24L * 60L * 60L * 1000L)).toInt()
        val hours = ((remainingMs % (24L * 60L * 60L * 1000L)) / (60L * 60L * 1000L)).toInt()
        val remainingFree = (MAX_POST_TRIAL_FREE_CONVERSIONS - record.postTrialUsed).coerceAtLeast(0)

        _state.value = TrialState(
            initialized = true,
            installTimeMs = record.installMs,
            trialEndsAtMs = trialEnds,
            isInSevenDayTrial = inTrial,
            trialRemainingMs = remainingMs,
            trialRemainingDays = days,
            trialRemainingHours = hours,
            postTrialConversionsUsed = record.postTrialUsed,
            postTrialConversionsRemaining = remainingFree,
            isPro = record.isPro,
            clockTampered = record.clockTampered,
            restoredFromAnchor = restoredFromAnchor,
            deviceCode = getDeviceCode(),
        )
    }

    private suspend fun persistAllAnchors(record: SignedRecord) {
        val signed = encodeAndSign(record)
        runCatching {
            context.trialDataStore.edit { it[DS_KEY] = signed }
        }
        runCatching {
            context.getSharedPreferences(ANCHOR_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(ANCHOR_PREF_KEY, signed)
                .apply()
        }
        runCatching {
            File(context.filesDir, ".tby_anchor").writeText(signed)
        }
        writeMediaStoreAnchor(signed)
    }

    private fun encodeAndSign(record: SignedRecord): String {
        val body = JSONObject().apply {
            put("i", record.installMs)
            put("l", record.lastSeenMs)
            put("u", record.postTrialUsed)
            put("p", record.isPro)
            put("t", record.clockTampered)
            put("k", record.proKey)
            put("d", getDeviceCode())
        }
        val rawBody = body.toString()
        val sig = hmacSha256(rawBody, getDeviceFingerprint() + APP_SALT)
        return JSONObject().apply {
            put("body", rawBody)
            put("sig", sig)
        }.toString()
    }

    private fun decodeAndVerify(payload: String): SignedRecord? {
        return runCatching {
            val outer = JSONObject(payload)
            val rawBody = outer.getString("body")
            val sig = outer.getString("sig")
            val expectedSig = hmacSha256(rawBody, getDeviceFingerprint() + APP_SALT)
            if (sig != expectedSig) return null
            val body = JSONObject(rawBody)
            SignedRecord(
                installMs = body.getLong("i"),
                lastSeenMs = body.getLong("l"),
                postTrialUsed = body.getInt("u"),
                isPro = body.getBoolean("p"),
                clockTampered = body.getBoolean("t"),
                proKey = body.optString("k", ""),
            )
        }.getOrNull()
    }

    private fun readInternalAnchor(): String? = runCatching {
        val f = File(context.filesDir, ".tby_anchor")
        if (f.exists()) f.readText() else null
    }.getOrNull()

    private fun readMediaStoreAnchor(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME)
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
            val args = arrayOf(MEDIA_ANCHOR_FILENAME)
            context.contentResolver.query(collection, projection, selection, args, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                    val uri = ContentUris.withAppendedId(collection, id)
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun writeMediaStoreAnchor(signedPayload: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
            val args = arrayOf(MEDIA_ANCHOR_FILENAME)
            var existingUri = resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID),
                selection,
                args,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID))
                    ContentUris.withAppendedId(collection, id)
                } else null
            }

            if (existingUri == null) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, MEDIA_ANCHOR_FILENAME)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/TabdilYar")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                existingUri = resolver.insert(collection, values)
                if (existingUri != null) {
                    resolver.openOutputStream(existingUri, "wt")?.use { out ->
                        out.write(signedPayload.toByteArray())
                    }
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(existingUri, values, null, null)
                }
            } else {
                resolver.openOutputStream(existingUri, "wt")?.use { out ->
                    out.write(signedPayload.toByteArray())
                }
            }
        }
    }

    private fun hmacSha256(data: String, key: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.toByteArray(), "HmacSHA256"))
        return mac.doFinal(data.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
