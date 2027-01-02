package org.example.clink.core.url

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import kotlin.coroutines.resume

class IosLinkActions(private val presenter: () -> UIViewController) : LinkActions {
    override suspend fun open(url: String): Boolean {
        val nsUrl = NSURL.URLWithString(url) ?: return false
        return suspendCancellableCoroutine { cont ->
            UIApplication.sharedApplication.openURL(nsUrl, emptyMap<Any?, Any>()) { ok -> cont.resume(ok) }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun share(url: String, title: String) {
        val item: Any = NSURL.URLWithString(url) ?: url
        val vc = UIActivityViewController(listOf(item), null)
        val host = presenter()
        vc.popoverPresentationController?.let {
            it.sourceView = host.view
            val (width, height) = host.view.bounds.useContents { size.width to size.height }
            it.sourceRect = CGRectMake(width / 2, height / 2, 0.0, 0.0)
            it.permittedArrowDirections = 0uL
        }
        host.presentViewController(vc, animated = true, completion = null)
    }

    override fun copy(url: String) {
        UIPasteboard.generalPasteboard.string = url
    }
}
