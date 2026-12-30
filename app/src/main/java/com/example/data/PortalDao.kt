package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PortalDao {
  @Query("SELECT * FROM portal_sites ORDER BY is_selected DESC, created_at ASC, id ASC")
  fun getAllPortals(): Flow<List<PortalSite>>

  @Query("SELECT * FROM portal_sites ORDER BY created_at ASC, id ASC")
  suspend fun getAllPortalsSnapshot(): List<PortalSite>

  @Query("SELECT COUNT(*) FROM portal_sites")
  suspend fun getPortalCount(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPortal(portal: PortalSite): Long

  @Delete
  suspend fun deletePortal(portal: PortalSite)

  @Query("UPDATE portal_sites SET is_selected = 0")
  suspend fun clearSelection()

  @Query("UPDATE portal_sites SET is_selected = 1 WHERE id = :portalId")
  suspend fun markSelected(portalId: Int)

  @Transaction
  suspend fun selectPortal(portalId: Int) {
    clearSelection()
    markSelected(portalId)
  }
}
