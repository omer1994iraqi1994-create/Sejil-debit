package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.ui.CustomerFilter
import com.example.ui.HomeUiState
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.CustomerBalanceSummaryText
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.OverdueBadge
import com.example.ui.theme.DebtRed
import com.example.util.NumberFormatter

@Composable
fun HomeScreen(
  uiState: HomeUiState,
  prefs: AppPreferences,
  onSearchChange: (String) -> Unit,
  onFilterChange: (CustomerFilter) -> Unit,
  onCustomerClick: (Long) -> Unit,
  onAddCustomerClick: () -> Unit,
  onBulkReminderClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Hero Summary Card
    item {
      HeroDebtSummaryCard(
        shopName = prefs.shopName,
        totalDebtIqd = uiState.totalDebtIqd,
        totalDebtUsd = uiState.totalDebtUsd,
        debtorCount = uiState.debtorCount,
        overdueCount = uiState.overdueCount,
        onAddCustomerClick = onAddCustomerClick,
        onBulkReminderClick = onBulkReminderClick,
      )
    }

    // Search Bar
    item {
      OutlinedTextField(
        value = uiState.searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text("ابحث باسم الزبون أو رقم الهاتف...") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "بحث") },
        trailingIcon = {
          if (uiState.searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchChange("") }) {
              Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
      )
    }

    // Filter Chips
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CustomerFilter.entries.forEach { filter ->
          FilterChip(
            selected = uiState.activeFilter == filter,
            onClick = { onFilterChange(filter) },
            label = { Text(filter.labelAr) },
            modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
          )
        }
      }
    }

    // Top 5 Debtors Section
    if (uiState.topDebtors.isNotEmpty() && uiState.searchQuery.isBlank() && uiState.activeFilter == CustomerFilter.ALL) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "أكبر 5 مدينين",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(uiState.topDebtors, key = { "top_${it.customer.id}" }) { debtor ->
              TopDebtorCard(
                customer = debtor,
                onClick = { onCustomerClick(debtor.customer.id) },
              )
            }
          }
        }
      }
    }

    // Customers Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "قائمة الزبائن (${uiState.filteredCustomers.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "اضغط على الزبون لكشف الحساب",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Empty state or Customer List
    if (uiState.filteredCustomers.isEmpty()) {
      item {
        EmptyLedgerState()
        if (uiState.customers.isEmpty()) {
          Spacer(modifier = Modifier.height(8.dp))
          Button(
            onClick = onAddCustomerClick,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("empty_add_customer_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("إضافة أول زبون", style = MaterialTheme.typography.titleMedium)
          }
        }
      }
    } else {
      items(uiState.filteredCustomers, key = { it.customer.id }) { item ->
        CustomerLedgerCard(
          item = item,
          overdueDaysThreshold = prefs.overdueDaysThreshold,
          onClick = { onCustomerClick(item.customer.id) },
        )
      }
    }
  }
}

@Composable
private fun HeroDebtSummaryCard(
  shopName: String,
  totalDebtIqd: Double,
  totalDebtUsd: Double,
  debtorCount: Int,
  overdueCount: Int,
  onAddCustomerClick: () -> Unit,
  onBulkReminderClick: () -> Unit,
) {
  val gradient =
    Brush.linearGradient(
      colors =
        listOf(
          MaterialTheme.colorScheme.primary,
          MaterialTheme.colorScheme.secondary,
        )
    )

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(gradient)
        .padding(18.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = shopName,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.85f),
          )
          Text(
            text = "إجمالي الديون الكلي",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
          )
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color.White.copy(alpha = 0.18f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              Icons.Filled.People,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "$debtorCount مدين",
              style = MaterialTheme.typography.labelLarge,
              color = Color.White,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      Text(
        text = NumberFormatter.formatAmount(totalDebtIqd, LedgerCurrency.IQD),
        style = MaterialTheme.typography.displaySmall,
        color = Color.White,
        fontWeight = FontWeight.Bold,
      )

      if (totalDebtUsd > 0.0) {
        Text(
          text = "+ ${NumberFormatter.formatAmount(totalDebtUsd, LedgerCurrency.USD)}",
          style = MaterialTheme.typography.titleLarge,
          color = Color.White.copy(alpha = 0.92f),
          fontWeight = FontWeight.SemiBold,
        )
      }

      if (overdueCount > 0) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFFFEF3C7).copy(alpha = 0.95f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              Icons.Filled.WarningAmber,
              contentDescription = null,
              tint = Color(0xFFB45309),
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "تنبيه: $overdueCount زبون متأخر عن التسديد",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF78350F),
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onAddCustomerClick,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = Color.White,
              contentColor = MaterialTheme.colorScheme.primary,
            ),
          modifier = Modifier.weight(1f).height(48.dp).testTag("hero_add_customer_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("إضافة زبون", fontWeight = FontWeight.Bold)
        }
        Button(
          onClick = onBulkReminderClick,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = Color.White.copy(alpha = 0.2f),
              contentColor = Color.White,
            ),
          modifier = Modifier.weight(1f).height(48.dp).testTag("hero_send_all_button"),
        ) {
          Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("إرسال للجميع", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun TopDebtorCard(
  customer: CustomerWithBalance,
  onClick: () -> Unit,
) {
  val (amount, currency) = customer.primaryBalance()
  Card(
    modifier =
      Modifier.width(156.dp)
        .clickable(onClick = onClick)
        .testTag("top_debtor_card_${customer.customer.id}"),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = customer.customer.name,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = NumberFormatter.formatAmount(amount, currency),
        style = MaterialTheme.typography.titleSmall,
        color = DebtRed,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "${customer.transactionCount} عمليات",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun CustomerLedgerCard(
  item: CustomerWithBalance,
  overdueDaysThreshold: Int,
  onClick: () -> Unit,
) {
  val isOverdue = item.isOverdue(overdueDaysThreshold)
  Card(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .testTag("customer_card_${item.customer.id}"),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CustomerAvatar(name = item.customer.name, isOverdue = isOverdue)

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = item.customer.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (item.customer.phone.isNotBlank()) {
          Text(
            text = item.customer.phone,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isOverdue) {
            OverdueBadge(days = item.daysSinceLastActivity())
          }
          if (item.customer.lastReminderAt != null) {
            Text(
              text = "آخر تذكير: ${NumberFormatter.formatDate(item.customer.lastReminderAt)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      CustomerBalanceSummaryText(customer = item)
    }
  }
}
