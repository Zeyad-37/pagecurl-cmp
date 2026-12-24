// Forked from oleksandrbalan/pagecurl v1.5.1 (Apache-2.0) and converted to Compose Multiplatform.
package com.zeyadgasser.pagecurl.page

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Constraints
import com.zeyadgasser.pagecurl.ExperimentalPageCurlApi
import com.zeyadgasser.pagecurl.config.PageCurlConfig
import com.zeyadgasser.pagecurl.config.rememberPageCurlConfig
import com.zeyadgasser.pagecurl.utils.mirrored
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Remembers the [PageCurlState].
 *
 * @param initialCurrent The initial current page.
 * @return The remembered [PageCurlState].
 */
@ExperimentalPageCurlApi
@Composable
public fun rememberPageCurlState(
    initialCurrent: Int = 0,
): PageCurlState =
    rememberSaveable(
        initialCurrent,
        saver = Saver(
            save = { it.current },
            restore = { PageCurlState(initialCurrent = it) }
        )
    ) {
        PageCurlState(
            initialCurrent = initialCurrent,
        )
    }

/**
 * Remembers the [PageCurlState].
 *
 * @param initialCurrent The initial current page.
 * @param config The configuration for PageCurl (deprecated — pass config to PageCurl composable instead).
 * @return The remembered [PageCurlState].
 */
@ExperimentalPageCurlApi
@Composable
@Deprecated(
    message = "Specify 'config' as 'config' in PageCurl composable.",
    level = DeprecationLevel.ERROR,
)
@Suppress("UnusedPrivateMember")
public fun rememberPageCurlState(
    initialCurrent: Int = 0,
    config: PageCurlConfig,
): PageCurlState =
    rememberSaveable(
        initialCurrent,
        saver = Saver(
            save = { it.current },
            restore = { PageCurlState(initialCurrent = it) }
        )
    ) {
        PageCurlState(
            initialCurrent = initialCurrent,
        )
    }

/**
 * Remembers the [PageCurlState].
 *
 * @param max The max number of pages.
 * @param initialCurrent The initial current page.
 * @param config The configuration for PageCurl (deprecated).
 * @return The remembered [PageCurlState].
 */
@ExperimentalPageCurlApi
@Composable
@Deprecated(
    message = "Specify 'max' as 'count' in PageCurl composable and 'config' as 'config' in PageCurl composable.",
    level = DeprecationLevel.ERROR,
)
@Suppress("UnusedPrivateMember")
public fun rememberPageCurlState(
    max: Int,
    initialCurrent: Int = 0,
    config: PageCurlConfig = rememberPageCurlConfig()
): PageCurlState =
    rememberSaveable(
        max, initialCurrent,
        saver = Saver(
            save = { it.current },
            restore = {
                PageCurlState(
                    initialCurrent = it,
                    initialMax = max,
                )
            }
        )
    ) {
        PageCurlState(
            initialCurrent = initialCurrent,
            initialMax = max,
        )
    }

/**
 * The state of the PageCurl.
 *
 * @param initialMax The initial max number of pages.
 * @param initialCurrent The initial current page.
 */
@ExperimentalPageCurlApi
public class PageCurlState(
    initialMax: Int = 0,
    initialCurrent: Int = 0,
) {
    /** The observable current page. */
    public var current: Int by mutableStateOf(initialCurrent)
        internal set

    /**
     * The observable progress as page is turned.
     * When going forward it changes from 0 to 1, when going backward it goes from 0 to -1.
     */
    public val progress: Float get() = internalState?.progress ?: 0f

    internal var max: Int = initialMax
        private set

    internal var internalState: InternalState? by mutableStateOf(null)
        private set

    internal fun setup(
        count: Int,
        constraints: Constraints,
        bindingSide: PageCurlConfig.BindingSide = PageCurlConfig.BindingSide.Left,
    ) {
        max = count
        if (current >= count) {
            current = (count - 1).coerceAtLeast(0)
        }

        if (internalState?.constraints == constraints && internalState?.bindingSide == bindingSide) {
            return
        }

        val maxWidthPx = constraints.maxWidth.toFloat()
        val maxHeightPx = constraints.maxHeight.toFloat()

        val left = Edge(Offset(0f, 0f), Offset(0f, maxHeightPx))
        val right = Edge(Offset(maxWidthPx, 0f), Offset(maxWidthPx, maxHeightPx))

        // A page that has not turned forward rests on the free side; a turned-back one rests on the binding.
        val (freeSide, binding) = when (bindingSide) {
            PageCurlConfig.BindingSide.Left -> right to left
            PageCurlConfig.BindingSide.Right -> left to right
        }

        val forward = Animatable(freeSide, Edge.VectorConverter, Edge.VisibilityThreshold)
        val backward = Animatable(binding, Edge.VectorConverter, Edge.VisibilityThreshold)

        internalState = InternalState(constraints, left, right, forward, backward, bindingSide)
    }

    /**
     * Instantly snaps the state to the given page.
     *
     * Safe to call before the [PageCurl] composable's first layout: until [setup] runs, [max] is
     * still 0 and the range `0..max-1` is empty — coercing into it would throw
     * `IllegalArgumentException` ("Cannot coerce value to an empty range"). In that window the
     * value is only floored at 0; [setup] clamps it against the real page count on first layout.
     *
     * @param value The page to snap to.
     */
    public suspend fun snapTo(value: Int) {
        current = if (max > 0) value.coerceIn(0, max - 1) else value.coerceAtLeast(0)
        internalState?.reset()
    }

    /**
     * Go forward with an animation.
     *
     * @param block The animation block to animate a change. The default follows
     * [PageCurlConfig.bindingSide]. The [Edge] values of a custom block are physical coordinates and are not
     * mirrored: for a right-bound book the block animates from the left side to the right one.
     */
    public suspend fun next(
        block: suspend Animatable<Edge, AnimationVector4D>.(Size) -> Unit = defaultNext(layoutBindingSide),
    ) {
        internalState?.animateTo(
            target = { current + 1 },
            animate = { forward.block(it) }
        )
    }

    /**
     * Go backward with an animation.
     *
     * @param block The animation block to animate a change. The default follows
     * [PageCurlConfig.bindingSide]. The [Edge] values of a custom block are physical coordinates and are not
     * mirrored: for a right-bound book the block animates from the right side to the left one.
     */
    public suspend fun prev(
        block: suspend Animatable<Edge, AnimationVector4D>.(Size) -> Unit = defaultPrev(layoutBindingSide),
    ) {
        internalState?.animateTo(
            target = { current - 1 },
            animate = { backward.block(it) }
        )
    }

    /** The binding side of the last layout. Before the first one there is nothing to animate. */
    private val layoutBindingSide: PageCurlConfig.BindingSide
        get() = internalState?.bindingSide ?: PageCurlConfig.BindingSide.Left

    internal inner class InternalState(
        val constraints: Constraints,
        val leftEdge: Edge,
        val rightEdge: Edge,
        val forward: Animatable<Edge, AnimationVector4D>,
        val backward: Animatable<Edge, AnimationVector4D>,
        val bindingSide: PageCurlConfig.BindingSide,
    ) {

        val forwardRest: Edge =
            if (bindingSide == PageCurlConfig.BindingSide.Left) rightEdge else leftEdge

        val backwardRest: Edge =
            if (bindingSide == PageCurlConfig.BindingSide.Left) leftEdge else rightEdge

        var animateJob: Job? = null

        val progress: Float by derivedStateOf {
            if (forward.value != forwardRest) {
                1f - fromBinding(forward.value.centerX) / constraints.maxWidth
            } else if (backward.value != backwardRest) {
                -fromBinding(backward.value.centerX) / constraints.maxWidth
            } else {
                0f
            }
        }

        private fun fromBinding(x: Float): Float =
            if (bindingSide == PageCurlConfig.BindingSide.Left) x else constraints.maxWidth - x

        suspend fun reset() {
            forward.snapTo(forwardRest)
            backward.snapTo(backwardRest)
        }

        suspend fun animateTo(
            target: () -> Int,
            animate: suspend InternalState.(Size) -> Unit
        ) {
            animateJob?.cancel()

            val targetIndex = target()
            if (targetIndex < 0 || targetIndex >= max) {
                return
            }

            coroutineScope {
                animateJob = launch {
                    try {
                        reset()
                        animate(Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()))
                    } finally {
                        withContext(NonCancellable) {
                            snapTo(target())
                        }
                    }
                }
            }
        }
    }
}

/**
 * The wrapper to represent a line with 2 points: [top] and [bottom].
 */
public data class Edge(val top: Offset, val bottom: Offset) {

    internal val centerX: Float = (top.x + bottom.x) * 0.5f

    internal companion object {
        val VectorConverter: TwoWayConverter<Edge, AnimationVector4D> =
            TwoWayConverter(
                convertToVector = { AnimationVector4D(it.top.x, it.top.y, it.bottom.x, it.bottom.y) },
                convertFromVector = { Edge(Offset(it.v1, it.v2), Offset(it.v3, it.v4)) }
            )

        val VisibilityThreshold: Edge =
            Edge(Offset.VisibilityThreshold, Offset.VisibilityThreshold)
    }
}

/** The fold lines of a built-in turn: where it starts, where it passes mid-way and where it comes to rest. */
internal data class TurnKeyframes(val from: Edge, val middle: Edge, val to: Edge)

@ExperimentalPageCurlApi
internal fun defaultForwardKeyframes(
    size: Size,
    bindingSide: PageCurlConfig.BindingSide = PageCurlConfig.BindingSide.Left,
): TurnKeyframes =
    TurnKeyframes(from = size.end, middle = size.middle, to = size.start).boundOn(bindingSide, size)

@ExperimentalPageCurlApi
internal fun defaultBackwardKeyframes(
    size: Size,
    bindingSide: PageCurlConfig.BindingSide = PageCurlConfig.BindingSide.Left,
): TurnKeyframes =
    TurnKeyframes(from = size.start, middle = size.middle, to = size.end).boundOn(bindingSide, size)

@ExperimentalPageCurlApi
private fun TurnKeyframes.boundOn(bindingSide: PageCurlConfig.BindingSide, size: Size): TurnKeyframes =
    when (bindingSide) {
        PageCurlConfig.BindingSide.Left -> this
        PageCurlConfig.BindingSide.Right ->
            TurnKeyframes(from.mirrored(size.width), middle.mirrored(size.width), to.mirrored(size.width))
    }

@ExperimentalPageCurlApi
private fun defaultNext(
    bindingSide: PageCurlConfig.BindingSide,
): suspend Animatable<Edge, AnimationVector4D>.(Size) -> Unit = { size ->
    val frames = defaultForwardKeyframes(size, bindingSide)
    animateTo(
        targetValue = frames.to,
        animationSpec = keyframes {
            durationMillis = DefaultAnimDuration
            frames.from at 0
            frames.middle at DefaultMidPointDuration
        }
    )
}

@ExperimentalPageCurlApi
private fun defaultPrev(
    bindingSide: PageCurlConfig.BindingSide,
): suspend Animatable<Edge, AnimationVector4D>.(Size) -> Unit = { size ->
    val frames = defaultBackwardKeyframes(size, bindingSide)
    animateTo(
        targetValue = frames.to,
        animationSpec = keyframes {
            durationMillis = DefaultAnimDuration
            frames.from at 0
            frames.middle at DefaultAnimDuration - DefaultMidPointDuration
        }
    )
}

private const val DefaultAnimDuration: Int = 450
private const val DefaultMidPointDuration: Int = 150

private val Size.start: Edge
    get() = Edge(Offset(0f, 0f), Offset(0f, height))

private val Size.middle: Edge
    get() = Edge(Offset(width, height / 2f), Offset(width / 2f, height))

private val Size.end: Edge
    get() = Edge(Offset(width, height), Offset(width, height))
