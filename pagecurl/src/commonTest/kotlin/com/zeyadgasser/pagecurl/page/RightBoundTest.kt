package com.zeyadgasser.pagecurl.page

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zeyadgasser.pagecurl.ExperimentalPageCurlApi
import com.zeyadgasser.pagecurl.config.PageCurlConfig
import com.zeyadgasser.pagecurl.config.PageCurlConfig.BindingSide
import com.zeyadgasser.pagecurl.config.pageCurlConfigSaver
import com.zeyadgasser.pagecurl.utils.Polygon
import com.zeyadgasser.pagecurl.utils.mirrored
import com.zeyadgasser.pagecurl.utils.rotate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalPageCurlApi::class)
class RightBoundTest {

    private val size = IntSize(WIDTH, HEIGHT)
    private val pageSize = Size(WIDTH.toFloat(), HEIGHT.toFloat())
    private val width = WIDTH.toFloat()

    private val left = Edge(Offset(0f, 0f), Offset(0f, 200f))
    private val right = Edge(Offset(100f, 0f), Offset(100f, 200f))

    private val nearLeft = Offset(5f, 100f)
    private val nearRight = Offset(95f, 100f)

    /** Curl lines as a left-bound page sees them: mid-page, past each side, and leaving by the free side. */
    private val folds = listOf(
        Offset(60f, 0f) to Offset(40f, 200f),
        Offset(-40f, 0f) to Offset(20f, 200f),
        Offset(70f, 0f) to Offset(130f, 200f),
        Offset(130f, 0f) to Offset(70f, 200f),
        Offset(50f, 0f) to Offset(50f, 200f),
    )

    @Test
    fun when_right_bound_drag_starts_at_the_left_then_it_is_next() {
        val interaction = PageCurlConfig.StartEndDragInteraction()

        assertEquals(PageTurn.Forward, startEndDragTurn(interaction, size, nearLeft, BindingSide.Right))
        assertEquals(PageTurn.Backward, startEndDragTurn(interaction, size, nearRight, BindingSide.Right))
    }

    @Test
    fun when_right_bound_drag_ends_on_the_far_half_then_the_turn_succeeds() {
        val interaction = PageCurlConfig.StartEndDragInteraction()
        fun succeeds(turn: PageTurn, end: Offset) =
            startEndDragSucceeds(interaction, size, turn, end, BindingSide.Right)

        assertTrue(succeeds(PageTurn.Forward, nearRight))
        assertTrue(!succeeds(PageTurn.Forward, nearLeft))
        assertTrue(succeeds(PageTurn.Backward, nearLeft))
        assertTrue(!succeeds(PageTurn.Backward, nearRight))
    }

    @Test
    fun when_right_bound_with_only_the_pointer_behaviour_changed_then_the_default_zones_still_mirror() {
        val interaction = PageCurlConfig.StartEndDragInteraction(
            pointerBehavior = PageCurlConfig.DragInteraction.PointerBehavior.PageEdge,
        )

        assertEquals(PageTurn.Forward, startEndDragTurn(interaction, size, nearLeft, BindingSide.Right))
    }

    @Test
    fun when_right_bound_with_caller_zones_then_they_are_used_as_written() {
        // Only the backward zones differ from the default, and that keeps both sets physical.
        val interaction = PageCurlConfig.StartEndDragInteraction(
            backward = PageCurlConfig.StartEndDragInteraction.Config(
                start = Rect(0.1f, 0f, 0.5f, 1f),
                end = Rect(0.5f, 0f, 1f, 1f),
            ),
        )
        val tap = PageCurlConfig.TargetTapInteraction(
            forward = PageCurlConfig.TargetTapInteraction.Config(Rect(0.8f, 0f, 1f, 1f)),
        )

        assertEquals(PageTurn.Forward, startEndDragTurn(interaction, size, nearRight, BindingSide.Right))
        assertNull(startEndDragTurn(interaction, size, nearLeft, BindingSide.Right))
        assertEquals(PageTurn.Forward, tapTurn(tap, size, nearRight, true, true, BindingSide.Right))
        assertEquals(PageTurn.Backward, tapTurn(tap, size, nearLeft, true, true, BindingSide.Right))
    }

    @Test
    fun when_right_bound_gesture_drag_moves_right_then_forward() {
        val interaction = PageCurlConfig.GestureDragInteraction()
        val centre = Offset(50f, 100f)
        fun turn(current: Offset) = gestureDragTurn(interaction, size, centre, current, BindingSide.Right)

        assertEquals(PageTurn.Forward, turn(nearRight))
        assertEquals(PageTurn.Backward, turn(nearLeft))
        assertNull(turn(centre))
        assertTrue(isSwipeToward(PageTurn.Forward, centre, nearRight, BindingSide.Right))
        assertTrue(isSwipeToward(PageTurn.Backward, centre, nearLeft, BindingSide.Right))
    }

    @Test
    fun when_right_bound_tap_then_left_half_is_next() {
        val interaction = PageCurlConfig.TargetTapInteraction()

        assertEquals(PageTurn.Forward, tapTurn(interaction, size, nearLeft, true, true, BindingSide.Right))
        assertEquals(PageTurn.Backward, tapTurn(interaction, size, nearRight, true, true, BindingSide.Right))
    }

    @Test
    fun when_right_bound_then_forward_rests_on_the_left_edge_and_backward_on_the_right() {
        val internal = setUpState()

        assertEquals(left, internal.forward.value)
        assertEquals(right, internal.backward.value)
        assertEquals(left, internal.forwardRest)
        assertEquals(right, internal.backwardRest)
        assertEquals(0f, internal.progress)
    }

    @Test
    fun when_right_bound_folds_are_mid_page_then_progress_keeps_its_sign() = runTest {
        val forwards = setUpState()
        forwards.forward.snapTo(Edge(Offset(75f, 0f), Offset(75f, 200f)))
        val backwards = setUpState()
        backwards.backward.snapTo(Edge(Offset(75f, 0f), Offset(75f, 200f)))

        assertEquals(0.75f, forwards.progress)
        assertEquals(-0.25f, backwards.progress)
    }

    @Test
    fun when_right_bound_page_is_snapped_to_then_both_folds_park_on_the_mirrored_rest_edges() = runTest {
        val state = rightBoundState()
        val internal = requireNotNull(state.internalState)
        val midFold = Edge(Offset(50f, 0f), Offset(50f, 200f))
        internal.forward.snapTo(midFold)
        internal.backward.snapTo(midFold)

        state.snapTo(1)

        assertEquals(left, internal.forward.value)
        assertEquals(right, internal.backward.value)
        assertEquals(0f, internal.progress)
    }

    @Test
    fun when_right_bound_turns_use_a_caller_block_then_its_edges_are_used_as_written() = runTest {
        val state = rightBoundState()
        val internal = requireNotNull(state.internalState)
        val custom = Edge(Offset(30f, 0f), Offset(20f, 200f))
        val seen = mutableListOf<Edge>()

        state.next {
            snapTo(custom)
            seen += value
        }

        assertEquals(2, state.current)
        assertEquals(left, internal.forward.value)

        state.prev {
            snapTo(custom)
            seen += value
        }

        assertEquals(1, state.current)
        assertEquals(right, internal.backward.value)
        assertEquals(listOf(custom, custom), seen)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun when_right_bound_turn_is_interrupted_then_it_still_commits_its_target() = runTest {
        val state = rightBoundState()
        val internal = requireNotNull(state.internalState)
        val turn = launch {
            state.next {
                snapTo(Edge(Offset(50f, 0f), Offset(50f, 200f)))
                awaitCancellation()
            }
        }
        runCurrent()
        assertEquals(1, state.current)

        // What a new drag does to the turn under way.
        requireNotNull(internal.animateJob).cancel()
        turn.join()

        assertEquals(2, state.current)
        assertEquals(left, internal.forward.value)
    }

    @Test
    fun when_the_binding_side_changes_then_the_state_is_rebuilt_and_the_page_is_kept() {
        val state = PageCurlState(initialCurrent = 1)
        val constraints = Constraints.fixed(WIDTH, HEIGHT)
        state.setup(count = 3, constraints = constraints)
        val leftBound = state.internalState

        state.setup(count = 3, constraints = constraints)
        assertSame(leftBound, state.internalState)

        state.setup(count = 3, constraints = constraints, bindingSide = BindingSide.Right)
        assertNotSame(leftBound, state.internalState)
        assertEquals(1, state.current)
    }

    @Test
    fun when_right_bound_default_turns_then_they_mirror_the_left_bound_ones() {
        val forward = defaultForwardKeyframes(pageSize, BindingSide.Right)
        val backward = defaultBackwardKeyframes(pageSize, BindingSide.Right)
        val middle = Edge(Offset(0f, 100f), Offset(50f, 200f))
        val bottomLeft = Edge(Offset(0f, 200f), Offset(0f, 200f))

        assertEquals(TurnKeyframes(from = bottomLeft, middle = middle, to = right), forward)
        assertEquals(TurnKeyframes(from = right, middle = middle, to = bottomLeft), backward)
    }

    @Test
    fun when_right_bound_curl_is_at_the_right_edge_then_hidden_and_at_the_left_edge_then_flat() {
        assertEquals(CurlGeometry.Hidden, curlGeometry(pageSize, right.top, right.bottom, BindingSide.Right))
        assertEquals(CurlGeometry.Flat, curlGeometry(pageSize, left.top, left.bottom, BindingSide.Right))
    }

    @Test
    fun when_right_bound_then_every_fold_is_the_mirror_image_of_the_left_bound_one() {
        folds.forEach { (top, bottom) ->
            val leftBound = curlGeometry(pageSize, top, bottom) as CurlGeometry.Folded
            val rightBound = curlGeometry(
                pageSize, top.mirrored(width), bottom.mirrored(width), BindingSide.Right
            ) as CurlGeometry.Folded

            assertNear(leftBound.top.mirrored(width), rightBound.top)
            assertNear(leftBound.bottom.mirrored(width), rightBound.bottom)
            assertSameCorners(leftBound.front, rightBound.front)
            assertSameCorners(leftBound.back, rightBound.back)
            // A vertex's offset depends on its neighbours, so this also catches vertices listed in a wrong order.
            assertSameCorners(leftBound.back.offset(5f), rightBound.back.offset(5f))
        }
    }

    @Test
    fun when_the_back_page_is_offset_for_the_shadow_then_it_grows_on_both_binding_sides() {
        val top = Offset(60f, 0f)
        val bottom = Offset(40f, 200f)
        val leftBound = curlGeometry(pageSize, top, bottom) as CurlGeometry.Folded
        val rightBound = curlGeometry(
            pageSize, top.mirrored(width), bottom.mirrored(width), BindingSide.Right
        ) as CurlGeometry.Folded

        // A positive signed area means clockwise on screen, the order Polygon.offset needs to push outward.
        listOf(leftBound.back, rightBound.back).forEach { back ->
            assertTrue(signedArea(back) > 0f)
            assertTrue(signedArea(back.offset(5f)) > signedArea(back))
        }
    }

    @Test
    fun when_right_bound_drag_then_the_fold_mirrors_the_left_bound_one() {
        val start = Offset(90f, 100f)
        val current = Offset(60f, 130f)

        listOf(NewEdgeCreator.Default(), NewEdgeCreator.PageEdge()).forEach { creator ->
            val leftBound = creator.createNew(size, start, current, BindingSide.Left)
            val rightBound = creator.createNew(
                size, start.mirrored(width), current.mirrored(width), BindingSide.Right
            )

            assertEquals(creator.createNew(size, start, current), leftBound)
            assertNear(leftBound.top.mirrored(width), rightBound.top)
            assertNear(leftBound.bottom.mirrored(width), rightBound.bottom)
            assertTrue(rightBound.top.y < rightBound.bottom.y)
        }
    }

    @Test
    fun when_right_bound_then_the_shadow_falls_the_mirrored_way_on_screen() {
        val configured = Offset(-5f, 2f)

        listOf(0f, PI.toFloat() / 6, PI.toFloat() / 2, PI.toFloat()).forEach { angle ->
            val rotated = shadowOffsetInPageSpace(configured, angle, BindingSide.Right).rotate(angle)

            // The back-page transform rotates (above) and then mirrors in x.
            assertNear(Offset(5f, 2f), Offset(-rotated.x, rotated.y))
        }
    }

    @Test
    fun when_config_is_saved_and_restored_then_the_binding_side_survives() {
        val saved = save(config().apply { bindingSide = BindingSide.Right })

        val restored = requireNotNull(pageCurlConfigSaver { _, _ -> false }.restore(saved))

        assertEquals(BindingSide.Right, restored.bindingSide)
        assertEquals(PageCurlConfig.StartEndDragInteraction(), restored.dragInteraction)
        assertEquals(PageCurlConfig.TargetTapInteraction(), restored.tapInteraction)
    }

    @Test
    fun when_config_was_saved_without_a_binding_side_then_it_restores_as_left_bound() {
        val saved = (save(config()) as List<*>).dropLast(1)

        val restored = requireNotNull(pageCurlConfigSaver { _, _ -> false }.restore(saved))

        assertEquals(BindingSide.Left, restored.bindingSide)
    }

    private fun save(config: PageCurlConfig): Any =
        requireNotNull(with(pageCurlConfigSaver { _, _ -> false }) { SaverScope { true }.save(config) })

    private fun config() = PageCurlConfig(
        backPageColor = Color.White,
        backPageContentAlpha = 0.1f,
        shadowColor = Color.Black,
        shadowAlpha = 0.2f,
        shadowRadius = 15.dp,
        shadowOffset = DpOffset((-5).dp, 0.dp),
        dragForwardEnabled = true,
        dragBackwardEnabled = true,
        tapForwardEnabled = true,
        tapBackwardEnabled = true,
        tapCustomEnabled = true,
        dragInteraction = PageCurlConfig.StartEndDragInteraction(),
        tapInteraction = PageCurlConfig.TargetTapInteraction(),
        onCustomTap = { _, _ -> false },
    )

    private fun setUpState(): PageCurlState.InternalState = requireNotNull(rightBoundState().internalState)

    private fun rightBoundState(): PageCurlState =
        PageCurlState(initialCurrent = 1).apply {
            setup(count = 3, constraints = Constraints.fixed(WIDTH, HEIGHT), bindingSide = BindingSide.Right)
        }

    /** The vertices of [right] are those of [left] mirrored; the listing order may differ. */
    private fun assertSameCorners(left: Polygon, right: Polygon) {
        val order = compareBy<Offset>({ it.y }, { it.x })
        val expected = left.vertices.map { it.mirrored(width) }.sortedWith(order)
        val actual = right.vertices.sortedWith(order)

        assertEquals(expected.size, actual.size, "expected $expected, was $actual")
        expected.zip(actual).forEach { (want, got) -> assertNear(want, got) }
    }

    private fun signedArea(polygon: Polygon): Float {
        val points = polygon.vertices
        return points.indices.sumOf { index ->
            val from = points[index]
            val to = points[(index + 1) % points.size]
            (from.x * to.y - to.x * from.y).toDouble()
        }.toFloat() / 2f
    }

    private fun assertNear(expected: Offset, actual: Offset) {
        assertTrue(
            abs(expected.x - actual.x) < TOLERANCE && abs(expected.y - actual.y) < TOLERANCE,
            "expected $expected, was $actual",
        )
    }

    private companion object {
        const val WIDTH = 100
        const val HEIGHT = 200
        const val TOLERANCE = 0.001f
    }
}
