package com.vendetta.rinconcitoencantador

import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.vendetta.rinconcitoencantador.ui.theme.BrandError
import com.vendetta.rinconcitoencantador.ui.theme.BrandErrorSurface
import com.vendetta.rinconcitoencantador.ui.theme.BrandInk
import com.vendetta.rinconcitoencantador.ui.theme.BrandOrange
import com.vendetta.rinconcitoencantador.ui.theme.RinconcitoEncantadorTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class AppScreen {
    Home,
    Loading,
    Web
}

class MainActivity : ComponentActivity() {

    companion object {
        // Si la app estuvo en segundo plano más de este tiempo, recarga el WebView
        private const val BACKGROUND_REFRESH_THRESHOLD_MS = 2 * 60 * 1000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        CookieManager.getInstance().setAcceptCookie(true)
        android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        hideSystemUI()

        setContent {
            RinconcitoEncantadorTheme(darkTheme = false, dynamicColor = false) {
                WebViewApp()
            }
        }
    }

    @Composable
    fun WebViewApp() {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val settings by UrlDataStore.getSettings(context).collectAsState(initial = null)

        var screen by remember { mutableStateOf(AppScreen.Home) }
        var showSettings by remember { mutableStateOf(false) }
        var statusMessage by remember { mutableStateOf<String?>(null) }
        var connectStartedAt by remember { mutableLongStateOf(0L) }
        var tick by remember { mutableLongStateOf(0L) }

        val timeoutSeconds = settings?.timeoutSeconds ?: UrlDataStore.DEFAULT_TIMEOUT_SECONDS
        val savedUrl = settings?.url

        BackHandler(enabled = screen != AppScreen.Home) {
            screen = AppScreen.Home
        }

        LaunchedEffect(screen) {
            if (screen == AppScreen.Loading) {
                while (isActive) {
                    tick = System.currentTimeMillis()
                    delay(250)
                }
            }
        }

        val remainingSeconds = if (screen == AppScreen.Loading && connectStartedAt > 0L) {
            val elapsedMs = (if (tick > 0L) tick else System.currentTimeMillis()) - connectStartedAt
            ((timeoutSeconds * 1000L - elapsedMs) / 1000L).toInt().coerceAtLeast(0)
        } else {
            timeoutSeconds
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (screen != AppScreen.Home && !savedUrl.isNullOrBlank()) {
                WebViewScreen(
                    url = savedUrl,
                    timeoutSeconds = timeoutSeconds,
                    reloadWhenVisible = screen == AppScreen.Web,
                    onLoaded = {
                        if (screen == AppScreen.Loading) screen = AppScreen.Web
                    },
                    onLoadError = { description ->
                        if (screen == AppScreen.Loading) {
                            screen = AppScreen.Home
                            statusMessage = description
                        }
                    }
                )
            }

            if (screen != AppScreen.Web) {
                HomeScreen(
                    isConnecting = screen == AppScreen.Loading,
                    remainingSeconds = remainingSeconds,
                    statusMessage = statusMessage,
                    settingsReady = settings != null,
                    onOpenSettings = { showSettings = true },
                    onEnter = {
                        val current = settings ?: return@HomeScreen
                        if (current.url.isNullOrBlank()) {
                            statusMessage = "Configura la dirección del sistema antes de entrar."
                            showSettings = true
                            return@HomeScreen
                        }
                        statusMessage = null
                        connectStartedAt = System.currentTimeMillis()
                        tick = connectStartedAt
                        screen = AppScreen.Loading
                    },
                    onCancel = { screen = AppScreen.Home }
                )
            }
        }

        if (showSettings) {
            SettingsDialog(
                initialUrl = savedUrl.orEmpty(),
                initialTimeout = timeoutSeconds,
                onDismiss = { showSettings = false },
                onSave = { url, timeout ->
                    scope.launch {
                        UrlDataStore.saveSettings(context, url, timeout)
                        statusMessage = null
                        showSettings = false
                    }
                }
            )
        }
    }

    @Composable
    fun HomeScreen(
        isConnecting: Boolean,
        remainingSeconds: Int,
        statusMessage: String?,
        settingsReady: Boolean,
        onOpenSettings: () -> Unit,
        onEnter: () -> Unit,
        onCancel: () -> Unit
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false).consume()
                    }
                }
        ) {
            if (!isConnecting) {
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Configuración",
                        tint = BrandInk,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.mipmap.ic_launcher_foreground),
                    contentDescription = "Easy Restaurant",
                    modifier = Modifier.size(if (isConnecting) 150.dp else 210.dp)
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Easy Restaurant",
                    color = BrandInk,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(28.dp))

                if (isConnecting) {
                    CircularProgressIndicator(color = BrandOrange)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Conectando…",
                        color = BrandInk,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Tiempo restante: $remainingSeconds s",
                        color = BrandInk.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(24.dp))
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Cancelar")
                    }
                } else {
                    Button(
                        onClick = onEnter,
                        enabled = settingsReady,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandOrange,
                            contentColor = Color.White,
                            disabledContainerColor = BrandOrange.copy(alpha = 0.4f),
                            disabledContentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "Entrar al sistema",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(18.dp))
                        Surface(
                            color = BrandErrorSurface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusMessage,
                                color = BrandError,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun SettingsDialog(
        initialUrl: String,
        initialTimeout: Int,
        onDismiss: () -> Unit,
        onSave: (String, Int) -> Unit
    ) {
        var url by remember(initialUrl) { mutableStateOf(initialUrl) }
        var timeout by remember(initialTimeout) { mutableFloatStateOf(initialTimeout.toFloat()) }
        var urlError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = Color.White,
            title = {
                Text(
                    text = "Configuración",
                    color = BrandInk,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Dirección del sistema",
                        color = BrandInk,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = {
                            url = it
                            urlError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("192.168.1.100:3000") },
                        isError = urlError != null,
                        supportingText = {
                            Text(urlError ?: "Puedes escribirla con o sin http://")
                        }
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "Tiempo de espera: ${timeout.toInt()} s",
                        color = BrandInk,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = timeout,
                        onValueChange = { timeout = it },
                        valueRange = UrlDataStore.MIN_TIMEOUT_SECONDS.toFloat()..UrlDataStore.MAX_TIMEOUT_SECONDS.toFloat(),
                        steps = 21,
                        colors = SliderDefaults.colors(
                            thumbColor = BrandOrange,
                            activeTrackColor = BrandOrange
                        )
                    )
                    Text(
                        text = "Si la página no responde en ese tiempo, vuelves al inicio.",
                        color = BrandInk.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (url.isBlank()) {
                            urlError = "Escribe una dirección"
                            return@Button
                        }
                        onSave(url, timeout.roundToInt())
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandOrange,
                        contentColor = Color.White
                    )
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancelar", color = BrandInk)
                }
            }
        )
    }

    @Composable
    fun WebViewScreen(
        url: String,
        timeoutSeconds: Int,
        reloadWhenVisible: Boolean,
        onLoaded: () -> Unit,
        onLoadError: (String) -> Unit
    ) {
        val lifecycleOwner = LocalLifecycleOwner.current
        val webViewRef = remember { mutableStateOf<WebView?>(null) }
        val pageReady = remember { mutableStateOf(false) }
        val allowReload = rememberUpdatedState(reloadWhenVisible)
        val gate = remember(url) {
            object {
                var settled = false
                var failed = false
            }
        }
        val callbacks = remember {
            object {
                var onLoaded: () -> Unit = {}
                var onLoadError: (String) -> Unit = {}
            }
        }
        callbacks.onLoaded = onLoaded
        callbacks.onLoadError = onLoadError

        DisposableEffect(lifecycleOwner) {
            var backgroundedAt: Long? = null
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        backgroundedAt = System.currentTimeMillis()
                    }
                    Lifecycle.Event.ON_START -> {
                        val pausedAt = backgroundedAt ?: return@LifecycleEventObserver
                        val elapsed = System.currentTimeMillis() - pausedAt
                        if (elapsed >= BACKGROUND_REFRESH_THRESHOLD_MS &&
                            pageReady.value &&
                            allowReload.value
                        ) {
                            webViewRef.value?.reload()
                        }
                        backgroundedAt = null
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                webViewRef.value?.stopLoading()
            }
        }

        LaunchedEffect(url, timeoutSeconds) {
            delay(timeoutSeconds * 1000L)
            if (!gate.settled) {
                gate.settled = true
                webViewRef.value?.stopLoading()
                callbacks.onLoadError(
                    "No se pudo conectar en $timeoutSeconds segundos. Revisa la dirección o la red."
                )
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    webViewRef.value = this
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        loadsImagesAutomatically = true
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                        javaScriptCanOpenWindowsAutomatically = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }

                    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                    warnIfWebViewOutdated(context)

                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            url: String?
                        ): Boolean = false

                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            super.onPageFinished(view, finishedUrl)
                            if (gate.settled || gate.failed) return
                            if (finishedUrl.isNullOrBlank() || finishedUrl == "about:blank") return
                            view?.postDelayed({
                                if (gate.settled || gate.failed) return@postDelayed
                                gate.settled = true
                                pageReady.value = true
                                callbacks.onLoaded()
                            }, 250)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            if (request?.isForMainFrame != true) return
                            gate.failed = true
                            if (gate.settled) return
                            gate.settled = true
                            view?.stopLoading()
                            val description = error?.description?.toString() ?: "error desconocido"
                            callbacks.onLoadError(
                                "No se pudo cargar la página: $description"
                            )
                        }
                    }

                    webChromeClient = WebChromeClient()
                    loadUrl(url)
                }
            },
            update = { webView ->
                webViewRef.value = webView
            }
        )
    }

    private val MIN_CHROMIUM_VERSION = 111

    private fun warnIfWebViewOutdated(context: android.content.Context) {
        val userAgent = WebSettings.getDefaultUserAgent(context)
        val version = Regex("Chrome/(\\d+)").find(userAgent)
            ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return

        android.util.Log.i(
            "WebViewCompat",
            "Android System WebView -> Chromium $version | UA: $userAgent"
        )

        if (version < MIN_CHROMIUM_VERSION) {
            Toast.makeText(
                context,
                "Tu Android System WebView (Chromium $version) está desactualizado. " +
                    "Actualízalo desde Play Store para que los estilos se vean igual que en Chrome.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun hideSystemUI() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            (android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }
}
