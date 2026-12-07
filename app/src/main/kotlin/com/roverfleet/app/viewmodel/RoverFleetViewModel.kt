package com.roverfleet.app.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.roverfleet.app.data.CameraFramePoller
import com.roverfleet.app.data.FleetHttpHelper
import com.roverfleet.app.data.FleetLanDiscovery
import com.roverfleet.app.data.HeadTracker
import com.roverfleet.app.data.HeadTrackerMath
import com.roverfleet.app.data.MecanumCodec
import com.roverfleet.app.data.ReconnectingWebSocket
import com.roverfleet.app.data.Rover2wdCodec
import com.roverfleet.app.data.SampleFleetData
import com.roverfleet.app.data.VioMapCodec
import com.roverfleet.app.model.AppTab
import com.roverfleet.app.model.CostmapOverlayMode
import com.roverfleet.app.model.DEFAULT_MAP_RESOLUTION_M
import com.roverfleet.app.model.EndpointConfig
import com.roverfleet.app.model.LinkHealthSummary
import com.roverfleet.app.model.MapBrushMode
import com.roverfleet.app.model.NavGoalPoint
import com.roverfleet.app.model.Rover2wdTuning
import com.roverfleet.app.model.RoverFleetUiState
import com.roverfleet.app.model.RoverType
import com.roverfleet.app.model.TofViewMode
import com.roverfleet.app.model.VisorMode
import com.roverfleet.app.model.validateMapResolution
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.math.atan2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

class RoverFleetViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("aether_rover_prefs", Context.MODE_PRIVATE)
    private val httpClient = FleetHttpHelper.createClient()
    private val wsClient = FleetHttpHelper.createWsClient()

    private val initialEndpoints = loadSavedEndpoints()
    private val _uiState = MutableStateFlow(
        SampleFleetData.sampleUiState().let { base ->
            val cleanR2 = if (initialEndpoints.demoMode) {
                base.rover2wd
            } else {
                base.rover2wd.copy(connected = false, hubConnected = false)
            }
            val cleanMec = if (initialEndpoints.demoMode) {
                base.mecanum
            } else {
                base.mecanum.copy(connected = false)
            }
            base.copy(
                endpoints = initialEndpoints,
                rover2wd = cleanR2,
                mecanum = cleanMec,
                invertVrPan = prefs.getBoolean("vr_inv_pan", false),
                invertVrTilt = prefs.getBoolean("vr_inv_tilt", false),
                cameraStatusLabel = if (initialEndpoints.demoMode) {
                    "CAM STANDBY · DEMO OPTICAL HUD"
                } else {
                    "SCANNING LAN HUB..."
                },
            )
        },
    )
    val uiState: StateFlow<RoverFleetUiState> = _uiState.asStateFlow()

    private val headTracker = HeadTracker(application) { dYaw, dPitch ->
        val cur = _uiState.value
        if (!cur.showVrMode || !cur.headTrackActive) return@HeadTracker
        val (panUs, tiltUs) = HeadTrackerMath.mapAnglesToPanTilt(
            deltaYawDeg = dYaw,
            deltaPitchDeg = dPitch,
            invertPan = cur.invertVrPan,
            invertTilt = cur.invertVrTilt,
        )
        if (abs(panUs - cur.mecanum.panUs) >= 10 || abs(tiltUs - cur.mecanum.tiltUs) >= 10) {
            updateGimbal(panUs, tiltUs)
        }
    }

    private val rover2wdWs = ReconnectingWebSocket(
        client = wsClient,
        scope = viewModelScope,
        onMessage = ::handleRover2wdMessage,
        onStatusChange = { connected ->
            _uiState.update { cur ->
                cur.copy(
                    rover2wd = cur.rover2wd.copy(
                        hubConnected = connected,
                        connected = if (connected) cur.rover2wd.connected else false,
                    ),
                )
            }
        },
    )

    private val mecanumWs = ReconnectingWebSocket(
        client = wsClient,
        scope = viewModelScope,
        onMessage = ::handleMecanumMessage,
        onStatusChange = { connected ->
            _uiState.update { it.copy(mecanum = it.mecanum.copy(connected = connected)) }
        },
    )

    private val vioMapWs = ReconnectingWebSocket(
        client = wsClient,
        scope = viewModelScope,
        onMessage = ::handleVioMapMessage,
        onStatusChange = { connected ->
            _uiState.update { it.copy(sharedMap = it.sharedMap.copy(hubConnected = connected)) }
        },
    )

    private val cameraPoller = CameraFramePoller(
        client = httpClient,
        scope = viewModelScope,
        onFrame = { bmp: Bitmap, label: String ->
            _uiState.update { it.copy(cameraBitmap = bmp, cameraStatusLabel = label) }
        },
        onOffline = { label ->
            _uiState.update { it.copy(cameraBitmap = null, cameraStatusLabel = label) }
        },
    )

    @Volatile
    private var simDriveX = 0f
    @Volatile
    private var simDriveY = 0f
    @Volatile
    private var simDriveYaw = 0f
    private var lastDriveSentMs = 0L
    private var simJob: Job? = null
    private var discoveryJob: Job? = null

    init {
        if (initialEndpoints.demoMode) {
            startDemoSimulation()
            autoPromoteLiveIfReachable(initialEndpoints)
        } else {
            connectAllLive(initialEndpoints)
            startAutoDiscoveryLoop()
        }
    }

    fun onAppForegrounded() {
        val cur = _uiState.value
        if (cur.endpoints.demoMode) return
        if (!cur.rover2wd.hubConnected) {
            viewModelScope.launch(Dispatchers.IO) {
                discoverAndConnectOnce(forceBanner = false)
            }
        }
    }

    private fun startAutoDiscoveryLoop() {
        discoveryJob?.cancel()
        discoveryJob = viewModelScope.launch(Dispatchers.IO) {
            var firstPass = true
            while (isActive) {
                val cur = _uiState.value
                if (cur.endpoints.demoMode) break
                if (!cur.rover2wd.hubConnected || firstPass) {
                    firstPass = false
                    discoverAndConnectOnce(forceBanner = false)
                }
                delay(3500L)
            }
        }
    }

    private suspend fun discoverAndConnectOnce(forceBanner: Boolean): Boolean {
        val curCfg = _uiState.value.endpoints
        if (curCfg.demoMode) return false

        val discovered = FleetLanDiscovery.discoverDashboardHub(14552, 800)
        if (discovered != null) {
            val vioReachable = FleetHttpHelper.getJson(
                httpClient,
                "http://${discovered.host}:${discovered.vioPort}/api/health",
            ).isSuccess
            val nextCfg = curCfg.copy(
                rover2wdHost = discovered.host,
                rover2wdPort = discovered.httpPort,
                vioHubHost = if (vioReachable) discovered.host else curCfg.vioHubHost,
                vioHubHttpPort = if (vioReachable) discovered.vioPort else curCfg.vioHubHttpPort,
                demoMode = false,
            )
            if (nextCfg != curCfg || !_uiState.value.rover2wd.hubConnected) {
                saveEndpoints(nextCfg)
                _uiState.update { it.copy(endpoints = nextCfg) }
                connectAllLive(nextCfg, forceReconnect = !_uiState.value.rover2wd.hubConnected)
                if (forceBanner || nextCfg.rover2wdHost != curCfg.rover2wdHost || !_uiState.value.rover2wd.hubConnected) {
                    postBanner("Auto-connected 2WD Hub @ ${discovered.host}:${discovered.httpPort}")
                }
            }
            return true
        }

        val candidates = listOf(
            curCfg.rover2wdHost.trim(),
            "192.168.0.106",
            "192.168.0.105",
            "localhost",
            "192.168.0.111",
        ).filter { it.isNotEmpty() }.distinct()

        val matchedHost = coroutineScope {
            candidates.map { host ->
                async {
                    val ok = FleetHttpHelper.getJson(
                        httpClient,
                        "http://$host:${curCfg.rover2wdPort}/api/health",
                    ).isSuccess
                    if (ok) host else null
                }
            }.firstNotNullOfOrNull { it.await() }
        } ?: FleetLanDiscovery.scanSubnetForDashboard(httpClient, curCfg.rover2wdPort) ?: return false

        val vioReachable = FleetHttpHelper.getJson(
            httpClient,
            "http://$matchedHost:${curCfg.vioHubHttpPort}/api/health",
        ).isSuccess
        val nextCfg = curCfg.copy(
            rover2wdHost = matchedHost,
            vioHubHost = if (vioReachable) matchedHost else curCfg.vioHubHost,
            demoMode = false,
        )
        if (nextCfg != curCfg || !_uiState.value.rover2wd.hubConnected) {
            saveEndpoints(nextCfg)
            _uiState.update { it.copy(endpoints = nextCfg) }
            connectAllLive(nextCfg, forceReconnect = !_uiState.value.rover2wd.hubConnected)
            if (forceBanner || nextCfg.rover2wdHost != curCfg.rover2wdHost || !_uiState.value.rover2wd.hubConnected) {
                postBanner("Auto-connected 2WD Hub @ $matchedHost:${curCfg.rover2wdPort}")
            }
        }
        return true
    }

    private fun autoPromoteLiveIfReachable(cfg: EndpointConfig) {
        if (prefs.contains("demo_mode")) return
        viewModelScope.launch(Dispatchers.IO) {
            val vioLive = FleetHttpHelper.getJson(httpClient, "http://localhost:${cfg.vioHubHttpPort}/api/health").isSuccess
            val r2Live = FleetHttpHelper.getJson(httpClient, "http://localhost:${cfg.rover2wdPort}/api/health").isSuccess
            if (vioLive || r2Live) {
                val nextCfg = cfg.copy(
                    rover2wdHost = if (r2Live) "localhost" else cfg.rover2wdHost,
                    vioHubHost = if (vioLive) "localhost" else cfg.vioHubHost,
                    demoMode = false,
                )
                _uiState.update { it.copy(endpoints = nextCfg, statusBanner = "Auto-connected live hubs via ADB") }
                connectAllLive(nextCfg)
                startAutoDiscoveryLoop()
            }
        }
    }

    private fun loadSavedEndpoints(): EndpointConfig = EndpointConfig(
        rover2wdHost = prefs.getString("r2_host", "192.168.0.106") ?: "192.168.0.106",
        rover2wdPort = prefs.getInt("r2_port", 8080),
        rover2wdCamUrl = prefs.getString("r2_cam_url", "") ?: "",
        mecanumHost = prefs.getString("mec_host", "192.168.0.111") ?: "192.168.0.111",
        mecanumPort = prefs.getInt("mec_port", 8090),
        piCamHost = prefs.getString("picam_host", "192.168.0.103") ?: "192.168.0.103",
        piCamPort = prefs.getInt("picam_port", 8081),
        vioHubHost = prefs.getString("vio_host", "localhost") ?: "localhost",
        vioHubHttpPort = prefs.getInt("vio_http_port", 8443),
        vioHubHttpsPort = prefs.getInt("vio_https_port", 8444),
        demoMode = prefs.getBoolean("demo_mode", false),
    )

    private fun saveEndpoints(cfg: EndpointConfig) {
        prefs.edit()
            .putString("r2_host", cfg.rover2wdHost)
            .putInt("r2_port", cfg.rover2wdPort)
            .putString("r2_cam_url", cfg.rover2wdCamUrl)
            .putString("mec_host", cfg.mecanumHost)
            .putInt("mec_port", cfg.mecanumPort)
            .putString("picam_host", cfg.piCamHost)
            .putInt("picam_port", cfg.piCamPort)
            .putString("vio_host", cfg.vioHubHost)
            .putInt("vio_http_port", cfg.vioHubHttpPort)
            .putInt("vio_https_port", cfg.vioHubHttpsPort)
            .putBoolean("demo_mode", cfg.demoMode)
            .apply()
    }

    private fun connectAllLive(cfg: EndpointConfig, forceReconnect: Boolean = false) {
        stopDemoSimulation()
        rover2wdWs.connect(cfg.rover2wdWsUrl, forceReconnect = forceReconnect)
        mecanumWs.connect(cfg.mecanumWsUrl, forceReconnect = forceReconnect)
        vioMapWs.connect(cfg.vioMapWsUrl, forceReconnect = forceReconnect)
        startCameraForActiveRover(_uiState.value.activeRover, cfg)
    }

    private fun disconnectAllLive() {
        rover2wdWs.disconnect()
        mecanumWs.disconnect()
        vioMapWs.disconnect()
        cameraPoller.stop()
    }

    private fun startCameraForActiveRover(rover: RoverType, cfg: EndpointConfig) {
        if (cfg.demoMode) {
            cameraPoller.stop(
                if (rover == RoverType.MECANUM) "PI CAM 3B+ · DEMO OPTICAL HUD"
                else "2WD CAM STANDBY · DEMO OPTICAL HUD",
            )
            return
        }
        val url = cfg.activeCameraSnapshotUrl(rover)
        val label = if (rover == RoverType.MECANUM) "PI CAM 3B+" else "2WD CAM"
        if (url != null) {
            cameraPoller.start(url, label)
        } else {
            cameraPoller.stop("2WD CAM URL NOT SET · SENSOR VISOR ACTIVE")
        }
    }

    private fun startDemoSimulation() {
        simJob?.cancel()
        simJob = viewModelScope.launch {
            var phase = 0f
            while (isActive) {
                delay(55L)
                phase += 0.09f
                val state = _uiState.value
                if (!state.endpoints.demoMode) break

                when (state.activeRover) {
                    RoverType.ROVER_2WD -> {
                        val r2 = state.rover2wd
                        if (!r2.estopActive) {
                            val manualActive = abs(simDriveX) > 0.04f || abs(simDriveY) > 0.04f
                            var nextGoal = r2.navGoal
                            val (v, w) = when {
                                r2.spin360Active -> 0f to 1.65f
                                !manualActive && r2.mode == 7 -> {
                                    val cycle = phase % 9f
                                    if (cycle < 5.5f) {
                                        0.24f to sin(phase * 1.1f) * 0.75f
                                    } else {
                                        0f to sin(phase * 2.4f) * 1.05f
                                    }
                                }
                                !manualActive && nextGoal != null -> {
                                    val dx = nextGoal.x - r2.poseX
                                    val dy = nextGoal.y - r2.poseY
                                    val dist = hypot(dx, dy)
                                    if (dist < 0.05f) {
                                        nextGoal = null
                                        0f to 0f
                                    } else {
                                        val desiredYaw = atan2(dy, dx)
                                        val errYaw = Math.toRadians(HeadTrackerMath.wrapAngleDeg(Math.toDegrees((desiredYaw - r2.poseYawRad).toDouble()).toFloat()).toDouble()).toFloat()
                                        0.38f.coerceAtMost(dist * 1.4f) to (errYaw * 2.4f).coerceIn(-1.6f, 1.6f)
                                    }
                                }
                                else -> (simDriveY * 0.55f) to (-simDriveX * 1.95f)
                            }
                            val dt = 0.055f
                            val nxYaw = r2.poseYawRad + w * dt
                            val nx = (r2.poseX + v * cos(nxYaw) * dt).coerceIn(-1.25f, 1.25f)
                            val ny = (r2.poseY + v * sin(nxYaw) * dt).coerceIn(-1.15f, 1.15f)
                            val crumbs = if (hypot(nx - r2.poseX, ny - r2.poseY) > 0.005f) {
                                val last = r2.breadcrumbs.lastOrNull()
                                if (last == null || hypot(nx - last.first, ny - last.second) > 0.06f) {
                                    (r2.breadcrumbs + (nx to ny)).takeLast(160)
                                } else r2.breadcrumbs
                            } else r2.breadcrumbs

                            val pwmL = (((v - w * 0.14f) / 0.65f) * 850f).roundToInt().coerceIn(-850, 850)
                            val pwmR = (((v + w * 0.14f) / 0.65f) * 850f).roundToInt().coerceIn(-850, 850)
                            val dFront = (1280 + sin(phase * 0.7f) * 140 - abs(v) * 280).roundToInt().coerceIn(180, 2400)
                            val dRear = (1640 + cos(phase * 0.5f) * 120).roundToInt().coerceIn(220, 2400)

                            _uiState.update { cur ->
                                cur.copy(
                                    rover2wd = cur.rover2wd.copy(
                                        seq = cur.rover2wd.seq + 1,
                                        poseX = nx,
                                        poseY = ny,
                                        poseYawRad = nxYaw,
                                        poseYawDeg = Math.toDegrees(nxYaw.toDouble()).toFloat(),
                                        linearVelMps = v,
                                        angularVelRadps = w,
                                        pwmLeftPermille = pwmL,
                                        pwmRightPermille = pwmR,
                                        leftTicks = cur.rover2wd.leftTicks + if (abs(pwmL) > 30) 2 else 0,
                                        rightTicks = cur.rover2wd.rightTicks + if (abs(pwmR) > 30) 2 else 0,
                                        rollDeg = sin(phase * 0.5f) * 0.8f,
                                        pitchDeg = -v * 2.1f,
                                        yawDeg = Math.toDegrees(nxYaw.toDouble()).toFloat(),
                                        tofGridMm = SampleFleetData.createSampleTof8x8(phase),
                                        clearLeftMm = (1080 + cos(phase) * 90).roundToInt(),
                                        clearCenterMm = dFront,
                                        clearRightMm = (930 + sin(phase * 0.9f) * 110).roundToInt(),
                                        frontUsMm = dFront,
                                        rearUsMm = dRear,
                                        navGoal = nextGoal,
                                        breadcrumbs = crumbs,
                                    ),
                                )
                            }
                        }
                    }

                    RoverType.MECANUM -> {
                        val m = state.mecanum
                        val dt = 0.055f
                        val yawRad = Math.toRadians(m.poseYawDeg.toDouble()).toFloat() + (-simDriveYaw * 1.7f * dt)
                        val spdScale = m.speedCeilingPct / 100f * 0.68f
                        val vxWorld = (simDriveY * cos(yawRad) - simDriveX * sin(yawRad)) * spdScale
                        val vyWorld = (simDriveY * sin(yawRad) + simDriveX * cos(yawRad)) * spdScale
                        val nx = (m.poseX + vxWorld * dt).coerceIn(-1.20f, 1.20f)
                        val ny = (m.poseY + vyWorld * dt).coerceIn(-1.10f, 1.10f)
                        val trail = if (hypot(nx - m.poseX, ny - m.poseY) > 0.004f) {
                            val last = m.pathTrail.lastOrNull()
                            if (last == null || hypot(nx - last.first, ny - last.second) > 0.06f) {
                                (m.pathTrail + (nx to ny)).takeLast(160)
                            } else m.pathTrail
                        } else m.pathTrail

                        val fl = ((simDriveY + simDriveX - simDriveYaw) * m.speedCeilingPct).roundToInt().coerceIn(-100, 100)
                        val fr = ((simDriveY - simDriveX + simDriveYaw) * m.speedCeilingPct).roundToInt().coerceIn(-100, 100)
                        val rl = ((simDriveY - simDriveX - simDriveYaw) * m.speedCeilingPct).roundToInt().coerceIn(-100, 100)
                        val rr = ((simDriveY + simDriveX + simDriveYaw) * m.speedCeilingPct).roundToInt().coerceIn(-100, 100)

                        _uiState.update { cur ->
                            cur.copy(
                                mecanum = cur.mecanum.copy(
                                    poseX = nx,
                                    poseY = ny,
                                    poseYawDeg = Math.toDegrees(yawRad.toDouble()).toFloat(),
                                    rollDeg = sin(phase * 0.4f) * 0.5f,
                                    pitchDeg = -simDriveY * 1.4f,
                                    wheelPwm = listOf(fl, fr, rl, rr),
                                    tofFrontMm = (1180 + sin(phase * 0.6f) * 90).roundToInt(),
                                    tofRearMm = (960 + cos(phase * 0.6f) * 70).roundToInt(),
                                    doaDeg = (-30f + sin(phase * 0.25f) * 18f),
                                    piCamFps = 24.4f + sin(phase) * 0.6f,
                                    pathTrail = trail,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun stopDemoSimulation() {
        simJob?.cancel()
        simJob = null
    }

    private fun handleRover2wdMessage(raw: String) {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (obj.optString("type")) {
            "telemetry" -> {
                _uiState.update { cur ->
                    val parsed = Rover2wdCodec.parseTelemetry(raw, cur.rover2wd) ?: return@update cur
                    cur.copy(rover2wd = parsed)
                }
            }

            "scene_3d" -> {
                val tofYaw = obj.optDouble("tof_yaw_deg", Double.NaN)
                _uiState.update { cur ->
                    val nextYaw = if (tofYaw.isFinite()) tofYaw.toFloat() else cur.rover2wd.tofYawDeg
                    cur.copy(
                        rover2wd = cur.rover2wd.copy(
                            scene3dJson = raw,
                            tofYawDeg = nextYaw,
                        ),
                    )
                }
            }

            "map" -> {
                val curState = _uiState.value
                val curMap = curState.sharedMap
                if (!curMap.hubConnected) {
                    val res = obj.optDouble("resolution", 0.04).toFloat()
                    if (res >= 0.01f) {
                        val parsed = runCatching { VioMapCodec.parseMapGrid(obj, curMap) }.getOrNull()
                        if (parsed != null) {
                            val r2Live = curState.rover2wd.connected
                            _uiState.update {
                                it.copy(
                                    sharedMap = parsed.copy(
                                        hubConnected = false,
                                        poseSource = if (r2Live) "onboard_slam" else "none",
                                        onboardPoseConnected = r2Live,
                                        onboardPoseHz = if (r2Live) 20f else 0f,
                                        tofConnected = r2Live && curState.rover2wd.tofOk,
                                        tofHz = if (r2Live && curState.rover2wd.tofOk) 15f else 0f,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            "ack" -> {
                if (!obj.optBoolean("ok", true)) {
                    val detail = obj.optString("detail", "Command rejected")
                    postBanner(detail)
                }
            }
        }
    }

    private fun handleMecanumMessage(raw: String) {
        runCatching {
            _uiState.update { cur ->
                cur.copy(mecanum = MecanumCodec.parseTelemetry(raw, cur.mecanum))
            }
        }
    }

    private fun handleVioMapMessage(raw: String) {
        runCatching {
            val next = VioMapCodec.parseMessage(raw, _uiState.value.sharedMap) ?: return
            _uiState.update { cur ->
                val banner = if (next.lastExportSummary != cur.sharedMap.lastExportSummary && next.lastExportSummary != null) {
                    next.lastExportSummary
                } else {
                    cur.statusBanner
                }
                cur.copy(sharedMap = next, statusBanner = banner)
            }
        }
    }

    fun selectRover(rover: RoverType) {
        simDriveX = 0f
        simDriveY = 0f
        simDriveYaw = 0f
        _uiState.update { cur ->
            cur.copy(
                activeRover = rover,
                sharedMap = cur.sharedMap.copy(activeProfile = rover.profileKey),
                statusBanner = "Active rover switched to ${rover.label} (shared Home Map preserved)",
            )
        }
        val cfg = _uiState.value.endpoints
        startCameraForActiveRover(rover, cfg)
        if (!cfg.demoMode) {
            vioMapWs.send(VioMapCodec.profileCmd(rover))
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setMapBrush(mode: MapBrushMode) {
        _uiState.update { it.copy(mapBrushMode = mode) }
    }

    fun setCostmapOverlay(mode: CostmapOverlayMode) {
        _uiState.update { it.copy(costmapOverlayMode = mode) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun toggleArCoreSheet(open: Boolean) {
        _uiState.update { it.copy(showArCoreSheet = open) }
    }

    fun onDualJoystickInput(leftX: Float, leftY: Float, rightX: Float, rightY: Float) {
        val state = _uiState.value
        when (state.activeRover) {
            RoverType.ROVER_2WD -> {
                val steer = if (abs(rightX) > 0.04f) rightX else (leftX * 0.85f)
                onJoystickInput(xNorm = steer, yNorm = leftY, yawNorm = steer)
            }

            RoverType.MECANUM -> {
                if (abs(rightY) > 0.14f) {
                    val nextTilt = (state.mecanum.tiltUs - rightY * 18f).roundToInt().coerceIn(800, 2200)
                    updateGimbal(state.mecanum.panUs, nextTilt)
                }
                onJoystickInput(xNorm = leftX, yNorm = leftY, yawNorm = rightX)
            }
        }
    }

    fun onJoystickInput(xNorm: Float, yNorm: Float, yawNorm: Float = xNorm) {
        simDriveX = xNorm.coerceIn(-1f, 1f)
        simDriveY = yNorm.coerceIn(-1f, 1f)
        simDriveYaw = yawNorm.coerceIn(-1f, 1f)

        val state = _uiState.value
        if (state.endpoints.demoMode) return

        val now = System.currentTimeMillis()
        val isZero = abs(xNorm) < 0.02f && abs(yNorm) < 0.02f && abs(yawNorm) < 0.02f
        if (!isZero && (now - lastDriveSentMs) < 48L) return
        lastDriveSentMs = now

        when (state.activeRover) {
            RoverType.ROVER_2WD -> {
                val r2Mode = state.rover2wd.mode
                val inAutoMode = r2Mode == 1 || r2Mode == 3 || r2Mode == 5 || r2Mode == 6 || r2Mode == 7
                if (isZero && inAutoMode) return
                val cmd = if (r2Mode == 2) {
                    Rover2wdCodec.semiAutoDriveCmd(yNorm, -xNorm)
                } else {
                    Rover2wdCodec.manualDriveCmd(yNorm, -xNorm)
                }
                rover2wdWs.send(cmd)
            }

            RoverType.MECANUM -> {
                val m = state.mecanum
                val flags = if (m.crashProtOn) 1 else 0
                val cmd = MecanumCodec.controlCmd(
                    vx = yNorm,
                    vy = -xNorm,
                    vz = -yawNorm,
                    speedPct = m.speedCeilingPct,
                    mode = m.mode,
                    flags = flags,
                    panUs = m.panUs,
                    tiltUs = m.tiltUs,
                )
                mecanumWs.send(cmd)
            }
        }
    }

    fun nudgeMecanum(vx: Float, vy: Float, vz: Float = 0f) {
        val m = _uiState.value.mecanum
        if (_uiState.value.endpoints.demoMode) {
            _uiState.update { cur ->
                cur.copy(
                    mecanum = cur.mecanum.copy(
                        poseX = (cur.mecanum.poseX + vx * 0.14f).coerceIn(-1.2f, 1.2f),
                        poseY = (cur.mecanum.poseY + vy * 0.14f).coerceIn(-1.1f, 1.1f),
                    ),
                )
            }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            mecanumWs.send(
                MecanumCodec.controlCmd(vx, vy, vz, m.speedCeilingPct, m.mode, if (m.crashProtOn) 1 else 0, m.panUs, m.tiltUs),
            )
            delay(220L)
            mecanumWs.send(
                MecanumCodec.controlCmd(0f, 0f, 0f, m.speedCeilingPct, m.mode, if (m.crashProtOn) 1 else 0, m.panUs, m.tiltUs),
            )
        }
    }

    fun set2wdMode(modeId: Int) {
        _uiState.update { cur ->
            cur.copy(
                rover2wd = cur.rover2wd.copy(
                    mode = modeId,
                    estopActive = modeId == 255,
                    modeName = when (modeId) {
                        0 -> "MANUAL"
                        1 -> "HIGH_SPEED_SCURVE"
                        2 -> "SEMI_AUTO_ASSIST"
                        3 -> "ROS2_NAV"
                        5 -> "TABLE"
                        6 -> "AUTO_MAP"
                        7 -> "ANIMAL"
                        255 -> "ESTOP"
                        else -> "MODE_$modeId"
                    },
                ),
            )
        }
        if (!_uiState.value.endpoints.demoMode) {
            rover2wdWs.send(Rover2wdCodec.setModeCmd(modeId))
        }
    }

    fun setMecanumMode(modeId: Int) {
        val name = when (modeId) {
            1 -> "Holonomic"
            2 -> "Strafe"
            3 -> "Pivot"
            4 -> "Diagonal"
            5 -> "Head-Lock"
            7 -> "Semi-Auto"
            9 -> "VFH+ Auto"
            else -> "Mode $modeId"
        }
        _uiState.update { cur ->
            cur.copy(mecanum = cur.mecanum.copy(mode = modeId, modeName = name))
        }
        if (!_uiState.value.endpoints.demoMode) {
            mecanumWs.send(MecanumCodec.setModeCmd(modeId, _uiState.value.mecanum.crashProtOn))
        }
    }

    fun toggleMecanumCrashProtection() {
        val nextProt = !_uiState.value.mecanum.crashProtOn
        _uiState.update { cur ->
            cur.copy(mecanum = cur.mecanum.copy(crashProtOn = nextProt))
        }
        if (!_uiState.value.endpoints.demoMode) {
            mecanumWs.send(MecanumCodec.setModeCmd(_uiState.value.mecanum.mode, nextProt))
        }
    }

    fun triggerEstop() {
        simDriveX = 0f
        simDriveY = 0f
        simDriveYaw = 0f
        when (_uiState.value.activeRover) {
            RoverType.ROVER_2WD -> {
                _uiState.update { cur ->
                    cur.copy(
                        rover2wd = cur.rover2wd.copy(estopActive = true, mode = 255, modeName = "ESTOP", linearVelMps = 0f, angularVelRadps = 0f),
                        statusBanner = "E-STOP LATCHED on Rover 2WD",
                    )
                }
                if (!_uiState.value.endpoints.demoMode) {
                    rover2wdWs.send(Rover2wdCodec.simpleCmd("estop"))
                }
            }

            RoverType.MECANUM -> {
                _uiState.update { cur ->
                    cur.copy(
                        mecanum = cur.mecanum.copy(mode = 1, wheelPwm = listOf(0, 0, 0, 0)),
                        statusBanner = "EMERGENCY STOP sent to Mecanum",
                    )
                }
                if (!_uiState.value.endpoints.demoMode) {
                    val m = _uiState.value.mecanum
                    mecanumWs.send(MecanumCodec.controlCmd(0f, 0f, 0f, 0, 1, 0, m.panUs, m.tiltUs))
                }
            }
        }
    }

    fun clear2wdEstop() {
        _uiState.update { cur ->
            cur.copy(
                rover2wd = cur.rover2wd.copy(estopActive = false, mode = 0, modeName = "MANUAL"),
                statusBanner = "2WD E-STOP cleared -> MANUAL",
            )
        }
        if (!_uiState.value.endpoints.demoMode) {
            rover2wdWs.send(Rover2wdCodec.clearEstopCmd(0))
        }
    }

    fun scan360() {
        _uiState.update { cur ->
            cur.copy(
                rover2wd = cur.rover2wd.copy(spin360Active = !cur.rover2wd.spin360Active),
                statusBanner = "360° Room Scan triggered",
            )
        }
        if (!_uiState.value.endpoints.demoMode) {
            rover2wdWs.send(Rover2wdCodec.simpleCmd("scan_360"))
        }
    }

    fun returnHome() {
        val state = _uiState.value
        when (state.activeRover) {
            RoverType.ROVER_2WD -> {
                _uiState.update { cur ->
                    cur.copy(
                        rover2wd = cur.rover2wd.copy(navGoal = NavGoalPoint(0f, 0f, 0f, "return_home")),
                        statusBanner = "Return Home queued (0.00, 0.00)",
                    )
                }
                if (!state.endpoints.demoMode) {
                    rover2wdWs.send(Rover2wdCodec.simpleCmd("return_home"))
                }
            }

            RoverType.MECANUM -> {
                postBanner("Mecanum Return-Home command dispatched via VFH+")
                if (!state.endpoints.demoMode) {
                    mecanumWs.send(MecanumCodec.setModeCmd(9, state.mecanum.crashProtOn))
                }
            }
        }
    }

    fun zeroOdom() {
        when (_uiState.value.activeRover) {
            RoverType.ROVER_2WD -> {
                _uiState.update { cur ->
                    cur.copy(
                        rover2wd = cur.rover2wd.copy(poseX = 0f, poseY = 0f, poseYawRad = 0f, poseYawDeg = 0f, breadcrumbs = emptyList(), navGoal = null),
                        statusBanner = "Rover 2WD odometry & trail zeroed",
                    )
                }
                if (!_uiState.value.endpoints.demoMode) {
                    rover2wdWs.send(Rover2wdCodec.simpleCmd("zero_odom"))
                }
            }

            RoverType.MECANUM -> {
                _uiState.update { cur ->
                    cur.copy(
                        mecanum = cur.mecanum.copy(poseX = 0f, poseY = 0f, pathTrail = emptyList()),
                        statusBanner = "Mecanum local path trail reset",
                    )
                }
            }
        }
    }

    fun handleMapTapOrStroke(x0M: Float, y0M: Float, x1M: Float, y1M: Float) {
        val state = _uiState.value
        when (state.mapBrushMode) {
            MapBrushMode.NAV_GOAL -> {
                _uiState.update { cur ->
                    cur.copy(
                        rover2wd = cur.rover2wd.copy(navGoal = NavGoalPoint(x1M, y1M, 0f, "nav_goal")),
                        statusBanner = "Nav2 Goal set (${"%.2f".format(x1M)}, ${"%.2f".format(y1M)}) m",
                    )
                }
                if (!state.endpoints.demoMode) {
                    if (state.activeRover == RoverType.ROVER_2WD) {
                        rover2wdWs.send(Rover2wdCodec.navGoalCmd(x1M, y1M))
                    } else {
                        mecanumWs.send(MecanumCodec.setModeCmd(9, state.mecanum.crashProtOn))
                    }
                }
            }

            MapBrushMode.WALL_DRAW -> applyVirtualWallStroke("draw", x0M, y0M, x1M, y1M)
            MapBrushMode.WALL_ERASE -> applyVirtualWallStroke("erase", x0M, y0M, x1M, y1M)
        }
    }

    fun applyVirtualWallStroke(action: String, x0M: Float = 0f, y0M: Float = 0f, x1M: Float = 0f, y1M: Float = 0f) {
        val curMap = _uiState.value.sharedMap
        val nextWalls = if (action == "clear") {
            emptySet()
        } else {
            val res = curMap.resolutionM
            val w = curMap.widthPx
            val h = curMap.heightPx
            val gx0 = ((x0M - curMap.originXM) / res).roundToInt()
            val gy0 = ((y0M - curMap.originYM) / res).roundToInt()
            val gx1 = ((x1M - curMap.originXM) / res).roundToInt()
            val gy1 = ((y1M - curMap.originYM) / res).roundToInt()
            val steps = maxOf(abs(gx1 - gx0), abs(gy1 - gy0), 1)
            val strokeIndices = buildSet {
                for (s in 0..steps) {
                    val t = s.toFloat() / steps
                    val cx = (gx0 + (gx1 - gx0) * t).roundToInt()
                    val cy = (gy0 + (gy1 - gy0) * t).roundToInt()
                    for (dy in -1..1) {
                        for (dx in -1..1) {
                            val px = cx + dx
                            val py = cy + dy
                            if (px in 0 until w && py in 0 until h) {
                                add(py * w + px)
                            }
                        }
                    }
                }
            }
            if (action == "draw") curMap.virtualWallIndices + strokeIndices
            else curMap.virtualWallIndices - strokeIndices
        }

        _uiState.update { cur ->
            cur.copy(sharedMap = cur.sharedMap.copy(virtualWallIndices = nextWalls, mapRevision = cur.sharedMap.mapRevision + 1))
        }
        val cfg = _uiState.value.endpoints
        if (!cfg.demoMode) {
            val payload = VioMapCodec.virtualWallCmd(action, x0M, y0M, x1M, y1M)
            if (!vioMapWs.send(payload)) {
                viewModelScope.launch(Dispatchers.IO) {
                    FleetHttpHelper.postJson(httpClient, "${cfg.vioMapHttpBase}/api/virtual_wall", payload)
                }
            }
        }
    }

    fun zeroVioHome() {
        postBanner("Shared Home Origin (0.00, 0.00) Zeroed")
        val cfg = _uiState.value.endpoints
        if (!cfg.demoMode) {
            val payload = VioMapCodec.zeroHomeCmd()
            vioMapWs.send(payload)
            viewModelScope.launch(Dispatchers.IO) {
                FleetHttpHelper.postJson(httpClient, "${cfg.vioMapHttpBase}/api/zero_home", payload)
            }
        }
    }

    fun exportNav2Map() {
        val validRes = validateMapResolution(DEFAULT_MAP_RESOLUTION_M)
        val cfg = _uiState.value.endpoints
        if (cfg.demoMode) {
            _uiState.update { cur ->
                val summary = "home_map.pgm (${cur.sharedMap.widthPx}×${cur.sharedMap.heightPx} @ $validRes m/px + 2wd & mecanum overlays)"
                cur.copy(
                    sharedMap = cur.sharedMap.copy(lastExportSummary = summary),
                    statusBanner = "Exported $summary",
                )
            }
            return
        }
        val payload = VioMapCodec.exportMapCmd("home_map", validRes)
        if (!vioMapWs.send(payload)) {
            viewModelScope.launch(Dispatchers.IO) {
                val res = FleetHttpHelper.postJson(httpClient, "${cfg.vioMapHttpBase}/api/export", payload)
                res.onSuccess { body ->
                    runCatching { JSONObject(body) }.getOrNull()?.let { obj ->
                        _uiState.update { cur ->
                            val sum = "Exported home_map.pgm (${obj.optInt("width_px")}×${obj.optInt("height_px")} @ $validRes m/px)"
                            cur.copy(sharedMap = cur.sharedMap.copy(lastExportSummary = sum), statusBanner = sum)
                        }
                    }
                }.onFailure { err -> postBanner("Export failed: ${err.message}") }
            }
        } else {
            postBanner("Exporting shared 0.02 m/px Nav2 map + both rover overlays...")
        }
    }

    fun resetSharedMap() {
        val state = _uiState.value
        val cfg = state.endpoints
        if (state.activeRover == RoverType.ROVER_2WD) {
            _uiState.update { cur ->
                cur.copy(
                    rover2wd = cur.rover2wd.copy(breadcrumbs = emptyList(), navGoal = null, scene3dJson = null, surfelCount = 0),
                )
            }
            if (!cfg.demoMode) {
                rover2wdWs.send(Rover2wdCodec.simpleCmd("clear_map"))
            }
        }
        if (cfg.demoMode) {
            _uiState.update { cur ->
                cur.copy(
                    sharedMap = SampleFleetData.createSampleHomeMap(cur.activeRover.profileKey),
                    statusBanner = "Shared Home Map restored to clean floorplan",
                )
            }
            return
        }
        if (!vioMapWs.send(VioMapCodec.resetMapCmd())) {
            viewModelScope.launch(Dispatchers.IO) {
                FleetHttpHelper.postJson(httpClient, "${cfg.vioMapHttpBase}/api/reset_map", "{}")
            }
        }
        postBanner("Shared Home Map reset requested")
    }

    fun toggle2wdTofFlip() {
        val nextYaw = if (_uiState.value.rover2wd.tofYawDeg >= 90f) 0f else 180f
        _uiState.update { cur ->
            cur.copy(
                rover2wd = cur.rover2wd.copy(tofYawDeg = nextYaw),
                statusBanner = "2WD ToF mount yaw set to ${nextYaw.roundToInt()}°",
            )
        }
        if (!_uiState.value.endpoints.demoMode) {
            rover2wdWs.send(Rover2wdCodec.setTofYawCmd(nextYaw))
        }
    }

    fun update2wdTuning(transform: (Rover2wdTuning) -> Rover2wdTuning) {
        val updated = transform(_uiState.value.rover2wd.tuning)
        _uiState.update { cur ->
            cur.copy(rover2wd = cur.rover2wd.copy(tuning = updated))
        }
        if (!_uiState.value.endpoints.demoMode) {
            rover2wdWs.send(Rover2wdCodec.tuningCmd(updated))
        }
    }

    fun switch2wdRuntime(runtimeMode: String) {
        _uiState.update { cur ->
            cur.copy(
                rover2wd = cur.rover2wd.copy(runtimeMode = runtimeMode),
                statusBanner = "2WD transport switched to $runtimeMode",
            )
        }
        if (!_uiState.value.endpoints.demoMode) {
            rover2wdWs.send(
                Rover2wdCodec.switchRuntimeCmd(runtimeMode, ""),
            )
        }
    }

    fun updateMecanumSpeed(pct: Int) {
        val clamped = pct.coerceIn(5, 100)
        _uiState.update { cur ->
            cur.copy(mecanum = cur.mecanum.copy(speedCeilingPct = clamped))
        }
    }

    fun updateMecanumTrims(vx: Int, vy: Int, vz: Int) {
        _uiState.update { cur ->
            cur.copy(
                mecanum = cur.mecanum.copy(
                    trimVx = vx.coerceIn(-20, 20),
                    trimVy = vy.coerceIn(-20, 20),
                    trimVz = vz.coerceIn(-20, 20),
                ),
            )
        }
    }

    fun updateGimbal(panUs: Int, tiltUs: Int) {
        val p = panUs.coerceIn(1000, 2000)
        val t = tiltUs.coerceIn(1000, 2000)
        _uiState.update { cur ->
            cur.copy(mecanum = cur.mecanum.copy(panUs = p, tiltUs = t))
        }
        if (!_uiState.value.endpoints.demoMode) {
            mecanumWs.send(MecanumCodec.panTiltCmd(p, t))
        }
    }

    fun setPiCamResolution(resolution: String) {
        _uiState.update { cur ->
            cur.copy(mecanum = cur.mecanum.copy(piCamResolution = resolution))
        }
        val cfg = _uiState.value.endpoints
        if (!cfg.demoMode) {
            viewModelScope.launch(Dispatchers.IO) {
                FleetHttpHelper.postJson(
                    httpClient,
                    "${cfg.mecanumHttpBase}/api/pi_cam/resolution?res=$resolution",
                    "{}",
                )
            }
        }
    }

    fun updateEndpoints(nextCfg: EndpointConfig) {
        saveEndpoints(nextCfg)
        _uiState.update { it.copy(endpoints = nextCfg) }
        if (nextCfg.demoMode) {
            discoveryJob?.cancel()
            disconnectAllLive()
            _uiState.update { cur ->
                cur.copy(
                    rover2wd = SampleFleetData.createSample2wdState(),
                    mecanum = SampleFleetData.createSampleMecanumState(),
                    sharedMap = SampleFleetData.createSampleHomeMap(cur.activeRover.profileKey),
                    statusBanner = "Demo Mode enabled (all sensors simulated)",
                )
            }
            startDemoSimulation()
            startCameraForActiveRover(_uiState.value.activeRover, nextCfg)
        } else {
            connectAllLive(nextCfg)
            startAutoDiscoveryLoop()
            postBanner("Connecting live to LAN fleet endpoints...")
        }
    }

    fun setTofViewMode(mode: TofViewMode) {
        _uiState.update { it.copy(tofViewMode = mode) }
    }

    fun setVisorMode(mode: VisorMode) {
        _uiState.update { it.copy(visorMode = mode) }
    }

    fun toggleFullscreenCam(open: Boolean) {
        _uiState.update { it.copy(showFullscreenCam = open) }
    }

    fun testFleetLinks(cfg: EndpointConfig = _uiState.value.endpoints) {
        postBanner("Testing LAN & ADB tunnel reachability...")
        viewModelScope.launch(Dispatchers.IO) {
            val summary = coroutineScope {
                val r2 = async { FleetHttpHelper.getJson(httpClient, "http://${cfg.rover2wdHost.trim()}:${cfg.rover2wdPort}/api/health").isSuccess }
                val mec = async { FleetHttpHelper.getJson(httpClient, "${cfg.mecanumHttpBase}/api/telemetry").isSuccess }
                val cam = async { FleetHttpHelper.getJson(httpClient, "http://${cfg.piCamHost.trim()}:${cfg.piCamPort}/status").isSuccess }
                val vio = async { FleetHttpHelper.getJson(httpClient, "${cfg.vioMapHttpBase}/api/health").isSuccess }
                LinkHealthSummary(
                    rover2wdOk = r2.await(),
                    mecanumOk = mec.await(),
                    piCamOk = cam.await(),
                    vioHubOk = vio.await(),
                    lastCheckedLabel = "Checked",
                )
            }
            if (summary.rover2wdOk != true && !cfg.demoMode) {
                discoverAndConnectOnce(forceBanner = true)
            }
            _uiState.update { cur ->
                val okList = listOfNotNull(
                    if (summary.rover2wdOk == true) "2WD" else null,
                    if (summary.mecanumOk == true) "MEC" else null,
                    if (summary.piCamOk == true) "PiCam" else null,
                    if (summary.vioHubOk == true) "VIO" else null,
                )
                val updatedSummary = if (cur.endpoints.rover2wdHost != cfg.rover2wdHost) {
                    summary.copy(rover2wdOk = true)
                } else {
                    summary
                }
                cur.copy(
                    linkHealth = updatedSummary,
                    statusBanner = if (cur.endpoints.rover2wdHost != cfg.rover2wdHost) {
                        "Auto-discovered 2WD Hub @ ${cur.endpoints.rover2wdHost}:${cur.endpoints.rover2wdPort}"
                    } else if (okList.isEmpty()) {
                        "No live hubs answered on LAN/ADB — retrying auto-discovery"
                    } else {
                        "Reachable: ${okList.joinToString(", ")}"
                    },
                )
            }
        }
    }

    fun toggleVrMode(open: Boolean) {
        _uiState.update { it.copy(showVrMode = open) }
        if (open) headTracker.start() else headTracker.stop()
    }

    fun toggleHeadTracking() {
        val next = !_uiState.value.headTrackActive
        _uiState.update { it.copy(headTrackActive = next) }
        if (next && _uiState.value.showVrMode) headTracker.recenter()
    }

    fun recenterHeadTracker() {
        headTracker.recenter()
        updateGimbal(1500, 1500)
        postBanner("VR Head Tracker & Gimbal centered")
    }

    fun toggleInvertVrPan() {
        val next = !_uiState.value.invertVrPan
        prefs.edit().putBoolean("vr_inv_pan", next).apply()
        _uiState.update { it.copy(invertVrPan = next) }
    }

    fun toggleInvertVrTilt() {
        val next = !_uiState.value.invertVrTilt
        prefs.edit().putBoolean("vr_inv_tilt", next).apply()
        _uiState.update { it.copy(invertVrTilt = next) }
    }

    private fun postBanner(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
    }

    override fun onCleared() {
        headTracker.stop()
        discoveryJob?.cancel()
        stopDemoSimulation()
        disconnectAllLive()
        super.onCleared()
    }
}
