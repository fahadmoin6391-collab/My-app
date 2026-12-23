package com.example.data.local

import android.content.Context

/**
 * Lightweight SharedPreferences store for shop header details printed on Cash Memo PDFs
 * and invoices. Mirrors the requested `shop_name`, `shop_address`, and `shop_phone` keys.
 */
data class ShopDetails(
    val shopName: String = DEFAULT_SHOP_NAME,
    val shopAddress: String = DEFAULT_SHOP_ADDRESS,
    val shopPhone: String = DEFAULT_SHOP_PHONE,
) {
    companion object {
        const val DEFAULT_SHOP_NAME = "Mera Business Store"
        const val DEFAULT_SHOP_ADDRESS = "Kanpur, Uttar Pradesh"
        const val DEFAULT_SHOP_PHONE = "+91 9876543210"
    }
}

object ShopPreferences {
    private const val PREFS_NAME = "billstock_shop_prefs"
    private const val KEY_SHOP_NAME = "shop_name"
    private const val KEY_SHOP_ADDRESS = "shop_address"
    private const val KEY_SHOP_PHONE = "shop_phone"

    fun load(context: Context): ShopDetails {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ShopDetails(
            shopName = prefs.getString(KEY_SHOP_NAME, null)?.takeIf { it.isNotBlank() }
                ?: ShopDetails.DEFAULT_SHOP_NAME,
            shopAddress = prefs.getString(KEY_SHOP_ADDRESS, null)?.takeIf { it.isNotBlank() }
                ?: ShopDetails.DEFAULT_SHOP_ADDRESS,
            shopPhone = prefs.getString(KEY_SHOP_PHONE, null)?.takeIf { it.isNotBlank() }
                ?: ShopDetails.DEFAULT_SHOP_PHONE,
        )
    }

    fun save(
        context: Context,
        shopName: String,
        shopAddress: String,
        shopPhone: String,
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_SHOP_NAME, shopName.trim())
            .putString(KEY_SHOP_ADDRESS, shopAddress.trim())
            .putString(KEY_SHOP_PHONE, shopPhone.trim())
            .apply()
    }
}
