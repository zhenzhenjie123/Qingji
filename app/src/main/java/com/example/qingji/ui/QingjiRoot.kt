package com.example.qingji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.qingji.data.EntryType
import com.example.qingji.data.QingjiRepository
import com.example.qingji.ui.screens.CategoryEditorScreen
import com.example.qingji.ui.screens.CategoryManagerScreen
import com.example.qingji.ui.screens.EntryEditorScreen
import com.example.qingji.ui.screens.HomeScreen
import com.example.qingji.ui.screens.LedgerScreen
import com.example.qingji.ui.screens.LedgerStatsScreen
import com.example.qingji.ui.screens.ProfileEditorScreen
import com.example.qingji.ui.screens.SettingsScreen
import com.example.qingji.ui.screens.WeightEditorScreen
import com.example.qingji.ui.screens.WeightScreen
import com.example.qingji.ui.theme.colors
import java.time.LocalDate

private object Routes {
    const val HOME = "home"
    const val LEDGER = "ledger"
    const val LEDGER_STATS = "ledgerStats"
    const val WEIGHT = "weight"
    const val SETTINGS = "settings"

    const val ENTRY_EDITOR = "entryEditor?entryId={entryId}&type={type}&date={date}"
    const val WEIGHT_EDITOR = "weightEditor?weightId={weightId}"
    const val PROFILE_EDITOR = "profileEditor"
    const val CATEGORY_MANAGER = "categoryManager"
    const val CATEGORY_EDITOR = "categoryEditor?categoryId={categoryId}&type={type}"

    fun entryEditor(entryId: Long? = null, type: EntryType = EntryType.EXPENSE, date: LocalDate = LocalDate.now()): String =
        "entryEditor?entryId=${entryId ?: -1L}&type=${type.name}&date=$date"

    fun weightEditor(weightId: Long? = null): String =
        "weightEditor?weightId=${weightId ?: -1L}"

    fun categoryEditor(categoryId: Long? = null, type: EntryType = EntryType.EXPENSE): String =
        "categoryEditor?categoryId=${categoryId ?: -1L}&type=${type.name}"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(Routes.HOME, "首页", Icons.Default.Home),
    BottomTab(Routes.LEDGER, "账本", Icons.AutoMirrored.Filled.List),
    BottomTab(Routes.WEIGHT, "体重", Icons.Default.Favorite),
    BottomTab(Routes.SETTINGS, "设置", Icons.Default.Settings)
)

@Composable
fun QingjiRoot(repository: QingjiRepository) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = bottomTabs.any { it.route == currentRoute }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                JournalBottomBar(
                    currentRoute = currentRoute,
                    onSelect = { route -> navController.navigateToTab(route) }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    repository = repository,
                    onAddExpense = { navController.navigate(Routes.entryEditor(type = EntryType.EXPENSE)) },
                    onAddIncome = { navController.navigate(Routes.entryEditor(type = EntryType.INCOME)) },
                    onAddWeight = { navController.navigate(Routes.weightEditor()) },
                    onOpenWeight = { navController.navigateToTab(Routes.WEIGHT) },
                    onOpenStats = { navController.navigate(Routes.LEDGER_STATS) }
                )
            }

            composable(Routes.LEDGER) {
                LedgerScreen(
                    repository = repository,
                    onAddEntry = { type, date ->
                        navController.navigate(Routes.entryEditor(type = type, date = date))
                    },
                    onEditEntry = { entryId ->
                        navController.navigate(Routes.entryEditor(entryId = entryId))
                    },
                    onOpenStats = { navController.navigate(Routes.LEDGER_STATS) }
                )
            }

            composable(Routes.LEDGER_STATS) {
                LedgerStatsScreen(
                    repository = repository,
                    onBack = { navController.popBackStack() },
                    onAddEntry = { type, date ->
                        navController.navigate(Routes.entryEditor(type = type, date = date))
                    },
                    onEditEntry = { entryId ->
                        navController.navigate(Routes.entryEditor(entryId = entryId))
                    }
                )
            }

            composable(Routes.WEIGHT) {
                WeightScreen(
                    repository = repository,
                    onAddWeight = { navController.navigate(Routes.weightEditor()) },
                    onEditWeight = { weightId -> navController.navigate(Routes.weightEditor(weightId)) },
                    onEditProfile = { navController.navigate(Routes.PROFILE_EDITOR) }
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    repository = repository,
                    onOpenProfile = { navController.navigate(Routes.PROFILE_EDITOR) },
                    onOpenCategories = { navController.navigate(Routes.CATEGORY_MANAGER) }
                )
            }

            composable(
                route = Routes.ENTRY_EDITOR,
                arguments = listOf(
                    navArgument("entryId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("type") { type = NavType.StringType; defaultValue = EntryType.EXPENSE.name },
                    navArgument("date") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val entryId = entry.arguments?.getLong("entryId")?.takeIf { it > 0 }
                val type = entry.arguments?.getString("type").toEntryType()
                val date = entry.arguments?.getString("date").toLocalDateOrNull() ?: LocalDate.now()
                EntryEditorScreen(
                    repository = repository,
                    entryId = entryId,
                    initialType = type,
                    initialDate = date,
                    onDone = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.WEIGHT_EDITOR,
                arguments = listOf(navArgument("weightId") { type = NavType.LongType; defaultValue = -1L })
            ) { entry ->
                WeightEditorScreen(
                    repository = repository,
                    weightId = entry.arguments?.getLong("weightId")?.takeIf { it > 0 },
                    onDone = { navController.popBackStack() }
                )
            }

            composable(Routes.PROFILE_EDITOR) {
                ProfileEditorScreen(
                    repository = repository,
                    onDone = { navController.popBackStack() }
                )
            }

            composable(Routes.CATEGORY_MANAGER) {
                CategoryManagerScreen(
                    repository = repository,
                    onAddCategory = { type ->
                        navController.navigate(Routes.categoryEditor(type = type))
                    },
                    onEditCategory = { categoryId ->
                        navController.navigate(Routes.categoryEditor(categoryId = categoryId))
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Routes.CATEGORY_EDITOR,
                arguments = listOf(
                    navArgument("categoryId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("type") { type = NavType.StringType; defaultValue = EntryType.EXPENSE.name }
                )
            ) { entry ->
                CategoryEditorScreen(
                    repository = repository,
                    categoryId = entry.arguments?.getLong("categoryId")?.takeIf { it > 0 },
                    initialType = entry.arguments?.getString("type").toEntryType(),
                    onDone = { navController.popBackStack() }
                )
            }
        }
    }
}

/** Floating dark-espresso journal tab bar with a warm cream selected tab. */
@Composable
private fun JournalBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit
) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(if (colors.isDark) 6.dp else 14.dp, shape, clip = false)
                .clip(shape)
                .background(colors.nav)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            bottomTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val foreground = if (selected) colors.navOnSelected else colors.navUnselected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(23.dp))
                        .background(if (selected) colors.navSelected else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelect(tab.route) }
                        .semantics {
                            role = Role.Tab
                            this.selected = selected
                        },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = foreground,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = foreground,
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    )
                }
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

private fun String?.toEntryType(): EntryType =
    runCatching { EntryType.valueOf(this.orEmpty()) }.getOrDefault(EntryType.EXPENSE)

private fun String?.toLocalDateOrNull(): LocalDate? {
    val text = this
    if (text.isNullOrBlank()) return null
    return runCatching { LocalDate.parse(text) }.getOrNull()
}
