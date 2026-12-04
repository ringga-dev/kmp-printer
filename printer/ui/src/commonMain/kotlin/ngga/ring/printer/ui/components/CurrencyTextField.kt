package ngga.ring.printer.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType

/**
 * Pure-Kotlin integer currency formatting helper (e.g., `150000L` -> `"Rp 150.000"`).
 */
object CurrencyFormatter {
    fun format(
        amount: Long,
        currencyPrefix: String = "Rp ",
        thousandSeparator: Char = '.'
    ): String {
        val negative = amount < 0
        val digits = kotlin.math.abs(amount).toString()
        val grouped = buildString(digits.length + digits.length / 3) {
            for (i in digits.indices) {
                if (i > 0 && (digits.length - i) % 3 == 0) {
                    append(thousandSeparator)
                }
                append(digits[i])
            }
        }
        return if (negative) "-$currencyPrefix$grouped" else "$currencyPrefix$grouped"
    }

    fun parseDigits(input: String): Long {
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty()) return 0L
        return digits.toLongOrNull() ?: Long.MAX_VALUE
    }
}

/**
 * Material 3 numeric currency input field tailored for POS checkout screens.
 */
@Composable
fun CurrencyTextField(
    value: Long,
    onValueChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Nominal",
    currencyPrefix: String = "Rp ",
    thousandSeparator: Char = '.',
    enabled: Boolean = true
) {
    val displayText = if (value == 0L) "" else CurrencyFormatter.format(value, "", thousandSeparator)

    OutlinedTextField(
        value = displayText,
        onValueChange = { raw ->
            onValueChange(CurrencyFormatter.parseDigits(raw))
        },
        label = { Text(label) },
        prefix = { Text(currencyPrefix) },
        placeholder = { Text("0") },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth()
    )
}
