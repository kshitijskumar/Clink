package org.example.clink

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import org.example.clink.feature.share.ShareSheet
import org.example.clink.feature.share.SharedContent

private val SystemChoosers = setOf("android", "com.android.intentresolver")

class ShareActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val content = SharedContent(
            text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
            subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
            senderAppName = senderAppName(),
        )
        setContent {
            SystemBarsEffect(isSystemInDarkTheme())
            ShareSheet(
                container = (application as ClinkApplication).container,
                content = content,
                onSaved = { Toast.makeText(applicationContext, it, Toast.LENGTH_SHORT).show() },
                onClose = ::finish,
            )
        }
    }

    private fun senderAppName(): String? {
        val pkg = referrer?.takeIf { it.scheme == "android-app" }?.host ?: return null
        if (pkg == packageName || pkg in SystemChoosers) return null
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }
}
