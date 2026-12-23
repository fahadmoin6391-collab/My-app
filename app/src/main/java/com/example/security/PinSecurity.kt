package com.example.security

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

enum class AccessRole(val label: String) {
    OWNER("Owner"),
    CASHIER("Cashier");

    companion object {
        fun fromRaw(raw: String): AccessRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OWNER
    }
}

data class SecuritySettings(
    val lockEnabled: Boolean = false,
    val ownerPinHash: String = "",
    val ownerPinSalt: String = "",
    val loyaltyEnabled: Boolean = true,
    val spendPerPoint: Double = 100.0,
    val pointValue: Double = 1.0,
    val maxRedeemPercent: Double = 50.0,
) {
    val hasOwnerPin: Boolean get() = ownerPinHash.isNotBlank() && ownerPinSalt.isNotBlank()
}

object PinHasher {
    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt.toByteArray(Charsets.UTF_8))
        digest.update(":".toByteArray(Charsets.UTF_8))
        val hashed = digest.digest(pin.trim().toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(hashed, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, salt: String, expectedHash: String): Boolean {
        if (pin.isBlank() || salt.isBlank() || expectedHash.isBlank()) return false
        val actual = hashPin(pin, salt)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8),
        )
    }
}

object SecurityPreferences {
    private const val PREFS_NAME = "billstock_security_prefs"
    private const val KEY_LOCK_ENABLED = "lock_enabled"
    private const val KEY_OWNER_PIN_HASH = "owner_pin_hash"
    private const val KEY_OWNER_PIN_SALT = "owner_pin_salt"
    private const val KEY_LOYALTY_ENABLED = "loyalty_enabled"
    private const val KEY_SPEND_PER_POINT = "spend_per_point"
    private const val KEY_POINT_VALUE = "point_value"
    private const val KEY_MAX_REDEEM_PCT = "max_redeem_percent"

    fun load(context: Context): SecuritySettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return SecuritySettings(
            lockEnabled = prefs.getBoolean(KEY_LOCK_ENABLED, false),
            ownerPinHash = prefs.getString(KEY_OWNER_PIN_HASH, "").orEmpty(),
            ownerPinSalt = prefs.getString(KEY_OWNER_PIN_SALT, "").orEmpty(),
            loyaltyEnabled = prefs.getBoolean(KEY_LOYALTY_ENABLED, true),
            spendPerPoint = prefs.getFloat(KEY_SPEND_PER_POINT, 100f).toDouble().coerceAtLeast(1.0),
            pointValue = prefs.getFloat(KEY_POINT_VALUE, 1f).toDouble().coerceAtLeast(0.1),
            maxRedeemPercent = prefs.getFloat(KEY_MAX_REDEEM_PCT, 50f).toDouble().coerceIn(5.0, 100.0),
        )
    }

    fun setOwnerPin(context: Context, pin: String, enableLock: Boolean = true): SecuritySettings {
        val clean = pin.trim()
        require(clean.length in 4..6 && clean.all { it.isDigit() }) {
            "PIN must be 4 to 6 digits."
        }
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(clean, salt)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_OWNER_PIN_HASH, hash)
            .putString(KEY_OWNER_PIN_SALT, salt)
            .putBoolean(KEY_LOCK_ENABLED, enableLock)
            .apply()
        return load(context)
    }

    fun setLockEnabled(context: Context, enabled: Boolean): SecuritySettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_LOCK_ENABLED, enabled).apply()
        return load(context)
    }

    fun clearOwnerPin(context: Context): SecuritySettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_OWNER_PIN_HASH)
            .remove(KEY_OWNER_PIN_SALT)
            .putBoolean(KEY_LOCK_ENABLED, false)
            .apply()
        return load(context)
    }

    fun saveLoyaltyConfig(
        context: Context,
        enabled: Boolean,
        spendPerPoint: Double,
        pointValue: Double,
        maxRedeemPercent: Double,
    ): SecuritySettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_LOYALTY_ENABLED, enabled)
            .putFloat(KEY_SPEND_PER_POINT, spendPerPoint.coerceAtLeast(1.0).toFloat())
            .putFloat(KEY_POINT_VALUE, pointValue.coerceAtLeast(0.1).toFloat())
            .putFloat(KEY_MAX_REDEEM_PCT, maxRedeemPercent.coerceIn(5.0, 100.0).toFloat())
            .apply()
        return load(context)
    }
}
