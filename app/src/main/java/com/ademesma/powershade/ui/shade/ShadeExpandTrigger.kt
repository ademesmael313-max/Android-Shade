package com.ademesma.powershade.ui.shade

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Bridge between the imperative window layer ([com.ademesma.powershade.panel.ShadeWindowManager])
 * and the declarative Compose panel.
 *
 * The window manager needs to say "open" from outside composition (a broadcast, a
 * tile tap, the accessibility service), while the panel owns the actual animation.
 * A shared flow with a replay-free, conflated buffer does exactly that.
 */
class ShadeExpandTrigger {

    private val _events = MutableSharedFlow<Event>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    val events: SharedFlow<Event> = _events

    fun requestExpand() {
        _events.tryEmit(Event.EXPAND)
    }

    fun requestCollapse() {
        _events.tryEmit(Event.COLLAPSE)
    }

    fun requestToggle() {
        _events.tryEmit(Event.TOGGLE)
    }

    /** No-op hook kept for symmetry with teardown code paths. */
    fun cancel() = Unit

    enum class Event { EXPAND, COLLAPSE, TOGGLE }
}
