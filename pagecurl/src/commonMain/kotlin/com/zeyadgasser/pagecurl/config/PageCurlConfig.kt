// Forked from oleksandrbalan/pagecurl v1.5.1 (Apache-2.0) and converted to Compose Multiplatform.
// Changes: replaced .java class references in listSaver with string discriminators for KMP commonMain compatibility.
@file:Suppress("ComplexMethod", "LongParameterList", "LongMethod")

package com.zeyadgasser.pagecurl.config

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zeyadgasser.pagecurl.ExperimentalPageCurlApi
import com.zeyadgasser.pagecurl.page.Edge
import com.zeyadgasser.pagecurl.page.PageCurl
import com.zeyadgasser.pagecurl.page.PageCurlState

private const val DRAG_TYPE_GESTURE = "gesture"
private const val DRAG_TYPE_START_END = "start_end"
private const val TAP_TYPE_TARGET = "target"

/**
 * Creates a PageCurlConfig with the default properties and memorizes it.
 *
 * The side the book is bound on is not a parameter: set [PageCurlConfig.bindingSide] on the returned config.
 *
 * @param backPageColor Color of the back-page. In majority of use-cases it should be set to the content background
 * color.
 * @param backPageContentAlpha The alpha which defines how content is "seen through" the back-page. From 0 (nothing
 * is visible) to 1 (everything is visible).
 * @param shadowColor The color of the shadow. In majority of use-cases it should be set to the inverted color to the
 * content background color. Should be a solid color, see [shadowAlpha] to adjust opacity.
 * @param shadowAlpha The alpha of the [shadowColor].
 * @param shadowRadius Defines how big the shadow is.
 * @param shadowOffset Defines how shadow is shifted from the page. A little shift may add more realism.
 * The x value is relative to a book bound on the left, see [PageCurlConfig.bindingSide].
 * @param dragForwardEnabled True if forward drag interaction is enabled or not.
 * @param dragBackwardEnabled True if backward drag interaction is enabled or not.
 * @param tapForwardEnabled True if forward tap interaction is enabled or not.
 * @param tapBackwardEnabled True if backward tap interaction is enabled or not.
 * @param tapCustomEnabled True if custom tap interaction is enabled or not, see [onCustomTap].
 * @param dragInteraction The drag interaction setting.
 * @param tapInteraction The tap interaction setting.
 * @param onCustomTap The lambda to invoke to check if tap is handled by custom tap or not. Receives the density
 * scope, the PageCurl size and tap position. Returns true if tap is handled and false otherwise.
 */
@ExperimentalPageCurlApi
@Composable
public fun rememberPageCurlConfig(
    backPageColor: Color = Color.White,
    backPageContentAlpha: Float = 0.1f,
    shadowColor: Color = Color.Black,
    shadowAlpha: Float = 0.2f,
    shadowRadius: Dp = 15.dp,
    shadowOffset: DpOffset = DpOffset((-5).dp, 0.dp),
    dragForwardEnabled: Boolean = true,
    dragBackwardEnabled: Boolean = true,
    tapForwardEnabled: Boolean = true,
    tapBackwardEnabled: Boolean = true,
    tapCustomEnabled: Boolean = true,
    dragInteraction: PageCurlConfig.DragInteraction = PageCurlConfig.StartEndDragInteraction(),
    tapInteraction: PageCurlConfig.TapInteraction = PageCurlConfig.TargetTapInteraction(),
    onCustomTap: Density.(IntSize, Offset) -> Boolean = { _, _ -> false },
): PageCurlConfig =
    rememberSaveable(
        saver = pageCurlConfigSaver(onCustomTap)
    ) {
        PageCurlConfig(
            backPageColor = backPageColor,
            backPageContentAlpha = backPageContentAlpha,
            shadowColor = shadowColor,
            shadowAlpha = shadowAlpha,
            shadowRadius = shadowRadius,
            shadowOffset = shadowOffset,
            dragForwardEnabled = dragForwardEnabled,
            dragBackwardEnabled = dragBackwardEnabled,
            tapForwardEnabled = tapForwardEnabled,
            tapBackwardEnabled = tapBackwardEnabled,
            tapCustomEnabled = tapCustomEnabled,
            dragInteraction = dragInteraction,
            tapInteraction = tapInteraction,
            onCustomTap = onCustomTap
        )
    }.also { config ->
        // Changed vs upstream: the saver restores the config entirely from SAVED values, and the
        // keyless rememberSaveable only reads the factory parameters on first creation — so a
        // theme-derived color passed here (the dominant use-case for backPageColor/shadowColor)
        // stayed pinned to the value captured at creation/save time across theme switches and
        // state restoration. Re-assert the color parameters on every call so callers passing
        // reactive theme colors always render with the current theme; the interaction fields keep
        // upstream's semantics (mutable at runtime via the config object, survive save/restore).
        config.backPageColor = backPageColor
        config.shadowColor = shadowColor
    }

/** Saves a [PageCurlConfig] as a flat list and restores it, reading by position. */
@ExperimentalPageCurlApi
internal fun pageCurlConfigSaver(
    onCustomTap: Density.(IntSize, Offset) -> Boolean,
): Saver<PageCurlConfig, Any> =
    listSaver(
        save = {
            fun Rect.forSave(): List<Any> =
                listOf(topLeft.x, topLeft.y, bottomRight.x, bottomRight.y)

            fun PageCurlConfig.DragInteraction.getRectList(): List<Rect> =
                when (this) {
                    is PageCurlConfig.GestureDragInteraction ->
                        listOf(forward.target, backward.target)

                    is PageCurlConfig.StartEndDragInteraction ->
                        listOf(forward.start, forward.end, backward.start, backward.end)
                }

            fun PageCurlConfig.TapInteraction.getRectList(): List<Rect> =
                when (this) {
                    is PageCurlConfig.TargetTapInteraction ->
                        listOf(forward.target, backward.target)
                }

            // Use string discriminators instead of .java class references (KMP commonMain)
            fun PageCurlConfig.DragInteraction.typeKey(): String =
                when (this) {
                    is PageCurlConfig.GestureDragInteraction -> DRAG_TYPE_GESTURE
                    is PageCurlConfig.StartEndDragInteraction -> DRAG_TYPE_START_END
                }

            fun PageCurlConfig.DragInteraction.forSave(): List<Any> =
                listOf(typeKey(), pointerBehavior.name) + getRectList().flatMap(Rect::forSave)

            fun PageCurlConfig.TapInteraction.forSave(): List<Any> =
                listOf(TAP_TYPE_TARGET) + getRectList().flatMap(Rect::forSave)

            listOf(
                (it.backPageColor.value shr 32).toInt(),
                it.backPageContentAlpha,
                (it.shadowColor.value shr 32).toInt(),
                it.shadowAlpha,
                it.shadowRadius.value,
                it.shadowOffset.x.value,
                it.shadowOffset.y.value,
                it.dragForwardEnabled,
                it.dragBackwardEnabled,
                it.tapForwardEnabled,
                it.tapBackwardEnabled,
                it.tapCustomEnabled,
                *it.dragInteraction.forSave().toTypedArray(),
                *it.tapInteraction.forSave().toTypedArray(),
                // Appended last, so that a list saved without it still restores.
                it.bindingSide.name,
            )
        },
        restore = {
            val iterator = it.iterator()
            fun Iterator<Any>.nextRect(): Rect =
                Rect(next() as Float, next() as Float, next() as Float, next() as Float)

            PageCurlConfig(
                Color(iterator.next() as Int),
                iterator.next() as Float,
                Color(iterator.next() as Int),
                iterator.next() as Float,
                Dp(iterator.next() as Float),
                DpOffset(Dp(iterator.next() as Float), Dp(iterator.next() as Float)),
                iterator.next() as Boolean,
                iterator.next() as Boolean,
                iterator.next() as Boolean,
                iterator.next() as Boolean,
                iterator.next() as Boolean,
                when (iterator.next() as String) {
                    DRAG_TYPE_GESTURE -> {
                        PageCurlConfig.GestureDragInteraction(
                            PageCurlConfig.DragInteraction.PointerBehavior.valueOf(iterator.next() as String),
                            PageCurlConfig.GestureDragInteraction.Config(iterator.nextRect()),
                            PageCurlConfig.GestureDragInteraction.Config(iterator.nextRect()),
                        )
                    }

                    DRAG_TYPE_START_END -> {
                        PageCurlConfig.StartEndDragInteraction(
                            PageCurlConfig.DragInteraction.PointerBehavior.valueOf(iterator.next() as String),
                            PageCurlConfig.StartEndDragInteraction.Config(iterator.nextRect(), iterator.nextRect()),
                            PageCurlConfig.StartEndDragInteraction.Config(iterator.nextRect(), iterator.nextRect()),
                        )
                    }

                    else -> error("Unable to restore PageCurlConfig DragInteraction")
                },
                when (iterator.next() as String) {
                    TAP_TYPE_TARGET -> {
                        PageCurlConfig.TargetTapInteraction(
                            PageCurlConfig.TargetTapInteraction.Config(iterator.nextRect()),
                            PageCurlConfig.TargetTapInteraction.Config(iterator.nextRect()),
                        )
                    }

                    else -> error("Unable to restore PageCurlConfig TapInteraction")
                },
                onCustomTap
            ).also { config ->
                if (iterator.hasNext()) {
                    config.bindingSide = PageCurlConfig.BindingSide.valueOf(iterator.next() as String)
                }
            }
        }
    )

/**
 * The configuration for PageCurl.
 *
 * @param backPageColor Color of the back-page. In majority of use-cases it should be set to the content background
 * color.
 * @param backPageContentAlpha The alpha which defines how content is "seen through" the back-page. From 0 (nothing
 * is visible) to 1 (everything is visible).
 * @param shadowColor The color of the shadow. In majority of use-cases it should be set to the inverted color to the
 * content background color. Should be a solid color, see [shadowAlpha] to adjust opacity.
 * @param shadowAlpha The alpha of the [shadowColor].
 * @param shadowRadius Defines how big the shadow is.
 * @param shadowOffset Defines how shadow is shifted from the page. A little shift may add more realism.
 * The x value is relative to a book bound on the left, see [PageCurlConfig.bindingSide].
 * @param dragForwardEnabled True if forward drag interaction is enabled or not.
 * @param dragBackwardEnabled True if backward drag interaction is enabled or not.
 * @param tapForwardEnabled True if forward tap interaction is enabled or not.
 * @param tapBackwardEnabled True if backward tap interaction is enabled or not.
 * @param tapCustomEnabled True if custom tap interaction is enabled or not, see [onCustomTap].
 * @param dragInteraction The drag interaction setting.
 * @param tapInteraction The tap interaction setting.
 * @param onCustomTap The lambda to invoke to check if tap is handled by custom tap or not. Receives the density
 * scope, the PageCurl size and tap position. Returns true if tap is handled and false otherwise.
 */
@ExperimentalPageCurlApi
public class PageCurlConfig(
    backPageColor: Color,
    backPageContentAlpha: Float,
    shadowColor: Color,
    shadowAlpha: Float,
    shadowRadius: Dp,
    shadowOffset: DpOffset,
    dragForwardEnabled: Boolean,
    dragBackwardEnabled: Boolean,
    tapForwardEnabled: Boolean,
    tapBackwardEnabled: Boolean,
    tapCustomEnabled: Boolean,
    dragInteraction: DragInteraction,
    tapInteraction: TapInteraction,
    public val onCustomTap: Density.(IntSize, Offset) -> Boolean,
) {
    /** The color of the back-page. In majority of use-cases it should be set to the content background color. */
    public var backPageColor: Color by mutableStateOf(backPageColor)

    /** The alpha which defines how content is "seen through" the back-page. */
    public var backPageContentAlpha: Float by mutableStateOf(backPageContentAlpha)

    /** The color of the shadow. */
    public var shadowColor: Color by mutableStateOf(shadowColor)

    /** The alpha of the [shadowColor]. */
    public var shadowAlpha: Float by mutableStateOf(shadowAlpha)

    /** Defines how big the shadow is. */
    public var shadowRadius: Dp by mutableStateOf(shadowRadius)

    /**
     * Defines how shadow is shifted from the page. The value is relative to a book bound on the left: with
     * [BindingSide.Right] the x offset is mirrored together with the page.
     */
    public var shadowOffset: DpOffset by mutableStateOf(shadowOffset)

    /** True if forward drag interaction is enabled or not. */
    public var dragForwardEnabled: Boolean by mutableStateOf(dragForwardEnabled)

    /** True if backward drag interaction is enabled or not. */
    public var dragBackwardEnabled: Boolean by mutableStateOf(dragBackwardEnabled)

    /** True if forward tap interaction is enabled or not. */
    public var tapForwardEnabled: Boolean by mutableStateOf(tapForwardEnabled)

    /** True if backward tap interaction is enabled or not. */
    public var tapBackwardEnabled: Boolean by mutableStateOf(tapBackwardEnabled)

    /** True if custom tap interaction is enabled or not, see [onCustomTap]. */
    public var tapCustomEnabled: Boolean by mutableStateOf(tapCustomEnabled)

    /**
     * The drag interaction setting.
     *
     * The drag gesture reads it on the first touch after it starts. A new value of the same kind
     * ([StartEndDragInteraction] or [GestureDragInteraction]) assigned before that touch is used. Assigned later,
     * it is ignored until the gesture restarts, for example when [bindingSide] or the size of [PageCurl] changes.
     * Assigning the other kind restarts the gesture at once, and a drag then in progress is dropped without
     * settling.
     */
    public var dragInteraction: DragInteraction by mutableStateOf(dragInteraction)

    /** The tap interaction setting. */
    public var tapInteraction: TapInteraction by mutableStateOf(tapInteraction)

    /**
     * The side the book is bound on, which decides the direction pages turn. [BindingSide.Left] by default.
     *
     * With [BindingSide.Right] the next page is turned by dragging from the left edge towards the right one, and
     * the previous page by dragging from the right edge. Page indices do not change: "next" is still the current
     * page plus one, and `progress` keeps its sign (positive going forward).
     *
     * This is a physical setting of the book. The library does not read the layout direction; a caller which
     * wants right-to-left layouts to turn this way sets it.
     *
     * The library mirrors its own defaults: drag and tap zones, rest edges, the built-in [PageCurlState.next]
     * and [PageCurlState.prev] animations, the curl and the shadow. Values a caller passes explicitly are in
     * physical coordinates and are never remapped, namely:
     *
     * - zones in [dragInteraction] and [tapInteraction] which differ from the library defaults. The comparison is
     *   by value and covers the forward and backward zones together: if either differs, both are used as written;
     * - the [Edge] values inside a custom animation block given to [PageCurlState.next] or [PageCurlState.prev];
     * - the size and position given to [onCustomTap].
     *
     * With a right-bound book every page must be as wide as [PageCurl].
     *
     * The value is saved and restored with the config.
     */
    public var bindingSide: BindingSide by mutableStateOf(BindingSide.Left)

    /** The side of the page the book is bound on. */
    public enum class BindingSide {
        /** Pages hinge on the left and the next page is turned from the right edge. */
        Left,

        /** Pages hinge on the right and the next page is turned from the left edge. */
        Right,
    }

    /** The drag interaction setting. */
    public sealed interface DragInteraction {

        /** The pointer behavior during drag interaction. */
        public val pointerBehavior: PointerBehavior

        /** The enumeration of available pointer behaviors. */
        public enum class PointerBehavior {
            /** The default behavior anchors "page flip" to the user's finger. */
            Default,

            /** In the page-edge behavior the free edge of the current page is anchored to the user's finger. */
            PageEdge;
        }
    }

    /**
     * The drag interaction setting based on where user start and end drag gesture inside the PageCurl.
     *
     * The default zones follow [bindingSide]; other zones are physical, see [bindingSide].
     *
     * @property pointerBehavior The pointer behavior during drag interaction.
     * @property forward The forward drag configuration.
     * @property backward The backward drag configuration.
     */
    public data class StartEndDragInteraction(
        override val pointerBehavior: DragInteraction.PointerBehavior = DragInteraction.PointerBehavior.Default,
        val forward: Config = Config(start = rightHalf(), end = leftHalf()),
        val backward: Config = Config(start = leftHalf(), end = rightHalf())
    ) : DragInteraction {

        /**
         * The drag interaction configuration for forward or backward drag.
         *
         * @property start Defines a rectangle where interaction should start (relative 0..1).
         * @property end Defines a rectangle where interaction should end (relative 0..1).
         */
        public data class Config(val start: Rect, val end: Rect)
    }

    /**
     * The drag interaction setting based on the direction where drag has been started.
     *
     * The swipe direction which turns forward follows [bindingSide]; the target zones are physical.
     *
     * @property pointerBehavior The pointer behavior during drag interaction.
     * @property forward The forward drag configuration.
     * @property backward The backward drag configuration.
     */
    public data class GestureDragInteraction(
        override val pointerBehavior: DragInteraction.PointerBehavior = DragInteraction.PointerBehavior.Default,
        val forward: Config = Config(target = full()),
        val backward: Config = Config(target = full()),
    ) : DragInteraction {

        /**
         * The drag interaction configuration for forward or backward drag.
         *
         * @property target Defines a rectangle where interaction is captured (relative 0..1).
         */
        public data class Config(val target: Rect)
    }

    /** The tap interaction setting. */
    public sealed interface TapInteraction

    /**
     * The tap interaction setting based on where user taps inside the PageCurl.
     *
     * The default zones follow [bindingSide]; other zones are physical, see [bindingSide].
     *
     * @property forward The forward tap configuration.
     * @property backward The backward tap configuration.
     */
    public data class TargetTapInteraction(
        val forward: Config = Config(target = rightHalf()),
        val backward: Config = Config(target = leftHalf())
    ) : TapInteraction {

        /**
         * The tap interaction configuration for forward or backward tap.
         *
         * @property target Defines a rectangle where interaction is captured (relative 0..1).
         */
        public data class Config(val target: Rect)
    }
}

/** The normalised midpoint of the page (0..1 coordinate space). */
private const val PAGE_MIDPOINT = 0.5f

/** The full size of the PageCurl. */
private fun full(): Rect = Rect(0.0f, 0.0f, 1.0f, 1.0f)

/** The left half of the PageCurl. */
private fun leftHalf(): Rect = Rect(0.0f, 0.0f, PAGE_MIDPOINT, 1.0f)

/** The right half of the PageCurl. */
private fun rightHalf(): Rect = Rect(PAGE_MIDPOINT, 0.0f, 1.0f, 1.0f)
