package com.example

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

object OnboardingPrefs {
    private const val PREF_NAME = "pulseir_onboarding"
    private const val KEY_FREE_SEEN = "seen_free_guide"
    private const val KEY_PRO_SEEN = "seen_pro_guide"

    fun hasSeenGuide(context: Context, isPro: Boolean): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return if (isPro) prefs.getBoolean(KEY_PRO_SEEN, false)
        else prefs.getBoolean(KEY_FREE_SEEN, false)
    }

    fun markGuideSeen(context: Context, isPro: Boolean) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(if (isPro) KEY_PRO_SEEN else KEY_FREE_SEEN, true).apply()
    }

    fun resetGuides(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }
}

@Composable
fun AppOnboardingDialog(
    isPro: Boolean,
    onDismiss: () -> Unit,
    onUpgradeClick: () -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isPro) "PulseIR Pro Mode-e Swagotom!" else "PulseIR-e Swagotom (Free Mode)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isPro) {
                    Text("Apnar Pro Mode active ache! Ekhane ja-ja paben:")
                    Text("• Ads-free experience: Kono Banner ad dekhabe na.")
                    Text("• IR / Wi-Fi / Bluetooth: Shob device unrestricted control korun.")
                    Text("• Premium Features: Shob pro remote o brand unlock ache.")
                } else {
                    Text("Apni ekhon Free Mode use korchen. Kibhabe use korben:")
                    Text("• 1. Device Select korun: TV, AC ba Box beche nin.")
                    Text("• 2. Control korun: Phone-er IR blaster device-er dike dhore button chapun (Wi-Fi/BT-o cholbe).")
                    Text("• 3. Free Pro Trial: Chhoto ekta Video Ad dekhe 24 ghontar jonno Pro unlock korun.")
                    Text("• 4. Lifetime Pro: Ekbar ₹99 dile Ads off o shob Pro feature lifetime paben!")
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(if (isPro) "Bujhechi, Shuru Kori" else "Free-te Shuru Kori")
            }
        },
        dismissButton = {
            if (!isPro) {
                TextButton(onClick = {
                    onDismiss()
                    onUpgradeClick()
                }) {
                    Text("₹99 Pro Nin")
                }
            }
        }
    )
}
