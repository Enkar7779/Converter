package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversion_records")
data class ConversionRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val toolType: String,
    val outputFormat: String,
    val filePath: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val createdAtMs: Long = System.currentTimeMillis(),
)
