package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.data.local.PreferencesManager
import com.example.data.local.ReminderTemplateType
import com.example.data.local.ThemeMode
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.repository.AiRepository
import com.example.data.repository.DebtRepository
import com.example.data.repository.PlaceholderAiRepository
import com.example.data.repository.SmartSummaryResult
import com.example.data.repository.VoiceIntent
import com.example.util.NumberFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CustomerFilter(val labelAr: String) {
  ALL("الكل"),
  DEBTORS("المدينين"),
  OVERDUE("المتأخرين"),
}

data class HomeUiState(
  val customers: List<CustomerWithBalance> = emptyList(),
  val filteredCustomers: List<CustomerWithBalance> = emptyList(),
  val topDebtors: List<CustomerWithBalance> = emptyList(),
  val totalDebtIqd: Double = 0.0,
  val totalDebtUsd: Double = 0.0,
  val debtorCount: Int = 0,
  val overdueCount: Int = 0,
  val searchQuery: String = "",
  val activeFilter: CustomerFilter = CustomerFilter.ALL,
)

sealed interface VoiceUiState {
  data object Idle : VoiceUiState
  data class Listening(val partialText: String = "") : VoiceUiState
  data object Processing : VoiceUiState
  data class Confirmation(
    val intent: VoiceIntent.RecordTransaction,
    val selectedCustomerId: Long?,
    val editableAmount: String,
    val editableCurrency: LedgerCurrency,
    val editableType: TransactionType,
    val editableNote: String,
  ) : VoiceUiState

  data class InquiryResult(
    val intent: VoiceIntent.BalanceInquiry,
    val selectedCustomer: CustomerWithBalance?,
    val spokenReply: String,
  ) : VoiceUiState

  data class Error(val message: String, val notice: String) : VoiceUiState
}

class LedgerViewModel(
  private val repository: DebtRepository,
  private val preferencesManager: PreferencesManager,
  private val aiRepository: AiRepository,
) : ViewModel() {

  val preferences: StateFlow<AppPreferences> =
    preferencesManager.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = AppPreferences(),
    )

  val allCustomers: StateFlow<List<CustomerWithBalance>> =
    repository.customersWithBalances.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  val allTransactions: StateFlow<List<TransactionEntity>> =
    repository.allTransactions.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  private val _searchQuery = MutableStateFlow("")
  private val _activeFilter = MutableStateFlow(CustomerFilter.ALL)

  val homeUiState: StateFlow<HomeUiState> =
    combine(allCustomers, _searchQuery, _activeFilter, preferences) {
      customers,
      query,
      filter,
      prefs ->
      val now = System.currentTimeMillis()
      val debtors = customers.filter { it.hasOutstandingDebt }
      val overdueList = customers.filter { it.isOverdue(prefs.overdueDaysThreshold, now) }

      val filtered =
        customers
          .filter { c ->
            when (filter) {
              CustomerFilter.ALL -> true
              CustomerFilter.DEBTORS -> c.hasOutstandingDebt
              CustomerFilter.OVERDUE -> c.isOverdue(prefs.overdueDaysThreshold, now)
            }
          }
          .filter { c ->
            if (query.isBlank()) true
            else
              c.customer.name.contains(query, ignoreCase = true) ||
                c.customer.phone.contains(query, ignoreCase = true) ||
                c.customer.notes.contains(query, ignoreCase = true)
          }
          .sortedByDescending { it.balanceIqd + it.balanceUsd * 1500.0 }

      HomeUiState(
        customers = customers,
        filteredCustomers = filtered,
        topDebtors = debtors.sortedByDescending { it.balanceIqd + it.balanceUsd * 1500.0 }.take(5),
        totalDebtIqd = debtors.sumOf { it.balanceIqd.coerceAtLeast(0.0) },
        totalDebtUsd = debtors.sumOf { it.balanceUsd.coerceAtLeast(0.0) },
        debtorCount = debtors.size,
        overdueCount = overdueList.size,
        searchQuery = query,
        activeFilter = filter,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = HomeUiState(),
    )

  private val _voiceState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
  val voiceState: StateFlow<VoiceUiState> = _voiceState.asStateFlow()

  private val _smartSummary = MutableStateFlow<SmartSummaryResult?>(null)
  val smartSummary: StateFlow<SmartSummaryResult?> = _smartSummary.asStateFlow()

  private val _isUnlocked = MutableStateFlow(false)
  val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun setFilter(filter: CustomerFilter) {
    _activeFilter.value = filter
  }

  fun observeCustomer(customerId: Long): Flow<CustomerWithBalance?> =
    repository.observeCustomerDetail(customerId)

  fun observeCustomerTransactions(customerId: Long): Flow<List<TransactionEntity>> =
    repository.observeCustomerTransactions(customerId)

  fun addCustomer(
    name: String,
    phone: String,
    notes: String,
    currency: LedgerCurrency,
    onSaved: (Long) -> Unit = {},
  ) {
    viewModelScope.launch {
      val id = repository.addCustomer(name, phone, notes, currency)
      _statusMessage.value = "تمت إضافة الزبون ($name)"
      onSaved(id)
    }
  }

  fun updateCustomer(customer: CustomerEntity) {
    viewModelScope.launch {
      repository.updateCustomer(customer)
      _statusMessage.value = "تم تحديث بيانات ${customer.name}"
    }
  }

  fun deleteCustomer(customerId: Long, onDeleted: () -> Unit = {}) {
    viewModelScope.launch {
      repository.deleteCustomer(customerId)
      _statusMessage.value = "تم حذف الزبون"
      onDeleted()
    }
  }

  fun addTransaction(
    customerId: Long,
    type: TransactionType,
    amount: Double,
    currency: LedgerCurrency,
    note: String,
    timestamp: Long = System.currentTimeMillis(),
  ) {
    viewModelScope.launch {
      repository.addTransaction(customerId, type, amount, currency, note, timestamp)
      _statusMessage.value =
        if (type == TransactionType.DEBT) "تم تسجيل الدين بنجاح" else "تم تسجيل التسديد بنجاح"
    }
  }

  fun deleteTransaction(transactionId: Long) {
    viewModelScope.launch {
      repository.deleteTransaction(transactionId)
      _statusMessage.value = "تم حذف العملية"
    }
  }

  fun markReminderSent(customerId: Long) {
    viewModelScope.launch { repository.markReminderSent(customerId) }
  }

  // Voice & AI Logic
  fun resetVoiceState() {
    _voiceState.value = VoiceUiState.Idle
  }

  fun setVoiceListening(partialText: String = "") {
    _voiceState.value = VoiceUiState.Listening(partialText)
  }

  fun setVoiceError(message: String) {
    _voiceState.value =
      VoiceUiState.Error(message = message, notice = PlaceholderAiRepository.FIREBASE_REQUIRED_NOTICE)
  }

  fun processVoiceText(spokenText: String, onSpeakReply: (String) -> Unit) {
    viewModelScope.launch {
      _voiceState.value = VoiceUiState.Processing
      val customers = allCustomers.value
      val intent =
        aiRepository.parseIraqiVoiceCommand(
          spokenText = spokenText,
          customers = customers,
          defaultCurrency = preferences.value.defaultCurrency,
        )
      when (intent) {
        is VoiceIntent.RecordTransaction -> {
          _voiceState.value =
            VoiceUiState.Confirmation(
              intent = intent,
              selectedCustomerId = intent.matchedCustomerId,
              editableAmount = NumberFormatter.formatAmountNumberOnly(intent.amount, intent.currency).replace(",", ""),
              editableCurrency = intent.currency,
              editableType = intent.type,
              editableNote = intent.note,
            )
        }
        is VoiceIntent.BalanceInquiry -> {
          val selected = customers.firstOrNull { it.customer.id == intent.matchedCustomerId }
          val reply = buildBalanceReply(selected, intent.customerQuery)
          _voiceState.value =
            VoiceUiState.InquiryResult(
              intent = intent,
              selectedCustomer = selected,
              spokenReply = reply,
            )
          if (selected != null) {
            onSpeakReply(reply)
          }
        }
        is VoiceIntent.Unrecognized -> {
          _voiceState.value = VoiceUiState.Error(intent.reason, intent.notice)
        }
      }
    }
  }

  fun selectDisambiguatedInquiryCustomer(customer: CustomerWithBalance, onSpeakReply: (String) -> Unit) {
    val current = _voiceState.value as? VoiceUiState.InquiryResult ?: return
    val reply = buildBalanceReply(customer, customer.customer.name)
    _voiceState.value = current.copy(selectedCustomer = customer, spokenReply = reply)
    onSpeakReply(reply)
  }

  fun updateVoiceConfirmation(
    selectedCustomerId: Long? = null,
    amount: String? = null,
    currency: LedgerCurrency? = null,
    type: TransactionType? = null,
    note: String? = null,
  ) {
    val current = _voiceState.value as? VoiceUiState.Confirmation ?: return
    _voiceState.value =
      current.copy(
        selectedCustomerId = selectedCustomerId ?: current.selectedCustomerId,
        editableAmount = amount ?: current.editableAmount,
        editableCurrency = currency ?: current.editableCurrency,
        editableType = type ?: current.editableType,
        editableNote = note ?: current.editableNote,
      )
  }

  fun confirmVoiceTransaction(createCustomerIfMissing: Boolean = false) {
    val current = _voiceState.value as? VoiceUiState.Confirmation ?: return
    val parsedAmount =
      NumberFormatter.normalizeDigits(current.editableAmount).replace(",", "").toDoubleOrNull()
    if (parsedAmount == null || parsedAmount <= 0.0) {
      _statusMessage.value = "يرجى إدخال مبلغ صحيح"
      return
    }
    viewModelScope.launch {
      val targetCustomerId =
        current.selectedCustomerId
          ?: if (createCustomerIfMissing) {
            repository.addCustomer(
              name = current.intent.customerQuery,
              phone = "",
              notes = "أُضيف عبر المساعد الصوتي",
              preferredCurrency = current.editableCurrency,
            )
          } else {
            null
          }
      if (targetCustomerId == null) {
        _statusMessage.value = "يرجى اختيار الزبون أولاً"
        return@launch
      }
      repository.addTransaction(
        customerId = targetCustomerId,
        type = current.editableType,
        amount = parsedAmount,
        currency = current.editableCurrency,
        note = current.editableNote,
      )
      _voiceState.value = VoiceUiState.Idle
      _statusMessage.value = "تم الحفظ بنجاح عبر الصوت"
    }
  }

  private fun buildBalanceReply(customer: CustomerWithBalance?, fallbackName: String): String {
    if (customer == null) {
      return "اختر الزبون المطلوب لعرض رصيده ($fallbackName)."
    }
    val parts = mutableListOf<String>()
    if (customer.balanceIqd != 0.0 || customer.balanceUsd == 0.0) {
      parts.add(NumberFormatter.formatAmount(customer.balanceIqd, LedgerCurrency.IQD))
    }
    if (customer.balanceUsd != 0.0) {
      parts.add(NumberFormatter.formatAmount(customer.balanceUsd, LedgerCurrency.USD))
    }
    val totalText = parts.joinToString(" و ")
    return if (!customer.hasOutstandingDebt) {
      "لا يوجد دين مستحق على ${customer.customer.name}."
    } else {
      "المبلغ المتبقي على ${customer.customer.name} هو $totalText."
    }
  }

  fun refreshWeeklySummary() {
    viewModelScope.launch {
      _smartSummary.value =
        aiRepository.generateWeeklySmartSummary(
          customers = allCustomers.value,
          transactions = allTransactions.value,
          overdueDaysThreshold = preferences.value.overdueDaysThreshold,
        )
    }
  }

  // Backup & Restore
  suspend fun exportBackupJson(): String = repository.exportBackupJson()

  fun importBackupJson(json: String) {
    viewModelScope.launch {
      repository
        .importBackupJson(json)
        .onSuccess { (cCount, tCount) ->
          _statusMessage.value = "تم استعادة $cCount زبون و $tCount عملية بنجاح"
        }
        .onFailure {
          _statusMessage.value = "ملف النسخة الاحتياطية غير صالح"
        }
    }
  }

  // Preferences & Lock
  fun unlockWithPin(pin: String): Boolean {
    val ok = preferencesManager.verifyPin(pin, preferences.value.pinHash)
    if (ok) _isUnlocked.value = true
    return ok
  }

  fun unlockWithBiometric() {
    _isUnlocked.value = true
  }

  fun updateShopName(name: String) {
    viewModelScope.launch { preferencesManager.updateShopName(name) }
  }

  fun updateDefaultCurrency(currency: LedgerCurrency) {
    viewModelScope.launch { preferencesManager.updateDefaultCurrency(currency) }
  }

  fun updateOverdueDays(days: Int) {
    viewModelScope.launch { preferencesManager.updateOverdueDays(days) }
  }

  fun updateThemeMode(mode: ThemeMode) {
    viewModelScope.launch { preferencesManager.updateThemeMode(mode) }
  }

  fun setPin(pin: String?) {
    viewModelScope.launch {
      preferencesManager.setPin(pin)
      if (!pin.isNullOrBlank()) {
        _isUnlocked.value = true
      }
      _statusMessage.value = if (pin.isNullOrBlank()) "تم إلغاء رمز القفل" else "تم تفعيل رمز PIN بنجاح"
    }
  }

  fun setBiometricEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesManager.setBiometricEnabled(enabled) }
  }

  fun setPeriodicReminderEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesManager.setPeriodicReminderEnabled(enabled) }
  }

  fun updateTemplate(type: ReminderTemplateType, content: String) {
    viewModelScope.launch {
      preferencesManager.updateTemplate(type, content)
      _statusMessage.value = "تم حفظ قالب التذكير"
    }
  }

  companion object {
    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          val db = AppDatabase.getInstance(context)
          val repo = DebtRepository(db.debtDao())
          val prefs = PreferencesManager(context)
          val ai = PlaceholderAiRepository()
          return LedgerViewModel(repo, prefs, ai) as T
        }
      }
  }
}
