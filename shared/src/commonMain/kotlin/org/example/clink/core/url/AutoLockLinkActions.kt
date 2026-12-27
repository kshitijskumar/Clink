package org.example.clink.core.url

import org.example.clink.data.links.AutoLock

/** Tells [autoLock] when [delegate] sends the user to another app. */
class AutoLockLinkActions(
    private val delegate: LinkActions,
    private val autoLock: AutoLock,
) : LinkActions {
    override suspend fun open(url: String): Boolean =
        delegate.open(url).also { opened -> if (opened) autoLock.openedOtherApp() }

    override fun share(url: String, title: String) {
        delegate.share(url, title)
        autoLock.openedOtherApp()
    }

    override fun copy(url: String) = delegate.copy(url)
}
