package dev.orrery.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.xr.compose.platform.LocalSession
import androidx.xr.compose.platform.LocalSpatialCapabilities
import androidx.xr.compose.platform.LocalSpatialConfiguration
import androidx.xr.scenecore.scene
import dev.orrery.OrreryViewModel
import dev.orrery.ui.theme.OrreryTheme

/**
 * Spatial panels in Full Space; an ordinary adaptive layout everywhere else, which covers Home
 * Space, phones and tablets.
 */
@Composable
fun OrreryApp(viewModel: OrreryViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val session = LocalSession.current

    val hasFullSpace = LocalSpatialConfiguration.current.hasXrSpatialFeature
    val isInFullSpace = LocalSpatialCapabilities.current.isSpatialUiEnabled

    OrreryTheme(accent = Color(state.planet.accent)) {
        // Stays composed in Home Space, where the system hides it. Rebuilding it on every switch
        // leaks: in Compose for XR 1.0.0-rc01 a panel that hosts an Orbiter is never released.
        // It also means panels are still where the user left them on the way back.
        if (session != null && hasFullSpace) {
            SpatialOrrery(
                session = session,
                state = if (isInFullSpace) state else state.copy(isSpinning = false),
                viewModel = viewModel,
                onExitFullSpace = { session.scene.requestHomeSpace() },
            )
        }
        if (!isInFullSpace) {
            FlatOrrery(
                planet = state.planet,
                onSelectPlanet = viewModel::selectPlanet,
                onEnterFullSpace = if (session != null && hasFullSpace) {
                    { session.scene.requestFullSpace() }
                } else {
                    null
                },
            )
        }
    }
}
