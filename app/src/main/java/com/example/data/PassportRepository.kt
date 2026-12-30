package com.example.data

import kotlinx.coroutines.flow.Flow

class PassportRepository(private val passportDao: PassportDao) {
  val allRecords: Flow<List<PassportRecord>> = passportDao.getAllRecords()

  suspend fun getRecordById(id: Int): PassportRecord? = passportDao.getRecordById(id)

  suspend fun insert(record: PassportRecord): Long = passportDao.insertRecord(record)

  suspend fun update(record: PassportRecord) = passportDao.updateRecord(record)

  suspend fun delete(record: PassportRecord) = passportDao.deleteRecord(record)

  suspend fun deleteById(id: Int) = passportDao.deleteRecordById(id)
}
