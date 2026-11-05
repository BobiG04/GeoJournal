package com.bobig04.geojournal.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.bobig04.geojournal.data.PlaceCategories
import com.bobig04.geojournal.utils.AppUtils
import com.bobig04.geojournal.viewmodel.PlaceViewModel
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
    var latitude by remember { mutableDoubleStateOf(0.0) }
    var longitude by remember { mutableDoubleStateOf(0.0) }
    var locationSource by remember { mutableStateOf("Текущ GPS") }
    var createdAt by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isLoaded by remember { mutableStateOf(false) }

    // Проверяваме в реално време дали координатите съвпадат с вече съществуващ запис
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
        if (locationGranted && placeId == 0 && locationSource != "От снимката (EXIF)") {
            AppUtils.fetchCurrentLocation(context) { lat, lon ->
                latitude = lat
                longitude = lon
                locationSource = "Текущ GPS"
            }
        }
    }

    // Камера: добавя новата снимка към списъка със снимки на записа
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = tempCameraUri
        if (success && uri != null) {
            photoUris = photoUris + uri.toString()
            // Ако снимката от камерата има EXIF координати, проверяваме ги
            AppUtils.extractLocationFromPhoto(context, uri)?.let { (exifLat, exifLon) ->
                latitude = exifLat
                longitude = exifLon
                locationSource = "От снимката (EXIF)"
            }
        }
    }

    // Галерия: избор на МНОЖЕСТВО снимки и проверка на EXIF локацията им
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            var targetLat = latitude
            var targetLon = longitude
            var hasReferenceExif = (locationSource == "От снимката (EXIF)")
            val acceptedPhotos = mutableListOf<String>()
            var skippedCount = 0

            uris.forEach { uri ->
                val exifLoc = AppUtils.extractLocationFromPhoto(context, uri)
                if (exifLoc != null) {
                    val (photoLat, photoLon) = exifLoc
                    if (!hasReferenceExif) {
                        // Първата снимка с EXIF задава реалната локация на заснемане
                        targetLat = photoLat
                        targetLon = photoLon
                        hasReferenceExif = true
                        locationSource = "От снимката (EXIF)"
                        acceptedPhotos.add(AppUtils.copyUriToInternalStorage(context, uri))
                    } else {
                        // Проверяваме дали следващите снимки съвпадат по локация с първата
                        if (AppUtils.areLocationsClose(targetLat, targetLon, photoLat, photoLon)) {
                            acceptedPhotos.add(AppUtils.copyUriToInternalStorage(context, uri))
                        } else {
                            skippedCount++
                        }
                    }
                } else {
                    // Снимка без EXIF метаданни се добавя към текущия запис
                    acceptedPhotos.add(AppUtils.copyUriToInternalStorage(context, uri))
                }
            }

            latitude = targetLat
            longitude = targetLon
            photoUris = (photoUris + acceptedPhotos).distinct()

            if (skippedCount > 0) {
                Toast.makeText(
                    context,
                    "Пропуснати са $skippedCount снимки, заснети на друга локация.",
                    Toast.LENGTH_LONG
                ).show()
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
                    if (locationSource != "От снимката (EXIF)") {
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
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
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
            // Информационен банер, ако е открит запис със съвпадаща локация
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
                            Icons.Default.MergeType,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Открито е съвпадение по локация със запис „${matchedPlace.title}“. При запазване снимките ще се добавят към него!",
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
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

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

            // Секция за множество снимки
            Text("Снимки (${photoUris.size}):", fontWeight = FontWeight.SemiBold)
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
                    onClick = { galleryLauncher.launch("image/*") },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Галерия (Множество)")
                }
            }

            // Хоризонтална галерия с всички добавени снимки и бутон за премахване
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

            // Карта с GPS координати и техния източник (EXIF от снимката или Текущ GPS)
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GPS Координати ($locationSource):", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (latitude == 0.0 && longitude == 0.0)
                                "Определяне на локация..."
                            else
                                String.format(Locale.US, "Lat: %.5f, Lon: %.5f", latitude, longitude),
                            style = MaterialTheme.typography.bodyMedium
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
                        Icon(Icons.Default.MyLocation, contentDescription = "Обнови от текущ GPS")
                    }
                }
            }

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