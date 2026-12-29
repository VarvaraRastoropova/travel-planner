package ru.travelplanner.client

import android.os.Bundle
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import com.yandex.mapkit.MapKitFactory
import ru.travelplanner.client.platform.AndroidServices
import ru.travelplanner.client.presentation.App

class MainActivity : ComponentActivity() {
    private lateinit var platform: AndroidServices
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        platform.permissionChanged()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        MapKitFactory.initialize(this)
        platform = AndroidServices(this) { permissions.launch(it) }
        setContent { App(platform) }
    }

    override fun onStart() {
        super.onStart()
        MapKitFactory.getInstance().onStart()
    }

    override fun onResume() {
        super.onResume()
        if (::platform.isInitialized) platform.resume()
    }

    override fun onStop() {
        platform.pause()
        MapKitFactory.getInstance().onStop()
        super.onStop()
    }
}
