package com.iqbal.seatwatcher.service

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckTimerTest {
    private fun now() = System.nanoTime() / 1_000_000

    @Test fun lateAlarmDoesNotCauseAnExtraCheck() = runBlocking {
        val t = CheckTimer(::now)
        t.tick() // left over from the check that just ran
        val start = now()
        assertFalse(t.awaitDue(start + 300))
        assertTrue("returned after ${now() - start} ms", now() - start >= 300)
    }

    @Test fun kickEndsTheWaitEarly() = runBlocking {
        val t = CheckTimer(::now)
        val start = now()
        launch { delay(50); t.kick() }
        assertTrue(t.awaitDue(start + 10_000))
        assertTrue(now() - start < 5_000)
    }

    @Test fun alarmWakesTheTimerAfterThePhoneSlept() = runBlocking {
        var clock = 0L
        val t = CheckTimer { clock }
        val start = now()
        launch { delay(50); clock = 60_000; t.tick() } // the clock jumped while the CPU was asleep
        assertFalse(t.awaitDue(60_000))
        assertTrue(now() - start < 5_000)
    }

    @Test fun clearDropsOldSignals() = runBlocking {
        val t = CheckTimer(::now)
        t.kick(); t.tick(); t.clear()
        assertFalse(t.awaitDue(now() + 100))
    }
}
