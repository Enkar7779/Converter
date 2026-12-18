package com.example.data

import kotlinx.coroutines.flow.Flow

class ConversionRepository(private val dao: ConversionDao) {
    val allRecords: Flow<List<ConversionRecord>> = dao.getAllRecords()

    suspend fun insert(record: ConversionRecord) = dao.insertRecord(record)

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun clearAll() = dao.deleteAll()
}
