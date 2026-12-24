package com.zeyadgasser.pagecurl.page

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import com.zeyadgasser.pagecurl.utils.Polygon
import com.zeyadgasser.pagecurl.utils.lineLineIntersection
import com.zeyadgasser.pagecurl.utils.rotate
import kotlin.math.PI
import kotlin.math.max

/** What has to be drawn for a page whose curl line runs between two points. */
internal sealed interface CurlGeometry {

    /** The page is fully turned: draw nothing. */
    data object Hidden : CurlGeometry

    /** The page is not turned: draw its whole content. */
    data object Flat : CurlGeometry

    /**
     * The page is part way through a turn.
     *
     * @property top Where the curl line meets the top side of the page.
     * @property bottom Where the curl line meets the bottom side of the page.
     * @property front The part of the page still lying flat.
     * @property back The part of the page to mirror over the curl line as the back-page.
     */
    data class Folded(
        val top: Offset,
        val bottom: Offset,
        val front: Polygon,
        val back: Polygon,
    ) : CurlGeometry
}

internal fun curlGeometry(size: Size, posA: Offset, posB: Offset): CurlGeometry {
    // Fast-check if curl is in left most position (gesture is fully completed)
    // In such case do not bother and draw nothing
    if (posA == size.toRect().topLeft && posB == size.toRect().bottomLeft) {
        return CurlGeometry.Hidden
    }

    // Fast-check if curl is in right most position (gesture is not yet started)
    // In such case do not bother and draw the full content
    if (posA == size.toRect().topRight && posB == size.toRect().bottomRight) {
        return CurlGeometry.Flat
    }

    // Find the intersection of the curl line ([posA, posB]) and top and bottom sides, so that we may clip and mirror
    // content correctly
    val topIntersection = lineLineIntersection(
        Offset(0f, 0f), Offset(size.width, 0f),
        posA, posB
    )
    val bottomIntersection = lineLineIntersection(
        Offset(0f, size.height), Offset(size.width, size.height),
        posA, posB
    )

    // Should not really happen, but in case there is no intersection (curl line is horizontal), just draw the full
    // content instead
    if (topIntersection == null || bottomIntersection == null) {
        return CurlGeometry.Flat
    }

    // Limit x coordinates of both intersections to be at least 0, so that page does not look like it was torn
    val top = Offset(max(0f, topIntersection.x), topIntersection.y)
    val bottom = Offset(max(0f, bottomIntersection.x), bottomIntersection.y)

    return CurlGeometry.Folded(
        top = top,
        bottom = bottom,
        front = frontPagePolygon(size, top, bottom),
        back = backPagePolygon(size, top, bottom),
    )
}

/** A quadrilateral from the left side of the page to the intersection points. */
private fun frontPagePolygon(size: Size, top: Offset, bottom: Offset): Polygon =
    Polygon(listOf(Offset.Zero, top, bottom, Offset(0f, size.height)))

/**
 * A quadrilateral of the part of the page which should be mirrored as the back-page.
 *
 * In all cases polygon should have 4 points, even when back-page is only a small "corner" (with 3 points) due to
 * the shadow rendering, otherwise it will create a visual artifact when switching between 3 and 4 points polygon.
 *
 * The vertices are listed clockwise on screen: [Polygon.offset] pushes them outward only for that order.
 */
private fun backPagePolygon(size: Size, top: Offset, bottom: Offset): Polygon =
    Polygon(
        sequence {
            // Find the intersection of the curl line and right side
            // If intersection is found adds to the polygon points list
            suspend fun SequenceScope<Offset>.yieldEndSideInterception() {
                val offset = lineLineIntersection(
                    top, bottom,
                    Offset(size.width, 0f), Offset(size.width, size.height)
                ) ?: return
                yield(offset)
                yield(offset)
            }

            // In case top intersection lays in the bounds of the page curl, take 2 points from the top side, otherwise
            // take the interception with a right side
            if (top.x < size.width) {
                yield(top)
                yield(Offset(size.width, top.y))
            } else {
                yieldEndSideInterception()
            }

            // In case bottom intersection lays in the bounds of the page curl, take 2 points from the bottom side,
            // otherwise take the interception with a right side
            if (bottom.x < size.width) {
                yield(Offset(size.width, size.height))
                yield(bottom)
            } else {
                yieldEndSideInterception()
            }
        }.toList()
    )

/**
 * The shadow offset to hand to the platform shadow, which draws inside the back-page transform (mirror, then
 * rotate by [angle]). Undoing that transform here makes the shadow fall in a fixed screen direction.
 */
internal fun shadowOffsetInPageSpace(offsetPx: Offset, angle: Float): Offset =
    Offset(-offsetPx.x, offsetPx.y).rotate(2 * PI.toFloat() - angle)
