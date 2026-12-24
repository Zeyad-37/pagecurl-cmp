// Forked from oleksandrbalan/pagecurl v1.5.1 (Apache-2.0) and converted to Compose Multiplatform.
// Changes vs upstream: the choice of turn, moved out of the gesture files, follows PageCurlConfig.bindingSide.
package com.zeyadgasser.pagecurl.page

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.zeyadgasser.pagecurl.ExperimentalPageCurlApi
import com.zeyadgasser.pagecurl.config.PageCurlConfig
import com.zeyadgasser.pagecurl.utils.mirroredRelative
import com.zeyadgasser.pagecurl.utils.multiply

/** Which way a gesture turns the book: [Forward] goes to the next page index, [Backward] to the previous one. */
internal enum class PageTurn { Forward, Backward }

// The interactions built with no arguments, to tell the library's own zones from a caller's.
@OptIn(ExperimentalPageCurlApi::class)
private val DefaultStartEndDrag = PageCurlConfig.StartEndDragInteraction()

@OptIn(ExperimentalPageCurlApi::class)
private val DefaultTap = PageCurlConfig.TargetTapInteraction()

/** The default zones mirrored for a right-bound book. Zones a caller chose are physical and stay as they are. */
@ExperimentalPageCurlApi
private fun PageCurlConfig.StartEndDragInteraction.zonesFor(
    bindingSide: PageCurlConfig.BindingSide,
): PageCurlConfig.StartEndDragInteraction {
    val isDefault = forward == DefaultStartEndDrag.forward && backward == DefaultStartEndDrag.backward
    if (bindingSide == PageCurlConfig.BindingSide.Left || !isDefault) return this

    fun PageCurlConfig.StartEndDragInteraction.Config.mirrored() =
        PageCurlConfig.StartEndDragInteraction.Config(start.mirroredRelative(), end.mirroredRelative())

    return copy(forward = forward.mirrored(), backward = backward.mirrored())
}

@ExperimentalPageCurlApi
private fun PageCurlConfig.TargetTapInteraction.zonesFor(
    bindingSide: PageCurlConfig.BindingSide,
): PageCurlConfig.TargetTapInteraction {
    val isDefault = forward == DefaultTap.forward && backward == DefaultTap.backward
    if (bindingSide == PageCurlConfig.BindingSide.Left || !isDefault) return this

    return copy(
        forward = PageCurlConfig.TargetTapInteraction.Config(forward.target.mirroredRelative()),
        backward = PageCurlConfig.TargetTapInteraction.Config(backward.target.mirroredRelative()),
    )
}

/** The turn a start/end drag beginning at [start] belongs to, or null when it starts in neither zone. */
@ExperimentalPageCurlApi
internal fun startEndDragTurn(
    interaction: PageCurlConfig.StartEndDragInteraction,
    size: IntSize,
    start: Offset,
    bindingSide: PageCurlConfig.BindingSide = PageCurlConfig.BindingSide.Left,
): PageTurn? {
    val zones = interaction.zonesFor(bindingSide)
    return when {
        zones.forward.start.multiply(size).contains(start) -> PageTurn.Forward
        zones.backward.start.multiply(size).contains(start) -> PageTurn.Backward
        else -> null
    }
}

/** True when a start/end drag for [turn] released (after the fling) at [end] completes the turn. */
@ExperimentalPageCurlApi
internal fun startEndDragSucceeds(
    interaction: PageCurlConfig.StartEndDragInteraction,
    size: IntSize,
    turn: PageTurn,
    end: Offset,
    bindingSide: PageCurlConfig.BindingSide = PageCurlConfig.BindingSide.Left,
): Boolean {
    val zones = interaction.zonesFor(bindingSide)
    val zone = when (turn) {
        PageTurn.Forward -> zones.forward.end
        PageTurn.Backward -> zones.backward.end
    }
    return zone.multiply(size).contains(end)
}

/** The turn a gesture-mode drag belongs to, from where it began and which way it first moved. */
@ExperimentalPageCurlApi
internal fun gestureDragTurn(
    interaction: PageCurlConfig.GestureDragInteraction,
    size: IntSize,
    start: Offset,
    current: Offset,
    bindingSide: PageCurlConfig.BindingSide = PageCurlConfig.BindingSide.Left,
): PageTurn? = when {
    interaction.forward.target.multiply(size).contains(start) &&
        isSwipeToward(PageTurn.Forward, start, current, bindingSide) -> PageTurn.Forward

    interaction.backward.target.multiply(size).contains(start) &&
        isSwipeToward(PageTurn.Backward, start, current, bindingSide) -> PageTurn.Backward

    else -> null
}

/** True when moving from [start] to [end] is a swipe in the direction of [turn]. */
@ExperimentalPageCurlApi
internal fun isSwipeToward(
    turn: PageTurn,
    start: Offset,
    end: Offset,
    bindingSide: PageCurlConfig.BindingSide = PageCurlConfig.BindingSide.Left,
): Boolean {
    // Forward pulls the free edge towards the binding.
    val towardBinding = when (bindingSide) {
        PageCurlConfig.BindingSide.Left -> end.x < start.x
        PageCurlConfig.BindingSide.Right -> end.x > start.x
    }
    val awayFromBinding = when (bindingSide) {
        PageCurlConfig.BindingSide.Left -> end.x > start.x
        PageCurlConfig.BindingSide.Right -> end.x < start.x
    }
    return when (turn) {
        PageTurn.Forward -> towardBinding
        PageTurn.Backward -> awayFromBinding
    }
}

/** The turn a tap at [position] asks for. A disabled turn does not claim its zone. */
@ExperimentalPageCurlApi
internal fun tapTurn(
    interaction: PageCurlConfig.TargetTapInteraction,
    size: IntSize,
    position: Offset,
    forwardEnabled: Boolean,
    backwardEnabled: Boolean,
    bindingSide: PageCurlConfig.BindingSide = PageCurlConfig.BindingSide.Left,
): PageTurn? {
    val zones = interaction.zonesFor(bindingSide)
    return when {
        forwardEnabled && zones.forward.target.multiply(size).contains(position) -> PageTurn.Forward
        backwardEnabled && zones.backward.target.multiply(size).contains(position) -> PageTurn.Backward
        else -> null
    }
}
