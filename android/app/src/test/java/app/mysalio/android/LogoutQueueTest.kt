package app.mysalio.android

import app.mysalio.android.sync.ApiException
import app.mysalio.android.sync.LogoutQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Signing out while offline: what's tried again, and the queue file. Made-up tokens only. */
class LogoutQueueTest {
    @Test
    fun onlyConnectionAndServerProblemsAreTriedAgain() {
        assertTrue(LogoutQueue.worthRetrying(ApiException(0, "Can't reach MySalio.")))
        assertTrue(LogoutQueue.worthRetrying(ApiException(503, "Busy")))
        assertFalse(LogoutQueue.worthRetrying(ApiException(401, "Already signed out")))
        assertFalse(LogoutQueue.worthRetrying(IllegalStateException()))
        assertFalse(LogoutQueue.worthRetrying(null))
    }

    @Test
    fun theQueueSurvivesARestartKeepsTheNewestAndHasNoRepeats() {
        var q = emptyList<LogoutQueue.Item>()
        q = LogoutQueue.add(q, LogoutQueue.Item("tok-a", "push-1"))
        q = LogoutQueue.add(q, LogoutQueue.Item("tok-b", null))
        q = LogoutQueue.add(q, LogoutQueue.Item("tok-a", "push-1")) // tried again while still queued
        assertEquals(listOf("tok-b", "tok-a"), q.map { it.token })
        assertEquals(q, LogoutQueue.read(LogoutQueue.write(q)))
        repeat(10) { q = LogoutQueue.add(q, LogoutQueue.Item("t$it", null)) }
        assertEquals(LogoutQueue.MAX, q.size)
        assertEquals("t9", q.last().token)
        assertEquals(emptyList<LogoutQueue.Item>(), LogoutQueue.read("""[{"token":""},{"push":"x"},"junk"]"""))
    }
}
