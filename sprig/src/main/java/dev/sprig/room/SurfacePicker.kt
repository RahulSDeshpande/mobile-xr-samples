package dev.sprig.room

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.xr.arcore.Plane
import androidx.xr.runtime.Session
import androidx.xr.runtime.math.FloatSize2d
import androidx.xr.runtime.math.IntSize2d
import androidx.xr.runtime.math.Pose
import androidx.xr.runtime.math.Quaternion
import androidx.xr.runtime.math.Vector2
import androidx.xr.runtime.math.Vector3
import androidx.xr.scenecore.PanelEntity
import androidx.xr.scenecore.scene
import kotlin.math.roundToInt

/** Resolution of the longer side, whether it is a side table or a hall. */
private const val LONG_SIDE_PIXELS = 2048

/** Keeps the grid clear of the real surface, which would otherwise swallow parts of it. */
private const val LIFT_METRES = 0.005f

/**
 * Lights up a real surface and reports where the user pinches it.
 *
 * It is a see-through panel lying on the surface, so the system's own pointer works on it like on
 * any other panel.
 *
 * @param onPick gets the spot as an offset from the plane's centre, in metres.
 */
@Composable
fun SurfacePicker(session: Session, plane: Plane, description: String, onPick: (Vector3) -> Unit) {
    val context = LocalContext.current
    val state by plane.state.collectAsStateWithLifecycle()
    val currentOnPick by rememberUpdatedState(onPick)

    val view = remember(plane) { GridView(context) { currentOnPick(it) } }
    val panel = remember(plane) {
        PanelEntity.create(session, view, pixelsFor(state.extents), "surface").apply {
            // Rounded by default, which would cut off the corners of the room.
            cornerRadius = 0f
        }
    }

    LaunchedEffect(view, state.vertices) { view.outline = Outline.of(state.vertices) }
    LaunchedEffect(panel, state.extents) {
        view.surface = state.extents
        panel.sizeInPixels = pixelsFor(state.extents)
        // A panel's pixels have a fixed size in the room. Stretch them to cover the surface.
        panel.setScale(state.extents.width / panel.size.width)
    }
    LaunchedEffect(panel, state.centerPose) {
        // Planes are in the headset's tracking space; entities are in the app's own space.
        val scene = session.scene
        val center = scene.perceptionSpace.transformPoseTo(state.centerPose, scene.activitySpace)
        panel.setPose(center.compose(LYING_FLAT))
    }
    LaunchedEffect(panel, description) { panel.contentDescription = description }

    DisposableEffect(panel) {
        panel.parent = session.scene.activitySpace
        onDispose { panel.parent = null }
    }
}

/** A panel faces +Z and a plane faces +Y. This turns the panel's face up. */
private val LYING_FLAT =
    Pose(Vector3(0f, LIFT_METRES, 0f), Quaternion.fromAxisAngle(Vector3.Right, -90f))

private fun pixelsFor(extents: FloatSize2d): IntSize2d {
    val perMetre = LONG_SIDE_PIXELS / maxOf(extents.width, extents.height)
    return IntSize2d(
        (extents.width * perMetre).roundToInt().coerceAtLeast(1),
        (extents.height * perMetre).roundToInt().coerceAtLeast(1),
    )
}

/** A grid of dots across the surface, and a ring under the pointer. */
@SuppressLint("ViewConstructor")
private class GridView(context: Context, private val onPick: (Vector3) -> Unit) : View(context) {
    var surface = FloatSize2d(1f, 1f)
        set(value) {
            field = value
            layOutGrid()
        }

    /** The panel is a rectangle, but the surface on it may be round. */
    var outline = Outline.Empty
        set(value) {
            field = value
            layOutGrid()
        }

    /** In metres from the centre, or null when the user isn't pointing at the surface. */
    private var pointer: Vector2? = null
        set(value) {
            field = value
            invalidate()
        }

    private val edge = Path()
    private var dots = emptyList<Vector2>()
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x4D4FBF74 }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCF2FFF0.toInt() }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF2FFF0.toInt()
        style = Paint.Style.STROKE
    }

    private fun layOutGrid() {
        edge.rewind()
        outline.corners.forEachIndexed { i, corner ->
            if (i == 0) edge.moveTo(corner.x, corner.y) else edge.lineTo(corner.x, corner.y)
        }
        edge.close()

        val spacing = if (maxOf(surface.width, surface.height) > 3f) 0.25f else 0.1f
        val columns = (surface.width / 2 / spacing).toInt()
        val rows = (surface.height / 2 / spacing).toInt()
        dots = (-columns..columns)
            .flatMap { column -> (-rows..rows).map { row -> Vector2(column * spacing, row * spacing) } }
            .filter { it in outline }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        // From here on, draw in metres around the centre.
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(width / surface.width, height / surface.height)
        val pixel = surface.width / width

        canvas.drawPath(edge, glow)
        line.strokeWidth = maxOf(0.006f, 1.5f * pixel)
        canvas.drawPath(edge, line)

        dots.forEach { canvas.drawCircle(it.x, it.y, maxOf(0.004f, pixel), dot) }
        pointer?.let { canvas.drawCircle(it.x, it.y, 0.08f, line) }
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        pointer = if (event.actionMasked == MotionEvent.ACTION_HOVER_EXIT) null else event.onSurface()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        pointer = event.onSurface()
        if (event.actionMasked == MotionEvent.ACTION_UP && pointer != null) performClick()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        // Without a pointer, such as from an accessibility service, use the middle.
        val at = pointer ?: Vector2.Zero
        onPick(Vector3(at.x, 0f, at.y))
        return true
    }

    private fun MotionEvent.onSurface(): Vector2? =
        Vector2((x / width - 0.5f) * surface.width, (y / height - 0.5f) * surface.height)
            .takeIf { it in outline }
}
