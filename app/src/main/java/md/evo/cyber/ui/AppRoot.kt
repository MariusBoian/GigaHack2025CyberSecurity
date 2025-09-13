// AppRoot.kt
package md.evo.cyber

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.work.WorkManager
import md.evo.cyber.features.alerts.AlertsScreen
import md.evo.cyber.features.alerts.prefs.AlertsPrefs
import md.evo.cyber.features.alerts.worker.AlertsWorker
import md.evo.cyber.features.home.HomeScreen
import md.evo.cyber.features.learning.LearningScreen
import md.evo.cyber.features.qr.QrScreen
import md.evo.cyber.features.report.ReportScreen
import md.evo.cyber.features.verify.VerifyFileScreen
import md.evo.cyber.features.verify.VerifyScreenshotScreen
import md.evo.cyber.features.verify.VerifyUrlScreen

/* ------------------------ Routes ------------------------ */

private sealed class RootTab(val route: String, val label: String, val icon: ImageVector) {
    data object Home : RootTab("tab_home", "Profil", Icons.Filled.AccountCircle)
    data object Docs : RootTab("tab_docs", "Documente", Icons.Filled.Description)
    data object Hub  : RootTab("tab_hub",  "e", Icons.Filled.Home)
    data object Pay  : RootTab("tab_pay",  "Plăți", Icons.Filled.CreditCard)
    data object QR   : RootTab("tab_qr",   "QR", Icons.Filled.QrCodeScanner)
}

private sealed class Dest(val route: String) {
    data object Home : Dest("home")
    data object VerifyUrl : Dest("verify-url")
    data object VerifyFile : Dest("verify-file")
    data object VerifyScreenshot : Dest("verify-screenshot")
    data object Alerts : Dest("alerts")
    data object Report : Dest("report")
    data object QR : Dest("qr")
    data object Learn : Dest("learn")
}

/* ------------------------ Helpers ------------------------ */

private fun NavHostController.navigateBottom(tab: RootTab) {
    val target = when (tab) {
        RootTab.Home, RootTab.Docs, RootTab.Hub, RootTab.Pay -> Dest.Home.route
        RootTab.QR -> Dest.QR.route
    }
    navigate(target) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
private fun NavHostController.push(route: String) = navigate(route)
fun NavHostController.goHome() = navigate(Dest.Home.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/* ------------------------ Root scaffold ------------------------ */

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val tabs = listOf(RootTab.Home, RootTab.Docs, RootTab.Hub, RootTab.Pay, RootTab.QR)

    // Alerts: ensure notification channel and schedule/cancel worker based on user pref
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AlertsWorker.ensureChannel(ctx) }
    val alertPrefs by AlertsPrefs.state(ctx).collectAsState(initial = AlertsPrefs.State())
    LaunchedEffect(alertPrefs.pushEnabled) {
        val wm = WorkManager.getInstance(ctx)
        if (alertPrefs.pushEnabled) {
            AlertsWorker.schedule(ctx)
        } else {
            wm.cancelUniqueWork("alerts-worker")
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                val currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected =
                            currentRoute?.startsWith(tab.route) == true ||
                                    (tab == RootTab.QR && currentRoute == Dest.QR.route) ||
                                    (tab != RootTab.QR && currentRoute == Dest.Home.route),
                        onClick = { nav.navigateBottom(tab) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Dest.Home.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(Dest.Home.route) {
                HomeScreen(
                    onOpenUrlVerify        = { nav.push(Dest.VerifyUrl.route) },
                    onOpenFileVerify       = { nav.push(Dest.VerifyFile.route) },
                    onOpenScreenshotVerify = { nav.push(Dest.VerifyScreenshot.route) },
                    onOpenAlerts           = { nav.push(Dest.Alerts.route) },
                    onOpenReport           = { nav.push(Dest.Report.route) },
                    onOpenQr               = { nav.push(Dest.QR.route) },
                    onOpenLearn            = { nav.push(Dest.Learn.route) },
                )
            }

            composable(Dest.VerifyFile.route) { VerifyFileScreen(onHome = { nav.goHome() }) }
            composable(Dest.VerifyUrl.route)  { VerifyUrlScreen(onHome = { nav.goHome() }) }
            composable(Dest.VerifyScreenshot.route) { VerifyScreenshotScreen(onBack = { nav.popBackStack() }) }
            composable(Dest.Alerts.route)     { AlertsScreen() }
            composable(Dest.Report.route)     { ReportScreen() }
            composable(Dest.QR.route)         { QrScreen(onNavigateHome = { nav.goHome() }) }
            composable(Dest.Learn.route)      { LearningScreen() }
        }
    }
}
