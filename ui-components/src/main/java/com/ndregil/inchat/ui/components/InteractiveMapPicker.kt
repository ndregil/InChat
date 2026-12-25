package com.ndregil.inchat.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.ndregil.inchat.ui.theme.clayCard
import com.ndregil.inchat.ui.theme.claySurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Collections
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private enum class LocationPickerMode {
    AUTO_GPS,
    MANUAL
}

fun parseManualCoordinates(latStr: String, lngStr: String): Pair<Double, Double>? {
    val lat = latStr.trim().replace(',', '.').toDoubleOrNull() ?: return null
    val lng = lngStr.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (!lat.isFinite() || !lng.isFinite()) return null
    if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    return lat to lng
}

fun parseCoordinatePairQuery(query: String): Pair<Double, Double>? {
    val parts = query.trim().split(Regex("[,\\s]+")).filter { it.isNotBlank() }
    if (parts.size != 2) return null
    return parseManualCoordinates(parts[0], parts[1])
}

private data class NominatimPlace(
    val lat: Double,
    val lng: Double,
    val title: String,
    val address: String
)

private fun fetchNominatimSearch(query: String): NominatimPlace? {
    var conn: HttpURLConnection? = null
    return try {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$encoded")
        conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "InChat-Android/${com.ndregil.inchat.core.AppBuildInfo.versionName}")
            setRequestProperty("Accept", "application/json")
        }
        if (conn.responseCode !in 200..299) return null
        val json = conn.inputStream.bufferedReader().use { it.readText() }
        val arr = JSONArray(json)
        if (arr.length() == 0) return null
        val obj = arr.getJSONObject(0)
        val lat = obj.optString("lat").toDoubleOrNull() ?: return null
        val lng = obj.optString("lon").toDoubleOrNull() ?: return null
        val display = obj.optString("display_name").ifBlank { return null }
        val title = display.substringBefore(",").trim().ifBlank { display }
        NominatimPlace(lat = lat, lng = lng, title = title, address = display)
    } catch (_: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}

private fun fetchNominatimReverse(lat: Double, lng: Double): Pair<String, String>? {
    var conn: HttpURLConnection? = null
    return try {
        val latFmt = String.format(Locale.US, "%.6f", lat)
        val lngFmt = String.format(Locale.US, "%.6f", lng)
        val url = URL("https://nominatim.openstreetmap.org/reverse?format=json&lat=$latFmt&lon=$lngFmt")
        conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "InChat-Android/${com.ndregil.inchat.core.AppBuildInfo.versionName}")
            setRequestProperty("Accept", "application/json")
        }
        if (conn.responseCode !in 200..299) return null
        val json = conn.inputStream.bufferedReader().use { it.readText() }
        val obj = JSONObject(json)
        val display = obj.optString("display_name")
        if (display.isBlank()) return null
        val addrObj = obj.optJSONObject("address")
        val title = listOfNotNull(
            addrObj?.optString("road")?.takeIf { it.isNotBlank() },
            addrObj?.optString("neighbourhood")?.takeIf { it.isNotBlank() },
            addrObj?.optString("suburb")?.takeIf { it.isNotBlank() },
            addrObj?.optString("city")?.takeIf { it.isNotBlank() },
            addrObj?.optString("town")?.takeIf { it.isNotBlank() },
            addrObj?.optString("village")?.takeIf { it.isNotBlank() }
        ).firstOrNull() ?: display.substringBefore(",").trim().ifBlank { display }
        title to display
    } catch (_: Exception) {
        null
    } finally {
        conn?.disconnect()
    }
}

private object OsmTileCache {
    private val cache = object : LruCache<String, ImageBitmap>(128) {}
    private val inFlight = Collections.synchronizedSet(HashSet<String>())
    private val semaphore = Semaphore(4)

    fun get(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }

    suspend fun loadTile(zoom: Int, x: Int, y: Int): ImageBitmap? {
        val key = "$zoom/$x/$y"
        get(key)?.let { return it }
        if (!inFlight.add(key)) return null

        return try {
            semaphore.withPermit {
                withContext(Dispatchers.IO) {
                    var conn: HttpURLConnection? = null
                    try {
                        val url = URL("https://tile.openstreetmap.org/$zoom/$x/$y.png")
                        conn = (url.openConnection() as HttpURLConnection).apply {
                            connectTimeout = 5000
                            readTimeout = 5000
                            setRequestProperty("User-Agent", "InChat-Android/${com.ndregil.inchat.core.AppBuildInfo.versionName} (XMPP Client)")
                        }
                        if (conn.responseCode in 200..299) {
                            val bytes = conn.inputStream.use { it.readBytes() }
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            if (bmp != null) {
                                synchronized(cache) { cache.put(key, bmp) }
                            }
                            bmp
                        } else {
                            null
                        }
                    } catch (_: Exception) {
                        null
                    } finally {
                        conn?.disconnect()
                    }
                }
            }
        } finally {
            inFlight.remove(key)
        }
    }
}

private fun latLngToTileFrac(lat: Double, lng: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val clampedLat = lat.coerceIn(-85.05112878, 85.05112878)
    val latRad = Math.toRadians(clampedLat)
    val xFrac = ((lng + 180.0) / 360.0) * n
    val yFrac = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    return xFrac to yFrac
}

private fun tileFracToLatLng(xFrac: Double, yFrac: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val wrappedX = ((xFrac % n) + n) % n
    val clampedY = yFrac.coerceIn(0.0, n - 1e-6)
    val lng = (wrappedX / n) * 360.0 - 180.0
    val nPi = PI - 2.0 * PI * (clampedY / n)
    val lat = Math.toDegrees(atan(sinh(nPi))).coerceIn(-85.05112878, 85.05112878)
    return lat to lng
}

@Composable
private fun NativeOsmMapCanvas(
    centerLat: Double,
    centerLng: Double,
    zoomLevel: Int,
    onMapMoved: (newLat: Double, newLng: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tileSizePx = remember(density) { with(density) { 256.dp.toPx() } }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var tileRevision by remember { mutableIntStateOf(0) }

    val latestLat by rememberUpdatedState(centerLat)
    val latestLng by rememberUpdatedState(centerLng)
    val latestZoom by rememberUpdatedState(zoomLevel)
    val latestSize by rememberUpdatedState(canvasSize)
    val latestOnMoved by rememberUpdatedState(onMapMoved)

    // Pre-fetch visible tiles whenever center/zoom/size changes
    LaunchedEffect(centerLat, centerLng, zoomLevel, canvasSize) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        val n = 1 shl zoomLevel
        val (centerXFrac, centerYFrac) = latLngToTileFrac(centerLat, centerLng, zoomLevel)
        val centerTileX = floor(centerXFrac).toInt()
        val centerTileY = floor(centerYFrac).toInt()

        val originX = canvasSize.width / 2f - ((centerXFrac - centerTileX) * tileSizePx).toFloat()
        val originY = canvasSize.height / 2f - ((centerYFrac - centerTileY) * tileSizePx).toFloat()

        val minDx = floor((0f - originX) / tileSizePx).toInt()
        val maxDx = ceil((canvasSize.width - originX) / tileSizePx).toInt()
        val minDy = floor((0f - originY) / tileSizePx).toInt()
        val maxDy = ceil((canvasSize.height - originY) / tileSizePx).toInt()

        for (dy in minDy..maxDy) {
            val tileY = centerTileY + dy
            if (tileY !in 0 until n) continue
            for (dx in minDx..maxDx) {
                val tileX = ((centerTileX + dx) % n + n) % n
                val key = "$zoomLevel/$tileX/$tileY"
                if (OsmTileCache.get(key) == null) {
                    scope.launch {
                        val loaded = OsmTileCache.loadTile(zoomLevel, tileX, tileY)
                        if (loaded != null) {
                            tileRevision++
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color(0xFFE2E8F0))
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val z = latestZoom
                    val n = 2.0.pow(z)
                    val (curX, curY) = latLngToTileFrac(latestLat, latestLng, z)
                    val nextX = (((curX - dragAmount.x / tileSizePx) % n) + n) % n
                    val nextY = (curY - dragAmount.y / tileSizePx).coerceIn(0.0, n - 1e-6)
                    val (newLat, newLng) = tileFracToLatLng(nextX, nextY, z)
                    latestOnMoved(newLat, newLng)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { tapOffset ->
                    if (latestSize.width <= 0 || latestSize.height <= 0) return@detectTapGestures
                    val z = latestZoom
                    val n = 2.0.pow(z)
                    val (curX, curY) = latLngToTileFrac(latestLat, latestLng, z)
                    val deltaX = (tapOffset.x - latestSize.width / 2f) / tileSizePx
                    val deltaY = (tapOffset.y - latestSize.height / 2f) / tileSizePx
                    val nextX = (((curX + deltaX) % n) + n) % n
                    val nextY = (curY + deltaY).coerceIn(0.0, n - 1e-6)
                    val (newLat, newLng) = tileFracToLatLng(nextX, nextY, z)
                    latestOnMoved(newLat, newLng)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Observe tileRevision so newly loaded tiles trigger redraw
            @Suppress("UNUSED_VARIABLE")
            val rev = tileRevision
            val z = latestZoom
            val n = 1 shl z
            val (centerXFrac, centerYFrac) = latLngToTileFrac(latestLat, latestLng, z)
            val centerTileX = floor(centerXFrac).toInt()
            val centerTileY = floor(centerYFrac).toInt()

            val originX = size.width / 2f - ((centerXFrac - centerTileX) * tileSizePx).toFloat()
            val originY = size.height / 2f - ((centerYFrac - centerTileY) * tileSizePx).toFloat()

            val minDx = floor((0f - originX) / tileSizePx).toInt()
            val maxDx = ceil((size.width - originX) / tileSizePx).toInt()
            val minDy = floor((0f - originY) / tileSizePx).toInt()
            val maxDy = ceil((size.height - originY) / tileSizePx).toInt()
            val drawTilePx = ceil(tileSizePx).toInt()

            for (dy in minDy..maxDy) {
                val tileY = centerTileY + dy
                val top = originY + dy * tileSizePx
                for (dx in minDx..maxDx) {
                    val left = originX + dx * tileSizePx
                    if (tileY !in 0 until n) continue
                    val tileX = ((centerTileX + dx) % n + n) % n
                    val bitmap = OsmTileCache.get("$z/$tileX/$tileY")
                    if (bitmap != null) {
                        drawImage(
                            image = bitmap,
                            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                            dstSize = IntSize(drawTilePx, drawTilePx)
                        )
                    } else {
                        // Subtle map grid tile fallback while tile downloads or offline
                        drawLine(
                            color = Color(0xFFCBD5E1),
                            start = Offset(left, top),
                            end = Offset(left + tileSizePx, top),
                            strokeWidth = 1f
                        )
                        drawLine(
                            color = Color(0xFFCBD5E1),
                            start = Offset(left, top),
                            end = Offset(left, top + tileSizePx),
                            strokeWidth = 1f
                        )
                    }
                }
            }
        }

        // Fixed Center Pin & Drop Shadow
        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(y = 2.dp)
                    .size(width = 14.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
            )
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = Color(0xFFEF4444),
                modifier = Modifier
                    .offset(y = (-20).dp)
                    .size(44.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InteractiveMapPickerDialog(
    onDismiss: () -> Unit,
    onShareLocation: (latitude: Double, longitude: Double, label: String, description: String) -> Unit
) {
    val strings = com.ndregil.inchat.ui.i18n.LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var locationMode by remember { mutableStateOf(LocationPickerMode.AUTO_GPS) }
    var selectedLat by remember { mutableDoubleStateOf(-6.200000) }
    var selectedLng by remember { mutableDoubleStateOf(106.816666) }
    var zoomLevel by remember { mutableIntStateOf(16) }
    var locationName by remember { mutableStateOf(strings.selectedLocationFallback) }
    var locationAddress by remember { mutableStateOf("") }
    var manualDescription by remember { mutableStateOf("") }

    var showManualCoordsEditor by remember { mutableStateOf(false) }
    var manualLatInput by remember { mutableStateOf(String.format(Locale.US, "%.6f", selectedLat)) }
    var manualLngInput by remember { mutableStateOf(String.format(Locale.US, "%.6f", selectedLng)) }
    var coordError by remember { mutableStateOf<String?>(null) }

    var isGeocoding by remember { mutableStateOf(false) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var hasGpsFix by remember { mutableStateOf(false) }
    var gpsAccuracyMeters by remember { mutableStateOf<Int?>(null) }
    var gpsPermissionMissing by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }

    val activeCancellationSignal = remember { mutableStateOf<CancellationSignal?>(null) }
    val activeLocationListener = remember { mutableStateOf<LocationListener?>(null) }

    fun moveMapTo(lat: Double, lng: Double, zoom: Int = zoomLevel) {
        selectedLat = lat
        selectedLng = lng
        zoomLevel = zoom.coerceIn(3, 19)
        manualLatInput = String.format(Locale.US, "%.6f", lat)
        manualLngInput = String.format(Locale.US, "%.6f", lng)
        coordError = null
    }

    fun cancelActiveGpsRequest() {
        try {
            activeCancellationSignal.value?.cancel()
            activeCancellationSignal.value = null
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            activeLocationListener.value?.let { listener ->
                lm?.removeUpdates(listener)
            }
            activeLocationListener.value = null
        } catch (_: Exception) {}
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelActiveGpsRequest()
        }
    }

    fun applyGpsLocation(location: Location, showToast: Boolean) {
        hasGpsFix = true
        gpsPermissionMissing = false
        gpsAccuracyMeters = if (location.hasAccuracy()) location.accuracy.roundToInt() else null
        isFetchingGps = false
        moveMapTo(location.latitude, location.longitude, 17)
        if (showToast) {
            Toast.makeText(context, strings.gpsFoundToast, Toast.LENGTH_SHORT).show()
        }
    }

    fun fetchGpsPosition(showNotif: Boolean = true) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            isFetchingGps = false
            Toast.makeText(context, strings.locationServiceUnavailable, Toast.LENGTH_SHORT).show()
            return
        }

        val isGpsEnabled = lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val isNetEnabled = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        val isPassiveEnabled = lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)

        if (!isGpsEnabled && !isNetEnabled) {
            isFetchingGps = false
            Toast.makeText(context, strings.enableGpsPrompt, Toast.LENGTH_LONG).show()
            return
        }

        cancelActiveGpsRequest()
        isFetchingGps = true
        gpsPermissionMissing = false

        try {
            @SuppressLint("MissingPermission")
            val candidates = listOfNotNull(
                if (isGpsEnabled) lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) else null,
                if (isNetEnabled) lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) else null,
                if (isPassiveEnabled) lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER) else null
            )
            val freshestLast = candidates.maxByOrNull { it.time }
            if (freshestLast != null) {
                val ageMs = System.currentTimeMillis() - freshestLast.time
                applyGpsLocation(freshestLast, showToast = ageMs < 120_000L && showNotif)
                if (ageMs < 30_000L) {
                    return
                }
                isFetchingGps = true
            } else if (showNotif) {
                Toast.makeText(context, strings.acquiringGpsToast, Toast.LENGTH_SHORT).show()
            }

            val provider = when {
                isGpsEnabled -> LocationManager.GPS_PROVIDER
                isNetEnabled -> LocationManager.NETWORK_PROVIDER
                else -> LocationManager.PASSIVE_PROVIDER
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val signal = CancellationSignal()
                activeCancellationSignal.value = signal
                @SuppressLint("MissingPermission")
                lm.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { loc ->
                    activeCancellationSignal.value = null
                    isFetchingGps = false
                    if (loc != null) {
                        applyGpsLocation(loc, showToast = showNotif)
                    } else if (isNetEnabled && provider != LocationManager.NETWORK_PROVIDER) {
                        @SuppressLint("MissingPermission")
                        val fallbackSignal = CancellationSignal()
                        activeCancellationSignal.value = fallbackSignal
                        lm.getCurrentLocation(
                            LocationManager.NETWORK_PROVIDER,
                            fallbackSignal,
                            ContextCompat.getMainExecutor(context)
                        ) { netLoc ->
                            activeCancellationSignal.value = null
                            isFetchingGps = false
                            if (netLoc != null) {
                                applyGpsLocation(netLoc, showToast = showNotif)
                            }
                        }
                    }
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        activeLocationListener.value = null
                        applyGpsLocation(location, showToast = showNotif)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                activeLocationListener.value = listener
                @SuppressLint("MissingPermission")
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }

            scope.launch {
                delay(8000L)
                if (isFetchingGps) {
                    cancelActiveGpsRequest()
                    isFetchingGps = false
                }
            }
        } catch (_: SecurityException) {
            isFetchingGps = false
            gpsPermissionMissing = true
            Toast.makeText(context, strings.locationPermissionRequired, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            isFetchingGps = false
            Toast.makeText(context, "${strings.gpsReadFailedPrefix} ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            gpsPermissionMissing = false
            fetchGpsPosition(showNotif = true)
        } else {
            isFetchingGps = false
            gpsPermissionMissing = true
            locationMode = LocationPickerMode.MANUAL
            Toast.makeText(context, strings.locationPermissionDeniedHint, Toast.LENGTH_LONG).show()
        }
    }

    fun checkAndFetchGps(requestIfMissing: Boolean = true) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (hasFine || hasCoarse) {
            gpsPermissionMissing = false
            fetchGpsPosition(showNotif = true)
        } else {
            gpsPermissionMissing = true
            if (requestIfMissing) {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchGpsPosition(showNotif = false)
        } else {
            gpsPermissionMissing = true
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(selectedLat, selectedLng) {
        delay(350L)
        isGeocoding = true
        val resolved = withContext(Dispatchers.IO) {
            try {
                if (Geocoder.isPresent()) {
                    val geocoder = Geocoder(context, Locale.getDefault())
                    @Suppress("DEPRECATION")
                    val results = geocoder.getFromLocation(selectedLat, selectedLng, 1)
                    if (!results.isNullOrEmpty()) {
                        val addr = results[0]
                        val feature = addr.featureName
                        val street = addr.thoroughfare ?: addr.subThoroughfare
                        val subLoc = addr.subLocality ?: addr.locality
                        val admin = addr.subAdminArea ?: addr.adminArea
                        val line = addr.getAddressLine(0)
                        val primaryName = listOfNotNull(feature, street, subLoc)
                            .firstOrNull { !it.isNullOrBlank() }
                            ?: admin ?: strings.selectedLocationFallback
                        val secondaryAddr = line ?: listOfNotNull(primaryName, admin).joinToString(", ")
                        return@withContext primaryName to secondaryAddr
                    }
                }
            } catch (_: Exception) {}
            fetchNominatimReverse(selectedLat, selectedLng)
        }

        if (resolved != null) {
            locationName = resolved.first
            locationAddress = resolved.second
        } else {
            locationName = if (locationMode == LocationPickerMode.AUTO_GPS && hasGpsFix) {
                strings.currentGpsLocationLabel
            } else {
                strings.selectedLocationFallback
            }
            locationAddress = "${strings.coordinatesPrefix} %.6f, %.6f".format(Locale.US, selectedLat, selectedLng)
        }
        isGeocoding = false
    }

    fun searchPlace(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return

        val directCoords = parseCoordinatePairQuery(trimmed)
        if (directCoords != null) {
            locationMode = LocationPickerMode.MANUAL
            moveMapTo(directCoords.first, directCoords.second, 17)
            return
        }

        isSearching = true
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                try {
                    if (Geocoder.isPresent()) {
                        val geocoder = Geocoder(context, Locale.getDefault())
                        @Suppress("DEPRECATION")
                        val results = geocoder.getFromLocationName(trimmed, 1)
                        if (!results.isNullOrEmpty()) {
                            val addr = results[0]
                            val title = addr.featureName?.takeIf { it.isNotBlank() }
                                ?: addr.locality ?: trimmed
                            val line = addr.getAddressLine(0) ?: trimmed
                            return@withContext NominatimPlace(addr.latitude, addr.longitude, title, line)
                        }
                    }
                } catch (_: Exception) {}
                fetchNominatimSearch(trimmed)
            }

            isSearching = false
            if (found != null) {
                locationMode = LocationPickerMode.MANUAL
                moveMapTo(found.lat, found.lng, 16)
                locationName = found.title
                locationAddress = found.address
            } else {
                Toast.makeText(context, strings.placeNotFoundToast, Toast.LENGTH_SHORT).show()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                // Slim Single-Row Top Header
                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                Surface(
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .claySurface(
                            shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
                            isDark = isDark,
                            tintColor = MaterialTheme.colorScheme.surface,
                            elevation = 6.dp,
                            cornerRadius = 18.dp
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                        }
                        Text(
                            text = strings.sendLocationTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (locationMode == LocationPickerMode.AUTO_GPS) {
                            IconButton(
                                onClick = { checkAndFetchGps(requestIfMissing = true) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_refresh_gps")
                            ) {
                                if (isFetchingGps) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        Icons.Default.MyLocation,
                                        contentDescription = strings.refreshGpsBtn,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Expanded Native Compose Interactive OpenStreetMap Tile Map (Zero WebView)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 100.dp)
                        .fillMaxWidth()
                ) {
                    NativeOsmMapCanvas(
                        centerLat = selectedLat,
                        centerLng = selectedLng,
                        zoomLevel = zoomLevel,
                        onMapMoved = { newLat, newLng ->
                            locationMode = LocationPickerMode.MANUAL
                            selectedLat = newLat
                            selectedLng = newLng
                            manualLatInput = String.format(Locale.US, "%.6f", newLat)
                            manualLngInput = String.format(Locale.US, "%.6f", newLng)
                            coordError = null
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Floating Compact Top Controls Over Map (Search Pill + Mode Switcher + Status + Zoom)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Floating Compact Search Pill
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .clayCard(
                                    cornerRadius = 24.dp,
                                    tintColor = MaterialTheme.colorScheme.surface,
                                    elevation = 6.dp
                                )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(start = 14.dp, end = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = strings.searchStreetOrCityPlaceholder,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 13.sp
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(onSearch = { searchPlace(searchQuery) }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_search_location")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = strings.clearInputDesc,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { searchPlace(searchQuery) },
                                    enabled = searchQuery.isNotBlank() && !isSearching,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    if (isSearching) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = strings.searchAction,
                                            tint = if (searchQuery.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Mode Toggle + Status Badge (Left) & Compact Zoom Controls (Right)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = Color.Transparent,
                                    modifier = Modifier.clayCard(
                                        cornerRadius = 24.dp,
                                        tintColor = MaterialTheme.colorScheme.surface,
                                        elevation = 5.dp
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val isAuto = locationMode == LocationPickerMode.AUTO_GPS
                                        Surface(
                                            shape = RoundedCornerShape(22.dp),
                                            color = if (isAuto) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            contentColor = if (isAuto) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(22.dp))
                                                .clickable {
                                                    locationMode = LocationPickerMode.AUTO_GPS
                                                    showManualCoordsEditor = false
                                                    checkAndFetchGps(requestIfMissing = true)
                                                }
                                                .testTag("mode_location_auto")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Text(
                                                    text = strings.locationModeAutoGps,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(22.dp),
                                            color = if (!isAuto) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            contentColor = if (!isAuto) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(22.dp))
                                                .clickable {
                                                    cancelActiveGpsRequest()
                                                    isFetchingGps = false
                                                    locationMode = LocationPickerMode.MANUAL
                                                }
                                                .testTag("mode_location_manual")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Icon(Icons.Default.EditLocationAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Text(
                                                    text = strings.locationModeManual,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }

                                // Compact GPS / Manual Status Badge
                                Surface(
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.clayCard(
                                        cornerRadius = 12.dp,
                                        tintColor = MaterialTheme.colorScheme.surface,
                                        elevation = 4.dp
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (locationMode == LocationPickerMode.AUTO_GPS) {
                                            if (isFetchingGps) {
                                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp)
                                                Text(strings.acquiringGpsToast, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            } else if (gpsPermissionMissing) {
                                                Icon(Icons.Default.LocationOff, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                                                Text(strings.gpsNeedPermissionHint, fontSize = 11.sp, color = MaterialTheme.colorScheme.error, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            } else if (hasGpsFix) {
                                                Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                                val accText = gpsAccuracyMeters?.let { " (±${it}m)" } ?: ""
                                                Text("${strings.gpsLockReadyLabel}$accText", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        } else {
                                            Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                            Text(strings.tapOrDragMapHint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }

                            // Compact Zoom Controls Pill
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.Transparent,
                                modifier = Modifier.clayCard(
                                    cornerRadius = 16.dp,
                                    tintColor = MaterialTheme.colorScheme.surface,
                                    elevation = 5.dp
                                )
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = { zoomLevel = (zoomLevel + 1).coerceAtMost(19) },
                                        enabled = zoomLevel < 19,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = strings.mapZoomInDesc, modifier = Modifier.size(20.dp))
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.width(28.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                    IconButton(
                                        onClick = { zoomLevel = (zoomLevel - 1).coerceAtLeast(3) },
                                        enabled = zoomLevel > 3,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = strings.mapZoomOutDesc, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Floating Action Button: Snap to Real Device GPS Location
                    FloatingActionButton(
                        onClick = {
                            locationMode = LocationPickerMode.AUTO_GPS
                            showManualCoordsEditor = false
                            checkAndFetchGps(requestIfMissing = true)
                        },
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = Color(0xFFEF4444),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(48.dp)
                            .testTag("btn_gps_my_location")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = strings.myLocationGpsDesc, modifier = Modifier.size(22.dp))
                    }
                }

                // Compact Bottom Selected Location & Note Card
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .claySurface(
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                            isDark = isDark,
                            tintColor = MaterialTheme.colorScheme.surface,
                            elevation = 10.dp,
                            cornerRadius = 20.dp,
                            accentGlow = MaterialTheme.colorScheme.primary
                        )
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444).copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Place,
                                    contentDescription = null,
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = locationName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isGeocoding) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.8.dp)
                                    }
                                }

                                val compactDetails = buildString {
                                    if (locationAddress.isNotBlank()) {
                                        append(locationAddress)
                                        append(" • ")
                                    }
                                    append(String.format(Locale.US, "%.5f, %.5f", selectedLat, selectedLng))
                                }
                                Text(
                                    text = compactDetails,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp
                                )
                            }

                            if (locationMode == LocationPickerMode.MANUAL) {
                                FilterChip(
                                    selected = showManualCoordsEditor,
                                    onClick = {
                                        showManualCoordsEditor = !showManualCoordsEditor
                                        coordError = null
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                    },
                                    label = { Text(strings.manualCoordinatesBtn, fontSize = 11.sp, maxLines = 1) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_toggle_manual_coords")
                                )
                            }
                        }

                        // Optional Manual Coordinate Input Panel
                        AnimatedVisibility(visible = locationMode == LocationPickerMode.MANUAL && showManualCoordsEditor) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = manualLatInput,
                                        onValueChange = {
                                            manualLatInput = it
                                            coordError = null
                                        },
                                        label = { Text(strings.latitudeLabel, fontSize = 11.sp) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        isError = coordError != null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("input_manual_lat")
                                    )
                                    OutlinedTextField(
                                        value = manualLngInput,
                                        onValueChange = {
                                            manualLngInput = it
                                            coordError = null
                                        },
                                        label = { Text(strings.longitudeLabel, fontSize = 11.sp) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        isError = coordError != null,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("input_manual_lng")
                                    )
                                    Button(
                                        onClick = {
                                            val parsed = parseManualCoordinates(manualLatInput, manualLngInput)
                                            if (parsed == null) {
                                                coordError = strings.invalidCoordinatesError
                                            } else {
                                                moveMapTo(parsed.first, parsed.second, 17)
                                            }
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_apply_manual_coords"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(strings.applyCoordinatesBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                coordError?.let { errText ->
                                    Text(
                                        text = errText,
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        // Compact Description / Note Input
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EditNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (manualDescription.isEmpty()) {
                                        Text(
                                            text = strings.locationDescriptionPlaceholder,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = manualDescription,
                                        onValueChange = { manualDescription = it },
                                        maxLines = 2,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 13.sp
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("input_location_description")
                                    )
                                }
                                if (manualDescription.isNotEmpty()) {
                                    IconButton(
                                        onClick = { manualDescription = "" },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = strings.clearInputDesc,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Compact Send / Share Selected Location Button
                        Button(
                            onClick = {
                                val resolvedLabel = if (locationMode == LocationPickerMode.AUTO_GPS &&
                                    locationName == strings.selectedLocationFallback
                                ) {
                                    strings.currentGpsLocationLabel
                                } else {
                                    locationName
                                }
                                onShareLocation(
                                    selectedLat,
                                    selectedLng,
                                    resolvedLabel,
                                    manualDescription.trim()
                                )
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_send_selected_location"),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.sendSelectedLocationBtn, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        }
                    }
                }
            }
        }
    }
}
