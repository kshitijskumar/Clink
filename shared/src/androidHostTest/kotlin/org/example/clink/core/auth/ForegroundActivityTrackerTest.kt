package org.example.clink.core.auth

import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame

class ForegroundActivityTrackerTest {

    private class FakeActivity(var focused: Boolean = false)

    @Test
    fun startsEmptyAndClearsOnRemove() {
        val stack = ResumedActivityStack<FakeActivity> { it.focused }
        val first = FakeActivity()

        assertNull(stack.current)

        stack.onResumed(first)
        assertSame(first, stack.current)

        stack.onRemoved(first)
        assertNull(stack.current)
    }

    @Test
    fun overlappingResumesKeepRemainingActivityWhenTopIsRemoved() {
        val stack = ResumedActivityStack<FakeActivity> { it.focused }
        val main = FakeActivity()
        val other = FakeActivity()

        stack.onResumed(main)
        stack.onResumed(other)
        assertSame(other, stack.current)

        stack.onRemoved(other)
        assertSame(main, stack.current)
    }

    @Test
    fun prefersFocusedActivityOverMoreRecentlyResumedUnfocusedActivity() {
        val stack = ResumedActivityStack<FakeActivity> { it.focused }
        val focused = FakeActivity(focused = true)
        val unfocused = FakeActivity(focused = false)

        stack.onResumed(focused)
        stack.onResumed(unfocused)
        assertSame(focused, stack.current)

        focused.focused = false
        assertSame(unfocused, stack.current)
    }

    @Test
    fun reResumingMovesActivityToEndWithoutDuplicating() {
        val stack = ResumedActivityStack<FakeActivity> { it.focused }
        val first = FakeActivity()
        val second = FakeActivity()

        stack.onResumed(first)
        stack.onResumed(second)
        stack.onResumed(first)
        assertSame(first, stack.current)

        stack.onRemoved(first)
        assertSame(second, stack.current)
    }

    @Test
    fun removingUnknownActivityDoesNotDisturbCurrent() {
        val stack = ResumedActivityStack<FakeActivity> { it.focused }
        val active = FakeActivity()
        val unknown = FakeActivity()

        stack.onResumed(active)
        stack.onRemoved(unknown)
        assertSame(active, stack.current)
    }
}
