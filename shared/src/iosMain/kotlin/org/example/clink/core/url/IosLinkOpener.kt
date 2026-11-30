package org.example.clink.core.url

import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import kotlin.coroutines.resume

class IosLinkOpener : LinkOpener {
    override suspend fun open(url: String): Boolean {
        val nsUrl = NSURL.URLWithString(url) ?: return false
        return suspendCancellableCoroutine { cont ->
            UIApplication.sharedApplication.openURL(nsUrl, emptyMap<Any?, Any>()) { ok -> cont.resume(ok) }
        }
    }
}
