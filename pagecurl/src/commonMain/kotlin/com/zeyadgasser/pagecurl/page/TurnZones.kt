package com.zeyadgasser.pagecurl.page

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.zeyadgasser.pagecurl.ExperimentalPageCurlApi
import com.zeyadgasser.pagecurl.config.PageCurlConfig
import com.zeyadgasser.pagecurl.utils.multiply

/** Which way a gesture turns the book: [Forward] goes to the next page index, [Backward] to the previous one. */
internal enum class PageTurn { Forward, Backward }

/** The turn a start/end drag beginning at [start] belongs to, or null when it starts in neither zone. */
@ExperimentalPageCurlApi
internal fun startEndDragTurn(
    interaction: PageCurlConfig.StartEndDragInteraction,
    size: IntSize,
    start: Offset,
): PageTurn? = when {
    interaction.forward.start.multiply(size).contains(start) -> PageTurn.Forward
    interaction.backward.start.multiply(size).contains(start) -> PageTurn.Backward
    else -> null
}

/** True when a start/end drag for [turn] released (after the fling) at [end] completes the turn. */
@ExperimentalPageCurlApi
internal fun startEndDragSucceeds(
    interaction: PageCurlConfig.StartEndDragInteraction,
    size: IntSize,
    turn: PageTurn,
    end: Offset,
): Boolean {
    val zone = when (turn) {
        PageTurn.Forward -> interaction.forward.end
        PageTurn.Backward -> interaction.backward.end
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
): PageTurn? = when {
    interaction.forward.target.multiply(size).contains(start) &&
        isSwipeToward(PageTurn.Forward, start, current) -> PageTurn.Forward

    interaction.backward.target.multiply(size).contains(start) &&
        isSwipeToward(PageTurn.Backward, start, current) -> PageTurn.Backward

    else -> null
}

/** True when moving from [start] to [end] is a swipe in the direction of [turn]. */
internal fun isSwipeToward(turn: PageTurn, start: Offset, end: Offset): Boolean =
    when (turn) {
        PageTurn.Forward -> end.x < start.x
        PageTurn.Backward -> end.x > start.x
    }

/** The turn a tap at [position] asks for. A disabled turn does not claim its zone. */
@ExperimentalPageCurlApi
internal fun tapTurn(
    interaction: PageCurlConfig.TargetTapInteraction,
    size: IntSize,
    position: Offset,
    forwardEnabled: Boolean,
    backwardEnabled: Boolean,
): PageTurn? = when {
    forwardEnabled && interaction.forward.target.multiply(size).contains(position) -> PageTurn.Forward
    backwardEnabled && interaction.backward.target.multiply(size).contains(position) -> PageTurn.Backward
    else -> null
}
