package com.bobig04.geojournal.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
    placeId: Int = 0,               // 0 = Нов запис, > 0 = Редактиране на запис
    onNavigateBack: () -> Unit      // Връщане назад към списъка
) {
    val context = LocalContext.current

    // Ако редактираме (placeId != 0), четем записа от базата
    val existingPlace by if (placeId != 0) {
        viewModel.getPlaceById(placeId).collectAsState(initial = null)
    } else {
        remember { mutableStateOf(null) }
    }

    // Състояния за полетата от формата
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(PlaceCategories.ALL.first()) }
    var rating by remember { mutableIntStateOf(5) }
    var photoUri by remember { mutableStateOf("") }
    var latitude by remember { mutableDoubleStateOf(0.0) }
    var longitude by remember { mutableDoubleStateOf(0.0) }
    var createdAt by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Пази временния път за снимката, докато камерата снима
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var isLoaded by remember { mutableStateOf(false) }

    // Попълваме полетата, ако сме в режим на редакция
    LaunchedEffect(existingPlace) {
        existingPlace?.let { place ->
            if (!isLoaded) {
                title = place.title
                note = place.note
                category = place.category
                rating = place.rating
                photoUri = place.photoUri
                latitude = place.latitude
                longitude = place.longitude
                createdAt = place.createdAt
                isLoaded = true
            }
        }
    }

    // 1. Договор (Contract) за заявяване на разрешения по време на изпълнение
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val locationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (locationGranted && placeId == 0) {
            AppUtils.fetchCurrentLocation(context) { lat, lon ->
                latitude = lat
                longitude = lon
            }
        }
    }

    // 2. Договор (Contract) за правене на снимка с камерата
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempCameraUri != null) {
            photoUri = tempCameraUri.toString()
        }
    }

    // 3. Договор (Contract) за избиране на снимка от галерията
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            photoUri = AppUtils.copyUriToInternalStorage(context, it)
        }
    }

    // Автоматично взимане на GPS координати при отваряне на формата за НОВ запис
    LaunchedEffect(Unit) {
        if (placeId == 0) {
            val hasLocationPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            if (hasLocationPermission) {
                AppUtils.fetchCurrentLocation(context) { lat, lon ->
                    latitude = lat
                    longitude = lon
                }
            } else {
                // Ако нямаме разрешение, питаме потребителя за локация и камера
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.CAMERA
                    )
                )
            }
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
            // Заглавие
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Заглавие *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            // Бележка
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Бележка") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            // Избор на категория (планина, град, ресторант, плаж, друго)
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

            // Оценка от 1 до 5 звезди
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

            // Бутони за Снимка (Камера или Галерия)
            Text("Снимка:", fontWeight = FontWeight.SemiBold)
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
                    Text("Галерия")
                }
            }

            // Визуализация на снимката чрез Coil
            if (photoUri.isNotEmpty()) {
                AsyncImage(
                    model = photoUri,
                    contentDescription = "Избрана снимка",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            // Карта с автоматично взетите GPS координати
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("GPS Координати:", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (latitude == 0.0 && longitude == 0.0)
                                "Определяне на локация..."
                            else
                                String.format(Locale.US, "Lat: %.5f, Lon: %.5f", latitude, longitude),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    // Бутон за ръчно опресняване на GPS-а
                    IconButton(onClick = {
                        val hasLocation = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasLocation) {
                            AppUtils.fetchCurrentLocation(context) { lat, lon ->
                                latitude = lat
                                longitude = lon
                            }
                        } else {
                            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                        }
                    }) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Обнови GPS")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Бутон за запис в Room базата данни
            Button(
                onClick = {
                    viewModel.savePlace(
                        id = placeId,
                        title = title.trim(),
                        note = note.trim(),
                        category = category,
                        rating = rating,
                        photoUri = photoUri,
                        latitude = latitude,
                        longitude = longitude,
                        createdAt = createdAt
                    )
                    onNavigateBack()
                },
                enabled = title.isNotBlank(), // Активен само ако има въведено заглавие
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Запази")
            }
        }
    }
}