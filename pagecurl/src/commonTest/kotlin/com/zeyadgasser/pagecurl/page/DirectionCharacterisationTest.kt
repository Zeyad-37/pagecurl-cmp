package com.zeyadgasser.pagecurl.page

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import com.zeyadgasser.pagecurl.ExperimentalPageCurlApi
import com.zeyadgasser.pagecurl.config.PageCurlConfig
import com.zeyadgasser.pagecurl.utils.rotate
import kotlinx.coroutines.test.runTest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pins the direction of a book that asks for nothing: hinged on the left, next page from the right edge.
 * These expectations must not change when a caller-selected direction is added.
 */
@OptIn(ExperimentalPageCurlApi::class)
class DirectionCharacterisationTest {

    private val size = IntSize(WIDTH, HEIGHT)
    private val pageSize = Size(WIDTH.toFloat(), HEIGHT.toFloat())

    private val left = Edge(Offset(0f, 0f), Offset(0f, 200f))
    private val right = Edge(Offset(100f, 0f), Offset(100f, 200f))

    private val nearLeft = Offset(5f, 100f)
    private val nearRight = Offset(95f, 100f)

    @Test
    fun when_default_drag_starts_then_right_half_is_forward_and_left_half_backward() {
        val interaction = PageCurlConfig.StartEndDragInteraction()

        assertEquals(PageTurn.Forward, startEndDragTurn(interaction, size, nearRight))
        assertEquals(PageTurn.Backward, startEndDragTurn(interaction, size, nearLeft))
    }

    @Test
    fun when_default_drag_ends_on_the_far_half_then_the_turn_succeeds() {
        val interaction = PageCurlConfig.StartEndDragInteraction()

        assertTrue(startEndDragSucceeds(interaction, size, PageTurn.Forward, nearLeft))
        assertTrue(!startEndDragSucceeds(interaction, size, PageTurn.Forward, nearRight))
        assertTrue(startEndDragSucceeds(interaction, size, PageTurn.Backward, nearRight))
        assertTrue(!startEndDragSucceeds(interaction, size, PageTurn.Backward, nearLeft))
    }

    @Test
    fun when_default_gesture_drag_moves_left_then_forward_and_right_then_backward() {
        val interaction = PageCurlConfig.GestureDragInteraction()
        val centre = Offset(50f, 100f)

        assertEquals(PageTurn.Forward, gestureDragTurn(interaction, size, centre, nearLeft))
        assertEquals(PageTurn.Backward, gestureDragTurn(interaction, size, centre, nearRight))
        assertNull(gestureDragTurn(interaction, size, centre, centre))
    }

    @Test
    fun when_default_tap_then_right_half_is_forward_and_left_half_backward() {
        val interaction = PageCurlConfig.TargetTapInteraction()

        assertEquals(PageTurn.Forward, tapTurn(interaction, size, nearRight, true, true))
        assertEquals(PageTurn.Backward, tapTurn(interaction, size, nearLeft, true, true))
        assertNull(tapTurn(interaction, size, nearRight, false, true))
        assertNull(tapTurn(interaction, size, nearLeft, true, false))
    }

    @Test
    fun when_state_is_set_up_then_forward_rests_on_the_right_edge_and_backward_on_the_left() {
        val internal = setUpState()

        assertEquals(left, internal.leftEdge)
        assertEquals(right, internal.rightEdge)
        assertEquals(right, internal.forward.value)
        assertEquals(left, internal.backward.value)
        assertEquals(0f, internal.progress)
    }

    @Test
    fun when_the_forward_fold_is_mid_page_then_progress_is_positive() = runTest {
        val internal = setUpState()

        internal.forward.snapTo(Edge(Offset(25f, 0f), Offset(25f, 200f)))

        assertEquals(0.75f, internal.progress)
    }

    @Test
    fun when_the_backward_fold_is_mid_page_then_progress_is_negative() = runTest {
        val internal = setUpState()

        internal.backward.snapTo(Edge(Offset(25f, 0f), Offset(25f, 200f)))

        assertEquals(-0.25f, internal.progress)
    }

    @Test
    fun when_default_turns_then_next_sweeps_right_to_left_and_prev_left_to_right() {
        val forward = defaultForwardKeyframes(pageSize)
        val backward = defaultBackwardKeyframes(pageSize)
        val middle = Edge(Offset(100f, 100f), Offset(50f, 200f))
        val bottomRight = Edge(Offset(100f, 200f), Offset(100f, 200f))

        assertEquals(TurnKeyframes(from = bottomRight, middle = middle, to = left), forward)
        assertEquals(TurnKeyframes(from = left, middle = middle, to = bottomRight), backward)
    }

    @Test
    fun when_curl_is_at_the_left_edge_then_hidden_and_at_the_right_edge_then_flat() {
        assertEquals(CurlGeometry.Hidden, curlGeometry(pageSize, left.top, left.bottom))
        assertEquals(CurlGeometry.Flat, curlGeometry(pageSize, right.top, right.bottom))
    }

    @Test
    fun when_folded_then_the_flat_part_is_on_the_left_and_the_back_page_comes_from_the_right() {
        val top = Offset(60f, 0f)
        val bottom = Offset(40f, 200f)

        val folded = curlGeometry(pageSize, top, bottom) as CurlGeometry.Folded

        assertNear(listOf(Offset(0f, 0f), top, bottom, Offset(0f, 200f)), folded.front.vertices)
        assertNear(listOf(top, Offset(100f, 0f), Offset(100f, 200f), bottom), folded.back.vertices)
    }

    @Test
    fun when_the_fold_leaves_the_left_side_then_it_is_clamped_to_it() {
        val folded = curlGeometry(pageSize, Offset(-40f, 0f), Offset(20f, 200f)) as CurlGeometry.Folded

        assertNear(Offset(0f, 0f), folded.top)
        assertNear(Offset(20f, 200f), folded.bottom)
    }

    @Test
    fun when_the_finger_drags_from_the_right_then_the_fold_follows_it() {
        val edge = NewEdgeCreator.Default().createNew(size, Offset(100f, 100f), Offset(60f, 100f))

        assertNear(Offset(60f, 60f), edge.top)
        assertNear(Offset(60f, 140f), edge.bottom)
    }

    @Test
    fun when_the_page_edge_is_dragged_from_the_right_then_the_fold_is_half_way_to_that_side() {
        val edge = NewEdgeCreator.PageEdge().createNew(size, Offset(100f, 100f), Offset(60f, 100f))

        assertNear(Offset(80f, 60f), edge.top)
        assertNear(Offset(80f, 140f), edge.bottom)
    }

    @Test
    fun when_the_shadow_offset_is_negative_then_it_falls_to_the_left_on_screen_at_any_fold_angle() {
        val configured = Offset(-5f, 2f)

        listOf(0f, PI.toFloat() / 6, PI.toFloat() / 2, PI.toFloat()).forEach { angle ->
            val inPageSpace = shadowOffsetInPageSpace(configured, angle)
            // What the back-page transform does to it: rotate by the angle, then mirror in x.
            val rotated = inPageSpace.rotate(angle)

            assertNear(configured, Offset(-rotated.x, rotated.y))
        }
    }

    private fun setUpState(): PageCurlState.InternalState {
        val state = PageCurlState(initialCurrent = 1)
        state.setup(count = 3, constraints = Constraints.fixed(WIDTH, HEIGHT))
        return requireNotNull(state.internalState)
    }

    private fun assertNear(expected: List<Offset>, actual: List<Offset>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (want, got) -> assertNear(want, got) }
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
