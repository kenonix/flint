package dev.flint.shared

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import dev.flint.designsystem.FlintHorizontalHairline
import dev.flint.designsystem.FlintIconButton
import dev.flint.designsystem.FlintIconType
import dev.flint.designsystem.FlintStatusChip
import dev.flint.designsystem.FlintTheme
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun WebPreviewPane(
    initialUrl: String,
    activeDistro: LinuxDistro?,
    guiBackend: GuiBackend,
    expanded: Boolean,
    hidden: Boolean,
    onToggleExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val colors = FlintTheme.colors
    val s = flintStrings
    val scope = rememberCoroutineScope()

    val isDisplayMode = guiBackend == GuiBackend.BuiltInDisplay
    val defaultUrl = if (isDisplayMode) {
        "http://127.0.0.1:6080/vnc.html?autoconnect=true&resize=scale"
    } else {
        initialUrl
    }

    var urlInput by remember(defaultUrl) { mutableStateOf(defaultUrl) }
    var activeUrl by remember(defaultUrl) { mutableStateOf(if (isDisplayMode) "" else defaultUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    var displayRunning by remember { mutableStateOf(LinuxRuntime.isBuiltInDisplayRunning()) }
    var displayStarting by remember { mutableStateOf(false) }
    var displayStatus by remember { mutableStateOf<String?>(null) }
    var currentScale by remember { mutableStateOf(1f) }
    var resetZoomAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Force noVNC canvas to re-fit cleanly when display returns from keyboard-hidden state
    LaunchedEffect(hidden, expanded) {
        if (!hidden) {
            webViewRef?.requestLayout()
            webViewRef?.evaluateJavascript("window.dispatchEvent(new Event('resize'));", null)
        }
    }

    // Auto-reconnect if the built-in display server is already running when opening the pane
    LaunchedEffect(isDisplayMode) {
        if (isDisplayMode && LinuxRuntime.isBuiltInDisplayRunning()) {
            displayRunning = true
            urlInput = defaultUrl
            activeUrl = defaultUrl
        }
    }

    Column(
        modifier = modifier
            .background(colors.surface1),
    ) {
        // Preview toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isDisplayMode) {
                FlintStatusChip(
                    label = when {
                        displayStarting -> s.displayStarting
                        displayRunning -> s.stopDisplay
                        else -> s.startDisplay
                    },
                    dotColor = when {
                        displayStarting -> colors.statusWarning
                        displayRunning -> colors.statusSuccess
                        else -> colors.accent
                    },
                    onClick = {
                        if (displayStarting) return@FlintStatusChip
                        if (displayRunning) {
                            LinuxRuntime.stopBuiltInDisplay()
                            displayRunning = false
                            displayStatus = null
                            activeUrl = ""
                        } else {
                            displayStarting = true
                            displayStatus = s.displayStarting
                            scope.launch {
                                val res = LinuxRuntime.startBuiltInDisplay(activeDistro) { msg ->
                                    displayStatus = msg
                                }
                                displayStarting = false
                                res.onSuccess { vncUrl ->
                                    displayRunning = true
                                    displayStatus = null
                                    urlInput = vncUrl
                                    activeUrl = vncUrl
                                    webViewRef?.loadUrl(vncUrl)
                                }.onFailure { err ->
                                    displayRunning = false
                                    displayStatus = err.message ?: "Failed to start display"
                                }
                            }
                        }
                    },
                )
                if (displayRunning && !displayStarting) {
                    FlintStatusChip(
                        label = s.reconnectDisplay,
                        dotColor = colors.accent,
                        onClick = {
                            val bust = "$defaultUrl&_t=${System.currentTimeMillis()}"
                            activeUrl = bust
                            webViewRef?.loadUrl(bust)
                        },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surface0)
                    .border(1.dp, colors.hairline, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                BasicTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.textPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        activeUrl = urlInput.trim()
                        webViewRef?.loadUrl(activeUrl)
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (currentScale != 1f) {
                FlintStatusChip(
                    label = "${(currentScale * 100).toInt()}%",
                    onClick = { resetZoomAction?.invoke() },
                )
            }
            FlintStatusChip(
                label = if (expanded) "↙" else "⤢",
                dotColor = if (expanded) colors.accent else null,
                onClick = onToggleExpand,
            )
            FlintIconButton(icon = FlintIconType.Close, onClick = onClose)
        }

        if (displayStatus != null) {
            Text(
                text = displayStatus!!,
                color = if (displayStarting) colors.accent else colors.statusError,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface0)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        FlintHorizontalHairline()

        if (activeUrl.isBlank()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(colors.surface0)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = s.builtInDisplayTip,
                    color = colors.textMuted,
                    fontSize = 12.sp,
                )
            }
        } else {
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxSize(),
                factory = { ctx ->
                    val webView = WebView(ctx).apply {
                        webViewClient = WebViewClient()
                        webChromeClient = WebChromeClient()
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.allowFileAccess = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        setBackgroundColor(android.graphics.Color.parseColor("#0B0C0E"))
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                        )
                        addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
                            val newH = bottom - top
                            val oldH = oldBottom - oldTop
                            if (newH > 80 && newH != oldH) {
                                postDelayed({
                                    evaluateJavascript(
                                        "window.dispatchEvent(new Event('resize'));",
                                        null,
                                    )
                                }, 80)
                            }
                        }
                        loadUrl(activeUrl)
                    }
                    webViewRef = webView

                    // Native 2-finger pinch-to-zoom & pan wrapper (bypasses noVNC user-scalable=no)
                    object : FrameLayout(ctx) {
                        private var scale = 1f
                        private var panX = 0f
                        private var panY = 0f
                        private var lastFocusX = 0f
                        private var lastFocusY = 0f
                        private var multiTouchActive = false

                        private val scaleDetector = ScaleGestureDetector(
                            ctx,
                            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                override fun onScale(detector: ScaleGestureDetector): Boolean {
                                    scale = (scale * detector.scaleFactor).coerceIn(0.6f, 3.5f)
                                    webView.scaleX = scale
                                    webView.scaleY = scale
                                    if (scale <= 1.02f) {
                                        panX = 0f
                                        panY = 0f
                                        webView.translationX = 0f
                                        webView.translationY = 0f
                                    }
                                    currentScale = scale
                                    return true
                                }
                            },
                        )

                        init {
                            clipChildren = true
                            setBackgroundColor(android.graphics.Color.parseColor("#0B0C0E"))
                            addView(webView)
                            resetZoomAction = {
                                scale = 1f
                                panX = 0f
                                panY = 0f
                                webView.scaleX = 1f
                                webView.scaleY = 1f
                                webView.translationX = 0f
                                webView.translationY = 0f
                                currentScale = 1f
                            }
                        }

                        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                            if (ev.pointerCount >= 2) {
                                scaleDetector.onTouchEvent(ev)
                                val focusX = (ev.getX(0) + ev.getX(1)) / 2f
                                val focusY = (ev.getY(0) + ev.getY(1)) / 2f
                                when (ev.actionMasked) {
                                    MotionEvent.ACTION_POINTER_DOWN -> {
                                        multiTouchActive = true
                                        lastFocusX = focusX
                                        lastFocusY = focusY
                                    }
                                    MotionEvent.ACTION_MOVE -> {
                                        if (multiTouchActive && scale > 1.02f) {
                                            val maxX = (width * (scale - 1f)) / 2f
                                            val maxY = (height * (scale - 1f)) / 2f
                                            panX = (panX + (focusX - lastFocusX)).coerceIn(-maxX, maxX)
                                            panY = (panY + (focusY - lastFocusY)).coerceIn(-maxY, maxY)
                                            webView.translationX = panX
                                            webView.translationY = panY
                                        }
                                        lastFocusX = focusX
                                        lastFocusY = focusY
                                    }
                                }
                                return true
                            }
                            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                                if (multiTouchActive) {
                                    multiTouchActive = false
                                    return true
                                }
                            }
                            return super.dispatchTouchEvent(ev)
                        }
                    }
                },
                update = { _ ->
                    val view = webViewRef ?: return@AndroidView
                    if (view.url != activeUrl && activeUrl.isNotBlank()) {
                        view.loadUrl(activeUrl)
                    }
                },
            )
        }
    }
}
