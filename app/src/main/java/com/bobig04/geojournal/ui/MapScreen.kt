package com.bobig04.geojournal.ui

import android.content.Context
import android.location.Location
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Star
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
import coil.compose.AsyncImage
import com.bobig04.geojournal.data.Place
import com.bobig04.geojournal.viewmodel.PlaceViewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    viewModel: PlaceViewModel,
    onOpenDetail: (Int) -> Unit
) {
    val context = LocalContext.current
    val places by viewModel.allPlaces.collectAsState()

    var selectedPlace by remember { mutableStateOf<Place?>(null) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    var isInitialCentered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(
            context,
            context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE)
        )
        Configuration.getInstance().userAgentValue = context.packageName
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Карта (${places.size} места)") },
                actions = {
                    if (places.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                mapViewRef?.let { map ->
                                    val target = selectedPlace
                                    if (target != null) {
                                        map.controller.animateTo(GeoPoint(target.latitude, target.longitude))
                                        map.controller.setZoom(15.0)
                                    } else {
                                        focusOnPhotoConcentration(map, places, animate = true)
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Фокус върху концентрацията")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(8.5)
                        controller.setCenter(GeoPoint(42.8747, 25.3187))
                        mapViewRef = this
                    }
                },
                update = { mapView ->
                    mapViewRef = mapView
                    mapView.overlays.clear()

                    places.forEach { place ->
                        val marker = Marker(mapView).apply {
                            position = GeoPoint(place.latitude, place.longitude)
                            title = "${place.title} (${place.rating}★)"
                            snippet = place.category
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            setOnMarkerClickListener { m, _ ->
                                m.showInfoWindow()
                                selectedPlace = place
                                mapView.controller.animateTo(m.position)
                                true
                            }
                        }
                        mapView.overlays.add(marker)
                    }

                    // Първоначално фокусиране върху зоната с най-много снимки
                    if (places.isNotEmpty() && !isInitialCentered) {
                        isInitialCentered = true
                        mapView.post {
                            focusOnPhotoConcentration(mapView, places, animate = false)
                        }
                    }

                    mapView.invalidate()
                }
            )

            // Изскачаща визитка долу при избран маркер
            selectedPlace?.let { place ->
                val coverPhoto = place.getCoverPhoto()
                Card(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (coverPhoto.isNotEmpty()) {
                                AsyncImage(
                                    model = coverPhoto,
                                    contentDescription = place.title,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Surface(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Icon(
                                        Icons.Default.Place,
                                        contentDescription = null,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = place.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${place.category} • 📷 ${place.getPhotoList().size} снимки",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row {
                                    repeat(place.rating) {
                                        Icon(
                                            Icons.Default.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFFFB300),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(onClick = { selectedPlace = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Затвори")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = { onOpenDetail(place.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Виж детайли")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Намира зоната (клъстер в радиус от 50 км) с най-голяма концентрация на снимки
 * и фокусира картата точно върху нея.
 */
private fun focusOnPhotoConcentration(
    mapView: MapView,
    places: List<Place>,
    animate: Boolean,
    clusterRadiusMeters: Float = 50_000f
) {
    if (places.isEmpty()) return

    if (places.size == 1) {
        val single = GeoPoint(places.first().latitude, places.first().longitude)
        mapView.controller.setZoom(14.5)
        if (animate) mapView.controller.animateTo(single) else mapView.controller.setCenter(single)
        return
    }

    val results = FloatArray(1)
    var bestCluster: List<Place> = emptyList()
    var maxPhotosInCluster = -1

    // За всяко място проверяваме колко общо снимки има в радиус от 50 км около него
    for (centerCandidate in places) {
        val neighbors = places.filter { other ->
            Location.distanceBetween(
                centerCandidate.latitude, centerCandidate.longitude,
                other.latitude, other.longitude,
                results
            )
            results[0] <= clusterRadiusMeters
        }
        val photoWeight = neighbors.sumOf { it.getPhotoList().size.coerceAtLeast(1) }
        if (photoWeight > maxPhotosInCluster) {
            maxPhotosInCluster = photoWeight
            bestCluster = neighbors
        }
    }

    if (bestCluster.size == 1) {
        val point = GeoPoint(bestCluster.first().latitude, bestCluster.first().longitude)
        mapView.controller.setZoom(14.5)
        if (animate) mapView.controller.animateTo(point) else mapView.controller.setCenter(point)
    } else if (bestCluster.size > 1) {
        val geoPoints = bestCluster.map { GeoPoint(it.latitude, it.longitude) }
        val boundingBox = BoundingBox.fromGeoPoints(geoPoints)
        if (boundingBox.diagonalLengthInMeters < 300.0) {
            mapView.controller.setZoom(15.5)
            if (animate) mapView.controller.animateTo(boundingBox.centerWithDateLine)
            else mapView.controller.setCenter(boundingBox.centerWithDateLine)
        } else {
            mapView.zoomToBoundingBox(boundingBox, animate, 120)
        }
    }
}