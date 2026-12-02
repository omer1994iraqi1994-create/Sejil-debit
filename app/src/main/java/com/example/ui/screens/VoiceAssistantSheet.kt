package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.data.local.TransactionType
import com.example.data.repository.PlaceholderAiRepository
import com.example.ui.IntentDetectionUiState
import com.example.ui.LedgerViewModel
import com.example.ui.VoiceIntentViewModel
import com.example.ui.VoiceUiState
import com.example.ui.components.AiNoticeBanner
import com.example.util.NumberFormatter
import com.example.util.VoiceSpeechController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantSheet(
  viewModel: LedgerViewModel,
  voiceState: VoiceUiState,
  customers: List<CustomerWithBalance>,
  onDismiss: () -> Unit,
  intentViewModel: VoiceIntentViewModel = viewModel(factory = VoiceIntentViewModel.factory()),
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var manualInput by remember { mutableStateOf("") }
  var isEditingConfirmation by remember { mutableStateOf(false) }
  var showJsonPreview by remember { mutableStateOf(true) }
  val intentDetectionState by intentViewModel.uiState.collectAsStateWithLifecycle()
  val customerNames = remember(customers) { customers.map { it.customer.name } }

  var speechControllerRef by remember { mutableStateOf<VoiceSpeechController?>(null) }

  val speechController = remember {
    VoiceSpeechController(
      context = context,
      onPartialOrFinalText = { text, isFinal ->
        manualInput = text
        if (isFinal) {
          intentViewModel.detectIntent(text, customerNames)
          viewModel.processVoiceText(text) { reply ->
            speechControllerRef?.speakArabic(reply)
          }
        } else {
          viewModel.setVoiceListening(text)
        }
      },
      onListeningChanged = { listening ->
        if (listening && voiceState !is VoiceUiState.Listening) {
          viewModel.setVoiceListening(manualInput)
        }
      },
      onError = { msg -> viewModel.setVoiceError(msg) },
    ).also { speechControllerRef = it }
  }

  val speakReply: (String) -> Unit = remember(speechController) {
    { text -> speechController.speakArabic(text) }
  }

  // Re-wire callback cleanly via DisposableEffect
  DisposableEffect(Unit) {
    onDispose { speechController.release() }
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        viewModel.setVoiceListening("")
        speechController.startListening()
      } else {
        viewModel.setVoiceError("تم رفض صلاحية المايكروفون. يمكنك كتابة الأمر الصوتي مباشرة بالأسفل.")
      }
    }

  fun startMic() {
    val hasPerm =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (hasPerm) {
      viewModel.setVoiceListening("")
      speechController.startListening()
    } else {
      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.voice_assistant_title),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = stringResource(R.string.voice_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      AiNoticeBanner(noticeText = PlaceholderAiRepository.FIREBASE_REQUIRED_NOTICE)

      // Mic Trigger + Input Field
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val listening = voiceState is VoiceUiState.Listening
        FilledIconButton(
          onClick = {
            if (listening) {
              speechController.stopListening()
              if (manualInput.isNotBlank()) {
                viewModel.processVoiceText(manualInput, speakReply)
              } else {
                viewModel.resetVoiceState()
              }
            } else {
              startMic()
            }
          },
          colors =
            IconButtonDefaults.filledIconButtonColors(
              containerColor =
                if (listening) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            ),
          modifier = Modifier.size(60.dp).testTag("voice_sheet_mic_button"),
          shape = CircleShape,
        ) {
          Icon(
            imageVector = if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
            contentDescription = if (listening) "إيقاف الاستماع" else "ابدأ التحدث",
            modifier = Modifier.size(28.dp),
          )
        }

        OutlinedTextField(
          value = manualInput,
          onValueChange = { manualInput = it },
          label = { Text("أو اكتب الأمر العراقي هنا") },
          placeholder = { Text("سجل على أبو علي 50 ألف دين") },
          modifier = Modifier.weight(1f).testTag("voice_text_input"),
          singleLine = true,
        )
      }

      // Quick Iraqi dialect example chips
      val examples =
        listOf(
          "سجل على أبو علي 50 ألف دين",
          "حسام سدد 25 ألف",
          "شكد على أم محمد؟",
          "سجل على نور ربع مليون",
        )
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        examples.forEach { sample ->
          AssistChip(
            onClick = {
              manualInput = sample
              isEditingConfirmation = false
              intentViewModel.detectIntent(sample, customerNames)
              viewModel.processVoiceText(sample, speakReply)
            },
            label = { Text(sample, style = MaterialTheme.typography.bodySmall) },
          )
        }
      }

      Button(
        onClick = {
          isEditingConfirmation = false
          intentViewModel.detectIntent(manualInput, customerNames)
          viewModel.processVoiceText(manualInput, speakReply)
        },
        enabled = manualInput.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("voice_analyze_button"),
      ) {
        Text("تحليل الأمر الصوتي")
      }

      // State rendering
      when (voiceState) {
        is VoiceUiState.Idle -> Unit
        is VoiceUiState.Listening -> {
          Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp))
            Text(
              text =
                if (voiceState.partialText.isBlank()) "  جاري الاستماع باللهجة العراقية..."
                else "  ${voiceState.partialText}",
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        is VoiceUiState.Processing -> {
          Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.Center,
          ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
          }
        }
        is VoiceUiState.Error -> {
          Card(
            colors =
              CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
          ) {
            Text(
              text = voiceState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
        is VoiceUiState.InquiryResult -> {
          Card(
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
              ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "نتيجة الاستعلام الصوتي",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                FilledIconButton(
                  onClick = { speechController.speakArabic(voiceState.spokenReply) },
                  modifier = Modifier.size(48.dp).testTag("voice_speak_reply_button"),
                ) {
                  Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "قراءة بالصوت")
                }
              }

              Text(
                text = voiceState.spokenReply,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )

              // Disambiguation options if multiple matches or no single match
              val candidateIds = voiceState.intent.candidateCustomerIds
              val candidates =
                if (candidateIds.isNotEmpty()) customers.filter { it.customer.id in candidateIds }
                else customers.take(5)

              if (voiceState.selectedCustomer == null && candidates.isNotEmpty()) {
                Text(
                  text = "اختر الزبون المقصود:",
                  style = MaterialTheme.typography.labelLarge,
                )
                candidates.forEach { cand ->
                  OutlinedButton(
                    onClick = { viewModel.selectDisambiguatedInquiryCustomer(cand, speakReply) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                  ) {
                    Text(cand.customer.name)
                  }
                }
              }
            }
          }
        }
        is VoiceUiState.Confirmation -> {
          val selectedCustomer =
            customers.firstOrNull { it.customer.id == voiceState.selectedCustomerId }
          val amountNum =
            NumberFormatter.normalizeDigits(voiceState.editableAmount)
              .replace(",", "")
              .toDoubleOrNull() ?: 0.0
          val formattedAmt =
            NumberFormatter.formatAmount(amountNum, voiceState.editableCurrency)
          val actionLabel =
            if (voiceState.editableType == TransactionType.DEBT) "تسجيل دين" else "تسجيل تسديد"
          val targetLabel = selectedCustomer?.customer?.name ?: voiceState.intent.customerQuery

          Card(
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
              ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = "$actionLabel $formattedAmt على $targetLabel؟",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )

              // Customer disambiguation or selector if ambiguous or missing
              val candidateList =
                if (voiceState.intent.candidateCustomerIds.size > 1) {
                  customers.filter { it.customer.id in voiceState.intent.candidateCustomerIds }
                } else if (selectedCustomer == null) {
                  customers
                } else {
                  emptyList()
                }

              if (candidateList.isNotEmpty()) {
                Text(
                  text =
                    if (voiceState.intent.candidateCustomerIds.size > 1)
                      "تم العثور على أكثر من اسم مشابه، اختر الزبون:"
                    else "الزبون غير مسجل بعد — اختر زبوناً أو أضفه تلقائياً:",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
                candidateList.take(5).forEach { cand ->
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clickable {
                          viewModel.updateVoiceConfirmation(selectedCustomerId = cand.customer.id)
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    RadioButton(
                      selected = voiceState.selectedCustomerId == cand.customer.id,
                      onClick = {
                        viewModel.updateVoiceConfirmation(selectedCustomerId = cand.customer.id)
                      },
                    )
                    Text(cand.customer.name, style = MaterialTheme.typography.bodyLarge)
                  }
                }
              }

              if (isEditingConfirmation) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  TransactionType.entries.forEach { t ->
                    FilterChip(
                      selected = voiceState.editableType == t,
                      onClick = { viewModel.updateVoiceConfirmation(type = t) },
                      label = { Text(t.labelAr) },
                    )
                  }
                  LedgerCurrency.entries.forEach { c ->
                    FilterChip(
                      selected = voiceState.editableCurrency == c,
                      onClick = { viewModel.updateVoiceConfirmation(currency = c) },
                      label = { Text(c.symbolAr) },
                    )
                  }
                }
                OutlinedTextField(
                  value = voiceState.editableAmount,
                  onValueChange = { viewModel.updateVoiceConfirmation(amount = it) },
                  label = { Text("تعديل المبلغ") },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                  modifier = Modifier.fillMaxWidth(),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = { isEditingConfirmation = !isEditingConfirmation },
                  modifier = Modifier.weight(1f).height(48.dp).testTag("voice_edit_button"),
                ) {
                  Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                  Text("  تعديل")
                }

                if (voiceState.selectedCustomerId != null) {
                  Button(
                    onClick = { viewModel.confirmVoiceTransaction(createCustomerIfMissing = false) },
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("voice_confirm_yes_button"),
                  ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  نعم، احفظ")
                  }
                } else {
                  Button(
                    onClick = { viewModel.confirmVoiceTransaction(createCustomerIfMissing = true) },
                    modifier = Modifier.weight(1.6f).height(48.dp).testTag("voice_confirm_create_button"),
                  ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("  إضافة وحفظ")
                  }
                }
              }
            }
          }
        }
      }

      if (intentDetectionState is IntentDetectionUiState.Success) {
        val successState = intentDetectionState as IntentDetectionUiState.Success
        Card(
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("voice_json_preview_card"),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "البيانات المستخرجة (JSON)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
              TextButton(onClick = { showJsonPreview = !showJsonPreview }) {
                Text(if (showJsonPreview) "إخفاء" else "عرض")
              }
            }
            if (showJsonPreview) {
              Text(
                text = successState.result.rawJson,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      TextButton(
        onClick = {
          speechController.stopListening()
          intentViewModel.reset()
          onDismiss()
        },
        modifier = Modifier.align(Alignment.End).height(48.dp),
      ) {
        Text("إغلاق")
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}
