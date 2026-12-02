package com.example.data.repository

import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.data.local.TransactionType

enum class DetectedOperationType(val jsonValue: String, val labelAr: String) {
  DEBT("DEBT", "دين جديد"),
  PAYMENT("PAYMENT", "تسديد"),
  BALANCE_INQUIRY("BALANCE_INQUIRY", "استعلام رصيد"),
  UNKNOWN("UNKNOWN", "غير محدد"),
}

data class IntentDetectionJsonResult(
  val intent: String,
  val customerName: String?,
  val amount: Double?,
  val currency: String,
  val operationType: DetectedOperationType,
  val rawJson: String,
  val isPlaceholder: Boolean,
  val notice: String,
)

/**
 * Single AI boundary for Intent Detection from Arabic / Iraqi speech transcripts.
 * Currently backed by [PlaceholderIntentDetectionService] because Firebase AI Logic
 * (required for Gemini API in AI Studio Android apps) was not enabled.
 */
interface IntentDetectionService {
  suspend fun detectIntentFromTranscript(
    transcript: String,
    knownCustomerNames: List<String>,
    defaultCurrency: LedgerCurrency = LedgerCurrency.IQD,
  ): IntentDetectionJsonResult
}

class PlaceholderIntentDetectionService(
  private val aiRepository: AiRepository = PlaceholderAiRepository(),
) : IntentDetectionService {

  override suspend fun detectIntentFromTranscript(
    transcript: String,
    knownCustomerNames: List<String>,
    defaultCurrency: LedgerCurrency,
  ): IntentDetectionJsonResult {
    val syntheticCustomers =
      knownCustomerNames.mapIndexed { idx, name ->
        CustomerWithBalance(
          customer = CustomerEntity(id = (idx + 1).toLong(), name = name, phone = ""),
          totalDebtIqd = 0.0,
          totalPaidIqd = 0.0,
          totalDebtUsd = 0.0,
          totalPaidUsd = 0.0,
          lastTransactionAt = null,
          transactionCount = 0,
        )
      }

    val parsed = aiRepository.parseIraqiVoiceCommand(transcript, syntheticCustomers, defaultCurrency)

    val (intentName, customerName, amount, currencyCode, opType) =
      when (parsed) {
        is VoiceIntent.RecordTransaction -> {
          val matchedName =
            parsed.matchedCustomerId?.let { id ->
              syntheticCustomers.firstOrNull { it.customer.id == id }?.customer?.name
            } ?: parsed.customerQuery.takeIf { it.isNotBlank() && it != "غير محدد" }
          val op =
            if (parsed.type == TransactionType.PAYMENT) DetectedOperationType.PAYMENT
            else DetectedOperationType.DEBT
          val intentTag =
            if (op == DetectedOperationType.PAYMENT) "RECORD_PAYMENT" else "RECORD_DEBT"
          Tuple5(intentTag, matchedName, parsed.amount, parsed.currency.code, op)
        }
        is VoiceIntent.BalanceInquiry -> {
          val matchedName =
            parsed.matchedCustomerId?.let { id ->
              syntheticCustomers.firstOrNull { it.customer.id == id }?.customer?.name
            } ?: parsed.customerQuery.takeIf { it.isNotBlank() && it != "غير محدد" }
          Tuple5(
            "CHECK_BALANCE",
            matchedName,
            null,
            defaultCurrency.code,
            DetectedOperationType.BALANCE_INQUIRY,
          )
        }
        is VoiceIntent.Unrecognized -> {
          Tuple5(
            "UNKNOWN",
            null,
            null,
            defaultCurrency.code,
            DetectedOperationType.UNKNOWN,
          )
        }
      }

    val amountJson =
      when {
        amount == null -> "null"
        amount % 1.0 == 0.0 -> amount.toLong().toString()
        else -> amount.toString()
      }

    val rawJson =
      buildString {
        appendLine("{")
        appendLine("  \"intent\": ${jsonQuote(intentName)},")
        appendLine("  \"customer_name\": ${customerName?.let(::jsonQuote) ?: "null"},")
        appendLine("  \"amount\": $amountJson,")
        appendLine("  \"currency\": ${jsonQuote(currencyCode)},")
        appendLine("  \"operation_type\": ${jsonQuote(opType.jsonValue)},")
        appendLine("  \"is_placeholder\": true,")
        appendLine("  \"notice\": ${jsonQuote(PlaceholderAiRepository.FIREBASE_REQUIRED_NOTICE)}")
        append("}")
      }

    return IntentDetectionJsonResult(
      intent = intentName,
      customerName = customerName,
      amount = amount,
      currency = currencyCode,
      operationType = opType,
      rawJson = rawJson,
      isPlaceholder = true,
      notice = PlaceholderAiRepository.FIREBASE_REQUIRED_NOTICE,
    )
  }

  private fun jsonQuote(value: String): String {
    val escaped =
      buildString(value.length + 2) {
        for (ch in value) {
          when (ch) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(ch)
          }
        }
      }
    return "\"$escaped\""
  }

  private data class Tuple5<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
  )
}
