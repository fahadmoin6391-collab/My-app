package com.example.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Loyalty
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.ShopPreferences
import com.example.data.model.BusinessProfile
import com.example.security.SecuritySettings
import com.example.upi.UpiListenerService

@Composable
fun StoreSettingsSheet(
    profile: BusinessProfile?,
    onSave: (
        companyName: String,
        ownerName: String,
        phone: String,
        email: String,
        address: String,
        taxId: String,
        currencySymbol: String,
        invoicePrefix: String,
        defaultTaxRate: Double,
        footerNote: String,
    ) -> Unit,
    securitySettings: SecuritySettings = SecuritySettings(),
    onSetOwnerPin: (String) -> Unit = {},
    onToggleLockEnabled: (Boolean) -> Unit = {},
    onClearOwnerPin: () -> Unit = {},
    onLockNow: () -> Unit = {},
    onSaveLoyaltyConfig: (enabled: Boolean, spendPerPoint: Double, pointValue: Double, maxRedeemPercent: Double) -> Unit = { _, _, _, _ -> },
) {
    val context = LocalContext.current
    val savedShop = remember { ShopPreferences.load(context) }

    var companyName by remember(profile?.companyName) {
        mutableStateOf(profile?.companyName?.takeIf { it.isNotBlank() } ?: savedShop.shopName)
    }
    var address by remember(profile?.address) {
        mutableStateOf(profile?.address?.takeIf { it.isNotBlank() } ?: savedShop.shopAddress)
    }
    var phone by remember(profile?.phone) {
        mutableStateOf(profile?.phone?.takeIf { it.isNotBlank() } ?: savedShop.shopPhone)
    }
    var ownerName by remember(profile?.ownerName) { mutableStateOf(profile?.ownerName.orEmpty()) }
    var email by remember(profile?.email) { mutableStateOf(profile?.email.orEmpty()) }
    var taxId by remember(profile?.taxId) { mutableStateOf(profile?.taxId.orEmpty()) }
    var currencySymbol by remember(profile?.currencySymbol) { mutableStateOf(profile?.currencySymbol ?: "₹") }
    var invoicePrefix by remember(profile?.invoicePrefix) { mutableStateOf(profile?.invoicePrefix ?: "INV") }
    var defaultTaxText by remember(profile?.defaultTaxRate) { mutableStateOf((profile?.defaultTaxRate ?: 0.0).toString()) }
    var footerNote by remember(profile?.footerNote) {
        mutableStateOf(profile?.footerNote ?: "Thank you for your business!")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Shop Settings",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Cash Memo / Bill Details",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = "These details are saved permanently on your device and printed at the top of every Cash Memo PDF receipt.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
        }

        // Primary Shop Details (shared to Cash Memo PDF via SharedPreferences + SQLite)
        OutlinedTextField(
            value = companyName,
            onValueChange = { companyName = it; errorMsg = null },
            label = { Text("Shop / Business Name *") },
            leadingIcon = { Icon(Icons.Rounded.Storefront, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_company_name_input"),
        )
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Shop Address") },
            leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_shop_address_input"),
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Mobile Number") },
            leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_shop_phone_input"),
        )

        Button(
            onClick = {
                val cleanName = companyName.trim()
                val tax = defaultTaxText.toDoubleOrNull() ?: 0.0
                when {
                    cleanName.isBlank() -> errorMsg = "Shop / business name is required."
                    tax < 0.0 || tax > 100.0 -> errorMsg = "Tax rate must be between 0% and 100%."
                    else -> onSave(
                        cleanName,
                        ownerName,
                        phone.trim(),
                        email,
                        address.trim(),
                        taxId,
                        currencySymbol,
                        invoicePrefix.ifBlank { "INV" },
                        tax,
                        footerNote,
                    )
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_settings_button"),
        ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Save Shop Details")
        }

        if (errorMsg != null) {
            Text(
                text = errorMsg.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        val lifecycleOwner = LocalLifecycleOwner.current
        var upiAccessEnabled by remember {
            mutableStateOf(UpiListenerService.isNotificationAccessEnabled(context))
        }
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    upiAccessEnabled = UpiListenerService.isNotificationAccessEnabled(context)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (upiAccessEnabled) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = if (upiAccessEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (upiAccessEnabled) "UPI Payment Alerts: Active" else "UPI Payment Alerts: Off",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "Allow notification access so BillStock can automatically alert you when a UPI payment notification arrives.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { UpiListenerService.openNotificationAccessSettings(context) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("upi_notification_access_button"),
                ) {
                    Text(if (upiAccessEnabled) "Manage Notification Access" else "Enable Notification Access")
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        Text(
            text = "Invoice & Tax Options",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = ownerName,
                onValueChange = { ownerName = it },
                label = { Text("Owner Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = taxId,
                onValueChange = { taxId = it },
                label = { Text("Tax / GST ID") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Business Email") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Currency Symbol",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("₹", "$", "€", "£", "AED ", "Rs.").forEach { sym ->
                    FilterChip(
                        selected = currencySymbol == sym,
                        onClick = { currencySymbol = sym },
                        label = { Text(sym.trim()) },
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = invoicePrefix,
                onValueChange = { invoicePrefix = it.uppercase().take(16) },
                label = { Text("Invoice Prefix") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = defaultTaxText,
                onValueChange = { defaultTaxText = it },
                label = { Text("Default Tax %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedTextField(
            value = footerNote,
            onValueChange = { footerNote = it },
            label = { Text("PDF Footer / Terms") },
            maxLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        // Security & Staff Roles (Owner PIN)
        var newPinText by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "PIN App Lock & Roles",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Text(
                    text = if (securitySettings.hasOwnerPin) {
                        "Owner PIN is active. Set Cashier PINs in Expenses & Staff to restrict profit, reports, and settings."
                    } else {
                        "Set a 4–6 digit Owner PIN to protect profits, payroll, suppliers, and settings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newPinText,
                        onValueChange = {
                            if (it.length <= 6 && it.all { c -> c.isDigit() }) {
                                newPinText = it
                                pinError = null
                            }
                        },
                        label = { Text(if (securitySettings.hasOwnerPin) "New Owner PIN" else "Set Owner PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_owner_pin_input"),
                    )
                    Button(
                        onClick = {
                            if (newPinText.length !in 4..6) {
                                pinError = "Enter 4 to 6 digits."
                            } else {
                                onSetOwnerPin(newPinText)
                                newPinText = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("settings_save_owner_pin_button"),
                    ) {
                        Text("Save PIN")
                    }
                }
                if (pinError != null) {
                    Text(pinError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (securitySettings.hasOwnerPin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Require PIN on launch", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = securitySettings.lockEnabled,
                            onCheckedChange = onToggleLockEnabled,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onLockNow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_lock_now_button"),
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lock Now")
                        }
                        TextButton(
                            onClick = onClearOwnerPin,
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Remove PIN", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Loyalty Points Rules
        var loyaltyEnabled by remember(securitySettings.loyaltyEnabled) { mutableStateOf(securitySettings.loyaltyEnabled) }
        var spendPerPointText by remember(securitySettings.spendPerPoint) {
            mutableStateOf(securitySettings.spendPerPoint.toInt().toString())
        }
        var pointValueText by remember(securitySettings.pointValue) {
            mutableStateOf(securitySettings.pointValue.toString())
        }
        var maxRedeemText by remember(securitySettings.maxRedeemPercent) {
            mutableStateOf(securitySettings.maxRedeemPercent.toInt().toString())
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Loyalty,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Loyalty Points Program",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                    Switch(
                        checked = loyaltyEnabled,
                        onCheckedChange = { loyaltyEnabled = it },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = spendPerPointText,
                        onValueChange = { spendPerPointText = it },
                        label = { Text("Spend/pt ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = pointValueText,
                        onValueChange = { pointValueText = it },
                        label = { Text("1 pt Value") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = maxRedeemText,
                        onValueChange = { maxRedeemText = it },
                        label = { Text("Max %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.8f),
                    )
                }
                OutlinedButton(
                    onClick = {
                        onSaveLoyaltyConfig(
                            loyaltyEnabled,
                            spendPerPointText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0,
                            pointValueText.toDoubleOrNull()?.coerceAtLeast(0.1) ?: 1.0,
                            maxRedeemText.toDoubleOrNull()?.coerceIn(5.0, 100.0) ?: 50.0,
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_loyalty_config_button"),
                ) {
                    Text("Save Loyalty Rules")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
