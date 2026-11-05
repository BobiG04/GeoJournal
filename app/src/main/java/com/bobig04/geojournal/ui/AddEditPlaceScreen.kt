package com.bobig04.geojournal.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.content.Context
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MergeType
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.bobig04.geojournal.data.PlaceCategories
import com.bobig04.geojournal.utils.AppUtils
import com.bobig04.geojournal.viewmodel.PlaceViewModel
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditPlaceScreen(
    viewModel: PlaceViewModel,
    placeId: Int = 0,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val allPlaces by viewModel.allPlaces.collectAsState()

    val existingPlace by if (placeId != 0) {
        viewModel.getPlaceById(placeId).collectAsState(initial = null)
    } else {
        remember { mutableStateOf(null) }
    }

    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(PlaceCategories.ALL.first()) }
    var rating by remember { mutableIntStateOf(5) }
    var photoUris by remember { mutableStateOf<List<String>>(emptyList()) }
    var latitude by remember { mutableDoubleStateOf(42.8747) }
    var longitude by remember { mutableDoubleStateOf(25.3187) }
    var locationSource by remember { mutableStateOf("Текущ GPS") }
    var createdAt by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Списък с автоматични предложения за заглавие според локацията
    var suggestedTitles by remember { mutableStateOf<List<String>>(emptyList()) }

    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(
            context,
            context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE)
        )
        Configuration.getInstance().userAgentValue = context.packageName
    }

    // При всяка промяна на координатите генерираме нови предложения за заглавие
    LaunchedEffect(latitude, longitude) {
        suggestedTitles = AppUtils.getLocationTitleSuggestions(context, latitude, longitude)
    }

    val matchedPlace = remember(latitude, longitude, allPlaces, placeId) {
        if (placeId == 0) viewModel.findMatchingPlace(latitude, longitude, placeId) else null
    }

    LaunchedEffect(existingPlace) {
        existingPlace?.let { place ->
            if (!isLoaded) {
                title = place.title
                note = place.note
                category = place.category
                rating = place.rating
                photoUris = place.getPhotoList()
                latitude = place.latitude
                longitude = place.longitude
                createdAt = place.createdAt
                locationSource = "Записана локация"
                isLoaded = true
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val locationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (locationGranted && placeId == 0 && locationSource == "Текущ GPS") {
            AppUtils.fetchCurrentLocation(context) { lat, lon ->
                latitude = lat
                longitude = lon
            }
        }
    }

    // 1. КАМЕРА: Използва текущата GPS локация в момента на снимане
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = tempCameraUri
        if (success && uri != null) {
            photoUris = photoUris + uri.toString()

            val hasLocationPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            if (hasLocationPermission) {
                AppUtils.fetchCurrentLocation(context) { lat, lon ->
                    latitude = lat
                    longitude = lon
                    locationSource = "Текущ GPS (при заснемане)"
                }
            }
        }
    }

    // 2. ГАЛЕРИЯ: Чиста нова сесия без маркирани предишни снимки
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val selectedUris = mutableListOf<Uri>()

            // Събираме избраните снимки (множество или единична)
            val clipData = data?.clipData
            if (clipData != null) {
                for (i in 0 until clipData.itemCount) {
                    clipData.getItemAt(i).uri?.let { selectedUris.add(it) }
                }
            } else {
                data?.data?.let { selectedUris.add(it) }
            }

            if (selectedUris.isNotEmpty()) {
                var targetLat = latitude
                var targetLon = longitude
                var hasReferenceExif = (locationSource == "От снимката (EXIF)")
                val acceptedPhotos = mutableListOf<String>()
                var skippedCount = 0

                selectedUris.forEach { uri ->
                    val exifLoc = AppUtils.extractLocationFromPhoto(context, uri)
                    if (exifLoc != null) {
                        val (photoLat, photoLon) = exifLoc
                        if (!hasReferenceExif) {
                            targetLat = photoLat
                            targetLon = photoLon
                            hasReferenceExif = true
                            locationSource = "От снимката (EXIF)"
                            acceptedPhotos.add(AppUtils.copyUriToInternalStorage(context, uri))
                        } else {
                            if (AppUtils.areLocationsClose(targetLat, targetLon, photoLat, photoLon)) {
                                acceptedPhotos.add(AppUtils.copyUriToInternalStorage(context, uri))
                            } else {
                                skippedCount++
                            }
                        }
                    } else {
                        acceptedPhotos.add(AppUtils.copyUriToInternalStorage(context, uri))
                    }
                }

                latitude = targetLat
                longitude = targetLon
                photoUris = photoUris + acceptedPhotos

                if (skippedCount > 0) {
                    Toast.makeText(
                        context,
                        "Пропуснати са $skippedCount снимки от друга локация.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (placeId == 0) {
            val permissionsToRequest = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.CAMERA
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                permissionsToRequest.add(Manifest.permission.ACCESS_MEDIA_LOCATION)
            }

            val hasLocationPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            if (hasLocationPermission) {
                AppUtils.fetchCurrentLocation(context) { lat, lon ->
                    if (locationSource == "Текущ GPS") {
                        latitude = lat
                        longitude = lon
                    }
                }
            }
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (placeId == 0) "Добавяне на място" else "Редактиране на място") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (matchedPlace != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.MergeType,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Съвпадение по локация със запис „${matchedPlace.title}“. При запазване снимките ще се добавят към него!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = {
                    Text(if (matchedPlace != null) "Заглавие (ще се ползва „${matchedPlace.title}“)" else "Заглавие *")
                },
                trailingIcon = {
                    if (title.isNotEmpty()) {
                        IconButton(onClick = { title = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Изчисти")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            // ПРЕДЛОЖЕНИЯ ЗА ЗАГЛАВИЕ СПОРЕД ЛОКАЦИЯТА
            if (suggestedTitles.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "💡 Предложения за заглавие според локацията:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        suggestedTitles.forEach { suggestion ->
                            SuggestionChip(
                                onClick = { title = suggestion },
                                label = { Text(suggestion) },
                                icon = {
                                    Icon(
                                        Icons.Default.Place,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Бележка") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            Text("Категория:", fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlaceCategories.ALL.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Text("Оценка ($rating от 5):", fontWeight = FontWeight.SemiBold)
            Row {
                (1..5).forEach { star ->
                    IconButton(onClick = { rating = star }) {
                        Icon(
                            imageVector = if (star <= rating) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "$star звезди",
                            tint = Color(0xFFFFB300),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Снимки (${photoUris.size}):", fontWeight = FontWeight.SemiBold)
                if (photoUris.isNotEmpty()) {
                    TextButton(onClick = { photoUris = emptyList() }) {
                        Text("Изчисти всички")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        val hasCameraPermission = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED

                        if (hasCameraPermission) {
                            val uri = AppUtils.createCameraImageUri(context)
                            tempCameraUri = uri
                            cameraLauncher.launch(uri)
                        } else {
                            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Камера")
                }

                OutlinedButton(
                    onClick = {
                        // Стартира чист прозорец за избор на изображения без кеширани маркировки
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            type = "image/*"
                            addCategory(Intent.CATEGORY_OPENABLE)
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                        }
                        galleryLauncher.launch(intent)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Галерия")
                }
            }

            if (photoUris.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(photoUris) { uriString ->
                        Box(
                            modifier = Modifier
                                .size(140.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            AsyncImage(
                                model = uriString,
                                contentDescription = "Снимка",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            IconButton(
                                onClick = { photoUris = photoUris - uriString },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(28.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Премахни",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GPS Локация ($locationSource):", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = String.format(Locale.US, "Lat: %.5f, Lon: %.5f", latitude, longitude),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Докоснете картата или преместете кабърчето за корекция",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        val hasLocation = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasLocation) {
                            AppUtils.fetchCurrentLocation(context) { lat, lon ->
                                latitude = lat
                                longitude = lon
                                locationSource = "Текущ GPS"
                            }
                        } else {
                            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                        }
                    }) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Моята локация")
                    }
                }
            }

            InteractiveLocationPickerMap(
                latitude = latitude,
                longitude = longitude,
                onLocationSelected = { newLat, newLon ->
                    latitude = newLat
                    longitude = newLon
                    locationSource = "Ръчно избрана от картата"
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    viewModel.savePlace(
                        id = placeId,
                        title = title.trim().ifBlank { matchedPlace?.title ?: "Без заглавие" },
                        note = note.trim(),
                        category = category,
                        rating = rating,
                        photoUris = photoUris,
                        latitude = latitude,
                        longitude = longitude,
                        createdAt = createdAt
                    )
                    onNavigateBack()
                },
                enabled = title.isNotBlank() || matchedPlace != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (matchedPlace != null) "Обедини със „${matchedPlace.title}“" else "Запази")
            }
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun InteractiveLocationPickerMap(
    latitude: Double,
    longitude: Double,
    onLocationSelected: (Double, Double) -> Unit
) {
    val currentOnLocationSelected by rememberUpdatedState(onLocationSelected)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(12.dp))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(16.0)
                    controller.setCenter(GeoPoint(latitude, longitude))

                    setOnTouchListener { v, event ->
                        when (event.action) {
                            MotionEvent.ACTION_DOWN -> v.parent.requestDisallowInterceptTouchEvent(true)
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.parent.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    }
                }
            },
            update = { mapView ->
                val targetPoint = GeoPoint(latitude, longitude)
                mapView.overlays.clear()

                val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                        p?.let { currentOnLocationSelected(it.latitude, it.longitude) }
                        return true
                    }

                    override fun longPressHelper(p: GeoPoint?): Boolean {
                        p?.let { currentOnLocationSelected(it.latitude, it.longitude) }
                        return true
                    }
                })
                mapView.overlays.add(eventsOverlay)

                val pinMarker = Marker(mapView).apply {
                    position = targetPoint
                    title = "Избрана локация"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    isDraggable = true
                    setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
                        override fun onMarkerDrag(marker: Marker?) {}
                        override fun onMarkerDragStart(marker: Marker?) {}
                        override fun onMarkerDragEnd(marker: Marker?) {
                            marker?.position?.let { newPos ->
                                currentOnLocationSelected(newPos.latitude, newPos.longitude)
                            }
                        }
                    })
                }
                mapView.overlays.add(pinMarker)

                mapView.controller.animateTo(targetPoint)
                mapView.invalidate()
            }
        )
    }
}