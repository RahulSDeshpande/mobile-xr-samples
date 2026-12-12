package dev.sprig.room

import androidx.xr.arcore.Anchor
import androidx.xr.arcore.AnchorCreateSuccess
import androidx.xr.arcore.AnchorResult
import androidx.xr.arcore.Plane
import androidx.xr.arcore.PlaneLabel
import androidx.xr.arcore.PlaneType
import androidx.xr.arcore.TrackingState
import androidx.xr.runtime.AnchorPersistenceMode
import androidx.xr.runtime.Config
import androidx.xr.runtime.PlaneTrackingMode
import androidx.xr.runtime.Session
import androidx.xr.runtime.SessionConfigureSuccess
import androidx.xr.runtime.math.Pose
import androidx.xr.runtime.math.Vector3
import dev.sprig.garden.Surface
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

/** The real room: the furniture found in it, and the spots on that furniture the app remembers. */
class Room private constructor(private val session: Session) {
    private val planes = Plane.subscribe(session)

    /**
     * Anchors in use, by the name the system gave them. They stay here until the plant is gone,
     * because an anchor that was let go can't be loaded again until the app restarts.
     */
    private val anchors = mutableMapOf<UUID, Anchor>()

    /** The tables, or the floor, found so far. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun surfaces(kind: Surface): Flow<List<Plane>> {
        val label = when (kind) {
            Surface.Table -> PlaneLabel.TABLE
            Surface.Floor -> PlaneLabel.FLOOR
        }
        return planes
            .flatMapLatest { found ->
                // Each plane reports its own changes, so watch them all.
                if (found.isEmpty()) flowOf(emptyList()) else combine(found.map { it.state }) { it.toList() }
            }
            .map { states ->
                states
                    .filter { it.label == label && it.trackingState == TrackingState.TRACKING }
                    // Two patches of one table merge as more of it is seen. Keep the merged one.
                    .filter { it.subsumedBy == null }
                    .map { it.owner }
                    .filter { it.type == PlaneType.HORIZONTAL_UPWARD_FACING }
            }
            .distinctUntilChanged()
    }

    // The calls below catch every RuntimeException. The runtime on the device also throws ones that
    // the documentation doesn't mention, and no plant is worth a crash.

    /**
     * Asks the system to remember a spot on [plane], even after the app closes.
     *
     * @param offset from the plane's centre, in metres.
     * @return the spot's name, or null if the system can't remember it now.
     */
    suspend fun remember(plane: Plane, offset: Vector3): UUID? {
        val anchor = orNull { plane.createAnchor(Pose(offset)).anchorOrNull() } ?: return null
        var spot: UUID? = null
        try {
            spot = withTimeoutOrNull(5.seconds) { anchor.persist() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: RuntimeException) {
            // Reported below, by returning null.
        } finally {
            if (spot != null) anchors[spot] = anchor else anchor.detach()
        }
        return spot
    }

    /** Returns null if the system no longer knows the spot. */
    fun find(spot: UUID): Anchor? = anchors[spot]
        ?: orNull { Anchor.load(session, spot).anchorOrNull() }?.also { anchors[spot] = it }

    fun forget(spot: UUID) {
        anchors.remove(spot)?.detach()
        orNull { Anchor.unpersist(session, spot) }
    }

    private fun <T> orNull(call: () -> T?): T? = try {
        call()
    } catch (_: RuntimeException) {
        null
    }

    private fun AnchorResult.anchorOrNull() = (this as? AnchorCreateSuccess)?.anchor

    companion object {
        /**
         * Starts looking for furniture. Needs the SCENE_UNDERSTANDING_COARSE permission.
         *
         * @return null if this device can't sense the room.
         */
        fun open(session: Session): Room? {
            val config = Config.Builder(session.config)
                .setPlaneTracking(PlaneTrackingMode.HORIZONTAL_AND_VERTICAL)
                .setAnchorPersistence(AnchorPersistenceMode.LOCAL)
                .build()
            return try {
                if (session.configure(config) is SessionConfigureSuccess) Room(session) else null
            } catch (_: UnsupportedOperationException) {
                null
            }
        }
    }
}
