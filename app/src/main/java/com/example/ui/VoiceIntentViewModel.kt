package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.LedgerCurrency
import com.example.data.repository.IntentDetectionJsonResult
import com.example.data.repository.IntentDetectionService
import com.example.data.repository.PlaceholderAiRepository
import com.example.data.repository.PlaceholderIntentDetectionService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "VoiceIntentViewModel"

sealed interface IntentDetectionUiState {
  data object Idle : IntentDetectionUiState

  data object Loading : IntentDetectionUiState

  data class Success(val result: IntentDetectionJsonResult) : IntentDetectionUiState

  data class Error(val message: String, val notice: String) : IntentDetectionUiState
}

class VoiceIntentViewModel(
  private val intentDetectionService: IntentDetectionService = PlaceholderIntentDetectionService(),
) : ViewModel() {

  private val _uiState = MutableStateFlow<IntentDetectionUiState>(IntentDetectionUiState.Idle)
  val uiState: StateFlow<IntentDetectionUiState> = _uiState.asStateFlow()

  fun detectIntent(
    transcript: String,
    knownCustomerNames: List<String>,
    defaultCurrency: LedgerCurrency = LedgerCurrency.IQD,
  ) {
    if (transcript.isBlank()) {
      _uiState.value =
        IntentDetectionUiState.Error(
          message = "النص الصوتي فارغ، يرجى التحدث أو كتابة العبارة أولاً.",
          notice = PlaceholderAiRepository.FIREBASE_REQUIRED_NOTICE,
        )
      return
    }

    viewModelScope.launch {
      _uiState.value = IntentDetectionUiState.Loading
      try {
        val result =
          withTimeout(60_000L) {
            intentDetectionService.detectIntentFromTranscript(
              transcript = transcript,
              knownCustomerNames = knownCustomerNames,
              defaultCurrency = defaultCurrency,
            )
          }
        _uiState.value = IntentDetectionUiState.Success(result)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Intent detection timed out", e)
        _uiState.value =
          IntentDetectionUiState.Error(
            message = "انتهت مهلة تحليل النص الصوتي. حاول مرة أخرى.",
            notice = PlaceholderAiRepository.FIREBASE_REQUIRED_NOTICE,
          )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Intent detection failed", e)
        _uiState.value =
          IntentDetectionUiState.Error(
            message = e.localizedMessage ?: "تعذر تحليل النية من النص.",
            notice = PlaceholderAiRepository.FIREBASE_REQUIRED_NOTICE,
          )
      }
    }
  }

  fun reset() {
    _uiState.value = IntentDetectionUiState.Idle
  }

  companion object {
    fun factory(
      service: IntentDetectionService = PlaceholderIntentDetectionService(),
    ): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return VoiceIntentViewModel(service) as T
        }
      }
  }
}
