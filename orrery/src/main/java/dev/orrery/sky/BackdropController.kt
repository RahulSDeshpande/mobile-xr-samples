package dev.orrery.sky

import androidx.core.net.toUri
import androidx.xr.runtime.Session
import androidx.xr.scenecore.GltfModel
import androidx.xr.scenecore.SpatialEnvironment.SpatialEnvironmentPreference
import androidx.xr.scenecore.scene
import dev.orrery.Backdrop

/** Applies a [Backdrop] to the XR scene, loading the starfield the first time it is needed. */
class BackdropController(private val session: Session) {
    private var starfield: SpatialEnvironmentPreference? = null

    suspend fun apply(backdrop: Backdrop) {
        val environment = session.scene.spatialEnvironment
        when (backdrop) {
            Backdrop.Room -> environment.preferredPassthroughOpacity = 1f

            Backdrop.Stars -> {
                val preference = starfield ?: loadStarfield().also { starfield = it }
                environment.preferredSpatialEnvironment = preference
                environment.preferredPassthroughOpacity = 0f
            }

            Backdrop.System -> {
                environment.preferredSpatialEnvironment = null
                environment.preferredPassthroughOpacity = 0f
            }
        }
    }

    private suspend fun loadStarfield() = SpatialEnvironmentPreference(
        imageBasedLightingAsset = null,
        geometry = GltfModel.create(session, "environments/starfield.glb".toUri()),
    )
}
