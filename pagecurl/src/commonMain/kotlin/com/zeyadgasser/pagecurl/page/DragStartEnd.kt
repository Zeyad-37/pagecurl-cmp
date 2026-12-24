// Forked from oleksandrbalan/pagecurl v1.5.1 (Apache-2.0).
// Changes vs upstream: the choice of turn moved to TurnZones.kt and follows PageCurlConfig.bindingSide.
package com.zeyadgasser.pagecurl.page

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import com.zeyadgasser.pagecurl.ExperimentalPageCurlApi
import com.zeyadgasser.pagecurl.config.PageCurlConfig
import com.zeyadgasser.pagecurl.config.PageCurlConfig.DragInteraction.PointerBehavior
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@ExperimentalPageCurlApi
internal fun Modifier.dragStartEnd(
    dragInteraction: PageCurlConfig.StartEndDragInteraction,
    state: PageCurlState.InternalState,
    enabledForward: Boolean,
    enabledBackward: Boolean,
    scope: CoroutineScope,
    onChange: (Int) -> Unit,
): Modifier = this.composed {
    val isEnabledForward = rememberUpdatedState(enabledForward)
    val isEnabledBackward = rememberUpdatedState(enabledBackward)

    pointerInput(state) {
        val forwardConfig = DragConfig(
            edge = state.forward,
            start = state.forwardRest,
            end = state.backwardRest,
            isEnabled = { isEnabledForward.value },
            isDragSucceed = { _, end ->
                startEndDragSucceeds(dragInteraction, size, PageTurn.Forward, end, state.bindingSide)
            },
            onChange = { onChange(+1) }
        )
        val backwardConfig = DragConfig(
            edge = state.backward,
            start = state.backwardRest,
            end = state.forwardRest,
            isEnabled = { isEnabledBackward.value },
            isDragSucceed = { _, end ->
                startEndDragSucceeds(dragInteraction, size, PageTurn.Backward, end, state.bindingSide)
            },
            onChange = { onChange(-1) }
        )

        detectCurlGestures(
            scope = scope,
            newEdgeCreator = when (dragInteraction.pointerBehavior) {
                PointerBehavior.Default -> NewEdgeCreator.Default()
                PointerBehavior.PageEdge -> NewEdgeCreator.PageEdge()
            },
            bindingSide = state.bindingSide,
            getConfig = { start, _ ->
                val config = when (startEndDragTurn(dragInteraction, size, start, state.bindingSide)) {
                    PageTurn.Forward -> forwardConfig
                    PageTurn.Backward -> backwardConfig
                    null -> null
                }

                if (config != null) {
                    scope.launch {
                        state.animateJob?.cancel()
                        state.reset()
                    }
                }

                config
            },
        )
    }
}
