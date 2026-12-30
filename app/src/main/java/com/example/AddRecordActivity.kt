package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppDatabase
import com.example.data.PassportRecord
import com.example.data.PassportRepository
import com.example.ui.theme.MonospaceIdStyle
import com.example.ui.theme.VisaAutoFillTheme
import kotlinx.coroutines.launch

class AddRecordActivity : ComponentActivity() {
  companion object {
    const val EXTRA_RECORD_ID = "extra_record_id"
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val editingRecordId = intent.getIntExtra(EXTRA_RECORD_ID, -1).takeIf { it > 0 }
    val repository = PassportRepository(AppDatabase.getInstance(this).passportDao())

    setContent {
      VisaAutoFillTheme {
        AddRecordScreen(
          editingRecordId = editingRecordId,
          repository = repository,
          onNavigateBack = { finish() },
          onSaved = { finish() },
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRecordScreen(
  editingRecordId: Int?,
  repository: PassportRepository,
  onNavigateBack: () -> Unit,
  onSaved: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val isEditing = editingRecordId != null

  var existingRecord by remember { mutableStateOf<PassportRecord?>(null) }
  var name by remember { mutableStateOf("") }
  var applicationId by remember { mutableStateOf("") }
  var passportNo by remember { mutableStateOf("") }

  var nameError by remember { mutableStateOf<String?>(null) }
  var appIdError by remember { mutableStateOf<String?>(null) }
  var passportError by remember { mutableStateOf<String?>(null) }
  var isSaving by remember { mutableStateOf(false) }

  val errorNameRequired = stringResource(R.string.error_name_required)
  val errorAppIdRequired = stringResource(R.string.error_app_id_required)
  val errorAppIdInvalid = stringResource(R.string.error_app_id_invalid)
  val errorPassportRequired = stringResource(R.string.error_passport_required)
  val errorPassportInvalid = stringResource(R.string.error_passport_invalid)

  LaunchedEffect(editingRecordId) {
    if (editingRecordId != null) {
      repository.getRecordById(editingRecordId)?.let { loaded ->
        existingRecord = loaded
        name = loaded.name
        applicationId = loaded.applicationId
        passportNo = loaded.passportNo
      }
    }
  }

  fun validateAndSave() {
    if (isSaving) return
    val cleanName = name.trim()
    val cleanAppId = applicationId.trim().uppercase()
    val cleanPassport = passportNo.trim().uppercase()

    nameError = if (cleanName.isEmpty()) errorNameRequired else null
    appIdError =
      when {
        cleanAppId.isEmpty() -> errorAppIdRequired
        cleanAppId.length < 4 || !cleanAppId.matches(Regex("^[A-Z0-9-]+$")) -> errorAppIdInvalid
        else -> null
      }
    passportError =
      when {
        cleanPassport.isEmpty() -> errorPassportRequired
        cleanPassport.length < 5 || !cleanPassport.matches(Regex("^[A-Z0-9]+$")) ->
          errorPassportInvalid
        else -> null
      }

    if (nameError != null || appIdError != null || passportError != null) return

    isSaving = true
    scope.launch {
      val current = existingRecord
      if (current != null) {
        repository.update(
          current.copy(
            name = cleanName,
            applicationId = cleanAppId,
            passportNo = cleanPassport,
          ),
        )
      } else {
        repository.insert(
          PassportRecord(
            name = cleanName,
            applicationId = cleanAppId,
            passportNo = cleanPassport,
          ),
        )
      }
      onSaved()
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text =
              stringResource(
                if (isEditing) R.string.title_edit_record else R.string.title_add_record,
              ),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onNavigateBack,
            modifier = Modifier.testTag("add_record_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_navigate_back),
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Live Diplomatic Card Preview
        LivePassportPreviewCard(
          name = name.ifBlank { stringResource(R.string.preview_placeholder_name) },
          applicationId = applicationId.ifBlank { "BGDDWC3CA226" },
          passportNo = passportNo.ifBlank { "B00308410" },
          isPlaceholder = name.isBlank() && applicationId.isBlank() && passportNo.isBlank(),
        )

        // Form Fields
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            if (nameError != null) nameError = null
          },
          modifier = Modifier.fillMaxWidth().testTag("name_input"),
          label = { Text(stringResource(R.string.field_name_label)) },
          placeholder = { Text(stringResource(R.string.field_name_hint)) },
          leadingIcon = {
            Icon(
              imageVector = Icons.Outlined.Person,
              contentDescription = null,
            )
          },
          isError = nameError != null,
          supportingText = nameError?.let { msg -> { Text(msg) } },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Words,
              imeAction = ImeAction.Next,
            ),
        )

        OutlinedTextField(
          value = applicationId,
          onValueChange = { raw ->
            applicationId = raw.uppercase().filter { !it.isWhitespace() }
            if (appIdError != null) appIdError = null
          },
          modifier = Modifier.fillMaxWidth().testTag("application_id_input"),
          label = { Text(stringResource(R.string.field_app_id_label)) },
          placeholder = { Text(stringResource(R.string.field_app_id_hint)) },
          textStyle = MonospaceIdStyle,
          leadingIcon = {
            Icon(
              imageVector = Icons.Outlined.ConfirmationNumber,
              contentDescription = null,
            )
          },
          isError = appIdError != null,
          supportingText = appIdError?.let { msg -> { Text(msg) } },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Characters,
              keyboardType = KeyboardType.Ascii,
              imeAction = ImeAction.Next,
            ),
        )

        OutlinedTextField(
          value = passportNo,
          onValueChange = { raw ->
            passportNo = raw.uppercase().filter { !it.isWhitespace() }
            if (passportError != null) passportError = null
          },
          modifier = Modifier.fillMaxWidth().testTag("passport_no_input"),
          label = { Text(stringResource(R.string.field_passport_label)) },
          placeholder = { Text(stringResource(R.string.field_passport_hint)) },
          textStyle = MonospaceIdStyle,
          leadingIcon = {
            Icon(
              imageVector = Icons.Outlined.Badge,
              contentDescription = null,
            )
          },
          isError = passportError != null,
          supportingText = passportError?.let { msg -> { Text(msg) } },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.Characters,
              keyboardType = KeyboardType.Ascii,
              imeAction = ImeAction.Done,
            ),
          keyboardActions = KeyboardActions(onDone = { validateAndSave() }),
        )

        // Security Guarantee Card
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp).padding(top = 2.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = stringResource(R.string.security_note_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = stringResource(R.string.security_note_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
          onClick = ::validateAndSave,
          enabled = !isSaving,
          modifier = Modifier.fillMaxWidth().testTag("save_record_button"),
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(vertical = 16.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text =
              stringResource(
                if (isEditing) R.string.action_update_record else R.string.action_save_record,
              ),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
        }

        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun LivePassportPreviewCard(
  name: String,
  applicationId: String,
  passportNo: String,
  isPlaceholder: Boolean,
) {
  val primary = MaterialTheme.colorScheme.primary
  val accent = MaterialTheme.colorScheme.secondary
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .background(
          brush =
            Brush.linearGradient(
              colors = listOf(primary, primary.copy(alpha = 0.86f), accent.copy(alpha = 0.78f)),
            ),
          shape = RoundedCornerShape(20.dp),
        )
        .padding(18.dp),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.live_preview_label),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f),
        )
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = name,
        style = MaterialTheme.typography.titleLarge,
        color =
          MaterialTheme.colorScheme.onPrimary.copy(alpha = if (isPlaceholder) 0.65f else 1f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        Column(modifier = Modifier.weight(1.1f)) {
          Text(
            text = stringResource(R.string.label_application_id),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = applicationId,
            style = MonospaceIdStyle,
            color =
              MaterialTheme.colorScheme.onPrimary.copy(alpha = if (isPlaceholder) 0.55f else 1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Column(modifier = Modifier.weight(0.9f)) {
          Text(
            text = stringResource(R.string.label_passport_no),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f),
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = passportNo,
            style = MonospaceIdStyle,
            color =
              MaterialTheme.colorScheme.onPrimary.copy(alpha = if (isPlaceholder) 0.55f else 1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
