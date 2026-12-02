package com.example.util

import com.example.data.local.LedgerCurrency
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NumberFormatter {
  private val englishSymbols = DecimalFormatSymbols(Locale.US)
  private val integerFormatter = DecimalFormat("#,##0", englishSymbols)
  private val decimalFormatter = DecimalFormat("#,##0.##", englishSymbols)

  fun normalizeDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
      val mapped =
        when (ch) {
          '٠' -> '0'
          '١' -> '1'
          '٢' -> '2'
          '٣' -> '3'
          '٤' -> '4'
          '٥' -> '5'
          '٦' -> '6'
          '٧' -> '7'
          '٨' -> '8'
          '٩' -> '9'
          '۰' -> '0'
          '۱' -> '1'
          '۲' -> '2'
          '۳' -> '3'
          '۴' -> '4'
          '۵' -> '5'
          '۶' -> '6'
          '۷' -> '7'
          '۸' -> '8'
          '۹' -> '9'
          '٬' -> ','
          '٫' -> '.'
          else -> ch
        }
      sb.append(mapped)
    }
    return sb.toString()
  }

  fun formatAmount(amount: Double, currency: LedgerCurrency): String {
    val formatted =
      if (currency == LedgerCurrency.IQD || amount % 1.0 == 0.0) {
        integerFormatter.format(amount)
      } else {
        decimalFormatter.format(amount)
      }
    return "$formatted ${currency.symbolAr}"
  }

  fun formatAmountNumberOnly(amount: Double, currency: LedgerCurrency): String {
    return if (currency == LedgerCurrency.IQD || amount % 1.0 == 0.0) {
      integerFormatter.format(amount)
    } else {
      decimalFormatter.format(amount)
    }
  }

  fun formatDate(timestampMillis: Long): String {
    val sdf = SimpleDateFormat("yyyy/MM/dd", Locale.US)
    return sdf.format(Date(timestampMillis))
  }

  fun formatDateTime(timestampMillis: Long): String {
    val sdf = SimpleDateFormat("yyyy/MM/dd - hh:mm a", Locale("ar"))
    return sdf.format(Date(timestampMillis))
  }

  /**
   * Parses Iraqi & Standard Arabic spoken amounts such as:
   * - "50 ألف" / "٥٠ الف" -> 50000
   * - "خمسين ألف" -> 50000
   * - "ربع مليون" -> 250000
   * - "نص مليون" / "نصف مليون" -> 500000
   * - "مليون ونص" -> 1500000
   * - "ميتين ألف" -> 200000
   * - "25,000" / "150 دولار" -> 25000 / 150
   */
  fun parseIraqiSpokenAmount(rawText: String): Double? {
    val text = normalizeDigits(rawText).lowercase()

    // Explicit compound phrases
    if (text.contains("مليونين ونص") || text.contains("مليونين ونصف")) return 2_500_000.0
    if (text.contains("مليون ونص") || text.contains("مليون ونصف")) return 1_500_000.0
    if (text.contains("مليون وربع")) return 1_250_000.0
    if (text.contains("ثلاث أرباع المليون") || text.contains("ثلاث ارباع المليون")) return 750_000.0
    if (text.contains("ربع مليون")) return 250_000.0
    if (text.contains("نص مليون") || text.contains("نصف مليون")) return 500_000.0
    if (text.contains("مليونين")) return 2_000_000.0

    // Numeric value followed by ألف/الاف/مليون
    val numericWithUnitRegex = Regex("""(\d+(?:[.,]\d+)?)\s*(ألف|الف|آلاف|الاف|مليون|ملايين)?""")
    val matches = numericWithUnitRegex.findAll(text).toList()
    if (matches.isNotEmpty()) {
      // Prefer a match that has a unit or isn't a tiny unrelated number
      val best = matches.firstOrNull { it.groupValues[2].isNotEmpty() } ?: matches.first()
      val baseVal = best.groupValues[1].replace(",", "").toDoubleOrNull()
      if (baseVal != null) {
        val unit = best.groupValues[2]
        val multiplier =
          when {
            unit.contains("مليون") || unit.contains("ملايين") -> 1_000_000.0
            unit.contains("ألف") || unit.contains("الف") || unit.contains("آلاف") || unit.contains("الاف") ->
              1_000.0
            else -> 1.0
          }
        val hasHalf =
          unit.isNotEmpty() && (text.contains("ونص") || text.contains("ونصف"))
        return baseVal * multiplier + if (hasHalf) multiplier * 0.5 else 0.0
      }
    }

    // Word-based numbers in Iraqi Arabic
    val wordValue = parseArabicNumberWords(text)
    if (wordValue != null && wordValue > 0.0) {
      return wordValue
    }

    return null
  }

  private fun parseArabicNumberWords(text: String): Double? {
    val unitsMap =
      mapOf(
        "واحد" to 1,
        "وحده" to 1,
        "اثنين" to 2,
        "ثنين" to 2,
        "ثلاثة" to 3,
        "تلاثة" to 3,
        "ثلاث" to 3,
        "اربعة" to 4,
        "أربعة" to 4,
        "اربع" to 4,
        "أربع" to 4,
        "خمسة" to 5,
        "خمس" to 5,
        "ستة" to 6,
        "ست" to 6,
        "سبعة" to 7,
        "سبع" to 7,
        "ثمانية" to 8,
        "ثمن" to 8,
        "تسعة" to 9,
        "تسع" to 9,
        "عشرة" to 10,
        "عشر" to 10,
        "عشره" to 10,
        "عشرين" to 20,
        "ثلاثين" to 30,
        "تلاثين" to 30,
        "اربعين" to 40,
        "أربعين" to 40,
        "خمسين" to 50,
        "ستين" to 60,
        "سبعين" to 70,
        "ثمانين" to 80,
        "تسعين" to 90,
        "مية" to 100,
        "مئة" to 100,
        "ميه" to 100,
        "ميتين" to 200,
        "مئتين" to 200,
        "ثلاثمية" to 300,
        "اربعمية" to 400,
        "أربعمية" to 400,
        "خمسمية" to 500,
        "ستمية" to 600,
        "سبعمية" to 700,
        "ثمانمية" to 800,
        "تسعمية" to 900,
      )

    var total = 0.0
    var current = 0.0
    var foundAny = false
    val tokens = text.split(Regex("""\s+"""))
    for (rawToken in tokens) {
      val token = rawToken.trim().removePrefix("و")
      when {
        token in unitsMap -> {
          current += unitsMap[token]!!.toDouble()
          foundAny = true
        }
        token == "ألف" || token == "الف" || token == "آلاف" || token == "الاف" -> {
          val mult = if (current == 0.0) 1.0 else current
          total += mult * 1_000.0
          current = 0.0
          foundAny = true
        }
        token == "مليون" -> {
          val mult = if (current == 0.0) 1.0 else current
          total += mult * 1_000_000.0
          current = 0.0
          foundAny = true
        }
      }
    }
    total += current
    return if (foundAny && total > 0.0) total else null
  }
}
