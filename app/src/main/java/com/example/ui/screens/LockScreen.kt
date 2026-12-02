package com.example.ui.screens

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R

@Composable
fun LockScreen(
  hasPin: Boolean,
  biometricEnabled: Boolean,
  onVerifyPin: (String) -> Boolean,
  onBiometricSuccess: () -> Unit,
) {
  val context = LocalContext.current
  var enteredPin by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  fun launchBiometric() {
    val activity = context as? FragmentActivity ?: return
    val manager = BiometricManager.from(activity)
    val canAuth =
      manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
    if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
      errorText = "البصمة غير متوفرة أو غير مسجلة على هذا الجهاز"
      return
    }
    val prompt =
      BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
          override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onBiometricSuccess()
          }

          override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            errorText = errString.toString()
          }
        },
      )
    val promptInfo =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle("فتح سجل الديون الذكي")
        .setSubtitle("استخدم بصمة الإصبع للدخول إلى السجل")
        .setNegativeButtonText("استخدام رمز PIN")
        .build()
    prompt.authenticate(promptInfo)
  }

  LaunchedEffect(biometricEnabled) {
    if (biometricEnabled) {
      launchBiometric()
    }
  }

  Scaffold { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(72.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = "قفل التطبيق",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(36.dp),
            )
          }
        }

        Text(
          text = stringResource(R.string.pin_lock_title),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = stringResource(R.string.pin_lock_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        if (hasPin) {
          // 4-dot PIN indicator
          Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(4) { index ->
              val filled = index < enteredPin.length
              Surface(
                shape = CircleShape,
                color =
                  if (filled) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(18.dp),
              ) {}
            }
          }

          if (errorText != null) {
            Text(
              text = errorText!!,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Numeric keypad
          val rows =
            listOf(
              listOf("1", "2", "3"),
              listOf("4", "5", "6"),
              listOf("7", "8", "9"),
              listOf("BIO", "0", "DEL"),
            )
          rows.forEach { row ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
              row.forEach { key ->
                when (key) {
                  "BIO" -> {
                    if (biometricEnabled) {
                      FilledTonalButton(
                        onClick = { launchBiometric() },
                        modifier = Modifier.size(68.dp).testTag("pin_biometric_button"),
                        shape = CircleShape,
                      ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = "فتح بالبصمة")
                      }
                    } else {
                      Spacer(modifier = Modifier.size(68.dp))
                    }
                  }
                  "DEL" -> {
                    FilledTonalButton(
                      onClick = {
                        if (enteredPin.isNotEmpty()) {
                          enteredPin = enteredPin.dropLast(1)
                          errorText = null
                        }
                      },
                      modifier = Modifier.size(68.dp).testTag("pin_backspace_button"),
                      shape = CircleShape,
                    ) {
                      Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "حذف")
                    }
                  }
                  else -> {
                    FilledTonalButton(
                      onClick = {
                        if (enteredPin.length < 4) {
                          val next = enteredPin + key
                          enteredPin = next
                          errorText = null
                          if (next.length == 4) {
                            if (!onVerifyPin(next)) {
                              errorText = "رمز PIN غير صحيح، حاول مرة أخرى"
                              enteredPin = ""
                            }
                          }
                        }
                      },
                      modifier = Modifier.size(68.dp).testTag("pin_digit_$key"),
                      shape = CircleShape,
                    ) {
                      Text(
                        text = key,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
              }
            }
          }
        } else if (biometricEnabled) {
          FilledTonalButton(
            onClick = { launchBiometric() },
            modifier = Modifier.height(56.dp).testTag("unlock_biometric_only_button"),
          ) {
            Icon(Icons.Filled.Fingerprint, contentDescription = null)
            Text("  فتح ببصمة الإصبع", style = MaterialTheme.typography.titleMedium)
          }
        }
      }
    }
  }
}
