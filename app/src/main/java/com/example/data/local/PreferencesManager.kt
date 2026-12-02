package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.MessageDigest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "smart_debt_prefs")

enum class ThemeMode(val labelAr: String) {
  SYSTEM("تلقائي (حسب الجهاز)"),
  LIGHT("الوضع النهاري"),
  DARK("الوضع الليلي");

  companion object {
    fun fromName(name: String?): ThemeMode =
      entries.firstOrNull { it.name == name } ?: SYSTEM
  }
}

enum class ReminderTemplateType(val labelAr: String) {
  FRIENDLY("لطيفة"),
  FORMAL("رسمية"),
  FINAL_NOTICE("تذكير أخير"),
}

data class AppPreferences(
  val shopName: String = "متجر البركة",
  val defaultCurrency: LedgerCurrency = LedgerCurrency.IQD,
  val overdueDaysThreshold: Int = 14,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val pinHash: String? = null,
  val biometricEnabled: Boolean = false,
  val periodicReminderEnabled: Boolean = false,
  val templateFriendly: String = DEFAULT_FRIENDLY_TEMPLATE,
  val templateFormal: String = DEFAULT_FORMAL_TEMPLATE,
  val templateFinal: String = DEFAULT_FINAL_TEMPLATE,
) {
  val isLockEnabled: Boolean
    get() = !pinHash.isNullOrBlank() || biometricEnabled

  fun templateFor(type: ReminderTemplateType): String =
    when (type) {
      ReminderTemplateType.FRIENDLY -> templateFriendly
      ReminderTemplateType.FORMAL -> templateFormal
      ReminderTemplateType.FINAL_NOTICE -> templateFinal
    }

  companion object {
    const val DEFAULT_FRIENDLY_TEMPLATE =
      "السلام عليكم أخي {اسم_الزبون} 🌹\nنذكرك بأن المبلغ المتبقي عليك هو {المبلغ} {العملة}.\nآخر عملية بتاريخ {التاريخ}.\nتحياتي، {اسم_المحل}"
    const val DEFAULT_FORMAL_TEMPLATE =
      "تحية طيبة أستاذ {اسم_الزبون}،\nنود إعلامكم بأن الرصيد المستحق في حسابكم يبلغ {المبلغ} {العملة} حتى تاريخ {التاريخ}.\nيرجى التفضل بالتسديد في أقرب وقت.\nمع التقدير، {اسم_المحل}"
    const val DEFAULT_FINAL_TEMPLATE =
      "السلام عليكم {اسم_الزبون}،\nهذا تذكير أخير بضرورة تسديد المبلغ المتأخر وقدره {المبلغ} {العملة} (آخر حركة بتاريخ {التاريخ}).\nنرجو المبادرة بالتسديد لتجنب إغلاق الحساب الآجل.\n{اسم_المحل}"
  }
}

class PreferencesManager(private val context: Context) {
  private object Keys {
    val SHOP_NAME = stringPreferencesKey("shop_name")
    val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
    val OVERDUE_DAYS = intPreferencesKey("overdue_days")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val PIN_HASH = stringPreferencesKey("pin_hash")
    val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
    val PERIODIC_REMINDER = booleanPreferencesKey("periodic_reminder")
    val TEMPLATE_FRIENDLY = stringPreferencesKey("template_friendly")
    val TEMPLATE_FORMAL = stringPreferencesKey("template_formal")
    val TEMPLATE_FINAL = stringPreferencesKey("template_final")
  }

  val preferencesFlow: Flow<AppPreferences> =
    context.dataStore.data.map { prefs ->
      AppPreferences(
        shopName = prefs[Keys.SHOP_NAME] ?: "متجر البركة",
        defaultCurrency = LedgerCurrency.fromCode(prefs[Keys.DEFAULT_CURRENCY]),
        overdueDaysThreshold = prefs[Keys.OVERDUE_DAYS] ?: 14,
        themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE]),
        pinHash = prefs[Keys.PIN_HASH],
        biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
        periodicReminderEnabled = prefs[Keys.PERIODIC_REMINDER] ?: false,
        templateFriendly = prefs[Keys.TEMPLATE_FRIENDLY] ?: AppPreferences.DEFAULT_FRIENDLY_TEMPLATE,
        templateFormal = prefs[Keys.TEMPLATE_FORMAL] ?: AppPreferences.DEFAULT_FORMAL_TEMPLATE,
        templateFinal = prefs[Keys.TEMPLATE_FINAL] ?: AppPreferences.DEFAULT_FINAL_TEMPLATE,
      )
    }

  suspend fun updateShopName(name: String) {
    context.dataStore.edit { it[Keys.SHOP_NAME] = name.trim().ifEmpty { "متجري" } }
  }

  suspend fun updateDefaultCurrency(currency: LedgerCurrency) {
    context.dataStore.edit { it[Keys.DEFAULT_CURRENCY] = currency.code }
  }

  suspend fun updateOverdueDays(days: Int) {
    context.dataStore.edit { it[Keys.OVERDUE_DAYS] = days.coerceIn(1, 365) }
  }

  suspend fun updateThemeMode(mode: ThemeMode) {
    context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setPin(pin: String?) {
    context.dataStore.edit { prefs ->
      if (pin.isNullOrBlank()) {
        prefs.remove(Keys.PIN_HASH)
      } else {
        prefs[Keys.PIN_HASH] = hashPin(pin)
      }
    }
  }

  suspend fun setBiometricEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
  }

  suspend fun setPeriodicReminderEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.PERIODIC_REMINDER] = enabled }
  }

  suspend fun updateTemplate(type: ReminderTemplateType, content: String) {
    context.dataStore.edit { prefs ->
      when (type) {
        ReminderTemplateType.FRIENDLY -> prefs[Keys.TEMPLATE_FRIENDLY] = content
        ReminderTemplateType.FORMAL -> prefs[Keys.TEMPLATE_FORMAL] = content
        ReminderTemplateType.FINAL_NOTICE -> prefs[Keys.TEMPLATE_FINAL] = content
      }
    }
  }

  fun verifyPin(rawPin: String, storedHash: String?): Boolean {
    if (storedHash.isNullOrBlank()) return false
    return hashPin(rawPin) == storedHash
  }

  private fun hashPin(pin: String): String {
    val bytes =
      MessageDigest.getInstance("SHA-256").digest("iq_debt_salt_$pin".toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }
}
