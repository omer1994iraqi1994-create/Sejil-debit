package com.example

import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.data.local.TransactionType
import com.example.data.repository.DebtRepository
import com.example.data.repository.PlaceholderAiRepository
import com.example.data.repository.VoiceIntent
import com.example.util.NumberFormatter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartDebtLedgerUnitTest {

  @Test
  fun parseIraqiSpokenNumbers_handlesDialectPhrases() {
    assertEquals(50_000.0, NumberFormatter.parseIraqiSpokenAmount("50 ألف") ?: 0.0, 0.01)
    assertEquals(50_000.0, NumberFormatter.parseIraqiSpokenAmount("خمسين ألف") ?: 0.0, 0.01)
    assertEquals(250_000.0, NumberFormatter.parseIraqiSpokenAmount("ربع مليون") ?: 0.0, 0.01)
    assertEquals(1_500_000.0, NumberFormatter.parseIraqiSpokenAmount("مليون ونص") ?: 0.0, 0.01)
    assertEquals(200_000.0, NumberFormatter.parseIraqiSpokenAmount("ميتين ألف") ?: 0.0, 0.01)
    assertEquals(25_000.0, NumberFormatter.parseIraqiSpokenAmount("حسام سدد ٢٥ الف") ?: 0.0, 0.01)
  }

  @Test
  fun formatAmount_formatsWithCommas() {
    assertEquals("50,000 د.ع", NumberFormatter.formatAmount(50_000.0, LedgerCurrency.IQD))
    assertEquals("125.5 $", NumberFormatter.formatAmount(125.5, LedgerCurrency.USD))
  }

  @Test
  fun normalizePhone_convertsLocalIraqiToInternational() {
    assertEquals(
      "+9647701234567",
      DebtRepository.normalizeInternationalPhone("0770 123 4567"),
    )
    assertEquals(
      "+9647809998877",
      DebtRepository.normalizeInternationalPhone("009647809998877"),
    )
  }

  @Test
  fun placeholderAiRepository_parsesDebtPaymentInquiryAndDisambiguation() = runTest {
    val ai = PlaceholderAiRepository()
    val customers =
      listOf(
        CustomerWithBalance(
          customer = CustomerEntity(id = 1L, name = "أبو علي", phone = "+9647701112233"),
          totalDebtIqd = 100_000.0,
          totalPaidIqd = 25_000.0,
          totalDebtUsd = 0.0,
          totalPaidUsd = 0.0,
          lastTransactionAt = 1000L,
          transactionCount = 2,
        ),
        CustomerWithBalance(
          customer = CustomerEntity(id = 2L, name = "علي حسن", phone = "+9647704445566"),
          totalDebtIqd = 50_000.0,
          totalPaidIqd = 0.0,
          totalDebtUsd = 0.0,
          totalPaidUsd = 0.0,
          lastTransactionAt = 1000L,
          transactionCount = 1,
        ),
        CustomerWithBalance(
          customer = CustomerEntity(id = 3L, name = "أم محمد", phone = "+9647710001122"),
          totalDebtIqd = 40_000.0,
          totalPaidIqd = 10_000.0,
          totalDebtUsd = 0.0,
          totalPaidUsd = 0.0,
          lastTransactionAt = 1000L,
          transactionCount = 2,
        ),
      )

    val debtIntent =
      ai.parseIraqiVoiceCommand("سجل على أبو علي 50 ألف دين", customers, LedgerCurrency.IQD)
    assertTrue(debtIntent is VoiceIntent.RecordTransaction)
    val rec = debtIntent as VoiceIntent.RecordTransaction
    assertEquals(1L, rec.matchedCustomerId)
    assertEquals(50_000.0, rec.amount, 0.01)
    assertEquals(TransactionType.DEBT, rec.type)

    val inquiryIntent = ai.parseIraqiVoiceCommand("شكد على أم محمد؟", customers, LedgerCurrency.IQD)
    assertTrue(inquiryIntent is VoiceIntent.BalanceInquiry)
    assertEquals(3L, (inquiryIntent as VoiceIntent.BalanceInquiry).matchedCustomerId)

    val ambiguousIntent = ai.parseIraqiVoiceCommand("سجل على علي 10 ألف", customers, LedgerCurrency.IQD)
    assertTrue(ambiguousIntent is VoiceIntent.RecordTransaction)
    val amb = ambiguousIntent as VoiceIntent.RecordTransaction
    assertTrue(amb.candidateCustomerIds.size >= 2)
  }

  @Test
  fun intentDetectionService_returnsStructuredJsonForTranscript() = runTest {
    val service = com.example.data.repository.PlaceholderIntentDetectionService()
    val res =
      service.detectIntentFromTranscript(
        transcript = "سجل على أبو علي 50 ألف دين",
        knownCustomerNames = listOf("أبو علي", "أم محمد"),
        defaultCurrency = LedgerCurrency.IQD,
      )
    assertEquals("RECORD_DEBT", res.intent)
    assertEquals("أبو علي", res.customerName)
    assertEquals(50_000.0, res.amount ?: 0.0, 0.01)
    assertEquals(
      com.example.data.repository.DetectedOperationType.DEBT,
      res.operationType,
    )
    assertTrue(res.isPlaceholder)
    assertTrue(res.rawJson.contains("\"operation_type\": \"DEBT\""))
  }
}
