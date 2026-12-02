package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.LedgerCurrency
import com.example.data.local.TransactionType
import com.example.ui.theme.DebtRed
import com.example.ui.theme.PaidGreen
import com.example.util.NumberFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
  customerName: String,
  initialType: TransactionType,
  defaultCurrency: LedgerCurrency,
  onDismiss: () -> Unit,
  onSave: (type: TransactionType, amount: Double, currency: LedgerCurrency, note: String) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var type by remember { mutableStateOf(initialType) }
  var amountText by remember { mutableStateOf("") }
  var currency by remember { mutableStateOf(defaultCurrency) }
  var note by remember { mutableStateOf("") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val quickAmounts =
    if (currency == LedgerCurrency.IQD) listOf("5000", "10000", "25000", "50000", "100000", "250000")
    else listOf("10", "25", "50", "100", "200")

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "تسجيل عملية — $customerName",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TransactionType.entries.forEach { txType ->
          FilterChip(
            selected = type == txType,
            onClick = { type = txType },
            label = {
              Text(
                text = if (txType == TransactionType.DEBT) "دين جديد (+)" else "تسديد دفعة (-)",
                style = MaterialTheme.typography.titleSmall,
              )
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("tx_type_${txType.name}"),
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LedgerCurrency.entries.forEach { curr ->
          FilterChip(
            selected = currency == curr,
            onClick = { currency = curr },
            label = { Text("${curr.labelAr} (${curr.symbolAr})") },
            modifier = Modifier.testTag("tx_currency_${curr.code}"),
          )
        }
      }

      OutlinedTextField(
        value = amountText,
        onValueChange = {
          amountText = it
          errorMsg = null
        },
        label = { Text("المبلغ (${currency.symbolAr})") },
        placeholder = { Text(if (currency == LedgerCurrency.IQD) "50000" else "100") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError = errorMsg != null,
        supportingText = errorMsg?.let { { Text(it) } },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("tx_amount_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        quickAmounts.forEach { preset ->
          val formatted =
            NumberFormatter.formatAmountNumberOnly(preset.toDouble(), currency)
          AssistChip(
            onClick = {
              amountText = preset
              errorMsg = null
            },
            label = { Text(formatted) },
          )
        }
      }

      OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text("ملاحظة (اختياري)") },
        placeholder = { Text("مثال: مواد غذائية / دفعة نقدية") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("tx_note_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        TextButton(
          onClick = onDismiss,
          modifier = Modifier.weight(1f).height(52.dp),
        ) {
          Text("إلغاء")
        }
        Button(
          onClick = {
            val parsed =
              NumberFormatter.normalizeDigits(amountText).replace(",", "").toDoubleOrNull()
            if (parsed == null || parsed <= 0.0) {
              errorMsg = "يرجى إدخال مبلغ أكبر من صفر"
            } else {
              onSave(type, parsed, currency, note)
            }
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (type == TransactionType.DEBT) DebtRed else PaidGreen
            ),
          modifier = Modifier.weight(2f).height(52.dp).testTag("confirm_transaction_button"),
        ) {
          Text(
            text = if (type == TransactionType.DEBT) "تأكيد الدين" else "تأكيد التسديد",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}
