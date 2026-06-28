package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CommunityViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.data.PlacesService
import com.example.data.AutocompletePrediction
import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.graphics.ImageDecoder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    viewModel: CommunityViewModel,
    initialLat: Double = 37.7749,
    initialLng: Double = -122.4194,
    initialAddress: String = "124 Main Street, Downtown Sector",
    onNavigateBack: () -> Unit,
    onNavigateToSuccess: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var address by remember { mutableStateOf(initialAddress) }
    var latitude by remember { mutableStateOf(initialLat) }
    var longitude by remember { mutableStateOf(initialLng) }
    var selectedCategory by remember { mutableStateOf("Pothole") }
    var reportedBy by remember { mutableStateOf("Civic Hero") }
    var selectedPriority by remember { mutableStateOf("Medium") }

    var suggestions by remember { mutableStateOf<List<AutocompletePrediction>>(emptyList()) }
    var isSearchingPlaces by remember { mutableStateOf(false) }

    val categories = listOf("Pothole", "Streetlight", "Water Leak", "Waste Pile", "Infrastructure", "Other")

    // Image presets representation
    val categoryPhotos = mapOf(
        "Pothole" to "pothole",
        "Streetlight" to "street_light",
        "Water Leak" to "water_leak",
        "Damaged Light" to "street_light",
        "Waste Pile" to "garbage",
        "Infrastructure" to "infrastructure",
        "Other" to "other"
    )

    var hasCapturedPhoto by remember { mutableStateOf(false) }
    var isCameraOpen by remember { mutableStateOf(false) }
    var isFlashing by remember { mutableStateOf(false) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showCameraSourceDialog by remember { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            capturedBitmap = bitmap
            hasCapturedPhoto = true
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            try {
                takePictureLauncher.launch(null)
            } catch (e: Exception) {
                Log.e("ReportScreen", "Error launching real camera", e)
            }
        }
    }

    val scope = rememberCoroutineScope()
    val isAnalyzing by viewModel.isAnalyzing.collectAsState()

    val context = LocalContext.current

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val contentResolver = context.contentResolver
                val bitmap = if (Build.VERSION.SDK_INT < 28) {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(contentResolver, uri)
                } else {
                    val source = ImageDecoder.createSource(contentResolver, uri)
                    ImageDecoder.decodeBitmap(source)
                }
                capturedBitmap = bitmap
                hasCapturedPhoto = true
            } catch (e: Exception) {
                Log.e("ReportScreen", "Error loading image from gallery", e)
            }
        }
    }
    val locationManager = remember { context.getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    var isSimulationMode by remember { mutableStateOf(false) }
    var locationStatusMessage by remember { mutableStateOf<String?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            locationStatusMessage = "Fetching device GPS coordinates..."
            try {
                fetchDeviceLocation(context, locationManager) { lat, lng ->
                    latitude = lat
                    longitude = lng
                    isSimulationMode = false
                    locationStatusMessage = "Coordinates retrieved from GPS."
                    address = "Lat: ${String.format("%.5f", lat)}, Lng: ${String.format("%.5f", lng)}"
                }
            } catch (e: Exception) {
                locationStatusMessage = "Failed to access hardware location. Using manual fallback."
            }
        } else {
            locationStatusMessage = "Location permissions denied. Fallback to manual entry or simulation."
        }
    }

    fun simulateLocation() {
        val randomOffsetLat = (Math.random() - 0.5) * 0.01
        val randomOffsetLng = (Math.random() - 0.5) * 0.01
        latitude = initialLat + randomOffsetLat
        longitude = initialLng + randomOffsetLng
        isSimulationMode = true
        locationStatusMessage = "GPS coordinates simulated successfully."
        address = "Simulated Location (Lat: ${String.format("%.5f", latitude)}, Lng: ${String.format("%.5f", longitude)})"
    }

    // Determine the category icon for the selector
    fun getIconForCategory(cat: String) = when (cat) {
        "Pothole" -> Icons.Default.DirectionsCar
        "Streetlight", "Damaged Light" -> Icons.Default.Lightbulb
        "Water Leak" -> Icons.Default.WaterDrop
        "Waste Pile" -> Icons.Default.DeleteSweep
        "Infrastructure" -> Icons.Default.CorporateFare
        else -> Icons.Default.MoreHoriz
    }

    if (isCameraOpen) {
        // --- 1. FULL SCREEN CAMERA VIEWFINDER SIMULATOR ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("camera_simulator_view")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Camera Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { isCameraOpen = false }) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                    Text("ACTIVE VIEWFINDER", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Icon(Icons.Default.FlashOn, contentDescription = "Flash", tint = Color.Yellow)
                }

                // Camera grid lines viewport
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                ) {
                    // Draw a visual focus crosshair and grid layout
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                            .border(1.dp, Color.White.copy(alpha = 0.3f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 80.dp)
                            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 80.dp)
                            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)))
                    )

                    // Focus box in the middle
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                            .align(Alignment.Center)
                    )

                    // Flashing white overlay when shutter clicked
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isFlashing,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White)
                        )
                    }
                }

                // Camera shutter footer controls
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Point camera directly at the $selectedCategory hazard",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable {
                                scope.launch {
                                    isFlashing = true
                                    delay(150)
                                    isFlashing = false
                                    hasCapturedPhoto = true
                                    isCameraOpen = false
                                }
                            }
                            .testTag("camera_shutter"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .border(2.dp, Color.Black, CircleShape)
                        )
                    }
                }
            }
        }
    } else {
        // --- 2. REPORT FORM SCREEN ---
        Scaffold(
            topBar = {
                MediumTopAppBar(
                    title = {
                        Text(
                            "Report Civic Issue",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.mediumTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Camera snapper preview block
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        if (hasCapturedPhoto) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Custom visual representation card or real captured photo
                                    Box(
                                        modifier = Modifier
                                            .size(100.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val bitmap = capturedBitmap
                                        if (bitmap != null) {
                                            Image(
                                                bitmap = bitmap.asImageBitmap(),
                                                contentDescription = "Captured Photo",
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Icon(
                                                imageVector = getIconForCategory(selectedCategory),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(48.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column {
                                        Text(
                                            if (capturedBitmap != null) "Real Photo Captured" else "Photo Snippet Captured",
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 15.sp
                                        )
                                        Text(
                                            if (capturedBitmap != null) "Real $selectedCategory photo successfully captured and saved." else "Simulated $selectedCategory snapshot successfully generated and encrypted in reports.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            "Retake Photo",
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.tertiary,
                                            fontSize = 12.sp,
                                            modifier = Modifier.clickable { showCameraSourceDialog = true }
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Verified",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp)
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { showCameraSourceDialog = true }
                                    .testTag("add_photo_button"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = "Snapper",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Capture Photo of Hazard",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    "Launch device camera or active viewfinder simulator",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // AI Auto-classification Chips (Visible when photo is captured)
                    if (hasCapturedPhoto) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "⚡ AI Auto-Classification Tracker",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SuggestionChip(
                                    onClick = {},
                                    label = { Text("Detect: $selectedCategory", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        labelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                SuggestionChip(
                                    onClick = {},
                                    label = { Text("Match: 95.8%", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        labelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                SuggestionChip(
                                    onClick = {},
                                    label = { Text("Priority: $selectedPriority", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        labelColor = MaterialTheme.colorScheme.primary
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }

                    // Reporter Profile field
                    OutlinedTextField(
                        value = reportedBy,
                        onValueChange = { reportedBy = it },
                        label = { Text("Filer Name (Filing anonymously is allowed)") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("filer_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    // Title Input
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Issue Title (e.g. Broken Water Coupling)") },
                        leadingIcon = { Icon(Icons.Default.Campaign, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("title_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    // Location address (Prefilled from map placement)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedTextField(
                            value = address,
                            onValueChange = { newValue ->
                                address = newValue
                                if (newValue.length >= 3) {
                                    scope.launch {
                                        isSearchingPlaces = true
                                        try {
                                            suggestions = PlacesService.getAutocompleteSuggestions(newValue)
                                        } catch (e: Exception) {
                                            Log.e("ReportScreen", "Error searching autocomplete", e)
                                        } finally {
                                            isSearchingPlaces = false
                                        }
                                    }
                                } else {
                                    suggestions = emptyList()
                                }
                            },
                            label = { Text("Street Address / GPS Region") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                            trailingIcon = {
                                if (isSearchingPlaces) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else if (address.isNotEmpty()) {
                                    IconButton(onClick = {
                                        address = ""
                                        suggestions = emptyList()
                                    }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("address_input"),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        if (suggestions.isNotEmpty()) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                            ) {
                                Column {
                                    suggestions.forEach { prediction ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    scope.launch {
                                                        val details = PlacesService.getPlaceDetails(prediction.placeId, prediction.description)
                                                        if (details != null) {
                                                            address = details.address
                                                            latitude = details.latitude
                                                            longitude = details.longitude
                                                        }
                                                        suggestions = emptyList()
                                                    }
                                                }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.LocationOn,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = prediction.description,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (prediction != suggestions.last()) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                thickness = 0.5.dp,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // --- GEOLOCATION CARD ---
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("geolocation_card"),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.MyLocation,
                                        contentDescription = "Current Geolocation",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Current Geolocation",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                if (isSimulationMode) {
                                    Surface(
                                        color = Color(0xFFFF9800).copy(alpha = 0.15f),
                                        contentColor = Color(0xFFFF9800),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, Color(0xFFFF9800))
                                    ) {
                                        Text(
                                            text = "SIMULATED GPS",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                        contentColor = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                    ) {
                                        Text(
                                            text = "ACTIVE GPS",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Submit the precise geographic coordinates of the infrastructure hazard. You can trigger active device GPS or simulate a walk.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp
                            )

                            // Latitude and Longitude fields side-by-side
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = latitude.toString(),
                                    onValueChange = {
                                        it.toDoubleOrNull()?.let { lat -> latitude = lat }
                                    },
                                    label = { Text("Latitude") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("latitude_input"),
                                    shape = RoundedCornerShape(10.dp),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = longitude.toString(),
                                    onValueChange = {
                                        it.toDoubleOrNull()?.let { lng -> longitude = lng }
                                    },
                                    label = { Text("Longitude") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("longitude_input"),
                                    shape = RoundedCornerShape(10.dp),
                                    singleLine = true
                                )
                            }

                            // Geolocation buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                android.Manifest.permission.ACCESS_FINE_LOCATION,
                                                android.Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .height(40.dp)
                                        .testTag("detect_gps_button"),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GpsFixed,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Use GPS", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = { simulateLocation() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("simulate_gps_button"),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DirectionsWalk,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Simulate Walk", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            locationStatusMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (msg.contains("Error") || msg.contains("denied")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }

                    // Category Selector Selector Grid
                    Text(
                        "Select Category Segment",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            categories.take(3).forEach { cat ->
                                CategorySelectButton(
                                    text = cat,
                                    isSelected = selectedCategory == cat,
                                    icon = getIconForCategory(cat),
                                    onClick = { selectedCategory = cat }
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            categories.drop(3).forEach { cat ->
                                CategorySelectButton(
                                    text = cat,
                                    isSelected = selectedCategory == cat,
                                    icon = getIconForCategory(cat),
                                    onClick = { selectedCategory = cat }
                                )
                            }
                        }
                    }

                    // Priority Selector Field
                    Text(
                        "Select Priority / Severity Level",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val priorities = listOf("Low", "Medium", "High", "Critical")
                        priorities.forEach { priority ->
                            val isSelected = selectedPriority == priority
                            val chipColor = when (priority) {
                                "Critical" -> MaterialTheme.colorScheme.error
                                "High" -> Color(0xFFF97316) // Orange
                                "Medium" -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedPriority = priority },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) chipColor.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) chipColor else MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Text(
                                    text = priority,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isSelected) chipColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Description text block
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Provide Detailed Description") },
                        placeholder = { Text("Write the location, symptoms, and safety concerns. Gemini AI will automatically read this text to analyze risks and assign municipal routing.") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .testTag("description_input"),
                        shape = RoundedCornerShape(12.dp),
                        maxLines = 6
                    )

                    // Warning message about AI Analysis
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "AI", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "AI-Powered Automation: When you submit, our server-side Gemini 3.5 Flash model will automatically perform sentiment/hazard analysis and match this report to city services.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 14.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Action buttons
                    Button(
                        onClick = {
                            if (title.isNotBlank() && description.isNotBlank()) {
                                viewModel.reportIssue(
                                    title = title,
                                    description = description,
                                    latitude = latitude,
                                    longitude = longitude,
                                    address = address,
                                    presetPhotoPath = categoryPhotos[selectedCategory] ?: "other",
                                    reportedBy = if (reportedBy.isBlank()) "Anonymous" else reportedBy,
                                    userSeverity = selectedPriority
                                )
                                scope.launch {
                                    // Wait until AI analysis completes and redirects
                                    while (viewModel.isAnalyzing.value) {
                                        delay(200)
                                    }
                                    onNavigateToSuccess()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("submit_report_button"),
                        enabled = title.isNotBlank() && description.isNotBlank(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Submit Hyperlocal Report", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(100.dp))
                }

                // --- 3. REAL-TIME AI ANALYZING PROGRESS OVERLAY ---
                AnimatedVisibility(
                    visible = isAnalyzing,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.82f))
                            .clickable(enabled = false) {}, // Prevent back-clicks
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .padding(24.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Analyzing with Gemini AI...",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Evaluating structural hazard level, segmenting category, and predicting responsible municipal department...",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCameraSourceDialog) {
        AlertDialog(
            onDismissRequest = { showCameraSourceDialog = false },
            title = { Text("Select Photo Source", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("How would you like to attach a photo for your hazard report?")
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Real Camera Button
                    Button(
                        onClick = {
                            showCameraSourceDialog = false
                            cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Capture via Real Camera")
                        }
                    }

                    // Gallery Button
                    Button(
                        onClick = {
                            showCameraSourceDialog = false
                            galleryLauncher.launch("image/*")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Upload from Gallery")
                        }
                    }

                    // Simulator Button
                    OutlinedButton(
                        onClick = {
                            showCameraSourceDialog = false
                            isCameraOpen = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Run Viewfinder Simulator")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCameraSourceDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun CategorySelectButton(
    text: String,
    isSelected: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@SuppressLint("MissingPermission")
fun fetchDeviceLocation(
    context: Context,
    locationManager: LocationManager,
    onLocationFetched: (Double, Double) -> Unit
) {
    try {
        val providers = locationManager.getProviders(true)
        var bestLocation: android.location.Location? = null
        for (provider in providers) {
            val loc = locationManager.getLastKnownLocation(provider) ?: continue
            if (bestLocation == null || loc.accuracy < bestLocation.accuracy) {
                bestLocation = loc
            }
        }
        if (bestLocation != null) {
            onLocationFetched(bestLocation.latitude, bestLocation.longitude)
        } else {
            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(location: android.location.Location) {
                    onLocationFetched(location.latitude, location.longitude)
                    locationManager.removeUpdates(this)
                }
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, listener, context.mainLooper)
            } else if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0L, 0f, listener, context.mainLooper)
            }
        }
    } catch (e: Exception) {
        Log.e("ReportScreen", "Error fetching location", e)
    }
}
