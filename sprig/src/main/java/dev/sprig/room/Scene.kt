package dev.sprig.room

import androidx.xr.scenecore.Entity

/**
 * Takes an entity out of the scene. SceneCore frees it once nothing refers to it.
 *
 * When the activity closes, the scene and everything in it can be gone before the composition
 * cleans up. Touching such an entity throws, and then there is nothing left to take out.
 */
internal fun Entity.leaveScene() {
    try {
        parent = null
    } catch (_: IllegalStateException) {
        // Already gone.
    }
}
