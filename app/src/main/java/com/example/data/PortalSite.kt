package com.example.data

import android.net.Uri
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "portal_sites")
data class PortalSite(
  @PrimaryKey(autoGenerate = true) val id: Int = 0,
  @ColumnInfo(name = "label") val label: String,
  @ColumnInfo(name = "url") val url: String,
  @ColumnInfo(name = "is_selected") val isSelected: Boolean = false,
  @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
) {
  val hostDisplay: String
    get() =
      Uri.parse(url).host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
        ?: url.removePrefix("https://").removePrefix("http://").substringBefore("/")
}
