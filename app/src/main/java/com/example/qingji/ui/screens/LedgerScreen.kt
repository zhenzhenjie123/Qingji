package com.example.qingji.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qingji.data.CategoryShare
import com.example.qingji.data.EntryType
import com.example.qingji.data.LedgerData
import com.example.qingji.data.LedgerRecord
import com.example.qingji.data.QingjiRepository
import com.example.qingji.data.categoryBreakdown
import com.example.qingji.data.formatDateLong
import com.example.qingji.data.formatDayTitle
import com.example.qingji.data.formatFen
import com.example.qingji.data.formatSignedFen
import com.example.qingji.ui.CircleButton
import com.example.qingji.ui.DeleteConfirmDialog
import com.example.qingji.ui.EmptyState
import com.example.qingji.ui.IconBadge
import com.example.qingji.ui.LedgerRow
import com.example.qingji.ui.LoadFailedState
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.MonthStepper
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.Resource
import com.example.qingji.ui.ScreenTitle
import com.example.qingji.ui.SectionLabel
import com.example.qingji.ui.SegmentedToggle
import com.example.qingji.ui.TerracottaPanel
import com.example.qingji.ui.loadResource
import com.example.qingji.ui.showToast
import com.example.qingji.ui.theme.categoryTone
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.userMessage
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

private const val FILTER_ALL = "ALL"
private const val FILTER_EXPENSE = "EXPENSE"
private const val FILTER_INCOME = "INCOME"

@Composable
fun LedgerScreen(
    repository: QingjiRepository,
    onAddEntry: (EntryType, LocalDate) -> Unit,
    onEditEntry: (Long) -> Unit,
    onOpenStats: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthText)
    var filter by rememberSaveable { mutableStateOf(FILTER_ALL) }
    var pendingDelete by remember { mutableStateOf<LedgerRecord?>(null) }
    var deletingId by remember { mutableStateOf<Long?>(null) }
    val loaded = loadResource(repository, month) { repository.loadLedger(month) }
    val today = LocalDate.now()
    val currentMonth = YearMonth.from(today)
    val defaultAddDate = if (month == currentMonth) today else month.atEndOfMonth()
    val addType = if (filter == FILTER_INCOME) EntryType.INCOME else EntryType.EXPENSE

    pendingDelete?.let { record ->
        DeleteConfirmDialog(
            title = "删除这条${record.type.label}记录？",
            message = "${formatDateLong(record.date)} · ${record.categoryName} · ${formatSignedFen(record.type, record.amountFen)}\n" +
                "删除后无法恢复，本月收支统计和分类占比会同步更新。",
            confirmLabel = "确认删除",
            onConfirm = {
                pendingDelete = null
                if (deletingId == null) {
                    deletingId = record.id
                    scope.launch {
                        val result = repository.deleteEntry(record.id)
                        deletingId = null
                        result.fold(
                            onSuccess = { showToast(context, "记录已删除，统计已更新") },
                            onFailure = { showToast(context, userMessage(it, "删除没有成功，请再试一次")) }
                        )
                    }
                }
            },
            onDismiss = { pendingDelete = null }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .qingjiPaper()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            ScreenTitle(title = "账本", subtitle = "每一笔，都清楚地在这里")
            Spacer(Modifier.height(8.dp))
            MonthStepper(
                month = month,
                onPrevious = { monthText = month.minusMonths(1).toString() },
                onNext = { monthText = month.plusMonths(1).toString() },
                nextEnabled = month < currentMonth
            )
            Spacer(Modifier.height(6.dp))
            when (val state = loaded.state) {
                is Resource.Loading -> LoadingState()
                is Resource.Failed -> LoadFailedState(state.message, loaded.retry)
                is Resource.Ready -> LedgerContent(
                    data = state.value,
                    filter = filter,
                    onFilterChange = { filter = it },
                    onEditEntry = onEditEntry,
                    deleteEnabled = deletingId == null,
                    onDeleteRequest = { pendingDelete = it },
                    onAddFirst = { onAddEntry(addType, defaultAddDate) },
                    onOpenStats = onOpenStats
                )
            }
            Spacer(Modifier.height(104.dp))
        }
        CircleButton(
            text = "+",
            onClick = { onAddEntry(addType, defaultAddDate) },
            contentDescription = "记一笔",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
        )
    }
}

@Composable
private fun LedgerContent(
    data: LedgerData,
    filter: String,
    onFilterChange: (String) -> Unit,
    onEditEntry: (Long) -> Unit,
    deleteEnabled: Boolean,
    onDeleteRequest: (LedgerRecord) -> Unit,
    onAddFirst: () -> Unit,
    onOpenStats: () -> Unit
) {
    val summary = data.summary
    val today = LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TerracottaPanel(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onOpenStats)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.heroAccent)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "本月结余",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.heroOn.copy(alpha = 0.9f),
                    letterSpacing = 0.6.sp
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.heroOn.copy(alpha = 0.12f))
                        .border(1.dp, colors.heroOn.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "收支日历  ›",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.heroOn
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = formatFen(summary.balanceFen),
                style = MaterialTheme.typography.displayMedium.copy(fontSize = 38.sp, lineHeight = 46.sp),
                color = colors.heroOn,
                maxLines = 1
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "收入 ${formatFen(summary.incomeFen)}  ·  支出 ${formatFen(summary.expenseFen)}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.heroMuted
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "点开日历，看看每一天的收支节奏  ✦",
                style = MaterialTheme.typography.labelSmall,
                color = colors.heroOn.copy(alpha = 0.86f)
            )
        }

        if (data.entries.isNotEmpty()) {
            val selectedColor = when (filter) {
                FILTER_EXPENSE -> colors.expense
                FILTER_INCOME -> colors.income
                else -> colors.primary
            }
            val selectedContent = when (filter) {
                FILTER_EXPENSE -> if (colors.isDark) Color(0xFF2B0802) else Color.White
                else -> colors.onPrimary
            }
            SegmentedToggle(
                options = listOf(FILTER_ALL, FILTER_EXPENSE, FILTER_INCOME),
                selected = filter,
                label = {
                    when (it) {
                        FILTER_EXPENSE -> "支出"
                        FILTER_INCOME -> "收入"
                        else -> "全部"
                    }
                },
                onSelect = onFilterChange,
                modifier = Modifier.fillMaxWidth(),
                selectedColor = selectedColor,
                selectedContentColor = selectedContent
            )
        }

        val filtered = data.entries.filter {
            filter == FILTER_ALL || (filter == FILTER_EXPENSE && it.type == EntryType.EXPENSE) ||
                (filter == FILTER_INCOME && it.type == EntryType.INCOME)
        }
        if (data.entries.isEmpty()) {
            QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(4.dp)) {
                EmptyState(
                    glyph = "账",
                    title = "这个月还没有收支",
                    body = "点右下角的加号，记下第一笔。",
                    actionLabel = "记第一笔",
                    onAction = onAddFirst
                )
            }
        } else if (filtered.isEmpty()) {
            QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(4.dp)) {
                EmptyState(
                    glyph = "空",
                    title = if (filter == FILTER_INCOME) "这个月还没有收入" else "这个月还没有支出",
                    body = "换一个筛选看看，或者记下新的一笔。"
                )
            }
        } else {
            val breakdownType = if (filter == FILTER_INCOME) EntryType.INCOME else EntryType.EXPENSE
            val shares = categoryBreakdown(data.entries, breakdownType)
            if (shares.isNotEmpty()) {
                CategoryBreakdownCard(
                    title = if (breakdownType == EntryType.INCOME) "收入分类占比" else "支出分类占比",
                    shares = shares
                )
            }

            val groups = filtered.groupBy { it.date }
            groups.forEach { (date, dayEntries) ->
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDayTitle(date, today),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.subtle
                        )
                        val dayExpense = dayEntries.filter { it.type == EntryType.EXPENSE }.sumOf { it.amountFen }
                        val dayIncome = dayEntries.filter { it.type == EntryType.INCOME }.sumOf { it.amountFen }
                        if (dayIncome > 0L) {
                            Text(
                                text = "收 ${formatFen(dayIncome)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.income
                            )
                            if (dayExpense > 0L) Spacer(Modifier.padding(horizontal = 4.dp))
                        }
                        if (dayExpense > 0L) {
                            Text(
                                text = "支 ${formatFen(dayExpense)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.subtle
                            )
                        }
                    }
                    QingjiCard(
                        modifier = Modifier.fillMaxWidth(),
                        padding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        dayEntries.forEachIndexed { index, entry ->
                            LedgerRow(
                                entry = entry,
                                onClick = { onEditEntry(entry.id) },
                                onDelete = { onDeleteRequest(entry) },
                                deleteEnabled = deleteEnabled
                            )
                            if (index < dayEntries.lastIndex) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 55.dp)
                                        .height(1.dp)
                                        .background(colors.hairline)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(title: String, shares: List<CategoryShare>) {
    QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            shares.forEach { share ->
                val tone = categoryTone(share.colorIndex, colors.isDark)
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            glyph = share.name.trim().take(1).ifEmpty { "记" },
                            colorIndex = share.colorIndex,
                            size = 30.dp
                        )
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text(
                            text = share.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.ink,
                            maxLines = 1
                        )
                        Text(
                            text = formatFen(share.amountFen),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.ink
                        )
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text(
                            text = "${(share.fraction * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.subtle
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceAlt)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(share.fraction.toFloat().coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(tone.background)
                        )
                    }
                }
            }
        }
    }
}
