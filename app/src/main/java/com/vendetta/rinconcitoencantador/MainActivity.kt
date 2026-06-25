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
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Habilitar cookies globalmente
        CookieManager.getInstance().setAcceptCookie(true)
        android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        hideSystemUI()

        setContent {
            WebViewApp()
        }
    }

    @Composable
    fun WebViewApp() {
        val context = androidx.compose.ui.platform.LocalContext.current
        val scope = rememberCoroutineScope()

        // Leer URL guardada en DataStore
        val savedUrl by UrlDataStore.getUrl(context).collectAsState(initial = null)
        var tempUrl by remember { mutableStateOf("") }

        if (savedUrl == null) {
            // Pedir URL la primera vez
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(30.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Introduce la URL:", style = MaterialTheme.typography.titleLarge)

                Spacer(Modifier.height(20.dp))

                OutlinedTextField(
                    value = if (tempUrl.isNotBlank()) tempUrl else "192.168.1.100:3000",
                    onValueChange = { tempUrl = it },
                    label = { Text("https://192.168.1.100:3000") },
                    singleLine = true
                )

                Spacer(Modifier.height(20.dp))

                Button(
                    onClick = {
                        if (tempUrl.isNotBlank()) {
                            scope.launch {
                                UrlDataStore.saveUrl(context, tempUrl)
                            }
                        }
                    }
                ) {
                    Text("Guardar y abrir")
                }
            }

        } else {
            // Abrir WebView directamente si hay URL guardada
            WebViewScreen(
                url = savedUrl!!,
                onLoadError = { description ->
                    // Si la página no carga, borrar la URL guardada para no
                    // quedar atrapado en un loop intentando abrir una URL mala
                    scope.launch {
                        UrlDataStore.clearUrl(context)
                    }
                    Toast.makeText(
                        context,
                        "No se pudo cargar la página: $description. Introduce la URL de nuevo.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            )
        }
    }

    @Composable
    fun WebViewScreen(url: String, onLoadError: (String) -> Unit) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                WebView(context).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        loadsImagesAutomatically = true
                        useWideViewPort = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        cacheMode = WebSettings.LOAD_DEFAULT
                    }

                    // Cookies
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    // WebViewClient moderno para evitar ERR_CACHE_MISS
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            url: String?
                        ): Boolean {
                            // Dejar que WebView maneje la navegación
                            return false
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            // Solo reaccionar a errores de la página principal,
                            // no de recursos secundarios (imágenes, scripts, etc.)
                            if (request?.isForMainFrame == true) {
                                val description = error?.description?.toString() ?: "error desconocido"
                                onLoadError(description)
                            }
                        }
                    }

                    webChromeClient = WebChromeClient()

                    loadUrl(url)
                }
            }
        )
    }

    private fun hideSystemUI() {
        window.decorView.systemUiVisibility =
            (android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }
}
