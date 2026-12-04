package ngga.ring.printer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Touch-friendly POS numeric keypad with configurable quick-cash denomination chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CashNumpad(
    amount: Long,
    onAmountChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    exactAmount: Long? = null,
    quickAmounts: List<Long> = listOf(10_000L, 20_000L, 50_000L, 100_000L),
    currencyPrefix: String = "Rp "
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (exactAmount != null || quickAmounts.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (exactAmount != null && exactAmount > 0L) {
                    Button(
                        onClick = { onAmountChange(exactAmount) },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Uang Pas")
                    }
                }
                quickAmounts.forEach { preset ->
                    FilledTonalButton(
                        onClick = { onAmountChange(amount + preset) },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("+${CurrencyFormatter.format(preset, currencyPrefix)}")
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("C", "0", "⌫")
        )

        rows.forEach { rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowKeys.forEach { key ->
                    OutlinedButton(
                        onClick = {
                            val next = when (key) {
                                "C" -> 0L
                                "⌫" -> amount / 10L
                                else -> {
                                    val digit = key.toLong()
                                    val candidate = amount * 10L + digit
                                    if (candidate >= 0L) candidate else amount
                                }
                            }
                            onAmountChange(next)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(text = key, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
