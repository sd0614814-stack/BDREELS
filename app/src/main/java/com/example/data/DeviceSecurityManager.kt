package com.example.data

import android.content.Context
import android.os.Build
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

/**
 * Manages device authorization identity, optional local 4-digit PIN lock,
 * and optional user-configured D:\ PC LAN companion server settings.
 */
class DeviceSecurityManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val deviceId: String
        get() {
            val existing = prefs.getString(KEY_DEVICE_ID, null)
            if (!existing.isNullOrBlank()) return existing
            val generated = "dev_" + UUID.randomUUID().toString().replace("-", "").take(16)
            prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
            return generated
        }

    val manufacturer: String
        get() = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }.ifBlank { "Android" }.take(60)

    val model: String
        get() = Build.MODEL.orEmpty().ifBlank { "Device" }.take(80)

    val androidVersion: String
        get() = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT}".take(30)

    val deviceDisplayName: String
        get() = "$manufacturer $model".trim().take(100)

    fun isPinEnabled(): Boolean =
        !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    fun setPin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be 4 digits" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()
        val hash = hashWithSalt(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .apply()
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val expected = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return hashWithSalt(pin, salt) == expected
    }

    fun getLocalLanServerUrl(): String =
        prefs.getString(KEY_LAN_URL, "") ?: ""

    fun setLocalLanServerUrl(url: String) {
        prefs.edit().putString(KEY_LAN_URL, url.trim()).apply()
    }

    fun getLocalQuotaGb(): Int =
        prefs.getInt(KEY_QUOTA_GB, DEFAULT_SERVER_QUOTA_GB).coerceIn(1, 2000)

    fun setLocalQuotaGb(gb: Int) {
        prefs.edit().putInt(KEY_QUOTA_GB, gb.coerceIn(1, 2000)).apply()
    }

    fun getMobileQuotaGb(): Int =
        prefs.getInt(KEY_MOBILE_QUOTA_GB, DEFAULT_MOBILE_SERVER_QUOTA_GB).coerceIn(1, 100)

    fun setMobileQuotaGb(gb: Int) {
        prefs.edit().putInt(KEY_MOBILE_QUOTA_GB, gb.coerceIn(1, 100)).apply()
    }

    private fun hashWithSalt(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    companion object {
        private const val PREFS_NAME = "bd6shorts_device_security"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_LAN_URL = "lan_server_url"
        private const val KEY_QUOTA_GB = "quota_gb"
        private const val KEY_MOBILE_QUOTA_GB = "mobile_quota_gb"
    }
}
