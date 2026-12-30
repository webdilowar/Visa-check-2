package com.example.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "passport_records")
data class PassportRecord(
  @PrimaryKey(autoGenerate = true) val id: Int = 0,
  @ColumnInfo(name = "name") val name: String,
  @ColumnInfo(name = "application_id") val applicationId: String,
  @ColumnInfo(name = "passport_no") val passportNo: String,
  @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
)
