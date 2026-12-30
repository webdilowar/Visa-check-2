package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.PassportRecord
import com.example.data.PortalRepository
import com.example.data.PortalSite
import com.example.ui.HomeUiState
import com.example.ui.HomeViewModel
import com.example.ui.components.PassportRecordCard
import com.example.ui.components.PortalPickerSheet
import com.example.ui.theme.VisaAutoFillTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val homeViewModel: HomeViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      VisaAutoFillTheme {
        val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
        HomeScreen(
          uiState = uiState,
          onSearchQueryChange = homeViewModel::onSearchQueryChange,
          onClearSearch = homeViewModel::clearSearch,
          onAddClick = {
            startActivity(Intent(this, AddRecordActivity::class.java))
          },
          onEditClick = { record ->
            val intent =
              Intent(this, AddRecordActivity::class.java).apply {
                putExtra(AddRecordActivity.EXTRA_RECORD_ID, record.id)
              }
            startActivity(intent)
          },
          onFillClick = { record, portal ->
            val intent =
              Intent(this, WebViewActivity::class.java).apply {
                putExtra(WebViewActivity.EXTRA_NAME, record.name)
                putExtra(WebViewActivity.EXTRA_APPLICATION_ID, record.applicationId)
                putExtra(WebViewActivity.EXTRA_PASSPORT_NO, record.passportNo)
                putExtra(WebViewActivity.EXTRA_PORTAL_URL, portal.url)
                putExtra(WebViewActivity.EXTRA_PORTAL_LABEL, portal.label)
              }
            startActivity(intent)
          },
          onDeleteConfirmed = homeViewModel::deleteRecord,
          onUndoDelete = homeViewModel::restoreRecord,
          onSelectPortal = homeViewModel::selectPortal,
          onAddPortal = homeViewModel::addPortal,
          onDeletePortal = homeViewModel::deletePortal,
        )
      }
    }
  }
}

@Composable
private fun HomeScreen(
  uiState: HomeUiState,
  onSearchQueryChange: (String) -> Unit,
  onClearSearch: () -> Unit,
  onAddClick: () -> Unit,
  onEditClick: (PassportRecord) -> Unit,
  onFillClick: (PassportRecord, PortalSite) -> Unit,
  onDeleteConfirmed: (PassportRecord) -> Unit,
  onUndoDelete: (PassportRecord) -> Unit,
  onSelectPortal: (PortalSite) -> Unit,
  onAddPortal: (label: String, url: String) -> Unit,
  onDeletePortal: (PortalSite) -> Unit,
) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var recordPendingDelete by remember { mutableStateOf<PassportRecord?>(null) }
  var showPortalSheet by remember { mutableStateOf(false) }

  val successState = uiState as? HomeUiState.Success
  val recordCount = successState?.allRecords?.size ?: 0
  val activePortal =
    successState?.activePortal
      ?: PortalSite(
        id = 0,
        label = PortalRepository.DEFAULT_PORTAL_LABEL,
        url = PortalRepository.DEFAULT_PORTAL_URL,
        isSelected = true,
      )
  val portalCount = successState?.portals?.size ?: 1
  val copyMessageTemplate = stringResource(R.string.copied_to_clipboard)
  val deletedMessageTemplate = stringResource(R.string.record_deleted_message)
  val undoLabel = stringResource(R.string.action_undo)

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.navigationBarsPadding(),
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = onAddClick,
        modifier = Modifier.testTag("add_record_fab"),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(16.dp),
        icon = {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
          )
        },
        text = {
          Text(
            text = stringResource(R.string.action_add_record),
            style = MaterialTheme.typography.labelLarge,
          )
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding()),
    ) {
      HomeHeaderBanner(
        recordCount = recordCount,
        activePortal = activePortal,
        portalCount = portalCount,
        onPortalClick = { showPortalSheet = true },
      )

      Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
      ) {
        when (uiState) {
          is HomeUiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }

          is HomeUiState.Success -> {
            Column(
              modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
            ) {
              AnimatedVisibility(
                visible = uiState.allRecords.size > 1,
                enter = fadeIn(),
                exit = fadeOut(),
              ) {
                OutlinedTextField(
                  value = uiState.searchQuery,
                  onValueChange = onSearchQueryChange,
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 12.dp)
                      .testTag("search_records_input"),
                  placeholder = {
                    Text(
                      text = stringResource(R.string.search_placeholder),
                      style = MaterialTheme.typography.bodyMedium,
                    )
                  },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Outlined.Search,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  },
                  trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                      IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.testTag("clear_search_button"),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Close,
                          contentDescription = stringResource(R.string.clear_search),
                        )
                      }
                    }
                  },
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                  colors =
                    OutlinedTextFieldDefaults.colors(
                      focusedContainerColor = MaterialTheme.colorScheme.surface,
                      unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                      focusedBorderColor = MaterialTheme.colorScheme.primary,
                      unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
              }

              if (uiState.allRecords.isEmpty()) {
                EmptyRecordsState(onAddClick = onAddClick)
              } else if (uiState.filteredRecords.isEmpty()) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(32.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Text(
                    text = stringResource(R.string.no_search_results),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                  )
                  Spacer(modifier = Modifier.height(8.dp))
                  TextButton(onClick = onClearSearch) {
                    Text(text = stringResource(R.string.clear_search))
                  }
                }
              } else {
                LazyColumn(
                  modifier = Modifier.fillMaxSize().testTag("records_list"),
                  contentPadding =
                    PaddingValues(
                      start = 16.dp,
                      end = 16.dp,
                      top = if (uiState.allRecords.size > 1) 4.dp else 16.dp,
                      bottom = 96.dp,
                    ),
                  verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                  items(
                    items = uiState.filteredRecords,
                    key = { it.id },
                  ) { record ->
                    PassportRecordCard(
                      record = record,
                      activePortalHost = uiState.activePortal.hostDisplay,
                      onFillClick = { onFillClick(it, uiState.activePortal) },
                      onEditClick = onEditClick,
                      onDeleteClick = { recordPendingDelete = it },
                      onCopyValue = { label, value ->
                        copyToClipboard(context, label, value)
                        scope.launch {
                          snackbarHostState.showSnackbar(
                            message = String.format(copyMessageTemplate, label),
                            duration = SnackbarDuration.Short,
                          )
                        }
                      },
                      modifier = Modifier.animateItem(),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  recordPendingDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { recordPendingDelete = null },
      title = { Text(text = stringResource(R.string.dialog_delete_title)) },
      text = {
        Text(
          text =
            stringResource(
              R.string.dialog_delete_message,
              target.name,
              target.passportNo,
            ),
        )
      },
      dismissButton = {
        TextButton(
          onClick = { recordPendingDelete = null },
          modifier = Modifier.testTag("cancel_delete_button"),
        ) {
          Text(text = stringResource(R.string.action_cancel))
        }
      },
      confirmButton = {
        Button(
          onClick = {
            recordPendingDelete = null
            onDeleteConfirmed(target)
            scope.launch {
              val result =
                snackbarHostState.showSnackbar(
                  message = String.format(deletedMessageTemplate, target.name),
                  actionLabel = undoLabel,
                  duration = SnackbarDuration.Short,
                )
              if (result == SnackbarResult.ActionPerformed) {
                onUndoDelete(target)
              }
            }
          },
          modifier = Modifier.testTag("confirm_delete_button"),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
        ) {
          Text(text = stringResource(R.string.action_delete))
        }
      },
    )
  }

  if (showPortalSheet && successState != null) {
    PortalPickerSheet(
      portals = successState.portals,
      activePortalUrl = successState.activePortal.url,
      onSelectPortal = { portal ->
        onSelectPortal(portal)
        showPortalSheet = false
      },
      onAddPortal = { label, url ->
        onAddPortal(label, url)
      },
      onDeletePortal = onDeletePortal,
      onDismiss = { showPortalSheet = false },
    )
  }
}

@Composable
private fun HomeHeaderBanner(
  recordCount: Int,
  activePortal: PortalSite,
  portalCount: Int,
  onPortalClick: () -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  val deeper = primary.copy(alpha = 0.88f)
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(primary, deeper),
          ),
        )
        .statusBarsPadding()
        .padding(horizontal = 20.dp, vertical = 18.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimary,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
          )
        }

        Surface(
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Lock,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondary,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
              text = stringResource(R.string.privacy_badge),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSecondary,
              maxLines = 1,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          modifier =
            Modifier.weight(1f, fill = false)
              .clip(RoundedCornerShape(10.dp))
              .clickable(onClick = onPortalClick)
              .testTag("home_portal_selector_chip"),
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
        ) {
          Row(
            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Language,
              contentDescription = stringResource(R.string.cd_switch_portal),
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = activePortal.hostDisplay,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimary,
              maxLines = 1,
              overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (portalCount > 1) {
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "($portalCount)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                maxLines = 1,
              )
            }
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
              imageVector = Icons.Rounded.KeyboardArrowDown,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(16.dp),
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
        ) {
          Text(
            text = stringResource(R.string.saved_records_count, recordCount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
private fun EmptyRecordsState(onAddClick: () -> Unit) {
  val previewPainter =
    if (LocalInspectionMode.current) {
      painterResource(R.drawable.img_empty_passport_1798652669296)
    } else {
      null
    }

  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    AsyncImage(
      model = R.drawable.img_empty_passport_1798652669296,
      contentDescription = stringResource(R.string.cd_empty_illustration),
      placeholder = previewPainter,
      error = previewPainter,
      modifier =
        Modifier.fillMaxWidth(0.76f)
          .widthIn(max = 280.dp)
          .aspectRatio(4f / 3f)
          .clip(RoundedCornerShape(20.dp)),
      contentScale = ContentScale.Crop,
    )

    Spacer(modifier = Modifier.height(22.dp))

    Text(
      text = stringResource(R.string.empty_state_title),
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = stringResource(R.string.empty_state_body),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(24.dp))

    Button(
      onClick = onAddClick,
      modifier = Modifier.testTag("empty_add_record_button"),
      shape = RoundedCornerShape(14.dp),
      contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Add,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = stringResource(R.string.empty_state_cta),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
    }

    Spacer(modifier = Modifier.height(52.dp))
  }
}

private fun copyToClipboard(context: Context, label: String, value: String) {
  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
  clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
}
