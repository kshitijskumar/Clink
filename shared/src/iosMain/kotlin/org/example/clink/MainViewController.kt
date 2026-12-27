package org.example.clink

import androidx.compose.ui.window.ComposeUIViewController
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import org.example.clink.core.auth.IosIdentityVerifier
import org.example.clink.core.di.AppContainer
import org.example.clink.core.url.IosLinkActions
import org.example.clink.data.db.ClinkDatabase
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController {
    lateinit var controller: UIViewController
    val container = AppContainer(
        NativeSqliteDriver(ClinkDatabase.Schema, "clink.db"),
        IosLinkActions { controller },
        IosIdentityVerifier(),
    )
    controller = ComposeUIViewController {
        App(container, showMessage = { text ->
            val alert = UIAlertController.alertControllerWithTitle(text, null, UIAlertControllerStyleAlert)
            alert.addAction(UIAlertAction.actionWithTitle("OK", UIAlertActionStyleDefault, null))
            controller.presentViewController(alert, animated = true, completion = null)
        })
    }
    return controller
}
