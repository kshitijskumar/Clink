package org.example.clink

import android.content.ComponentName
import android.os.Bundle
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import org.example.clink.core.auth.AndroidIdentityVerifier
import org.example.clink.core.di.AppContainer
import org.example.clink.core.url.AndroidLinkActions
import org.example.clink.data.db.createAndroidSqlDriver

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            SystemBarsEffect(isSystemInDarkTheme())
            App(
                (application as ClinkApplication).container,
                showMessage = { Toast.makeText(applicationContext, it, Toast.LENGTH_SHORT).show() },
                showLongMessage = { Toast.makeText(applicationContext, it, Toast.LENGTH_LONG).show() },
            )
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    val context = LocalContext.current
    App(
        AppContainer(
            createAndroidSqlDriver(context),
            AndroidLinkActions(context, ComponentName(context, ShareActivity::class.java)),
            AndroidIdentityVerifier(context) { null },
        ),
        showMessage = {},
        showLongMessage = {},
    )
}