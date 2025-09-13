// AppRoot.kt
package md.evo.cyber

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import md.evo.cyber.features.alerts.AlertsScreen
import md.evo.cyber.features.home.HomeScreen
import md.evo.cyber.features.learning.LearningScreen
import md.evo.cyber.features.qr.QrScreen
import md.evo.cyber.features.report.ReportScreen
import md.evo.cyber.features.verify.VerifyFileScreen
import md.evo.cyber.features.verify.VerifyUrlScreen
import md.evo.cyber.features.verify.VerifyScreenshotScreen   // ⬅️ import the new screen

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
    data object VerifyScreenshot : Dest("verify-screenshot")  // ⬅️ NEW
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
                    onOpenUrlVerify         = { nav.push(Dest.VerifyUrl.route) },
                    onOpenFileVerify        = { nav.push(Dest.VerifyFile.route) },
                    onOpenScreenshotVerify  = { nav.push(Dest.VerifyScreenshot.route) }, // ⬅️ NEW callback
                    onOpenAlerts            = { nav.push(Dest.Alerts.route) },
                    onOpenReport            = { nav.push(Dest.Report.route) },
                    onOpenQr                = { nav.push(Dest.QR.route) },
                    onOpenLearn             = { nav.push(Dest.Learn.route) },
                )
            }

            composable(Dest.VerifyFile.route) { VerifyFileScreen(onHome = { nav.goHome() }) }
            composable(Dest.VerifyUrl.route)  { VerifyUrlScreen(onHome = { nav.goHome() }) }
            composable(Dest.VerifyScreenshot.route) {        // ⬅️ NEW route
                VerifyScreenshotScreen(onBack = { nav.popBackStack() })
            }
            composable(Dest.Alerts.route)     { AlertsScreen() }
            composable(Dest.Report.route)     { ReportScreen() }
            composable(Dest.QR.route)         { QrScreen() }
            composable(Dest.Learn.route)      { LearningScreen() }
        }
    }
}
