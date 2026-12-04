package ngga.ring.printer_esc_pos.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ngga.ring.printer.ui.components.CashNumpad
import ngga.ring.printer.ui.components.CurrencyTextField

/**
 * Interactive POS checkout & Markdown preview playground card for [PrinterUiShowcaseScreen].
 */
@Composable
fun PosShowcaseCard(
    isPrinting: Boolean,
    onPreviewMarkdown: () -> Unit,
    onOpenPrintDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var paidAmount by remember { mutableLongStateOf(50_000L) }

    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "💳 POS Checkout & Markdown Kit",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            CurrencyTextField(
                value = paidAmount,
                onValueChange = { paidAmount = it },
                label = "Nominal Pembayaran"
            )

            CashNumpad(
                amount = paidAmount,
                onAmountChange = { paidAmount = it },
                exactAmount = 65_000L
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPreviewMarkdown,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Preview Markdown")
                }
                Button(
                    onClick = onOpenPrintDialog,
                    enabled = !isPrinting,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Print + Dialog")
                }
            }
        }
    }
}
