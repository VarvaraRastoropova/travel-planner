package ru.travelplanner.client.platform

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import ru.travelplanner.client.data.RoutePoint
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AndroidServices(private val activity: Activity, private val askPermissions: (Array<String>) -> Unit) : PlatformServices {
    override val defaultServerUrl = "http://10.0.2.2:8080"
    private val preferences = activity.getSharedPreferences("travel", Context.MODE_PRIVATE)
    private val manager = activity.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var onLocation: ((RoutePoint) -> Unit)? = null
    private var onError: ((String) -> Unit)? = null
    private var tracking = false
    private var active = true
    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            onLocation?.invoke(RoutePoint(location.latitude, location.longitude))
        }
        override fun onProviderDisabled(provider: String) {
            if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER) && !manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                onError?.invoke("Определение местоположения выключено. Включите его в настройках телефона.")
            }
        }
    }

    override fun requestLocationPermission() {
        if (!hasPermission()) askPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    private fun hasPermission(): Boolean = activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    override fun startLocationUpdates(onLocation: (RoutePoint) -> Unit, onError: (String) -> Unit) {
        this.onLocation = onLocation
        this.onError = onError
        tracking = true
        subscribe()
    }

    fun permissionChanged() { if (tracking) subscribe() }
    fun resume() { active = true; if (tracking) subscribe() }
    fun pause() { active = false; manager.removeUpdates(listener) }

    private fun subscribe() {
        manager.removeUpdates(listener)
        if (!active) return
        if (!hasPermission()) {
            onError?.invoke("Нет доступа к геопозиции. Разрешите его в настройках или укажите город вручную.")
            return
        }
        var subscribed = false
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            if (!manager.isProviderEnabled(provider)) continue
            try {
                manager.requestLocationUpdates(provider, 3000L, 5f, listener, Looper.getMainLooper())
                manager.getLastKnownLocation(provider)?.takeIf { System.currentTimeMillis() - it.time < 120_000 }?.let(listener::onLocationChanged)
                subscribed = true
            } catch (_: SecurityException) {
                onError?.invoke("Не удалось получить геопозицию. Проверьте разрешения приложения.")
            }
        }
        if (!subscribed) onError?.invoke("Определение местоположения выключено. Включите его в настройках телефона.")
    }

    override fun stopLocationUpdates() {
        tracking = false
        manager.removeUpdates(listener)
        onLocation = null
        onError = null
    }

    override fun openSettings() {
        activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}")))
    }

    override fun read(key: String): String? {
        val value = preferences.getString(key, null) ?: return null
        if (key != "token") return value
        return runCatching {
            val bytes = Base64.decode(value, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
        }.getOrNull()
    }

    override fun write(key: String, value: String?) {
        if (value == null) {
            preferences.edit().remove(key).apply()
            return
        }
        val stored = if (key == "token") {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        } else value
        preferences.edit().putString(key, stored).apply()
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("travel-token", null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("travel-token", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
}
