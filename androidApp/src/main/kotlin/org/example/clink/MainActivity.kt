package org.example.clink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import org.example.clink.core.di.AppContainer
import org.example.clink.data.db.createAndroidSqlDriver

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            App((application as ClinkApplication).container)
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App(AppContainer(createAndroidSqlDriver(LocalContext.current)))
}