package org.example.clink

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.PowerManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.example.clink.feature.share.ShareSheet
import org.example.clink.feature.share.ShareSheetIntent
import org.example.clink.feature.share.ShareSheetViewModel
import org.example.clink.feature.share.SharedContent

private val SystemChoosers = setOf("android", "com.android.intentresolver")

// A FragmentActivity so that it can host the phone's check.
class ShareActivity : FragmentActivity() {
    private val viewModel: ShareSheetViewModel by viewModels {
        viewModelFactory {
            initializer {
                val container = (application as ClinkApplication).container
                ShareSheetViewModel(
                    sharedContent(), container.savedLinkStore, container.observeVisibleLibrary, container.identityVerifier,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            SystemBarsEffect(isSystemInDarkTheme())
            ShareSheet(
                viewModel = viewModel,
                onSaved = { Toast.makeText(applicationContext, it, Toast.LENGTH_SHORT).show() },
                onClose = ::finish,
            )
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onIntent(ShareSheetIntent.Resumed)
    }

    // The sheet can still be open behind the PIN screen or the phone's settings when the next share arrives.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.onIntent(ShareSheetIntent.Reshared(sharedContent()))
    }

    // Leaving the sheet closes it. The screen turning off only locks it again.
    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        if (!getSystemService(PowerManager::class.java).isInteractive) {
            viewModel.onIntent(ShareSheetIntent.ScreenTurnedOff)
        } else if (!viewModel.state.value.staysWhenHidden) {
            finish()
        }
    }

    private fun sharedContent() = SharedContent(
        text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
        subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString(),
        senderAppName = senderAppName(),
    )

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
