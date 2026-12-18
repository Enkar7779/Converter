package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.TrialManager
import com.example.util.PersianUtils
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrialManagerAndPersianTest {

    @Test
    fun persianDigitsAndSizeFormatting_workCorrectly() {
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianUtils.toPersianDigits("1234567890"))
        assertTrue(PersianUtils.formatFileSize(2 * 1024 * 1024L).contains("۲.۰"))
    }

    @Test
    fun trialManager_initializesWith7DaysAndActivatesProWithValidCode() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = TrialManager(context)
        manager.initialize()

        val initial = manager.state.value
        assertTrue(initial.initialized)
        assertTrue(initial.isInSevenDayTrial)
        assertTrue(initial.hasProAccess)
        assertTrue(initial.canPerformConversion)
        assertEquals(2, initial.postTrialConversionsRemaining)

        // Invalid code fails
        val badResult = manager.activateWithLicenseCode("TBY-0000-0000")
        assertTrue(badResult.isFailure)

        // Valid device-bound code unlocks Pro
        val expectedCode = manager.computeExpectedProCode(initial.deviceCode)
        val okResult = manager.activateWithLicenseCode(expectedCode)
        assertTrue(okResult.isSuccess)
        assertTrue(manager.state.value.isPro)
        assertFalse(manager.state.value.clockTampered)
    }
}
