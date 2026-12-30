package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PortalRepository
import com.example.data.PortalSite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortalPickerSheet(
  portals: List<PortalSite>,
  activePortalUrl: String,
  onSelectPortal: (PortalSite) -> Unit,
  onAddPortal: (label: String, url: String) -> Unit,
  onDeletePortal: (PortalSite) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showAddForm by remember { mutableStateOf(false) }
  var labelInput by remember { mutableStateOf("") }
  var urlInput by remember { mutableStateOf("") }
  var urlError by remember { mutableStateOf<String?>(null) }

  val invalidUrlMessage = stringResource(R.string.portal_url_error)
  val isPlainHttpNonDefault =
    urlInput.trim().lowercase().startsWith("http://") &&
      !urlInput.trim().lowercase().contains("bangladesh.nic.in")

  fun submitNewPortal() {
    val normalized = PortalRepository.normalizePortalUrl(urlInput)
    if (normalized == null) {
      urlError = invalidUrlMessage
      return
    }
    onAddPortal(labelInput, normalized)
    labelInput = ""
    urlInput = ""
    urlError = null
    showAddForm = false
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .imePadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.portal_picker_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = stringResource(R.string.portal_picker_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("portal_sheet_close_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_close_dialog),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Saved portal list
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        portals.forEach { portal ->
          val isActive =
            portal.url.equals(activePortalUrl, ignoreCase = true) ||
              (activePortalUrl.isBlank() && portal.isSelected)
          PortalSiteRow(
            portal = portal,
            isActive = isActive,
            canDelete = portals.size > 1,
            onClick = { onSelectPortal(portal) },
            onDelete = { onDeletePortal(portal) },
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      AnimatedVisibility(visible = !showAddForm) {
        OutlinedButton(
          onClick = { showAddForm = true },
          modifier = Modifier.fillMaxWidth().testTag("toggle_add_portal_button"),
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(vertical = 13.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.portal_add_toggle),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      AnimatedVisibility(visible = showAddForm) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedTextField(
              value = labelInput,
              onValueChange = { labelInput = it },
              modifier = Modifier.fillMaxWidth().testTag("portal_label_input"),
              label = { Text(stringResource(R.string.portal_label_field)) },
              placeholder = { Text(stringResource(R.string.portal_label_hint)) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )

            OutlinedTextField(
              value = urlInput,
              onValueChange = {
                urlInput = it
                if (urlError != null) urlError = null
              },
              modifier = Modifier.fillMaxWidth().testTag("portal_url_input"),
              label = { Text(stringResource(R.string.portal_url_field)) },
              placeholder = { Text(stringResource(R.string.portal_url_hint)) },
              isError = urlError != null,
              supportingText = {
                when {
                  urlError != null -> Text(urlError!!)
                  isPlainHttpNonDefault ->
                    Text(
                      text = stringResource(R.string.portal_http_note),
                      color = MaterialTheme.colorScheme.tertiary,
                    )
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Uri,
                  imeAction = ImeAction.Done,
                ),
              keyboardActions = KeyboardActions(onDone = { submitNewPortal() }),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = {
                  showAddForm = false
                  urlError = null
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text(text = stringResource(R.string.action_cancel))
              }

              Button(
                onClick = ::submitNewPortal,
                modifier = Modifier.weight(1.4f).testTag("save_portal_button"),
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
              ) {
                Text(
                  text = stringResource(R.string.portal_save_and_use),
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PortalSiteRow(
  portal: PortalSite,
  isActive: Boolean,
  canDelete: Boolean,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("portal_item_${portal.id}"),
    shape = RoundedCornerShape(14.dp),
    color =
      if (isActive) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
      } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
      },
    border =
      BorderStroke(
        width = if (isActive) 1.5.dp else 1.dp,
        color =
          if (isActive) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.outlineVariant
          },
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Outlined.Language,
        contentDescription = null,
        tint =
          if (isActive) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
        modifier = Modifier.size(22.dp),
      )

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f).padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = portal.label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isActive) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = MaterialTheme.colorScheme.secondary,
            ) {
              Text(
                text = stringResource(R.string.portal_active_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = portal.url,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (canDelete) {
        IconButton(
          onClick = onDelete,
          modifier = Modifier.testTag("delete_portal_${portal.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = stringResource(R.string.cd_delete_portal),
            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp),
          )
        }
      } else {
        Spacer(modifier = Modifier.width(12.dp))
      }
    }
  }
}
