package com.example.data

import android.net.Uri
import kotlinx.coroutines.flow.Flow

class PortalRepository(private val portalDao: PortalDao) {
  val allPortals: Flow<List<PortalSite>> = portalDao.getAllPortals()

  suspend fun ensureDefaultPortalExists() {
    if (portalDao.getPortalCount() == 0) {
      portalDao.insertPortal(
        PortalSite(
          label = DEFAULT_PORTAL_LABEL,
          url = DEFAULT_PORTAL_URL,
          isSelected = true,
        ),
      )
    }
  }

  suspend fun getAllPortalsSnapshot(): List<PortalSite> {
    ensureDefaultPortalExists()
    return portalDao.getAllPortalsSnapshot()
  }

  suspend fun addPortal(label: String, rawUrl: String, selectImmediately: Boolean = true): PortalSite? {
    val normalized = normalizePortalUrl(rawUrl) ?: return null
    val uri = Uri.parse(normalized)
    val fallbackLabel = uri.host?.removePrefix("www.").orEmpty().ifBlank { normalized }
    val cleanLabel = label.trim().ifEmpty { fallbackLabel }
    if (selectImmediately) {
      portalDao.clearSelection()
    }
    val newId =
      portalDao.insertPortal(
        PortalSite(
          label = cleanLabel,
          url = normalized,
          isSelected = selectImmediately,
        ),
      ).toInt()
    return PortalSite(
      id = newId,
      label = cleanLabel,
      url = normalized,
      isSelected = selectImmediately,
    )
  }

  suspend fun selectPortal(portalId: Int) {
    portalDao.selectPortal(portalId)
  }

  suspend fun deletePortal(portal: PortalSite) {
    val currentCount = portalDao.getPortalCount()
    if (currentCount <= 1) return
    portalDao.deletePortal(portal)
    if (portal.isSelected) {
      val remaining = portalDao.getAllPortalsSnapshot()
      remaining.firstOrNull()?.let { next ->
        portalDao.selectPortal(next.id)
      }
    }
  }

  companion object {
    const val DEFAULT_PORTAL_LABEL = "Bangladesh NIC"
    const val DEFAULT_PORTAL_URL = "https://bangladesh.nic.in/"

    /**
     * Validates and normalizes a user-entered portal URL.
     * Allows only http/https schemes with a valid host name.
     */
    fun normalizePortalUrl(rawInput: String): String? {
      val trimmed = rawInput.trim()
      if (trimmed.isEmpty()) return null

      // Explicitly block dangerous schemes
      val lower = trimmed.lowercase()
      if (
        lower.startsWith("javascript:") ||
          lower.startsWith("file:") ||
          lower.startsWith("content:") ||
          lower.startsWith("data:") ||
          lower.startsWith("intent:")
      ) {
        return null
      }

      val withScheme =
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
          trimmed
        } else {
          "https://$trimmed"
        }

      val uri = Uri.parse(withScheme)
      val scheme = uri.scheme?.lowercase() ?: return null
      if (scheme != "https" && scheme != "http") return null

      val host = uri.host?.lowercase() ?: return null
      // Require a plausible domain (contains a dot and valid hostname characters, no whitespace)
      if (!host.contains('.') || host.contains(' ') || !host.matches(Regex("^[a-z0-9.-]+$"))) {
        return null
      }
      if (host.startsWith('.') || host.endsWith('.')) return null

      return withScheme
    }
  }
}
