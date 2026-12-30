package com.example

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.AppDatabase
import com.example.data.PortalRepository
import com.example.data.PortalSite
import com.example.ui.components.PortalPickerSheet
import com.example.ui.theme.MonospaceIdStyle
import com.example.ui.theme.VisaAutoFillTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.json.JSONObject

class WebViewActivity : ComponentActivity() {
  companion object {
    const val EXTRA_NAME = "extra_name"
    const val EXTRA_APPLICATION_ID = "extra_application_id"
    const val EXTRA_PASSPORT_NO = "extra_passport_no"
    const val EXTRA_PORTAL_URL = "extra_portal_url"
    const val EXTRA_PORTAL_LABEL = "extra_portal_label"

    const val VISA_PORTAL_URL = PortalRepository.DEFAULT_PORTAL_URL
    private const val JS_BRIDGE_NAME = "VisaBridge"
  }

  private val mainHandler = Handler(Looper.getMainLooper())
  private var webViewRef: WebView? = null
  private var autofillScriptCache: String? = null
  private lateinit var portalRepository: PortalRepository

  private var currentPortalUrlState = mutableStateOf(VISA_PORTAL_URL)
  private var currentPortalLabelState = mutableStateOf(PortalRepository.DEFAULT_PORTAL_LABEL)
  private var allowedHostsSet: Set<String> = setOf("bangladesh.nic.in")

  private var statusMessageState = mutableStateOf("")
  private var pageProgressState = mutableIntStateOf(0)
  private var isLoadingState = mutableStateOf(true)
  private var loadErrorState = mutableStateOf<String?>(null)
  private var showCaptchaDialogState = mutableStateOf(false)
  private var showPortalSheetState = mutableStateOf(false)
  private var captchaBitmapState = mutableStateOf<Bitmap?>(null)
  private var captchaCapturingState = mutableStateOf(false)
  private var captchaFallbackNoticeState = mutableStateOf(false)
  private var captchaInputTextState = mutableStateOf("")
  private var captchaErrorState = mutableStateOf<String?>(null)
  private var autofillAttemptedForUrl: String? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    portalRepository = PortalRepository(AppDatabase.getInstance(this).portalDao())

    val applicantName = intent.getStringExtra(EXTRA_NAME).orEmpty()
    val applicationId = intent.getStringExtra(EXTRA_APPLICATION_ID).orEmpty().trim()
    val passportNo = intent.getStringExtra(EXTRA_PASSPORT_NO).orEmpty().trim()

    val requestedUrl = intent.getStringExtra(EXTRA_PORTAL_URL).orEmpty()
    val safeInitialUrl = PortalRepository.normalizePortalUrl(requestedUrl) ?: VISA_PORTAL_URL
    val initialHost = Uri.parse(safeInitialUrl).host?.lowercase().orEmpty()
    val initialLabel =
      intent.getStringExtra(EXTRA_PORTAL_LABEL).orEmpty().ifBlank {
        initialHost.removePrefix("www.").ifBlank { PortalRepository.DEFAULT_PORTAL_LABEL }
      }

    currentPortalUrlState.value = safeInitialUrl
    currentPortalLabelState.value = initialLabel
    if (initialHost.isNotBlank()) {
      allowedHostsSet = allowedHostsSet + initialHost
    }

    lifecycleScope.launch {
      portalRepository.ensureDefaultPortalExists()
      portalRepository.allPortals.collect { portals ->
        val hosts = mutableSetOf("bangladesh.nic.in")
        portals.forEach { site ->
          Uri.parse(site.url).host?.lowercase()?.takeIf { it.isNotBlank() }?.let { hosts.add(it) }
        }
        Uri.parse(currentPortalUrlState.value)
          .host
          ?.lowercase()
          ?.takeIf { it.isNotBlank() }
          ?.let { hosts.add(it) }
        allowedHostsSet = hosts
      }
    }

    statusMessageState.value = getString(R.string.status_loading_portal)

    setContent {
      VisaAutoFillTheme {
        val savedPortals by portalRepository.allPortals.collectAsStateWithLifecycle(emptyList())

        if (applicationId.isBlank() || passportNo.isBlank()) {
          MissingRecordFallback(onBack = { finish() })
        } else {
          WebViewScreen(
            applicantName = applicantName.ifBlank { getString(R.string.title_webview) },
            applicationId = applicationId,
            passportNo = passportNo,
            activePortalLabel = currentPortalLabelState.value,
            activePortalHost =
              Uri.parse(currentPortalUrlState.value).host?.removePrefix("www.")
                ?: currentPortalLabelState.value,
            statusMessage = statusMessageState.value,
            pageProgress = pageProgressState.intValue,
            isLoading = isLoadingState.value,
            loadError = loadErrorState.value,
            showCaptchaDialog = showCaptchaDialogState.value,
            captchaBitmap = captchaBitmapState.value,
            captchaCapturing = captchaCapturingState.value,
            captchaFallbackNotice = captchaFallbackNoticeState.value,
            captchaInput = captchaInputTextState.value,
            captchaError = captchaErrorState.value,
            onNavigateBack = { handleBackNavigation() },
            onReload = { reloadPortal() },
            onSwitchSiteClick = { showPortalSheetState.value = true },
            onRefill = { injectAndRunAutofill(applicationId, passportNo, forceDetectCaptcha = true) },
            onOpenCaptcha = { openCaptchaOverlay() },
            onDismissCaptcha = { showCaptchaDialogState.value = false },
            onCaptchaInputChange = {
              captchaInputTextState.value = it
              if (captchaErrorState.value != null) captchaErrorState.value = null
            },
            onRefreshCaptcha = { requestCaptchaRefresh() },
            onFillCaptcha = { autoSubmit -> submitCaptcha(autoSubmit) },
            onCreateWebView = { context ->
              createConfiguredWebView(context, applicationId, passportNo, safeInitialUrl)
            },
          )

          if (showPortalSheetState.value) {
            PortalPickerSheet(
              portals = savedPortals,
              activePortalUrl = currentPortalUrlState.value,
              onSelectPortal = { site ->
                showPortalSheetState.value = false
                lifecycleScope.launch { portalRepository.selectPortal(site.id) }
                switchToPortal(site.label, site.url)
              },
              onAddPortal = { label, normalizedUrl ->
                lifecycleScope.launch {
                  val added =
                    portalRepository.addPortal(
                      label = label,
                      rawUrl = normalizedUrl,
                      selectImmediately = true,
                    )
                  if (added != null) {
                    showPortalSheetState.value = false
                    switchToPortal(added.label, added.url)
                  }
                }
              },
              onDeletePortal = { site ->
                lifecycleScope.launch { portalRepository.deletePortal(site) }
              },
              onDismiss = { showPortalSheetState.value = false },
            )
          }
        }
      }
    }
  }

  private fun switchToPortal(label: String, rawUrl: String) {
    val safeUrl = PortalRepository.normalizePortalUrl(rawUrl) ?: return
    val host = Uri.parse(safeUrl).host?.lowercase().orEmpty()
    if (host.isNotBlank()) {
      allowedHostsSet = allowedHostsSet + host
    }
    currentPortalLabelState.value = label.ifBlank { host.removePrefix("www.") }
    currentPortalUrlState.value = safeUrl
    autofillAttemptedForUrl = null
    loadErrorState.value = null
    showCaptchaDialogState.value = false
    captchaBitmapState.value = null
    captchaInputTextState.value = ""
    statusMessageState.value =
      getString(R.string.status_switching_portal, host.removePrefix("www.").ifBlank { label })
    webViewRef?.loadUrl(safeUrl)
  }

  private fun handleBackNavigation() {
    val wv = webViewRef
    if (wv != null && wv.canGoBack()) {
      wv.goBack()
    } else {
      finish()
    }
  }

  private fun reloadPortal() {
    loadErrorState.value = null
    autofillAttemptedForUrl = null
    statusMessageState.value = getString(R.string.status_loading_portal)
    webViewRef?.loadUrl(currentPortalUrlState.value)
  }

  private fun openCaptchaOverlay() {
    captchaErrorState.value = null
    captchaCapturingState.value = true
    captchaFallbackNoticeState.value = false
    showCaptchaDialogState.value = true
    injectScriptIfNeeded {
      webViewRef?.evaluateJavascript(
        "window.VisaAutoFill && window.VisaAutoFill.detectCaptcha(true);",
        null,
      )
    }
  }

  private fun requestCaptchaRefresh() {
    captchaInputTextState.value = ""
    captchaErrorState.value = null
    captchaCapturingState.value = true
    captchaFallbackNoticeState.value = false
    injectScriptIfNeeded {
      webViewRef?.evaluateJavascript(
        "window.VisaAutoFill && window.VisaAutoFill.refreshCaptcha();",
        null,
      )
    }
  }

  private fun submitCaptcha(autoSubmit: Boolean) {
    val text = captchaInputTextState.value.trim()
    if (text.isEmpty()) {
      captchaErrorState.value = getString(R.string.captcha_error_empty)
      return
    }
    showCaptchaDialogState.value = false
    val safeCaptcha = JSONObject.quote(text)
    injectScriptIfNeeded {
      webViewRef?.evaluateJavascript(
        "window.VisaAutoFill && window.VisaAutoFill.fillCaptchaAndSubmit($safeCaptcha, $autoSubmit);",
        null,
      )
    }
  }

  private fun loadAutofillScript(): String {
    autofillScriptCache?.let { return it }
    val script = assets.open("autofill.js").bufferedReader().use { it.readText() }
    autofillScriptCache = script
    return script
  }

  private fun injectScriptIfNeeded(onReady: () -> Unit) {
    val wv = webViewRef ?: return
    val script = loadAutofillScript()
    wv.evaluateJavascript(script) { onReady() }
  }

  private fun injectAndRunAutofill(
    applicationId: String,
    passportNo: String,
    forceDetectCaptcha: Boolean,
  ) {
    val wv = webViewRef ?: return
    statusMessageState.value = getString(R.string.status_autofilling)
    val safeAppId = JSONObject.quote(applicationId)
    val safePassport = JSONObject.quote(passportNo)
    injectScriptIfNeeded {
      wv.evaluateJavascript(
        "window.VisaAutoFill && window.VisaAutoFill.fillForm($safeAppId, $safePassport, $forceDetectCaptcha);",
        null,
      )
    }
  }

  @SuppressLint("SetJavaScriptEnabled")
  private fun createConfiguredWebView(
    context: android.content.Context,
    applicationId: String,
    passportNo: String,
    initialUrl: String,
  ): WebView {
    return WebView(context).apply {
      layoutParams =
        ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )

      settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = false
        allowFileAccess = false
        allowContentAccess = false
        loadWithOverviewMode = true
        useWideViewPort = true
        builtInZoomControls = true
        displayZoomControls = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          safeBrowsingEnabled = true
        }
      }

      addJavascriptInterface(VisaJsBridge(), JS_BRIDGE_NAME)

      webChromeClient =
        object : WebChromeClient() {
          override fun onProgressChanged(view: WebView?, newProgress: Int) {
            pageProgressState.intValue = newProgress
            isLoadingState.value = newProgress < 100
          }
        }

      webViewClient =
        object : WebViewClient() {
          override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
          ): Boolean {
            val uri = request?.url ?: return true
            return !isAllowedPortalUri(uri)
          }

          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            isLoadingState.value = true
            loadErrorState.value = null
            statusMessageState.value = getString(R.string.status_loading_portal)
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            isLoadingState.value = false
            val currentUrl = url ?: return
            val uri = Uri.parse(currentUrl)
            if (isAllowedPortalUri(uri) && autofillAttemptedForUrl != currentUrl) {
              autofillAttemptedForUrl = currentUrl
              mainHandler.postDelayed(
                { injectAndRunAutofill(applicationId, passportNo, forceDetectCaptcha = true) },
                450L,
              )
            }
          }

          override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?,
          ) {
            super.onReceivedError(view, request, error)
            if (request?.isForMainFrame == true) {
              isLoadingState.value = false
              val message = getString(R.string.status_page_error)
              loadErrorState.value = message
              statusMessageState.value = message
            }
          }
        }

      webViewRef = this
      loadUrl(initialUrl)
    }
  }

  private fun isAllowedPortalUri(uri: Uri): Boolean {
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "https" && scheme != "http") return false
    val host = uri.host?.lowercase() ?: return false
    val allowed = allowedHostsSet.any { target -> host == target || host.endsWith(".$target") }
    if (!allowed) {
      mainHandler.post {
        statusMessageState.value = getString(R.string.status_blocked_url)
      }
    }
    return allowed
  }

  private fun decodeCaptchaBitmapFromDataUrl(dataUrl: String): Bitmap? {
    if (dataUrl.isBlank()) return null
    val marker = "base64,"
    val index = dataUrl.indexOf(marker)
    if (index == -1) return null
    return try {
      val base64Bytes = Base64.decode(dataUrl.substring(index + marker.length), Base64.DEFAULT)
      BitmapFactory.decodeByteArray(base64Bytes, 0, base64Bytes.size)
    } catch (_: IllegalArgumentException) {
      null
    }
  }

  private fun cropCaptchaFromWebView(
    rectJson: JSONObject,
    viewportWidth: Double,
    viewportHeight: Double,
  ): Bitmap? {
    val wv = webViewRef ?: return null
    if (wv.width <= 0 || wv.height <= 0 || viewportWidth <= 0.0 || viewportHeight <= 0.0) {
      return null
    }
    return try {
      val scaleX = wv.width.toDouble() / viewportWidth
      val scaleY = wv.height.toDouble() / viewportHeight

      val left = (rectJson.optDouble("left", 0.0) * scaleX).roundToInt().coerceIn(0, wv.width - 1)
      val top = (rectJson.optDouble("top", 0.0) * scaleY).roundToInt().coerceIn(0, wv.height - 1)
      val width =
        (rectJson.optDouble("width", 0.0) * scaleX)
          .roundToInt()
          .coerceIn(1, wv.width - left)
      val height =
        (rectJson.optDouble("height", 0.0) * scaleY)
          .roundToInt()
          .coerceIn(1, wv.height - top)

      if (width < 20 || height < 12) return null

      val fullBitmap = Bitmap.createBitmap(wv.width, wv.height, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(fullBitmap)
      canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
      wv.draw(canvas)

      val cropped = Bitmap.createBitmap(fullBitmap, left, top, width, height)
      if (cropped !== fullBitmap) {
        fullBitmap.recycle()
      }
      cropped
    } catch (_: Exception) {
      null
    }
  }

  override fun onDestroy() {
    mainHandler.removeCallbacksAndMessages(null)
    webViewRef?.apply {
      removeJavascriptInterface(JS_BRIDGE_NAME)
      stopLoading()
      destroy()
    }
    webViewRef = null
    super.onDestroy()
  }

  private inner class VisaJsBridge {
    @JavascriptInterface
    fun onAutofillResult(json: String) {
      mainHandler.post {
        try {
          val obj = JSONObject(json)
          val appFilled = obj.optBoolean("appIdFilled", false)
          val passportFilled = obj.optBoolean("passportFilled", false)
          statusMessageState.value =
            when {
              appFilled && passportFilled -> getString(R.string.status_form_filled)
              appFilled || passportFilled -> getString(R.string.status_partial_fill)
              else -> getString(R.string.status_partial_fill)
            }
        } catch (_: Exception) {}
      }
    }

    @JavascriptInterface
    fun onCaptchaFound(json: String) {
      mainHandler.post {
        captchaCapturingState.value = false
        try {
          val obj = JSONObject(json)
          val found = obj.optBoolean("found", false)
          if (!found) {
            captchaBitmapState.value = null
            captchaFallbackNoticeState.value = true
            statusMessageState.value = getString(R.string.status_captcha_missing)
            return@post
          }

          val dataUrl = obj.optString("dataUrl", "")
          val rect = obj.optJSONObject("rect")
          val vpWidth = obj.optDouble("viewportWidth", 1.0)
          val vpHeight = obj.optDouble("viewportHeight", 1.0)

          val bitmap =
            decodeCaptchaBitmapFromDataUrl(dataUrl)
              ?: rect?.let { cropCaptchaFromWebView(it, vpWidth, vpHeight) }

          captchaBitmapState.value = bitmap
          captchaFallbackNoticeState.value = bitmap == null
          statusMessageState.value = getString(R.string.status_captcha_detected)
          showCaptchaDialogState.value = true
        } catch (_: Exception) {
          captchaBitmapState.value = null
          captchaFallbackNoticeState.value = true
        }
      }
    }

    @JavascriptInterface
    fun onCaptchaSubmitResult(json: String) {
      mainHandler.post {
        try {
          val obj = JSONObject(json)
          val submitted = obj.optBoolean("submitClicked", false)
          val filled = obj.optBoolean("captchaFilled", false)
          statusMessageState.value =
            when {
              submitted -> getString(R.string.status_submitted)
              filled -> getString(R.string.status_captcha_filled)
              else -> getString(R.string.status_captcha_missing)
            }
        } catch (_: Exception) {}
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebViewScreen(
  applicantName: String,
  applicationId: String,
  passportNo: String,
  activePortalLabel: String,
  activePortalHost: String,
  statusMessage: String,
  pageProgress: Int,
  isLoading: Boolean,
  loadError: String?,
  showCaptchaDialog: Boolean,
  captchaBitmap: Bitmap?,
  captchaCapturing: Boolean,
  captchaFallbackNotice: Boolean,
  captchaInput: String,
  captchaError: String?,
  onNavigateBack: () -> Unit,
  onReload: () -> Unit,
  onSwitchSiteClick: () -> Unit,
  onRefill: () -> Unit,
  onOpenCaptcha: () -> Unit,
  onDismissCaptcha: () -> Unit,
  onCaptchaInputChange: (String) -> Unit,
  onRefreshCaptcha: () -> Unit,
  onFillCaptcha: (autoSubmit: Boolean) -> Unit,
  onCreateWebView: (android.content.Context) -> WebView,
) {
  BackHandler { onNavigateBack() }

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      Column {
        TopAppBar(
          title = {
            Column {
              Text(
                text = applicantName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "$applicationId • $passportNo",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          },
          navigationIcon = {
            IconButton(
              onClick = onNavigateBack,
              modifier = Modifier.testTag("webview_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_navigate_back),
              )
            }
          },
          actions = {
            IconButton(
              onClick = onReload,
              modifier = Modifier.testTag("webview_reload_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.cd_reload_page),
              )
            }
          },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.primary,
              titleContentColor = MaterialTheme.colorScheme.onPrimary,
              navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
              actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        )

        // Interactive active portal strip so user can switch between 2-3 sites in one tap
        Surface(
          modifier =
            Modifier.fillMaxWidth()
              .clickable(onClick = onSwitchSiteClick)
              .testTag("webview_portal_switcher_bar"),
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Language,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "$activePortalLabel • $activePortalHost",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.primary,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.SwapHoriz,
                  contentDescription = stringResource(R.string.cd_switch_portal),
                  tint = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = stringResource(R.string.action_switch_site),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
          }
        }

        if (isLoading) {
          LinearProgressIndicator(
            progress = { (pageProgress / 100f).coerceIn(0.05f, 1f) },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = MaterialTheme.colorScheme.tertiary,
            trackColor = MaterialTheme.colorScheme.primaryContainer,
          )
        }
      }
    },
    bottomBar = {
      Surface(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
          Text(
            text = statusMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = 8.dp),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = onRefill,
              modifier = Modifier.weight(1f).testTag("webview_refill_button"),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.action_refill_short),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
              )
            }

            Button(
              onClick = onOpenCaptcha,
              modifier = Modifier.weight(1.25f).testTag("webview_captcha_button"),
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.tertiary,
                  contentColor = MaterialTheme.colorScheme.onTertiary,
                ),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ZoomIn,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.action_captcha_short),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).imePadding(),
    ) {
      AndroidView(
        factory = onCreateWebView,
        modifier = Modifier.fillMaxSize().testTag("visa_portal_webview"),
      )

      if (loadError != null) {
        Surface(
          modifier =
            Modifier.align(Alignment.Center)
              .padding(24.dp)
              .fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 8.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = loadError,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedButton(
                onClick = onSwitchSiteClick,
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.SwapHoriz,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.action_switch_site))
              }
              Button(
                onClick = onReload,
                modifier = Modifier.testTag("webview_retry_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.action_retry))
              }
            }
          }
        }
      }
    }
  }

  if (showCaptchaDialog) {
    CaptchaZoomDialog(
      captchaBitmap = captchaBitmap,
      isCapturing = captchaCapturing,
      showFallbackNotice = captchaFallbackNotice,
      inputText = captchaInput,
      inputError = captchaError,
      onInputChange = onCaptchaInputChange,
      onRefresh = onRefreshCaptcha,
      onDismiss = onDismissCaptcha,
      onFillOnly = { onFillCaptcha(false) },
      onSubmitAndCheck = { onFillCaptcha(true) },
    )
  }
}

@Composable
private fun CaptchaZoomDialog(
  captchaBitmap: Bitmap?,
  isCapturing: Boolean,
  showFallbackNotice: Boolean,
  inputText: String,
  inputError: String?,
  onInputChange: (String) -> Unit,
  onRefresh: () -> Unit,
  onDismiss: () -> Unit,
  onFillOnly: () -> Unit,
  onSubmitAndCheck: () -> Unit,
) {
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    runCatching { focusRequester.requestFocus() }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).imePadding(),
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 12.dp,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.captcha_dialog_title),
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.captcha_dialog_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("captcha_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_close_dialog),
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(116.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(Color.White)
              .padding(8.dp),
          contentAlignment = Alignment.Center,
        ) {
          when {
            isCapturing -> {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                  modifier = Modifier.size(28.dp),
                  strokeWidth = 3.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = stringResource(R.string.captcha_capturing),
                  style = MaterialTheme.typography.bodyMedium,
                  color = Color(0xFF4E5B69),
                )
              }
            }

            captchaBitmap != null -> {
              Image(
                bitmap = captchaBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_captcha_preview),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
              )
            }

            showFallbackNotice -> {
              Text(
                text = stringResource(R.string.captcha_fallback_note),
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF4E5B69),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(
            onClick = onRefresh,
            modifier = Modifier.testTag("captcha_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = stringResource(R.string.cd_refresh_captcha),
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.captcha_refresh_label),
              color = MaterialTheme.colorScheme.secondary,
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
          value = inputText,
          onValueChange = onInputChange,
          modifier =
            Modifier.fillMaxWidth()
              .focusRequester(focusRequester)
              .testTag("captcha_text_input"),
          label = { Text(stringResource(R.string.captcha_input_label)) },
          placeholder = { Text(stringResource(R.string.captcha_input_placeholder)) },
          textStyle = MonospaceIdStyle.copy(fontWeight = FontWeight.Bold),
          isError = inputError != null,
          supportingText = inputError?.let { msg -> { Text(msg) } },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          keyboardOptions =
            KeyboardOptions(
              capitalization = KeyboardCapitalization.None,
              autoCorrectEnabled = false,
              keyboardType = KeyboardType.Ascii,
              imeAction = ImeAction.Done,
            ),
          keyboardActions = KeyboardActions(onDone = { onSubmitAndCheck() }),
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onFillOnly,
            modifier = Modifier.weight(1f).testTag("captcha_fill_only_button"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(vertical = 13.dp),
          ) {
            Text(
              text = stringResource(R.string.action_fill_only),
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
            )
          }

          Button(
            onClick = onSubmitAndCheck,
            modifier = Modifier.weight(1.35f).testTag("captcha_submit_button"),
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
              ),
            contentPadding = PaddingValues(vertical = 13.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Send,
              contentDescription = null,
              modifier = Modifier.size(17.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.action_submit_captcha),
              style = MaterialTheme.typography.labelLarge,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MissingRecordFallback(onBack: () -> Unit) {
  Column(
    modifier = Modifier.fillMaxSize().padding(28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      text = stringResource(R.string.missing_record_error),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Button(onClick = onBack) {
      Text(text = stringResource(R.string.cd_navigate_back))
    }
  }
}
