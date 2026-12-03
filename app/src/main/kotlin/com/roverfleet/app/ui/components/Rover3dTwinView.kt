package com.roverfleet.app.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.roverfleet.app.model.RoverFleetUiState
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.ui.theme.AetherHudLabel
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SlateGlass
import com.roverfleet.app.ui.theme.accentForRover
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private const val ASSET_HOST = "appassets.androidplatform.net"

private fun mimeTypeForAsset(path: String): String = when {
    path.endsWith(".html", ignoreCase = true) -> "text/html"
    path.endsWith(".js", ignoreCase = true) -> "application/javascript"
    path.endsWith(".glb", ignoreCase = true) -> "model/gltf-binary"
    path.endsWith(".css", ignoreCase = true) -> "text/css"
    path.endsWith(".svg", ignoreCase = true) -> "image/svg+xml"
    else -> "application/octet-stream"
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Rover3dDigitalTwinView(
    uiState: RoverFleetUiState,
    modifier: Modifier = Modifier,
) {
    val accent = accentForRover(uiState.activeRover)
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF070D18), Color(0xFF0F1B2E), Color(0xFF070D18)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height * 0.56f)
                for (i in -4..4) {
                    val x = c.x + i * 24.dp.toPx()
                    drawLine(accent.copy(alpha = 0.14f), Offset(x, c.y - 42.dp.toPx()), Offset(x, c.y + 42.dp.toPx()), 1.dp.toPx())
                }
                for (j in -2..2) {
                    val y = c.y + j * 16.dp.toPx()
                    drawLine(accent.copy(alpha = 0.14f), Offset(c.x - 100.dp.toPx(), y), Offset(c.x + 100.dp.toPx(), y), 1.dp.toPx())
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .background(SlateGlass, RoundedCornerShape(12.dp))
                    .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "3D GLB DIGITAL TWIN",
                    style = AetherHudLabel.copy(fontSize = 10.sp),
                    color = accent,
                )
                Text(
                    text = if (uiState.activeRover == RoverType.ROVER_2WD) "Tripo PBR 2WD + 64-Ray ToF" else "Mecanum Pro + 5x ToF",
                    style = AetherHudLabel.copy(fontSize = 8.5.sp),
                    color = MistWhite.copy(alpha = 0.85f),
                )
            }
        }
        return
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastPushMs by remember { mutableLongStateOf(0L) }

    val payloadJson = remember(
        uiState.activeRover,
        uiState.rover2wd.rollDeg,
        uiState.rover2wd.pitchDeg,
        uiState.rover2wd.yawDeg,
        uiState.rover2wd.frontUsMm,
        uiState.rover2wd.rearUsMm,
        uiState.rover2wd.tofGridMm,
        uiState.rover2wd.tuning.tofPitchDeg,
        uiState.mecanum.rollDeg,
        uiState.mecanum.pitchDeg,
        uiState.mecanum.poseYawDeg,
        uiState.mecanum.tofFrontMm,
        uiState.mecanum.tofRearMm,
    ) {
        val obj = JSONObject()
        if (uiState.activeRover == RoverType.ROVER_2WD) {
            val r2 = uiState.rover2wd
            obj.put("rover", "2wd")
            obj.put("rollDeg", r2.rollDeg.toDouble())
            obj.put("pitchDeg", r2.pitchDeg.toDouble())
            obj.put("yawDeg", r2.yawDeg.toDouble())
            obj.put("tofPitchDeg", r2.tuning.tofPitchDeg.toDouble())
            obj.put("frontUsMm", r2.frontUsMm)
            obj.put("rearUsMm", r2.rearUsMm)
            obj.put("tofMm", JSONArray(r2.tofGridMm))
        } else {
            val mec = uiState.mecanum
            obj.put("rover", "mecanum")
            obj.put("rollDeg", mec.rollDeg.toDouble())
            obj.put("pitchDeg", mec.pitchDeg.toDouble())
            obj.put("yawDeg", mec.poseYawDeg.toDouble())
            obj.put("frontUsMm", mec.tofFrontMm)
            obj.put("rearUsMm", mec.tofRearMm)
        }
        obj.toString()
    }

    LaunchedEffect(webViewRef, payloadJson) {
        val wv = webViewRef ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        val gap = 45L - (now - lastPushMs)
        if (gap > 0L) delay(gap)
        lastPushMs = System.currentTimeMillis()
        wv.evaluateJavascript("window.updateTwin && window.updateTwin($payloadJson);", null)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.parseColor("#070D18"))
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest,
                    ): WebResourceResponse? {
                        val uri: Uri = request.url
                        if (uri.host != ASSET_HOST) return null
                        val path = uri.path ?: return null
                        if (!path.startsWith("/assets/")) return null
                        val rel = path.removePrefix("/assets/").trimStart('/')
                        return try {
                            val stream = ctx.assets.open(rel)
                            WebResourceResponse(mimeTypeForAsset(rel), "UTF-8", stream)
                        } catch (_: Throwable) {
                            null
                        }
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        super.onPageFinished(view, url)
                        view.evaluateJavascript("window.updateTwin && window.updateTwin($payloadJson);", null)
                    }
                }
                loadUrl("https://$ASSET_HOST/assets/twin_viewer.html")
                webViewRef = this
            }
        },
        modifier = modifier
            .fillMaxSize()
            .border(0.5.dp, MistBorderBottom, RoundedCornerShape(18.dp)),
    )
}
