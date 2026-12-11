package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.IndiaLocations
import com.example.domain.TextFormatHelper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

data class DetectedLocationAddress(
    val state: String,
    val district: String,
    val city: String,
    val pincode: String
)

/**
 * Play-Policy-compliant foreground COARSE location auto-fill for State, District, City & Pincode.
 * Falls back cleanly to manual typing if location permission is denied or unavailable.
 */
@Composable
fun AutoFillLocationButton(
    onLocationDetected: (DetectedLocationAddress) -> Unit,
    modifier: Modifier = Modifier,
    buttonLabel: String = "Auto-Fill from Current Location"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detecting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun runLocationFetch() {
        scope.launch {
            detecting = true
            statusMessage = null
            val detected = fetchCurrentAddress(context)
            detecting = false
            if (detected != null) {
                onLocationDetected(detected)
                statusMessage = "Location filled: ${listOf(detected.city, detected.district, detected.state).filter { it.isNotBlank() }.joinToString(", ")}"
            } else {
                statusMessage = "Could not detect location automatically. Please select or type State & District below."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runLocationFetch()
        } else {
            statusMessage = "Location permission skipped — you can pick or type State & District below."
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = {
                val hasCoarse = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                if (hasCoarse) {
                    runLocationFetch()
                } else {
                    permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            enabled = !detecting,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("autofill_location_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (detecting) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Detecting State & District...")
            } else {
                Icon(Icons.Rounded.MyLocation, contentDescription = "Auto-fill location", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(buttonLabel)
            }
        }
        if (!statusMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = statusMessage!!,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Combined State + District selector that:
 * 1) Offers 1-tap GPS/Network Auto-Fill for State, District, City & Pincode
 * 2) Provides a searchable picker with comprehensive Indian States & Districts
 * 3) Allows typing ANY District freely if the user's district isn't listed
 */
@Composable
fun StateAndDistrictPicker(
    state: String,
    district: String,
    onStateChanged: (String) -> Unit,
    onDistrictChanged: (String) -> Unit,
    onLocationAutoFilled: (DetectedLocationAddress) -> Unit,
    stateLabel: String = "State",
    districtLabel: String = "District (Select or Type)",
    showAutoFillButton: Boolean = true,
    enabled: Boolean = true
) {
    val districts = remember(state) { IndiaLocations.districtsFor(state) }
    var showStateDialog by remember { mutableStateOf(false) }
    var showDistrictDialog by remember { mutableStateOf(false) }

    if (showStateDialog) {
        SearchableOptionPickerDialog(
            title = "Select State / UT",
            options = IndiaLocations.allStates,
            currentSelection = state,
            allowCustomEntry = false,
            onSelected = { picked ->
                onStateChanged(picked)
                showStateDialog = false
            },
            onDismiss = { showStateDialog = false }
        )
    }

    if (showDistrictDialog) {
        SearchableOptionPickerDialog(
            title = if (state.isNotBlank()) "Select District ($state)" else "Select District",
            options = districts,
            currentSelection = district,
            allowCustomEntry = true,
            onSelected = { picked ->
                onDistrictChanged(TextFormatHelper.toProperTitleCase(picked))
                showDistrictDialog = false
            },
            onDismiss = { showDistrictDialog = false }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showAutoFillButton && enabled) {
            AutoFillLocationButton(onLocationDetected = onLocationAutoFilled)
        }

        // State searchable picker field
        OutlinedTextField(
            value = state,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(stateLabel) },
            placeholder = { Text("Tap to choose State") },
            trailingIcon = {
                IconButton(
                    onClick = { if (enabled) showStateDialog = true },
                    enabled = enabled
                ) {
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Select State")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { showStateDialog = true },
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        // Editable District field WITH searchable dropdown list icon
        OutlinedTextField(
            value = district,
            onValueChange = { onDistrictChanged(TextFormatHelper.toLiveTitleCase(it)) },
            enabled = enabled,
            label = { Text(districtLabel) },
            placeholder = {
                Text(
                    if (districts.isNotEmpty()) "Type district or tap arrow to pick from ${districts.size} districts"
                    else "Type your District"
                )
            },
            trailingIcon = if (districts.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { if (enabled) showDistrictDialog = true },
                        enabled = enabled
                    ) {
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Pick District from list")
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("location_district_input"),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )
    }
}

@Composable
private fun SearchableOptionPickerDialog(
    title: String,
    options: List<String>,
    currentSelection: String,
    allowCustomEntry: Boolean,
    onSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(options, search) {
        val q = search.trim()
        if (q.isBlank()) options else options.filter { it.contains(q, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search or type name...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (allowCustomEntry && search.trim().length >= 2 && filtered.none { it.equals(search.trim(), ignoreCase = true) }) {
                    TextButton(
                        onClick = { onSelected(search.trim()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Use \"${TextFormatHelper.toProperTitleCase(search.trim())}\"")
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(filtered) { option ->
                        val isSelected = option.equals(currentSelection, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelected(option) }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@SuppressLint("MissingPermission")
private suspend fun fetchCurrentAddress(context: Context): DetectedLocationAddress? = withContext(Dispatchers.IO) {
    val hasPerm = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasPerm) return@withContext null

    var location: Location? = null
    // 1. Try FusedLocationProviderClient (last location -> fresh current location)
    runCatching {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        location = runCatching { fused.lastLocation.await() }.getOrNull()
        if (location == null) {
            val cts = CancellationTokenSource()
            location = runCatching {
                fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
            }.getOrNull()
        }
    }

    // 2. Fallback to Android LocationManager if Play Services returned null
    if (location == null) {
        runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            location = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        }
    }

    val loc = location ?: return@withContext null

    // 3. Reverse-geocode lat/lng into State, true District (never Division), City, Pincode
    runCatching {
        if (!Geocoder.isPresent()) return@runCatching null
        val geocoder = Geocoder(context, Locale.ENGLISH)
        @Suppress("DEPRECATION")
        val addresses = geocoder.getFromLocation(loc.latitude, loc.longitude, 5)
            ?.takeIf { it.isNotEmpty() }
            ?: run {
                @Suppress("DEPRECATION")
                Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 5)
            }
        val addressList = addresses.orEmpty()
        if (addressList.isEmpty()) return@runCatching null

        val primary = addressList.first()
        val matchedState = addressList
            .firstNotNullOfOrNull { addr ->
                addr.adminArea?.takeIf { it.isNotBlank() }?.let { IndiaLocations.matchState(it) }
            }
            .orEmpty()

        val subAdminAreas = addressList.mapNotNull { it.subAdminArea?.trim()?.takeIf { s -> s.isNotBlank() } }.distinct()
        val localities = addressList.mapNotNull { it.locality?.trim()?.takeIf { s -> s.isNotBlank() } }.distinct()
        val subLocalities = addressList.mapNotNull { it.subLocality?.trim()?.takeIf { s -> s.isNotBlank() } }.distinct()
        val addressLines = addressList.mapNotNull { addr ->
            runCatching { addr.getAddressLine(0) }.getOrNull()?.trim()?.takeIf { it.isNotBlank() }
        }.distinct()

        val resolvedDistrict = IndiaLocations.resolveDistrictFromGeocoder(
            matchedState = matchedState,
            subAdminAreas = subAdminAreas,
            localities = localities,
            subLocalities = subLocalities,
            addressLines = addressLines
        )
        val cleanDistrict = TextFormatHelper.toProperTitleCase(resolvedDistrict)

        val rawCity = localities.firstOrNull { !IndiaLocations.isDivisionName(it) }
            ?: subLocalities.firstOrNull { !IndiaLocations.isDivisionName(it) }
            ?: cleanDistrict
        val cleanCity = TextFormatHelper.toProperTitleCase(rawCity)
        val cleanPin = addressList
            .mapNotNull { it.postalCode }
            .map { it.filter { ch -> ch.isDigit() }.take(6) }
            .firstOrNull { it.length == 6 }
            ?: primary.postalCode.orEmpty().filter { it.isDigit() }.take(6)

        if (matchedState.isBlank() && cleanDistrict.isBlank() && cleanCity.isBlank()) {
            null
        } else {
            DetectedLocationAddress(
                state = matchedState,
                district = cleanDistrict,
                city = cleanCity,
                pincode = cleanPin
            )
        }
    }.getOrNull()
}

data class OnSiteGpsCaptureResult(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val detectedAddress: DetectedLocationAddress?,
    val addressSummary: String
)

private sealed interface LiveGpsFetchOutcome {
    data class Success(val result: OnSiteGpsCaptureResult) : LiveGpsFetchOutcome
    data class Failure(val reason: String) : LiveGpsFetchOutcome
}

/**
 * On-Site Exact Library GPS Pinning Card.
 * Enforces physical presence at the library:
 * - Requests foreground FINE location permission (no manual lat/lng typing or map dragging).
 * - Uses fresh PRIORITY_HIGH_ACCURACY live GPS fix (never cached lastLocation).
 * - Rejects mock/fake GPS providers and weak accuracy (> 150m).
 * - Requires an explicit Yes/No On-Site Confirmation dialog before locking coordinates.
 */
@Composable
fun OnSiteLibraryGpsCard(
    currentLatitude: Double,
    currentLongitude: Double,
    currentAccuracyMeters: Double,
    libraryName: String,
    busy: Boolean = false,
    onGpsConfirmed: (OnSiteGpsCaptureResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var capturing by remember { mutableStateOf(false) }
    var statusError by remember { mutableStateOf<String?>(null) }
    var pendingCapture by remember { mutableStateOf<OnSiteGpsCaptureResult?>(null) }

    val hasPinnedLocation = currentLatitude in -90.0..90.0 &&
        currentLongitude in -180.0..180.0 &&
        (kotlin.math.abs(currentLatitude) > 0.0001 || kotlin.math.abs(currentLongitude) > 0.0001)

    fun startFreshOnSiteGpsCapture() {
        scope.launch {
            capturing = true
            statusError = null
            val outcome = fetchFreshHighAccuracyOnSiteGps(context)
            capturing = false
            when (outcome) {
                is LiveGpsFetchOutcome.Success -> {
                    pendingCapture = outcome.result
                }
                is LiveGpsFetchOutcome.Failure -> {
                    statusError = outcome.reason
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val fineGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (fineGranted) {
            startFreshOnSiteGpsCapture()
        } else {
            statusError = "Precise GPS location permission is required so students get exact directions to your library."
        }
    }

    pendingCapture?.let { capture ->
        AlertDialog(
            onDismissRequest = { pendingCapture = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.GpsFixed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Confirm On-Site Library Location",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Are you physically standing inside your library right now? Do NOT pin this location from home or any other place.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Live GPS Accuracy: ±${capture.accuracyMeters.toInt()} meters",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Coordinates: %.5f, %.5f".format(Locale.ENGLISH, capture.latitude, capture.longitude),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (capture.addressSummary.isNotBlank()) {
                                Text(
                                    text = "Detected Area: ${capture.addressSummary}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    Text(
                        text = "Students exploring StudySpace will use this exact GPS pin for Google Maps Directions.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val confirmed = capture
                        pendingCapture = null
                        onGpsConfirmed(confirmed)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("onsite_gps_confirm_yes")
                ) {
                    Text("Yes, I Am At Library")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingCapture = null },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("onsite_gps_confirm_no")
                ) {
                    Text("No, Cancel")
                }
            }
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (hasPinnedLocation) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (hasPinnedLocation) Icons.Rounded.CheckCircle else Icons.Rounded.GpsFixed,
                    contentDescription = "Exact Library GPS",
                    tint = if (hasPinnedLocation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasPinnedLocation) "Exact Library GPS Pinned (On-Site)" else "Pin Exact Library Location (On-Site Only)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hasPinnedLocation) {
                            "Lat %.5f, Lng %.5f • Accuracy ±%dm".format(
                                Locale.ENGLISH,
                                currentLatitude,
                                currentLongitude,
                                currentAccuracyMeters.toInt().coerceAtLeast(1)
                            )
                        } else {
                            "Update ONLY while physically present at your library (not from home)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasFine) {
                            startFreshOnSiteGpsCapture()
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    enabled = !capturing && !busy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("capture_onsite_gps_button")
                ) {
                    if (capturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Locking Live GPS...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (hasPinnedLocation) "Re-Pin On-Site GPS" else "Capture Live Library GPS")
                    }
                }

                if (hasPinnedLocation) {
                    OutlinedButton(
                        onClick = {
                            com.example.domain.LibraryMapsHelper.openExactCoordinatesPreview(
                                context = context,
                                latitude = currentLatitude,
                                longitude = currentLongitude,
                                label = libraryName.ifBlank { "My Library" }
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("verify_pinned_gps_maps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = "Verify in Maps",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Maps")
                    }
                }
            }

            if (!statusError.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = statusError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@SuppressLint("MissingPermission")
private suspend fun fetchFreshHighAccuracyOnSiteGps(context: Context): LiveGpsFetchOutcome = withContext(Dispatchers.IO) {
    val hasFine = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasFine) {
        return@withContext LiveGpsFetchOutcome.Failure("Precise GPS permission is required to pin your library location.")
    }

    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    val gpsEnabled = runCatching {
        lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
            lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
    }.getOrDefault(true)
    if (!gpsEnabled) {
        return@withContext LiveGpsFetchOutcome.Failure("Please turn ON your phone's GPS / Location setting while standing at your library and try again.")
    }

    // Always request a FRESH high-accuracy live reading (never cached lastLocation from home!)
    val fused = LocationServices.getFusedLocationProviderClient(context)
    val cts = CancellationTokenSource()
    val freshLocation: Location? = runCatching {
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
    }.getOrNull()

    if (freshLocation == null) {
        return@withContext LiveGpsFetchOutcome.Failure("Could not get a live GPS signal right now. Step near your library entrance with GPS ON and retry.")
    }

    // Block fake / mock GPS spoofing apps
    val isMock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        freshLocation.isMock
    } else {
        @Suppress("DEPRECATION")
        freshLocation.isFromMockProvider
    }
    if (isMock) {
        return@withContext LiveGpsFetchOutcome.Failure("Mock / Fake GPS location detected! Please disable mock location apps and pin from your real library.")
    }

    // Ensure reasonable on-site accuracy (reject coarse cell-tower guesses > 150m)
    val accuracy = freshLocation.accuracy.toDouble().coerceAtLeast(1.0)
    if (accuracy > 150.0) {
        return@withContext LiveGpsFetchOutcome.Failure(
            "GPS signal is too weak (±${accuracy.toInt()}m). Please stand near your library entrance/window with GPS ON for an exact pin (under 150m)."
        )
    }

    var detectedAddress: DetectedLocationAddress? = null
    var addressSummary = ""
    runCatching {
        if (Geocoder.isPresent()) {
            @Suppress("DEPRECATION")
            val addresses = Geocoder(context, Locale.ENGLISH)
                .getFromLocation(freshLocation.latitude, freshLocation.longitude, 5)
                ?.takeIf { it.isNotEmpty() }
                ?: run {
                    @Suppress("DEPRECATION")
                    Geocoder(context, Locale.getDefault())
                        .getFromLocation(freshLocation.latitude, freshLocation.longitude, 5)
                }
            val list = addresses.orEmpty()
            if (list.isNotEmpty()) {
                val primary = list.first()
                addressSummary = runCatching { primary.getAddressLine(0) }.getOrNull().orEmpty()
                val matchedState = list
                    .firstNotNullOfOrNull { addr ->
                        addr.adminArea?.takeIf { it.isNotBlank() }?.let { IndiaLocations.matchState(it) }
                    }
                    .orEmpty()
                val subAdmins = list.mapNotNull { it.subAdminArea?.trim()?.takeIf { s -> s.isNotBlank() } }.distinct()
                val localities = list.mapNotNull { it.locality?.trim()?.takeIf { s -> s.isNotBlank() } }.distinct()
                val subLocalities = list.mapNotNull { it.subLocality?.trim()?.takeIf { s -> s.isNotBlank() } }.distinct()
                val lines = list.mapNotNull { runCatching { it.getAddressLine(0) }.getOrNull()?.trim()?.takeIf { s -> s.isNotBlank() } }.distinct()
                val resolvedDistrict = IndiaLocations.resolveDistrictFromGeocoder(
                    matchedState = matchedState,
                    subAdminAreas = subAdmins,
                    localities = localities,
                    subLocalities = subLocalities,
                    addressLines = lines
                )
                val cleanDistrict = TextFormatHelper.toProperTitleCase(resolvedDistrict)
                val rawCity = localities.firstOrNull { !IndiaLocations.isDivisionName(it) }
                    ?: subLocalities.firstOrNull { !IndiaLocations.isDivisionName(it) }
                    ?: cleanDistrict
                val cleanCity = TextFormatHelper.toProperTitleCase(rawCity)
                val cleanPin = list.mapNotNull { it.postalCode }
                    .map { it.filter { ch -> ch.isDigit() }.take(6) }
                    .firstOrNull { it.length == 6 }
                    ?: primary.postalCode.orEmpty().filter { it.isDigit() }.take(6)

                if (matchedState.isNotBlank() || cleanDistrict.isNotBlank() || cleanCity.isNotBlank()) {
                    detectedAddress = DetectedLocationAddress(
                        state = matchedState,
                        district = cleanDistrict,
                        city = cleanCity,
                        pincode = cleanPin
                    )
                }
            }
        }
    }

    LiveGpsFetchOutcome.Success(
        OnSiteGpsCaptureResult(
            latitude = freshLocation.latitude,
            longitude = freshLocation.longitude,
            accuracyMeters = accuracy,
            detectedAddress = detectedAddress,
            addressSummary = addressSummary
        )
    )
}
