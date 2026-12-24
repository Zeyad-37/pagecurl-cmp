package com.zeyadgasser.pagecurl.utils

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.zeyadgasser.pagecurl.page.Edge

/** The point reflected across the vertical centre line of a page [width] wide. */
internal fun Offset.mirrored(width: Float): Offset = Offset(width - x, y)

/** The fold line reflected across the vertical centre line of a page [width] wide. Top stays top. */
internal fun Edge.mirrored(width: Float): Edge = Edge(top.mirrored(width), bottom.mirrored(width))

/** The relative (0..1) zone reflected across the vertical centre line. */
internal fun Rect.mirroredRelative(): Rect = Rect(1f - right, top, 1f - left, bottom)
