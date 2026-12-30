package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.PassportRecord
import com.example.data.PassportRepository
import com.example.data.PortalRepository
import com.example.data.PortalSite
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomeUiState {
  data object Loading : HomeUiState

  data class Success(
    val allRecords: List<PassportRecord>,
    val filteredRecords: List<PassportRecord>,
    val searchQuery: String,
    val portals: List<PortalSite>,
    val activePortal: PortalSite,
  ) : HomeUiState
}

class HomeViewModel(application: Application) : AndroidViewModel(application) {
  private val db = AppDatabase.getInstance(application)
  private val repository = PassportRepository(db.passportDao())
  private val portalRepository = PortalRepository(db.portalDao())

  private val searchQueryFlow = MutableStateFlow("")

  init {
    viewModelScope.launch { portalRepository.ensureDefaultPortalExists() }
  }

  val uiState: StateFlow<HomeUiState> =
    combine(repository.allRecords, portalRepository.allPortals, searchQueryFlow) {
        records,
        portals,
        query ->
        val trimmed = query.trim()
        val filtered =
          if (trimmed.isEmpty()) {
            records
          } else {
            records.filter { record ->
              record.name.contains(trimmed, ignoreCase = true) ||
                record.applicationId.contains(trimmed, ignoreCase = true) ||
                record.passportNo.contains(trimmed, ignoreCase = true)
            }
          }
        val activePortal =
          portals.firstOrNull { it.isSelected }
            ?: portals.firstOrNull()
            ?: PortalSite(
              id = 0,
              label = PortalRepository.DEFAULT_PORTAL_LABEL,
              url = PortalRepository.DEFAULT_PORTAL_URL,
              isSelected = true,
            )
        HomeUiState.Success(
          allRecords = records,
          filteredRecords = filtered,
          searchQuery = query,
          portals = portals,
          activePortal = activePortal,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState.Loading,
      )

  fun onSearchQueryChange(newQuery: String) {
    searchQueryFlow.value = newQuery
  }

  fun clearSearch() {
    searchQueryFlow.value = ""
  }

  fun deleteRecord(record: PassportRecord) {
    viewModelScope.launch { repository.delete(record) }
  }

  fun restoreRecord(record: PassportRecord) {
    viewModelScope.launch { repository.insert(record) }
  }

  fun selectPortal(portal: PortalSite) {
    viewModelScope.launch { portalRepository.selectPortal(portal.id) }
  }

  fun addPortal(label: String, url: String) {
    viewModelScope.launch { portalRepository.addPortal(label, url, selectImmediately = true) }
  }

  fun deletePortal(portal: PortalSite) {
    viewModelScope.launch { portalRepository.deletePortal(portal) }
  }
}
