package com.roverfleet.app.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.roverfleet.app.ui.theme.CloudSlate
import com.roverfleet.app.ui.theme.InnerWell
import com.roverfleet.app.ui.theme.MistBorderBottom
import com.roverfleet.app.ui.theme.MistWhite
import com.roverfleet.app.ui.theme.SageMint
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

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun Rover3dDigitalTwinView(
    uiState: RoverFleetUiState,
    modifier: Modifier = Modifier,
    showControls: Boolean = false,
    camPresetOverride: String? = null,
    showLayersOverride: Boolean? = null,
    onRequestFullscreen: (() -> Unit)? = null,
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
    var camPreset by remember { mutableStateOf("follow") }
    var showWalls by remember { mutableStateOf(true) }
    var showMesh by remember { mutableStateOf(true) }
    var showDepth by remember { mutableStateOf(true) }

    val payloadJson = remember(
        uiState.activeRover,
        uiState.rover2wd.poseX,
        uiState.rover2wd.poseY,
        uiState.rover2wd.poseYawRad,
        uiState.rover2wd.rollDeg,
        uiState.rover2wd.pitchDeg,
        uiState.rover2wd.yawDeg,
        uiState.rover2wd.frontUsMm,
        uiState.rover2wd.rearUsMm,
        uiState.rover2wd.tofGridMm,
        uiState.rover2wd.tofYawDeg,
        uiState.rover2wd.tuning.tofPitchDeg,
        uiState.rover2wd.breadcrumbs,
        uiState.rover2wd.navGoal,
        uiState.mecanum.poseX,
        uiState.mecanum.poseY,
        uiState.mecanum.rollDeg,
        uiState.mecanum.pitchDeg,
        uiState.mecanum.poseYawDeg,
        uiState.mecanum.tofFrontMm,
        uiState.mecanum.tofRearMm,
        uiState.mecanum.pathTrail,
    ) {
        val obj = JSONObject()
        if (uiState.activeRover == RoverType.ROVER_2WD) {
            val r2 = uiState.rover2wd
            obj.put("rover", "2wd")
            obj.put("poseX", r2.poseX.toDouble())
            obj.put("poseY", r2.poseY.toDouble())
            obj.put("poseYawRad", r2.poseYawRad.toDouble())
            obj.put("rollDeg", r2.rollDeg.toDouble())
            obj.put("pitchDeg", r2.pitchDeg.toDouble())
            obj.put("yawDeg", r2.yawDeg.toDouble())
            obj.put("tofPitchDeg", r2.tuning.tofPitchDeg.toDouble())
            obj.put("tofYawDeg", r2.tofYawDeg.toDouble())
            obj.put("frontUsMm", r2.frontUsMm)
            obj.put("rearUsMm", r2.rearUsMm)
            obj.put("tofMm", JSONArray(r2.tofGridMm))
            if (r2.breadcrumbs.size >= 2) {
                val arr = JSONArray()
                r2.breadcrumbs.takeLast(140).forEach { (bx, by) ->
                    arr.put(JSONArray().put(bx.toDouble()).put(by.toDouble()))
                }
                obj.put("breadcrumbs", arr)
            }
            r2.navGoal?.let { g ->
                obj.put("navGoal", JSONObject().put("x", g.x.toDouble()).put("y", g.y.toDouble()))
            }
        } else {
            val mec = uiState.mecanum
            obj.put("rover", "mecanum")
            obj.put("poseX", mec.poseX.toDouble())
            obj.put("poseY", mec.poseY.toDouble())
            obj.put("poseYawRad", Math.toRadians(mec.poseYawDeg.toDouble()))
            obj.put("rollDeg", mec.rollDeg.toDouble())
            obj.put("pitchDeg", mec.pitchDeg.toDouble())
            obj.put("yawDeg", mec.poseYawDeg.toDouble())
            obj.put("frontUsMm", mec.tofFrontMm)
            obj.put("rearUsMm", mec.tofRearMm)
            if (mec.pathTrail.size >= 2) {
                val arr = JSONArray()
                mec.pathTrail.takeLast(140).forEach { (bx, by) ->
                    arr.put(JSONArray().put(bx.toDouble()).put(by.toDouble()))
                }
                obj.put("breadcrumbs", arr)
            }
        }
        obj.toString()
    }

    val scene3dPayload = uiState.rover2wd.scene3dJson
    val effectiveCam = camPresetOverride ?: camPreset
    val effectiveWalls = showLayersOverride ?: showWalls
    val effectiveMesh = showLayersOverride ?: showMesh
    val effectiveDepth = showLayersOverride ?: showDepth

    val latestPayload by rememberUpdatedState(payloadJson)
    val latestScene3d by rememberUpdatedState(scene3dPayload)
    val latestActiveRover by rememberUpdatedState(uiState.activeRover)
    val latestCam by rememberUpdatedState(effectiveCam)
    val latestWalls by rememberUpdatedState(effectiveWalls)
    val latestMesh by rememberUpdatedState(effectiveMesh)
    val latestDepth by rememberUpdatedState(effectiveDepth)

    LaunchedEffect(webViewRef, payloadJson) {
        val wv = webViewRef ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        val gap = 45L - (now - lastPushMs)
        if (gap > 0L) delay(gap)
        lastPushMs = System.currentTimeMillis()
        wv.evaluateJavascript("window.updateTwin && window.updateTwin($payloadJson);", null)
    }

    LaunchedEffect(webViewRef, scene3dPayload, uiState.activeRover) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (uiState.activeRover == RoverType.ROVER_2WD && !scene3dPayload.isNullOrBlank()) {
            wv.evaluateJavascript("window.updateScene3d && window.updateScene3d($scene3dPayload);", null)
        } else {
            wv.evaluateJavascript("window.updateScene3d && window.updateScene3d(null);", null)
        }
    }

    LaunchedEffect(webViewRef, effectiveCam) {
        webViewRef?.evaluateJavascript("window.setTwinCam && window.setTwinCam('$effectiveCam');", null)
    }

    LaunchedEffect(webViewRef, effectiveWalls, effectiveMesh, effectiveDepth) {
        webViewRef?.evaluateJavascript(
            "window.setTwinLayers && window.setTwinLayers({walls:$effectiveWalls,mesh:$effectiveMesh,depth:$effectiveDepth});",
            null,
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .border(0.5.dp, MistBorderBottom, RoundedCornerShape(18.dp)),
    ) {
        AndroidView(
            factory = { ctx ->
                WebView.setWebContentsDebuggingEnabled(true)
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setBackgroundColor(android.graphics.Color.parseColor("#070D18"))
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    setOnTouchListener { v, ev ->
                        if (ev.action == MotionEvent.ACTION_DOWN || ev.action == MotionEvent.ACTION_MOVE) {
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        false
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                            Log.d("Rover3dTwin", "${msg.messageLevel()}: ${msg.message()} (L${msg.lineNumber()})")
                            return true
                        }
                    }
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
                                val enc = if (rel.endsWith(".glb", ignoreCase = true)) null else "UTF-8"
                                WebResourceResponse(
                                    mimeTypeForAsset(rel),
                                    enc,
                                    200,
                                    "OK",
                                    mapOf("Access-Control-Allow-Origin" to "*"),
                                    stream,
                                )
                            } catch (e: Throwable) {
                                Log.e("Rover3dTwin", "Failed opening asset $rel", e)
                                null
                            }
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            super.onPageFinished(view, url)
                            view.evaluateJavascript("window.setTwinCam && window.setTwinCam('$latestCam');", null)
                            view.evaluateJavascript(
                                "window.setTwinLayers && window.setTwinLayers({walls:$latestWalls,mesh:$latestMesh,depth:$latestDepth});",
                                null,
                            )
                            view.evaluateJavascript("window.updateTwin && window.updateTwin($latestPayload);", null)
                            val s3d = latestScene3d
                            if (latestActiveRover == RoverType.ROVER_2WD && !s3d.isNullOrBlank()) {
                                view.evaluateJavascript("window.updateScene3d && window.updateScene3d($s3d);", null)
                            }
                        }
                    }
                    loadUrl("https://$ASSET_HOST/assets/twin_viewer.html")
                    webViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (showControls) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("follow" to "FOLLOW", "orbit" to "ORBIT", "top" to "TOP", "fpv" to "FPV").forEach { (id, lbl) ->
                    TwinHudChip(
                        label = lbl,
                        active = effectiveCam == id,
                        accent = accent,
                        onClick = { camPreset = id },
                    )
                }
                if (uiState.activeRover == RoverType.ROVER_2WD) {
                    TwinHudChip("WALLS", showWalls, SageMint) { showWalls = !showWalls }
                    TwinHudChip("MESH", showMesh, SageMint) { showMesh = !showMesh }
                    TwinHudChip("DEPTH", showDepth, SageMint) { showDepth = !showDepth }
                }
                TwinHudChip("RST", false, CloudSlate) {
                    webViewRef?.evaluateJavascript("window.resetTwinCam && window.resetTwinCam();", null)
                }
                onRequestFullscreen?.let { onFs ->
                    TwinHudChip("GAMEPAD", false, accent) { onFs() }
                }
            }
        }
    }
}

@Composable
private fun TwinHudChip(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.clickable { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = if (active) accent.copy(alpha = 0.24f) else SlateGlass,
        border = BorderStroke(0.9.dp, if (active) accent else MistBorderBottom),
    ) {
        Text(
            text = label,
            style = AetherHudLabel.copy(fontSize = 8.6.sp),
            color = if (active) MistWhite else CloudSlate,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
