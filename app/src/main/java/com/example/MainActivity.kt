package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.LedgerViewModel
import com.example.ui.components.VoiceFloatingButton
import com.example.ui.screens.AddEditCustomerDialog
import com.example.ui.screens.BulkWhatsAppScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.ReportsAndSummaryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceAssistantSheet
import com.example.ui.theme.SmartDebtLedgerTheme
import com.example.util.ReminderNotificationHelper
import kotlinx.coroutines.launch

object Routes {
  const val HOME = "home"
  const val REPORTS = "reports"
  const val REMINDERS = "reminders"
  const val SETTINGS = "settings"
  const val CUSTOMER_DETAIL = "customer/{customerId}"

  fun customerDetail(customerId: Long) = "customer/$customerId"
}

private data class BottomTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

class MainActivity : FragmentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    val openBulkReminders =
      intent?.getBooleanExtra(ReminderNotificationHelper.EXTRA_OPEN_BULK_REMINDERS, false) == true

    setContent {
      val context = LocalContext.current
      val viewModel: LedgerViewModel =
        viewModel(factory = remember(context) { LedgerViewModel.factory(context) })
      val prefs by viewModel.preferences.collectAsStateWithLifecycle()
      val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()

      SmartDebtLedgerTheme(themeMode = prefs.themeMode) {
        if (prefs.isLockEnabled && !isUnlocked) {
          LockScreen(
            hasPin = !prefs.pinHash.isNullOrBlank(),
            biometricEnabled = prefs.biometricEnabled,
            onVerifyPin = { pin -> viewModel.unlockWithPin(pin) },
            onBiometricSuccess = { viewModel.unlockWithBiometric() },
          )
        } else {
          SmartDebtLedgerApp(
            viewModel = viewModel,
            startOnBulkReminders = openBulkReminders,
          )
        }
      }
    }
  }
}

@Composable
private fun SmartDebtLedgerApp(
  viewModel: LedgerViewModel,
  startOnBulkReminders: Boolean,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val prefs by viewModel.preferences.collectAsStateWithLifecycle()
  val homeState by viewModel.homeUiState.collectAsStateWithLifecycle()
  val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
  val allTransactions by viewModel.allTransactions.collectAsStateWithLifecycle()
  val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
  val smartSummary by viewModel.smartSummary.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

  var showAddCustomerDialog by remember { mutableStateOf(false) }
  var showVoiceSheet by remember { mutableStateOf(false) }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  LaunchedEffect(startOnBulkReminders) {
    if (startOnBulkReminders) {
      navController.navigate(Routes.REMINDERS) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
    }
  }

  val tabs = remember {
    listOf(
      BottomTab(Routes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
      BottomTab(Routes.REPORTS, R.string.nav_reports, Icons.Filled.Analytics, Icons.Outlined.Analytics),
      BottomTab(Routes.REMINDERS, R.string.nav_reminders, Icons.Filled.Campaign, Icons.Outlined.Campaign),
      BottomTab(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
    )
  }

  val isTopLevelRoute =
    currentDestination?.hierarchy?.any { dest ->
      tabs.any { it.route == dest.route }
    } == true

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    floatingActionButton = {
      if (isTopLevelRoute) {
        VoiceFloatingButton(
          onClick = {
            viewModel.resetVoiceState()
            showVoiceSheet = true
          }
        )
      }
    },
    bottomBar = {
      if (isTopLevelRoute) {
        NavigationBar {
          tabs.forEach { tab ->
            val selected =
              currentDestination?.hierarchy?.any { it.route == tab.route } == true
            NavigationBarItem(
              selected = selected,
              onClick = {
                navController.navigate(tab.route) {
                  popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                  launchSingleTop = true
                  restoreState = true
                }
              },
              icon = {
                Icon(
                  imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                  contentDescription = stringResource(tab.labelRes),
                )
              },
              label = { Text(stringResource(tab.labelRes)) },
              modifier = Modifier.testTag("nav_tab_${tab.route}"),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      NavHost(
        navController = navController,
        startDestination = Routes.HOME,
      ) {
        composable(Routes.HOME) {
          HomeScreen(
            uiState = homeState,
            prefs = prefs,
            onSearchChange = viewModel::setSearchQuery,
            onFilterChange = viewModel::setFilter,
            onCustomerClick = { id -> navController.navigate(Routes.customerDetail(id)) },
            onAddCustomerClick = { showAddCustomerDialog = true },
            onBulkReminderClick = {
              navController.navigate(Routes.REMINDERS) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
          )
        }

        composable(Routes.REPORTS) {
          ReportsAndSummaryScreen(
            customers = allCustomers,
            transactions = allTransactions,
            prefs = prefs,
            smartSummary = smartSummary,
            onRefreshSummary = viewModel::refreshWeeklySummary,
            onCustomerClick = { id -> navController.navigate(Routes.customerDetail(id)) },
          )
        }

        composable(Routes.REMINDERS) {
          BulkWhatsAppScreen(
            customers = allCustomers,
            prefs = prefs,
            onMarkReminderSent = viewModel::markReminderSent,
          )
        }

        composable(Routes.SETTINGS) {
          SettingsScreen(
            prefs = prefs,
            overdueCount = homeState.overdueCount,
            viewModel = viewModel,
            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
          )
        }

        composable(
          route = Routes.CUSTOMER_DETAIL,
          arguments = listOf(navArgument("customerId") { type = NavType.LongType }),
        ) { backStackEntry ->
          val customerId = backStackEntry.arguments?.getLong("customerId") ?: return@composable
          CustomerDetailScreen(
            customerId = customerId,
            viewModel = viewModel,
            prefs = prefs,
            onBack = { navController.popBackStack() },
            onOpenVoice = {
              viewModel.resetVoiceState()
              showVoiceSheet = true
            },
          )
        }
      }
    }
  }

  if (showAddCustomerDialog) {
    AddEditCustomerDialog(
      defaultCurrency = prefs.defaultCurrency,
      onDismiss = { showAddCustomerDialog = false },
      onConfirm = { name, phone, notes, curr ->
        viewModel.addCustomer(name, phone, notes, curr)
        showAddCustomerDialog = false
      },
    )
  }

  if (showVoiceSheet) {
    VoiceAssistantSheet(
      viewModel = viewModel,
      voiceState = voiceState,
      customers = allCustomers,
      onDismiss = {
        viewModel.resetVoiceState()
        showVoiceSheet = false
      },
    )
  }
}
