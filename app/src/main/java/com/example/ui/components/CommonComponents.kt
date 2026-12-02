package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.ui.theme.DebtRed
import com.example.ui.theme.DebtRedDarkBg
import com.example.ui.theme.DebtRedLightBg
import com.example.ui.theme.OverdueAmber
import com.example.ui.theme.OverdueAmberDarkBg
import com.example.ui.theme.OverdueAmberLightBg
import com.example.ui.theme.PaidGreen
import com.example.ui.theme.PaidGreenDarkBg
import com.example.ui.theme.PaidGreenLightBg
import com.example.util.NumberFormatter

@Composable
fun CustomerAvatar(name: String, isOverdue: Boolean, modifier: Modifier = Modifier) {
  val initial = name.trim().firstOrNull()?.toString() ?: "ز"
  val bgColor =
    if (isOverdue) MaterialTheme.colorScheme.tertiaryContainer
    else MaterialTheme.colorScheme.primaryContainer
  val fgColor =
    if (isOverdue) MaterialTheme.colorScheme.onTertiaryContainer
    else MaterialTheme.colorScheme.onPrimaryContainer

  Box(
    modifier = modifier.size(48.dp).clip(CircleShape).background(bgColor),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initial,
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      color = fgColor,
    )
  }
}

@Composable
fun BalanceChip(amount: Double, currency: LedgerCurrency, modifier: Modifier = Modifier) {
  val isDark = isSystemInDarkTheme()
  val (bg, fg) =
    when {
      amount > 0.0 -> (if (isDark) DebtRedDarkBg else DebtRedLightBg) to DebtRed
      amount <= 0.0 -> (if (isDark) PaidGreenDarkBg else PaidGreenLightBg) to PaidGreen
      else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = bg,
  ) {
    Text(
      text =
        if (amount <= 0.0) "خالص"
        else NumberFormatter.formatAmount(amount, currency),
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = fg,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun OverdueBadge(days: Int, modifier: Modifier = Modifier) {
  val isDark = isSystemInDarkTheme()
  val bg = if (isDark) OverdueAmberDarkBg else OverdueAmberLightBg
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = bg,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.WarningAmber,
        contentDescription = "متأخر",
        tint = OverdueAmber,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = "متأخر $days يوم",
        style = MaterialTheme.typography.labelSmall,
        color = OverdueAmber,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
fun AiNoticeBanner(noticeText: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
  ) {
    Row(
      modifier = Modifier.padding(12.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Info,
        contentDescription = "تنبيه الذكاء الاصطناعي",
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = noticeText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    }
  }
}

@Composable
fun VoiceFloatingButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
  FloatingActionButton(
    onClick = onClick,
    containerColor = MaterialTheme.colorScheme.secondary,
    contentColor = MaterialTheme.colorScheme.onSecondary,
    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
    modifier = modifier.size(60.dp).testTag("voice_mic_fab"),
  ) {
    Icon(
      imageVector = Icons.Filled.Mic,
      contentDescription = "الإدخال الصوتي باللهجة العراقية",
      modifier = Modifier.size(28.dp),
    )
  }
}

@Composable
fun EmptyLedgerState(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxWidth().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_ledger_empty),
      contentDescription = "سجل الديون فارغ",
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.fillMaxWidth(0.75f).height(170.dp).clip(RoundedCornerShape(20.dp)),
    )
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = stringResource(R.string.empty_ledger_title),
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
      color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = stringResource(R.string.empty_ledger_subtitle),
      style = MaterialTheme.typography.bodyMedium,
      textAlign = TextAlign.Center,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
fun CustomerBalanceSummaryText(
  customer: CustomerWithBalance,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier, horizontalAlignment = Alignment.End) {
    if (customer.balanceIqd != 0.0 || customer.balanceUsd == 0.0) {
      BalanceChip(amount = customer.balanceIqd, currency = LedgerCurrency.IQD)
    }
    if (customer.balanceUsd != 0.0) {
      if (customer.balanceIqd != 0.0) Spacer(modifier = Modifier.height(4.dp))
      BalanceChip(amount = customer.balanceUsd, currency = LedgerCurrency.USD)
    }
  }
}
