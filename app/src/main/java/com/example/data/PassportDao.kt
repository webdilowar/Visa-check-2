package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PassportDao {
  @Query("SELECT * FROM passport_records ORDER BY created_at DESC, id DESC")
  fun getAllRecords(): Flow<List<PassportRecord>>

  @Query("SELECT * FROM passport_records WHERE id = :id LIMIT 1")
  suspend fun getRecordById(id: Int): PassportRecord?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRecord(record: PassportRecord): Long

  @Update
  suspend fun updateRecord(record: PassportRecord)

  @Delete
  suspend fun deleteRecord(record: PassportRecord)

  @Query("DELETE FROM passport_records WHERE id = :id")
  suspend fun deleteRecordById(id: Int)
}
