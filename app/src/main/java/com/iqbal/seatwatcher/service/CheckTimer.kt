package com.iqbal.seatwatcher.service

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Waits for the next check. Two things can end the wait early:
 *  - [kick]: something changed (login finished, watch edited), so check now.
 *  - [tick]: the wake-up alarm fired. It only makes the timer look at the clock again, because the
 *    coroutine's own timer stands still while the phone sleeps. A late tick for a check that already
 *    ran is therefore ignored; it can't cause an extra check or cut a backoff short.
 */
class CheckTimer(private val clock: () -> Long) {
    private val kicks = Channel<Unit>(Channel.CONFLATED)
    private val ticks = Channel<Unit>(Channel.CONFLATED)

    fun kick() { kicks.trySend(Unit) }
    fun tick() { ticks.trySend(Unit) }

    /** Drops signals left over from an earlier run of the service. */
    fun clear() {
        kicks.tryReceive()
        ticks.tryReceive()
    }

    /** Returns true if kicked, false once [dueAt] (in [clock] time) has been reached. */
    suspend fun awaitDue(dueAt: Long): Boolean {
        while (true) {
            val left = dueAt - clock()
            if (left <= 0) return false
            val kicked = withTimeoutOrNull(left) {
                select<Boolean> {
                    kicks.onReceive { true }
                    ticks.onReceive { false }
                }
            }
            if (kicked == true) return true
        }
    }
}
