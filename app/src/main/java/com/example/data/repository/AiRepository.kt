package com.example.data.repository

import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.NumberFormatter

sealed interface VoiceIntent {
  val notice: String

  data class RecordTransaction(
    val customerQuery: String,
    val matchedCustomerId: Long?,
    val candidateCustomerIds: List<Long>,
    val amount: Double,
    val currency: LedgerCurrency,
    val type: TransactionType,
    val note: String,
    val isPlaceholder: Boolean,
    override val notice: String,
  ) : VoiceIntent

  data class BalanceInquiry(
    val customerQuery: String,
    val matchedCustomerId: Long?,
    val candidateCustomerIds: List<Long>,
    val isPlaceholder: Boolean,
    override val notice: String,
  ) : VoiceIntent

  data class Unrecognized(
    val rawText: String,
    val reason: String,
    override val notice: String,
  ) : VoiceIntent
}

data class SmartSummaryResult(
  val summaryText: String,
  val isPlaceholder: Boolean,
  val notice: String,
)

interface AiRepository {
  suspend fun parseIraqiVoiceCommand(
    spokenText: String,
    customers: List<CustomerWithBalance>,
    defaultCurrency: LedgerCurrency,
  ): VoiceIntent

  suspend fun generateWeeklySmartSummary(
    customers: List<CustomerWithBalance>,
    transactions: List<TransactionEntity>,
    overdueDaysThreshold: Int,
  ): SmartSummaryResult
}

/**
 * Placeholder implementation used when Firebase AI Logic is not enabled.
 * Provides clearly labeled sample/local responses and always surfaces an in-app notice
 * that full generative AI (Gemini) features require enabling Firebase.
 */
class PlaceholderAiRepository : AiRepository {

  companion object {
    const val FIREBASE_REQUIRED_NOTICE =
      "ملاحظة: الذكاء الاصطناعي التوليدي (Gemini عبر Firebase AI Logic) غير مفعّل حالياً. النتائج المعروضة هنا استجابات تجريبية محلية."
  }

  override suspend fun parseIraqiVoiceCommand(
    spokenText: String,
    customers: List<CustomerWithBalance>,
    defaultCurrency: LedgerCurrency,
  ): VoiceIntent {
    val cleanText = NumberFormatter.normalizeDigits(spokenText).trim()
    if (cleanText.isBlank()) {
      return VoiceIntent.Unrecognized(
        rawText = spokenText,
        reason = "لم يتم التقاط أي نص. جرّب قول: سجل على أبو علي 50 ألف دين",
        notice = FIREBASE_REQUIRED_NOTICE,
      )
    }

    val lower = cleanText.lowercase()

    // Check if it is a balance inquiry ("شكد على ...", "كم على ...", "حساب ...")
    val isInquiry =
      lower.contains("شكد") ||
        lower.contains("شگد") ||
        lower.contains("كم على") ||
        lower.contains("اشكد") ||
        lower.contains("شكد دين") ||
        lower.contains("رصيد")

    val matchedIds = findMatchingCustomerIds(cleanText, customers)
    val singleMatchId = if (matchedIds.size == 1) matchedIds.first() else null

    if (isInquiry) {
      val extractedName = extractNameFallback(cleanText)
      return VoiceIntent.BalanceInquiry(
        customerQuery = extractedName,
        matchedCustomerId = singleMatchId,
        candidateCustomerIds = matchedIds,
        isPlaceholder = true,
        notice = FIREBASE_REQUIRED_NOTICE,
      )
    }

    val isPayment =
      lower.contains("سدد") ||
        lower.contains("دفع") ||
        lower.contains("تسديد") ||
        lower.contains("وصل") ||
        lower.contains("انطى") ||
        lower.contains("انطاني")
    val txType = if (isPayment) TransactionType.PAYMENT else TransactionType.DEBT

    val currency =
      when {
        lower.contains("دولار") || lower.contains("ورقة") || lower.contains("ورقه") || lower.contains("$") ->
          LedgerCurrency.USD
        lower.contains("دينار") || lower.contains("د.ع") -> LedgerCurrency.IQD
        else -> defaultCurrency
      }

    val parsedAmount = NumberFormatter.parseIraqiSpokenAmount(cleanText)
    if (parsedAmount == null || parsedAmount <= 0.0) {
      return VoiceIntent.Unrecognized(
        rawText = spokenText,
        reason =
          "[تحليل تجريبي] تعذر تحديد المبلغ من الجملة. تأكد من ذكر المبلغ بوضوح مثل: 50 ألف أو ربع مليون.",
        notice = FIREBASE_REQUIRED_NOTICE,
      )
    }

    val extractedName = extractNameFallback(cleanText)
    return VoiceIntent.RecordTransaction(
      customerQuery = extractedName,
      matchedCustomerId = singleMatchId,
      candidateCustomerIds = matchedIds,
      amount = parsedAmount,
      currency = currency,
      type = txType,
      note = "إدخال صوتي (تجريبي): $cleanText",
      isPlaceholder = true,
      notice = FIREBASE_REQUIRED_NOTICE,
    )
  }

  override suspend fun generateWeeklySmartSummary(
    customers: List<CustomerWithBalance>,
    transactions: List<TransactionEntity>,
    overdueDaysThreshold: Int,
  ): SmartSummaryResult {
    val now = System.currentTimeMillis()
    val weekAgo = now - 7L * 24L * 60L * 60L * 1000L
    val weekTx = transactions.filter { it.timestamp >= weekAgo }

    val collectedIqd =
      weekTx
        .filter { it.type == TransactionType.PAYMENT.name && it.currency == LedgerCurrency.IQD.code }
        .sumOf { it.amount }
    val newDebtIqd =
      weekTx
        .filter { it.type == TransactionType.DEBT.name && it.currency == LedgerCurrency.IQD.code }
        .sumOf { it.amount }
    val overdueList = customers.filter { it.isOverdue(overdueDaysThreshold, now) }

    val topOverdueNames =
      if (overdueList.isEmpty()) "لا يوجد زبائن متأخرون حالياً"
      else overdueList.take(3).joinToString("، ") { it.customer.name }

    val summary =
      buildString {
        appendLine("[استجابة تجريبية - يتطلب تفعيل Firebase AI Logic]")
        appendLine("• إجمالي التحصيل خلال آخر 7 أيام: ${NumberFormatter.formatAmount(collectedIqd, LedgerCurrency.IQD)}")
        appendLine("• الديون الجديدة المسجلة هذا الأسبوع: ${NumberFormatter.formatAmount(newDebtIqd, LedgerCurrency.IQD)}")
        appendLine("• عدد الزبائن المتأخرين (+$overdueDaysThreshold يوم): ${overdueList.size} ($topOverdueNames)")
        append("• التوصية: يُنصح بإرسال تذكير واتساب لطيف للمتأخرين لتحفيز التسديد قبل نهاية الأسبوع.")
      }

    return SmartSummaryResult(
      summaryText = summary,
      isPlaceholder = true,
      notice = FIREBASE_REQUIRED_NOTICE,
    )
  }

  private fun findMatchingCustomerIds(
    spokenText: String,
    customers: List<CustomerWithBalance>,
  ): List<Long> {
    val normalizedSpoken = normalizeArabic(spokenText)
    // Exact full-name containment first
    val exactMatches =
      customers.filter { c ->
        val cname = normalizeArabic(c.customer.name)
        cname.isNotBlank() && normalizedSpoken.contains(cname)
      }
    if (exactMatches.isNotEmpty()) return exactMatches.map { it.customer.id }

    // Partial token overlap (helps trigger disambiguation when e.g. "علي" matches "أبو علي" and "علي حسن")
    val spokenTokens =
      normalizedSpoken.split(Regex("""\s+""")).filter {
        it.length >= 2 &&
          it !in
            setOf(
              "سجل",
              "على",
              "علي",
              "دين",
              "سدد",
              "دفع",
              "شكد",
              "شگد",
              "كم",
              "الف",
              "ألف",
              "مليون",
              "ربع",
              "نص",
              "ونص",
              "دينار",
              "دولار",
            )
      }

    // Also include "علي" if it's not preceded by "على" or if a customer's name contains a word from spoken text
    val allWords = normalizedSpoken.split(Regex("""\s+""")).filter { it.length >= 2 }
    val partialMatches =
      customers.filter { c ->
        val nameTokens = normalizeArabic(c.customer.name).split(Regex("""\s+""")).filter { it.length >= 2 }
        nameTokens.any { nt ->
          allWords.any { w -> w == nt || (nt.length >= 3 && w.contains(nt)) }
        }
      }
    if (partialMatches.isNotEmpty()) return partialMatches.map { it.customer.id }

    return spokenTokens.flatMap { tok ->
      customers.filter { normalizeArabic(it.customer.name).contains(tok) }.map { it.customer.id }
    }.distinct()
  }

  private fun extractNameFallback(spokenText: String): String {
    val cleaned =
      spokenText
        .replace(Regex("""(سجل|اكتب|اضف|أضف|على|عليه|شكد|شگد|كم|دين|سدد|دفع|تسديد|مبلغ|دينار|دولار|ألف|الف|آلاف|الاف|مليون|ربع|نص|نصف|ونص|ونصف)"""), " ")
        .replace(Regex("""[0-9٠-٩.,؟?]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
    return cleaned.ifBlank { "غير محدد" }
  }

  private fun normalizeArabic(input: String): String {
    return input
      .replace('أ', 'ا')
      .replace('إ', 'ا')
      .replace('آ', 'ا')
      .replace('ة', 'ه')
      .replace('ى', 'ي')
      .replace('گ', 'ك')
      .replace(Regex("""[\u064B-\u065F]"""), "")
      .trim()
      .lowercase()
  }
}
