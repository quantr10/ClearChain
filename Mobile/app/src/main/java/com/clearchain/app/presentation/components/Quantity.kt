package com.clearchain.app.presentation.components

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.clearchain.app.R
import java.text.NumberFormat

/*
 * Quantities in the app's language. Units are stored as the English text picked on the listing form ("kg",
 * "pieces"). The inventory screens and the QR label show them through [quantityText]; Cart, requests, Browse,
 * My listings and the dashboards still show the stored unit and should move to it.
 */

/** Stored units that are words, each with its plural in both languages. Symbols such as "kg" read the same. */
private val UnitWords: Map<String, Int> = mapOf(
    "pieces" to R.plurals.unit_pieces,
    "boxes" to R.plurals.unit_boxes,
    "bags" to R.plurals.unit_bags
)

/** The plural count that makes English pick "other" for a fraction ("2.5 pieces"). */
private const val FRACTION_PLURAL_COUNT = 2

/** A quantity and its unit in the app's language: "2 kg", "2.5 kg", "1 piece", "5 cái". */
@Composable
fun quantityText(quantity: Double, unit: String): String {
    // Read so the text is rebuilt when the language changes.
    LocalConfiguration.current
    return quantityText(LocalContext.current, quantity, unit)
}

/** [quantityText] outside composition, for text a service or a ViewModel builds. */
fun quantityText(context: Context, quantity: Double, unit: String): String {
    val isWhole = quantity % 1.0 == 0.0
    val number = if (isWhole) {
        quantity.toLong().toString()
    } else {
        NumberFormat.getNumberInstance(context.resources.configuration.locales[0])
            .apply { maximumFractionDigits = 2 }
            .format(quantity)
    }
    val trimmed = unit.trim()
    if (trimmed.isEmpty()) return number

    @PluralsRes val plural = UnitWords.entries.firstOrNull { it.key.equals(trimmed, ignoreCase = true) }?.value
    if (plural == null) return "$number $trimmed"

    val count = if (isWhole) quantity.toLong().coerceIn(0L, Int.MAX_VALUE.toLong()).toInt() else FRACTION_PLURAL_COUNT
    return context.resources.getQuantityString(plural, count, number)
}

/** [quantityText] for a whole quantity. */
@Composable
fun quantityText(quantity: Int, unit: String): String = quantityText(quantity.toDouble(), unit)
