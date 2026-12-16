package app.mysalio.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.mysalio.android.ui.Appearance
import app.mysalio.android.ui.Device
import app.mysalio.android.ui.MySalioApp
import app.mysalio.android.ui.MySalioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MySalioApplication
        Appearance.init(this)
        Device.init(this)
        setContent { MySalioTheme { MySalioApp(app) } }
    }

    override fun onStart() {
        super.onStart()
        // Back in front: today may have changed overnight, and unsynced changes can go now
        (application as MySalioApplication).onForeground()
    }
}
