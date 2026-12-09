package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainViewModel
import com.example.ui.screens.CashierScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.VaultSubRoute
import com.example.ui.theme.SilverLedgerTheme

enum class AppDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW("Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    CASHIER("Cashier", Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
    CATALOG("Supply", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    TIMELINE("History", Icons.Filled.History, Icons.Outlined.History),
    VAULT("Vault", Icons.Filled.FolderSpecial, Icons.Outlined.FolderSpecial)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SilverLedgerTheme {
                SilverLedgerApp()
            }
        }
    }
}

@Composable
fun SilverLedgerApp(
    viewModel: MainViewModel = viewModel()
) {
    val owner by viewModel.ownerProfile.collectAsStateWithLifecycle()
    val clients by viewModel.clients.collectAsStateWithLifecycle()
    val catalogItems by viewModel.catalogItems.collectAsStateWithLifecycle()
    val formTemplates by viewModel.formTemplates.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val dashboardMetrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val cashierDraft by viewModel.cashierDraft.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingBackupPreview by viewModel.pendingBackupPreview.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppDestination.OVERVIEW) }
    var vaultSubRoute by rememberSaveable { mutableStateOf(VaultSubRoute.HUB) }
    var timelineAmlInitial by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    currentTab = dest
                                    if (dest != AppDestination.TIMELINE) timelineAmlInitial = false
                                    if (dest == AppDestination.VAULT) vaultSubRoute = VaultSubRoute.HUB
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier.testTag("nav_${dest.name}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    currentTab = dest
                                    if (dest != AppDestination.TIMELINE) timelineAmlInitial = false
                                    if (dest == AppDestination.VAULT) vaultSubRoute = VaultSubRoute.HUB
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.name}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        AppDestination.OVERVIEW -> OverviewScreen(
                            owner = owner,
                            metrics = dashboardMetrics,
                            selectedPeriod = selectedPeriod,
                            onSelectPeriod = viewModel::setPeriod,
                            onNavigateToCashier = { currentTab = AppDestination.CASHIER },
                            onNavigateToOwnerInfo = {
                                vaultSubRoute = VaultSubRoute.OWNER_INFO
                                currentTab = AppDestination.VAULT
                            },
                            onNavigateToExports = {
                                vaultSubRoute = VaultSubRoute.HUB
                                currentTab = AppDestination.VAULT
                            },
                            onNavigateToCatalog = { currentTab = AppDestination.CATALOG },
                            onNavigateToAmlTimeline = {
                                timelineAmlInitial = true
                                currentTab = AppDestination.TIMELINE
                            }
                        )
                        AppDestination.CASHIER -> CashierScreen(
                            owner = owner,
                            draft = cashierDraft,
                            clients = clients,
                            catalogItems = catalogItems,
                            formTemplates = formTemplates,
                            onUpdateDraft = viewModel::updateDraft,
                            onAddLineItem = viewModel::addLineItemToDraft,
                            onUpdateLineItem = viewModel::updateLineItemAt,
                            onRemoveLineItem = viewModel::removeLineItemAt,
                            onApplyTemplate = viewModel::applyFormTemplate,
                            onQuickExecuteTemplate = viewModel::quickExecuteTemplate,
                            onAutoFillFromClient = viewModel::autoFillFromClientLastOrder,
                            onSaveFormTemplate = viewModel::saveFormTemplate,
                            onDeleteFormTemplate = viewModel::deleteFormTemplate,
                            onResetDraft = viewModel::resetCashierDraft,
                            onCommitDraft = viewModel::commitCashierDraft
                        )
                        AppDestination.CATALOG -> CatalogScreen(
                            owner = owner,
                            stats = dashboardMetrics.supplyDemandStats,
                            onSaveItem = viewModel::saveCatalogItem,
                            onDeleteItem = viewModel::deleteCatalogItem,
                            onRestockItem = viewModel::restockItem
                        )
                        AppDestination.TIMELINE -> TimelineScreen(
                            owner = owner,
                            transactions = transactions,
                            initialAmlFilter = timelineAmlInitial,
                            onTogglePaid = viewModel::toggleTransactionPaidStatus,
                            onMarkOverdue = viewModel::markTransactionOverdue,
                            onDeleteTransaction = viewModel::deleteTransaction
                        )
                        AppDestination.VAULT -> VaultScreen(
                            subRoute = vaultSubRoute,
                            onChangeSubRoute = { vaultSubRoute = it },
                            owner = owner,
                            clients = clients,
                            transactions = transactions,
                            formTemplateCount = formTemplates.size,
                            catalogCount = catalogItems.size,
                            isBusy = isBusy,
                            pendingBackupPreview = pendingBackupPreview,
                            onSaveOwnerProfile = viewModel::saveOwnerProfile,
                            onSaveClient = viewModel::saveClient,
                            onDeleteClient = viewModel::deleteClient,
                            onExportReportToUri = viewModel::exportReportToUri,
                            onExportBackupToUri = viewModel::exportSingleFileBackupToUri,
                            onInspectBackupUri = viewModel::inspectBackupFromUri,
                            onDismissBackupPreview = viewModel::dismissBackupPreview,
                            onConfirmImportBackup = viewModel::confirmImportBackup
                        )
                    }
                }
            }
        }
    }
}
