package dev.sprig.room

import androidx.xr.runtime.math.Vector2

/** The edge of a surface: corners in order, in metres from the surface's centre. */
class Outline private constructor(val corners: List<Vector2>) {

    operator fun contains(point: Vector2): Boolean {
        // Walk from the point in one direction. Crossing the edge an odd number of times means the
        // walk started inside.
        val crossings = corners.edges().count { (from, to) ->
            (from.y > point.y) != (to.y > point.y) &&
                point.x < (to.x - from.x) * (point.y - from.y) / (to.y - from.y) + from.x
        }
        return crossings % 2 == 1
    }

    companion object {
        val Empty = Outline(emptyList())

        /**
         * ARCore promises a convex outline. The emulator's room breaks that twice: the corners of a
         * round table come in no useful order, and the floor follows the walls around a corner. So
         * keep an outline that makes sense, and go around the outermost corners of one that doesn't.
         */
        fun of(vertices: List<Vector2>): Outline = when {
            vertices.size < 3 -> Empty
            vertices.edges().crossItself() -> Outline(hull(vertices))
            else -> Outline(vertices)
        }

        private fun List<Vector2>.edges() = indices.map { this[it] to this[(it + 1) % size] }

        private fun List<Pair<Vector2, Vector2>>.crossItself() = indices.any { i ->
            (i + 1 until size).any { j -> cross(this[i], this[j]) }
        }

        private fun cross(a: Pair<Vector2, Vector2>, b: Pair<Vector2, Vector2>): Boolean =
            turn(a.first, a.second, b.first) * turn(a.first, a.second, b.second) < 0 &&
                turn(b.first, b.second, a.first) * turn(b.first, b.second, a.second) < 0

        /** Positive when going from [a] over [b] to [c] turns one way, negative for the other way. */
        private fun turn(a: Vector2, b: Vector2, c: Vector2): Float =
            (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)

        /** Andrew's monotone chain: one side from left to right, the other side on the way back. */
        private fun hull(points: List<Vector2>): List<Vector2> {
            val sorted = points.sortedWith(compareBy({ it.x }, { it.y }))
            fun side(points: List<Vector2>): List<Vector2> {
                val side = mutableListOf<Vector2>()
                for (point in points) {
                    while (side.size >= 2 && turn(side[side.size - 2], side.last(), point) <= 0) {
                        side.removeAt(side.lastIndex)
                    }
                    side += point
                }
                return side.dropLast(1)
            }
            return side(sorted) + side(sorted.reversed())
        }
    }
}
