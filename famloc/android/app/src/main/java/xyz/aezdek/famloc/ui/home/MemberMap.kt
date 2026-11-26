package xyz.aezdek.famloc.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import xyz.aezdek.famloc.ui.ago

@Composable
fun MemberMap(members: List<Member>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val map = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            controller.setZoom(3.0)
        }
    }
    DisposableEffect(map) {
        map.onResume()
        onDispose {
            map.onPause()
            map.onDetach()
        }
    }
    AndroidView(factory = { map }, modifier = modifier, update = { view ->
        view.overlays.clear()
        val located = members.mapNotNull { m -> m.fix?.let { m to GeoPoint(it.lat, it.lon) } }
        located.forEach { (m, point) ->
            view.overlays += Marker(view).apply {
                position = point
                title = m.name
                snippet = ago(m.fix!!.ts)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
        }
        val points = located.map { it.second }
        view.post {
            when (points.size) {
                0 -> Unit
                1 -> {
                    view.controller.setZoom(16.0)
                    view.controller.setCenter(points[0])
                }
                else -> view.zoomToBoundingBox(BoundingBox.fromGeoPoints(points).increaseByScale(1.3f), true, 64)
            }
        }
        view.invalidate()
    })
}
