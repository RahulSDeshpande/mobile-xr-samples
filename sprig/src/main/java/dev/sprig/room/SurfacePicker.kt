package dev.sprig.room

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.compose.LocalSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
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
    val state by plane.state.collectAsStateWithLifecycle()
    val panel = rememberPanel(session, state.extents) {
        SurfaceGrid(
            size = state.extents,
            outline = remember(state.vertices) { Outline.of(state.vertices) },
            description = description,
            onPick = { onPick(Vector3(it.x, 0f, it.y)) },
        )
    }

    LaunchedEffect(panel, state.extents) {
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
}

/**
 * A panel that Compose for XR doesn't lay out, because the room decides where it goes. It leaves the
 * scene together with this composable.
 */
@Composable
private fun rememberPanel(
    session: Session,
    size: FloatSize2d,
    content: @Composable () -> Unit,
): PanelEntity {
    val context = LocalContext.current
    val composition = rememberCompositionContext()
    val lifecycleOwner = LocalLifecycleOwner.current
    val savedStateOwner = LocalSavedStateRegistryOwner.current
    val currentContent by rememberUpdatedState(content)

    val view = remember {
        ComposeView(context).apply {
            setParentCompositionContext(composition)
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(savedStateOwner)
            setContent { currentContent() }
        }
    }
    val panel = remember {
        PanelEntity.create(session, view, pixelsFor(size), "surface").apply {
            // Rounded by default, which would cut off the corners of the room.
            cornerRadius = 0f
        }
    }
    DisposableEffect(panel) {
        panel.parent = session.scene.activitySpace
        onDispose {
            panel.leaveScene()
            view.disposeComposition()
        }
    }
    return panel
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

/**
 * A grid of dots across the surface, and a ring under the pointer.
 *
 * @param size of the rectangle around the surface, in metres. The surface itself may be round.
 */
@Composable
private fun SurfaceGrid(
    size: FloatSize2d,
    outline: Outline,
    description: String,
    onPick: (Vector2) -> Unit,
) {
    // In metres from the centre, or null when the user isn't pointing at the surface.
    var pointer by remember { mutableStateOf<Vector2?>(null) }
    val currentOnPick by rememberUpdatedState(onPick)
    val edge = remember(outline) { outline.toPath() }
    val dots = remember(size, outline) { dotsOn(size, outline) }

    Canvas(
        Modifier
            .fillMaxSize()
            .semantics {
                contentDescription = description
                // Accessibility services have no position to offer, so use the middle.
                onClick { onPick(Vector2.Zero); true }
            }
            .pointerInput(size, outline) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val at = event.changes.first().position.onSurface(this.size, size)
                        pointer = at.takeIf { event.type != PointerEventType.Exit && it in outline }
                        if (event.type == PointerEventType.Release) pointer?.let { currentOnPick(it) }
                    }
                }
            },
    ) {
        val metre = this.size.width / size.width
        // Draw in metres around the centre.
        withTransform({
            translate(center.x, center.y)
            scale(metre, metre, pivot = Offset.Zero)
        }) {
            val line = Stroke(width = maxOf(0.006f, 1.5f / metre))
            drawPath(edge, Glow)
            drawPath(edge, Chalk, style = line)
            dots.forEach { drawCircle(Chalk, radius = maxOf(0.004f, 1f / metre), center = it, alpha = 0.8f) }
            pointer?.let { drawCircle(Chalk, radius = 0.08f, center = Offset(it.x, it.y), style = line) }
        }
    }
}

private val Glow = Color(0x4D4FBF74)
private val Chalk = Color(0xFFF2FFF0)

private fun Offset.onSurface(panel: IntSize, surface: FloatSize2d) =
    Vector2((x / panel.width - 0.5f) * surface.width, (y / panel.height - 0.5f) * surface.height)

private fun Outline.toPath() = Path().apply {
    corners.forEachIndexed { i, corner ->
        if (i == 0) moveTo(corner.x, corner.y) else lineTo(corner.x, corner.y)
    }
    close()
}

private fun dotsOn(size: FloatSize2d, outline: Outline): List<Offset> {
    val spacing = if (maxOf(size.width, size.height) > 3f) 0.25f else 0.1f
    val columns = (size.width / 2 / spacing).toInt()
    val rows = (size.height / 2 / spacing).toInt()
    return (-columns..columns)
        .flatMap { column -> (-rows..rows).map { row -> Offset(column * spacing, row * spacing) } }
        .filter { Vector2(it.x, it.y) in outline }
}
