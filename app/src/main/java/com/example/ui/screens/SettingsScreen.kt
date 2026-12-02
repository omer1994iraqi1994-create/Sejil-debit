package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.AppPreferences
import com.example.data.local.LedgerCurrency
import com.example.data.local.ReminderTemplateType
import com.example.data.local.ThemeMode
import com.example.ui.LedgerViewModel
import com.example.util.ReminderNotificationHelper
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
  prefs: AppPreferences,
  overdueCount: Int,
  viewModel: LedgerViewModel,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var shopNameInput by remember(prefs.shopName) { mutableStateOf(prefs.shopName) }
  var showPinDialog by remember { mutableStateOf(false) }
  var editingTemplateType by remember { mutableStateOf<ReminderTemplateType?>(null) }

  // Backup Export (SAF)
  val exportLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
      if (uri != null) {
        scope.launch {
          val json = viewModel.exportBackupJson()
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
          }
          onShowMessage("تم تصدير النسخة الاحتياطية بنجاح")
        }
      }
    }

  // Backup Import (SAF)
  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        scope.launch {
          val json =
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          if (!json.isNullOrBlank()) {
            viewModel.importBackupJson(json)
          }
        }
      }
    }

  val notifPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        viewModel.setPeriodicReminderEnabled(true)
        ReminderNotificationHelper.showOverdueReminderNotification(context, overdueCount)
      } else {
        onShowMessage("يرجى السماح بالإشعارات لتفعيل التذكير الدوري")
      }
    }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(
        text = "الإعدادات والأمان",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
    }

    // Shop Settings
    item {
      SettingsSectionCard(title = "معلومات المحل والعملة") {
        OutlinedTextField(
          value = shopNameInput,
          onValueChange = { shopNameInput = it },
          label = { Text("اسم المحل") },
          leadingIcon = { Icon(Icons.Filled.Store, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_shop_name_input"),
        )
        Button(
          onClick = {
            viewModel.updateShopName(shopNameInput)
            onShowMessage("تم حفظ اسم المحل")
          },
          modifier = Modifier.align(Alignment.End).height(48.dp).testTag("settings_save_shop_name"),
        ) {
          Text("حفظ الاسم")
        }

        Text("العملة الافتراضية:", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LedgerCurrency.entries.forEach { curr ->
            FilterChip(
              selected = prefs.defaultCurrency == curr,
              onClick = { viewModel.updateDefaultCurrency(curr) },
              label = { Text("${curr.labelAr} (${curr.symbolAr})") },
            )
          }
        }

        Text(
          "تنبيه المتأخرين بعد (يوم):",
          style = MaterialTheme.typography.labelLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(7, 14, 30, 60).forEach { days ->
            FilterChip(
              selected = prefs.overdueDaysThreshold == days,
              onClick = { viewModel.updateOverdueDays(days) },
              label = { Text("$days يوم") },
            )
          }
        }
      }
    }

    // Theme Mode
    item {
      SettingsSectionCard(title = "المظهر والوضع الليلي") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ThemeMode.entries.forEach { mode ->
            FilterChip(
              selected = prefs.themeMode == mode,
              onClick = { viewModel.updateThemeMode(mode) },
              label = { Text(mode.labelAr) },
              modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
            )
          }
        }
      }
    }

    // Security & Lock
    item {
      SettingsSectionCard(title = "قفل التطبيق والأمان") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Filled.Lock, contentDescription = null)
            Column {
              Text("قفل برمز PIN", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                text = if (!prefs.pinHash.isNullOrBlank()) "مفعّل (4 أرقام)" else "غير مفعّل",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
              onClick = { showPinDialog = true },
              modifier = Modifier.height(48.dp).testTag("settings_set_pin_button"),
            ) {
              Text(if (!prefs.pinHash.isNullOrBlank()) "تغيير" else "تفعيل")
            }
            if (!prefs.pinHash.isNullOrBlank()) {
              TextButton(
                onClick = { viewModel.setPin(null) },
                modifier = Modifier.height(48.dp),
              ) {
                Text("إلغاء")
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Filled.Fingerprint, contentDescription = null)
            Column {
              Text("فتح ببصمة الإصبع", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                text = "استخدام بصمة الجهاز لفتح السجل",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Switch(
            checked = prefs.biometricEnabled,
            onCheckedChange = { viewModel.setBiometricEnabled(it) },
            modifier = Modifier.testTag("settings_biometric_switch"),
          )
        }
      }
    }

    // WhatsApp Templates & Notifications
    item {
      SettingsSectionCard(title = "قوالب رسائل واتساب والتذكير") {
        Text(
          text = "المتغيرات المتاحة: {اسم_الزبون} {المبلغ} {العملة} {التاريخ} {اسم_المحل}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ReminderTemplateType.entries.forEach { t ->
            OutlinedButton(
              onClick = { editingTemplateType = t },
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text(t.labelAr)
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Filled.Notifications, contentDescription = null)
            Column {
              Text("تذكير دوري بالإشعارات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                text = "تنبيه لفتح التذكير الجماعي بضغطة واحدة",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Switch(
            checked = prefs.periodicReminderEnabled,
            onCheckedChange = { enabled ->
              if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted =
                  ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                  ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                  viewModel.setPeriodicReminderEnabled(true)
                  ReminderNotificationHelper.showOverdueReminderNotification(context, overdueCount)
                } else {
                  notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
              } else {
                viewModel.setPeriodicReminderEnabled(enabled)
                if (enabled) {
                  ReminderNotificationHelper.showOverdueReminderNotification(context, overdueCount)
                }
              }
            },
          )
        }
      }
    }

    // Backup & Restore
    item {
      SettingsSectionCard(title = "النسخ الاحتياطي واستعادة البيانات") {
        Text(
          text = "تُحفظ جميع البيانات محلياً في قاعدة بيانات Room وتعمل بدون إنترنت.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = {
              exportLauncher.launch("smart_debt_backup_${System.currentTimeMillis()}.json")
            },
            modifier = Modifier.weight(1f).height(48.dp).testTag("export_backup_button"),
          ) {
            Icon(Icons.Filled.Upload, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("تصدير JSON")
          }
          OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
            modifier = Modifier.weight(1f).height(48.dp).testTag("import_backup_button"),
          ) {
            Icon(Icons.Filled.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("استيراد JSON")
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(top = 4.dp),
        ) {
          Icon(
            Icons.Filled.CloudOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text =
              "المزامنة السحابية وميزات الذكاء الاصطناعي التوليدي عبر Gemini تتطلب تفعيل إعداد Firebase.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }

  if (showPinDialog) {
    var pinInput by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showPinDialog = false },
      title = { Text("تعيين رمز PIN (4 أرقام)") },
      text = {
        OutlinedTextField(
          value = pinInput,
          onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it },
          label = { Text("أدخل 4 أرقام") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("pin_setup_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (pinInput.length == 4) {
              viewModel.setPin(pinInput)
              showPinDialog = false
            }
          },
          enabled = pinInput.length == 4,
          modifier = Modifier.height(48.dp).testTag("pin_setup_confirm"),
        ) {
          Text("حفظ")
        }
      },
      dismissButton = {
        TextButton(onClick = { showPinDialog = false }, modifier = Modifier.height(48.dp)) {
          Text("إلغاء")
        }
      },
    )
  }

  val tType = editingTemplateType
  if (tType != null) {
    var content by remember(tType) { mutableStateOf(prefs.templateFor(tType)) }
    AlertDialog(
      onDismissRequest = { editingTemplateType = null },
      title = { Text("تعديل قالب (${tType.labelAr})") },
      text = {
        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          minLines = 4,
          maxLines = 7,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.updateTemplate(tType, content)
            editingTemplateType = null
          },
          modifier = Modifier.height(48.dp),
        ) {
          Text("حفظ القالب")
        }
      },
      dismissButton = {
        TextButton(onClick = { editingTemplateType = null }, modifier = Modifier.height(48.dp)) {
          Text("إلغاء")
        }
      },
    )
  }
}

@Composable
private fun SettingsSectionCard(
  title: String,
  content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      content = {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
        content()
      },
    )
  }
}
