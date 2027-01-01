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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qingji.data.EntryType
import com.example.qingji.data.LedgerRecord
import com.example.qingji.data.LedgerYearData
import com.example.qingji.data.MonthSummary
import com.example.qingji.data.QingjiRepository
import com.example.qingji.data.calendarDays
import com.example.qingji.data.formatCalendarFen
import com.example.qingji.data.formatDayTitle
import com.example.qingji.data.formatFen
import com.example.qingji.data.formatMonth
import com.example.qingji.data.formatSignedFen
import com.example.qingji.data.ledgerTotalsByDay
import com.example.qingji.data.ledgerTotalsByMonth
import com.example.qingji.data.summarize
import com.example.qingji.ui.DeleteConfirmDialog
import com.example.qingji.ui.EditorTopBar
import com.example.qingji.ui.EmptyState
import com.example.qingji.ui.LedgerRow
import com.example.qingji.ui.LoadFailedState
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.Resource
import com.example.qingji.ui.SecondaryActionButton
import com.example.qingji.ui.SectionLabel
import com.example.qingji.ui.SegmentedToggle
import com.example.qingji.ui.TerracottaPanel
import com.example.qingji.ui.loadResource
import com.example.qingji.ui.showToast
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.theme.ledgerBalanceColor
import com.example.qingji.ui.userMessage
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

private enum class StatsMode(val label: String) {
    YEAR("年"),
    MONTH("月")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerStatsScreen(
    repository: QingjiRepository,
    onBack: () -> Unit,
    onAddEntry: (EntryType, LocalDate) -> Unit,
    onEditEntry: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    val currentMonth = YearMonth.from(today)
    val minMonth = YearMonth.of(2000, 1)
    var modeName by rememberSaveable { mutableStateOf(StatsMode.MONTH.name) }
    val mode = runCatching { StatsMode.valueOf(modeName) }.getOrDefault(StatsMode.MONTH)
    var monthText by rememberSaveable { mutableStateOf(currentMonth.toString()) }
    val month = runCatching { YearMonth.parse(monthText) }.getOrDefault(currentMonth)
    var viewedYear by rememberSaveable { mutableIntStateOf(currentMonth.year) }
    var selectedEpoch by rememberSaveable { mutableLongStateOf(-1L) }
    var pendingDelete by remember { mutableStateOf<LedgerRecord?>(null) }
    var deletingId by remember { mutableStateOf<Long?>(null) }

    val loaded = loadResource(repository, viewedYear) { repository.loadLedgerYear(viewedYear) }
    val entries = (loaded.state as? Resource.Ready)?.value?.entries.orEmpty()
    val dayTotals = remember(entries) { ledgerTotalsByDay(entries) }
    val monthTotals = remember(entries) { ledgerTotalsByMonth(entries) }
    val selectedDate = if (selectedEpoch >= 0L) LocalDate.ofEpochDay(selectedEpoch) else null

    fun changeMode(next: StatsMode) {
        if (next == mode) return
        selectedEpoch = -1L
        if (next == StatsMode.YEAR) {
            viewedYear = month.year
        } else {
            val candidate = YearMonth.of(viewedYear, month.monthValue)
            val target = if (candidate > currentMonth) currentMonth else candidate
            monthText = target.toString()
            viewedYear = target.year
        }
        modeName = next.name
    }

    fun changeMonth(delta: Long) {
        val target = month.plusMonths(delta)
        if (target < minMonth || target > currentMonth) return
        monthText = target.toString()
        viewedYear = target.year
        selectedEpoch = -1L
    }

    fun changeYear(delta: Int) {
        val target = (viewedYear + delta).coerceIn(2000, currentMonth.year)
        if (target == viewedYear) return
        viewedYear = target
        selectedEpoch = -1L
    }

    fun selectDay(date: LocalDate) {
        if (date > today) return
        val targetMonth = YearMonth.from(date)
        if (targetMonth != month) {
            monthText = targetMonth.toString()
            viewedYear = targetMonth.year
        }
        selectedEpoch = date.toEpochDay()
    }

    fun openMonth(monthNumber: Int) {
        val target = YearMonth.of(viewedYear, monthNumber)
        if (target > currentMonth) return
        monthText = target.toString()
        viewedYear = target.year
        modeName = StatsMode.MONTH.name
        selectedEpoch = -1L
    }

    pendingDelete?.let { record ->
        DeleteConfirmDialog(
            title = "删除这条${record.type.label}记录？",
            message = "${formatDayTitle(record.date, today)} · ${record.categoryName} · ${formatSignedFen(record.type, record.amountFen)}\n" +
                "删除后无法恢复，日历汇总会同步更新。",
            confirmLabel = "确认删除",
            onConfirm = {
                pendingDelete = null
                if (deletingId == null) {
                    deletingId = record.id
                    scope.launch {
                        val result = repository.deleteEntry(record.id)
                        deletingId = null
                        result.fold(
                            onSuccess = { showToast(context, "记录已删除，日历已更新") },
                            onFailure = { showToast(context, userMessage(it, "删除没有成功，请再试一次")) }
                        )
                    }
                }
            },
            onDismiss = { pendingDelete = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .qingjiPaper()
    ) {
        EditorTopBar(title = "收支日历", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SegmentedToggle(
                    options = listOf(StatsMode.YEAR, StatsMode.MONTH),
                    selected = mode,
                    label = { it.label },
                    onSelect = { changeMode(it) },
                    modifier = Modifier.width(116.dp)
                )
                Spacer(Modifier.width(8.dp))
                CalendarPeriodStepper(
                    label = if (mode == StatsMode.MONTH) formatMonth(month) else "${viewedYear}年",
                    onPrevious = { if (mode == StatsMode.MONTH) changeMonth(-1) else changeYear(-1) },
                    onNext = { if (mode == StatsMode.MONTH) changeMonth(1) else changeYear(1) },
                    previousEnabled = if (mode == StatsMode.MONTH) month > minMonth else viewedYear > 2000,
                    nextEnabled = if (mode == StatsMode.MONTH) month < currentMonth else viewedYear < currentMonth.year,
                    previousDescription = if (mode == StatsMode.MONTH) "上个月" else "上一年",
                    nextDescription = if (mode == StatsMode.MONTH) "下个月" else "下一年",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(14.dp))
            when (val state = loaded.state) {
                is Resource.Loading -> LoadingState()
                is Resource.Failed -> LoadFailedState(state.message, loaded.retry)
                is Resource.Ready -> {
                    if (mode == StatsMode.MONTH) {
                        MonthStatsContent(
                            data = state.value,
                            month = month,
                            today = today,
                            dayTotals = dayTotals,
                            selectedDate = selectedDate,
                            onSelectDate = { selectDay(it) }
                        )
                    } else {
                        YearStatsContent(
                            data = state.value,
                            currentMonth = currentMonth,
                            monthTotals = monthTotals,
                            onOpenMonth = { openMonth(it) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    selectedDate?.let { date ->
        LedgerDaySheet(
            date = date,
            today = today,
            state = loaded.state,
            onRetry = loaded.retry,
            onDismiss = { selectedEpoch = -1L },
            onEditEntry = { id ->
                selectedEpoch = -1L
                onEditEntry(id)
            },
            onAddEntry = { type, pickedDate ->
                selectedEpoch = -1L
                onAddEntry(type, pickedDate)
            },
            onDeleteRequest = { pendingDelete = it },
            deleteEnabled = deletingId == null
        )
    }
}

@Composable
private fun CalendarPeriodStepper(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    previousDescription: String,
    nextDescription: String,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious, enabled = previousEnabled, modifier = Modifier.size(38.dp)) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = previousDescription,
                tint = if (previousEnabled) colors.ink else colors.faint
            )
        }
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = colors.ink,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        IconButton(onClick = onNext, enabled = nextEnabled, modifier = Modifier.size(38.dp)) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = nextDescription,
                tint = if (nextEnabled) colors.ink else colors.faint
            )
        }
    }
}

@Composable
private fun MonthStatsContent(
    data: LedgerYearData,
    month: YearMonth,
    today: LocalDate,
    dayTotals: Map<LocalDate, MonthSummary>,
    selectedDate: LocalDate?,
    onSelectDate: (LocalDate) -> Unit
) {
    val monthEntries = data.entries.filter { YearMonth.from(it.date) == month }
    val summary = summarize(monthEntries)
    val days = remember(month) { calendarDays(month) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatsSummaryCard(
            title = "本月结余",
            period = formatMonth(month),
            summary = summary,
            entryCount = monthEntries.size
        )
        QingjiCard(
            modifier = Modifier.fillMaxWidth(),
            padding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { weekday ->
                    Text(
                        text = weekday,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.subtle,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            days.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { date ->
                        val inMonth = YearMonth.from(date) == month
                        CalendarDayCell(
                            date = date,
                            today = today,
                            totals = if (inMonth) dayTotals[date] else null,
                            isCurrentMonth = inMonth,
                            selected = date == selectedDate,
                            onClick = { onSelectDate(date) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        CalendarLegend("格内为当天净结余，点日期查看或补记流水")
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    today: LocalDate,
    totals: MonthSummary?,
    isCurrentMonth: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isFuture = date > today
    val shape = RoundedCornerShape(10.dp)
    val balance = totals?.balanceFen
    val background = when {
        !isCurrentMonth || isFuture || totals == null -> Color.Transparent
        balance != null && balance > 0L -> colors.incomeSoft
        balance != null && balance < 0L -> colors.expenseSoft
        else -> colors.surfaceAlt
    }
    val amountColor = when {
        balance != null && balance > 0L -> colors.income
        balance != null && balance < 0L -> colors.expense
        else -> colors.subtle
    }
    val description = buildString {
        append("${date.monthValue}月${date.dayOfMonth}日")
        when {
            isFuture -> append("，未来日期")
            totals != null -> append(
                "，收入${formatFen(totals.incomeFen)}，支出${formatFen(totals.expenseFen)}，结余${formatFen(totals.balanceFen)}"
            )
            else -> append("，无收支记录")
        }
    }
    Box(
        modifier = modifier
            .padding(1.5.dp)
            .height(52.dp)
            .clip(shape)
            .background(background)
            .then(
                when {
                    selected -> Modifier.border(1.5.dp, colors.primary, shape)
                    isCurrentMonth && totals != null -> Modifier.border(1.dp, colors.hairline, shape)
                    else -> Modifier
                }
            )
            .clickable(
                enabled = !isFuture,
                role = Role.Button,
                onClickLabel = if (isCurrentMonth && totals == null) "查看或补记当天" else "查看当天",
                onClick = onClick
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (date == today) colors.primary else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        date == today -> colors.onPrimary
                        !isCurrentMonth || isFuture -> colors.faint
                        else -> colors.ink
                    }
                )
            }
            if (isCurrentMonth && !isFuture && totals != null) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = formatCalendarFen(totals.balanceFen),
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = amountColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun YearStatsContent(
    data: LedgerYearData,
    currentMonth: YearMonth,
    monthTotals: Map<Int, MonthSummary>,
    onOpenMonth: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatsSummaryCard(
            title = "全年结余",
            period = "${data.year}年",
            summary = data.summary,
            entryCount = data.entries.size
        )
        QingjiCard(
            modifier = Modifier.fillMaxWidth(),
            padding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
        ) {
            (1..12).chunked(3).forEach { rowMonths ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    rowMonths.forEach { monthNumber ->
                        val month = YearMonth.of(data.year, monthNumber)
                        MonthStatCell(
                            monthNumber = monthNumber,
                            totals = monthTotals[monthNumber],
                            enabled = month <= currentMonth,
                            onClick = { onOpenMonth(monthNumber) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        CalendarLegend("格内为当月结余与收支，点月份查看每日明细")
    }
}

@Composable
private fun MonthStatCell(
    monthNumber: Int,
    totals: MonthSummary?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    val balance = totals?.balanceFen
    val background = when {
        !enabled || totals == null -> Color.Transparent
        balance != null && balance > 0L -> colors.incomeSoft
        balance != null && balance < 0L -> colors.expenseSoft
        else -> colors.surfaceAlt
    }
    val amountColor = when {
        balance != null && balance > 0L -> colors.income
        balance != null && balance < 0L -> colors.expense
        else -> colors.subtle
    }
    val description = buildString {
        append("${monthNumber}月")
        if (!enabled) {
            append("，未来月份")
        } else if (totals != null) {
            append("，收入${formatFen(totals.incomeFen)}，支出${formatFen(totals.expenseFen)}，结余${formatFen(totals.balanceFen)}")
        } else {
            append("，无收支记录")
        }
    }
    Column(
        modifier = modifier
            .padding(2.dp)
            .height(86.dp)
            .clip(shape)
            .background(background)
            .then(
                if (enabled && totals != null) Modifier.border(1.dp, colors.hairline, shape) else Modifier
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = "查看${monthNumber}月每日收支",
                onClick = onClick
            )
            .semantics { contentDescription = description }
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Text(
            text = "${monthNumber}月",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) colors.ink else colors.faint,
            maxLines = 1
        )
        Spacer(Modifier.height(1.dp))
        if (totals != null) {
            Text(
                text = formatCalendarFen(totals.balanceFen),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = amountColor,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = "收 ${unsignedCalendarFen(totals.incomeFen)}",
                fontSize = 9.sp,
                lineHeight = 11.sp,
                color = colors.subtle,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "支 ${unsignedCalendarFen(totals.expenseFen)}",
                fontSize = 9.sp,
                lineHeight = 11.sp,
                color = colors.subtle,
                maxLines = 1,
                softWrap = false
            )
        } else {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "—",
                style = MaterialTheme.typography.titleMedium,
                color = colors.faint
            )
        }
    }
}

private fun unsignedCalendarFen(fen: Long): String {
    val text = formatCalendarFen(fen)
    return if (text.startsWith("+")) text.drop(1) else text
}

@Composable
private fun StatsSummaryCard(
    title: String,
    period: String,
    summary: MonthSummary,
    entryCount: Int
) {
    TerracottaPanel(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(colors.heroAccent)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = colors.heroOn.copy(alpha = 0.9f),
                letterSpacing = 0.6.sp
            )
            Text(period, style = MaterialTheme.typography.labelMedium, color = colors.heroMuted)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = formatFen(summary.balanceFen),
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 38.sp, lineHeight = 46.sp),
            color = colors.heroOn,
            maxLines = 1
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            TerracottaMetric("收入", formatFen(summary.incomeFen), colors.heroAccent)
            TerracottaMetric("支出", formatFen(summary.expenseFen), colors.heroOn)
        }
        Spacer(Modifier.height(8.dp))
        Text("共 $entryCount 笔", style = MaterialTheme.typography.bodySmall, color = colors.heroMuted)
    }
}

@Composable
private fun TerracottaMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.heroMuted)
        Spacer(Modifier.height(1.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.subtle)
        Spacer(Modifier.height(1.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun CalendarLegend(text: String) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LegendItem(colors.incomeSoft, colors.income, "结余为正")
            LegendItem(colors.expenseSoft, colors.expense, "结余为负")
        }
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = colors.subtle, textAlign = TextAlign.Center)
    }
}

@Composable
private fun LegendItem(background: Color, foreground: Color, label: String) {
    val shape = RoundedCornerShape(3.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(shape)
                .background(background)
                .border(1.dp, foreground.copy(alpha = 0.35f), shape)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.subtle)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LedgerDaySheet(
    date: LocalDate,
    today: LocalDate,
    state: Resource<LedgerYearData>,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onEditEntry: (Long) -> Unit,
    onAddEntry: (EntryType, LocalDate) -> Unit,
    onDeleteRequest: (LedgerRecord) -> Unit,
    deleteEnabled: Boolean
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.ink,
        scrimColor = colors.scrim
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            SectionLabel("当天明细")
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatDayTitle(date, today),
                style = MaterialTheme.typography.titleLarge,
                color = colors.ink
            )
            Spacer(Modifier.height(10.dp))
            when (state) {
                is Resource.Loading -> LoadingState()
                is Resource.Failed -> LoadFailedState(state.message, onRetry)
                is Resource.Ready -> {
                    val dayEntries = state.value.entries.filter { it.date == date }
                    val totals = summarize(dayEntries)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SummaryMetric("收入", formatFen(totals.incomeFen), colors.income, Modifier.weight(1f))
                        SummaryMetric("支出", formatFen(totals.expenseFen), colors.expense, Modifier.weight(1f))
                        SummaryMetric("结余", formatFen(totals.balanceFen), ledgerBalanceColor(totals.balanceFen), Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    if (dayEntries.isEmpty()) {
                        EmptyState(
                            glyph = "记",
                            title = "这一天还没有收支",
                            body = "可以补记一笔，让日历完整一点。",
                            actionLabel = "记在这一天",
                            onAction = { onAddEntry(EntryType.EXPENSE, date) }
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState())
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
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 55.dp)
                                            .height(1.dp)
                                            .background(colors.hairline)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        SecondaryActionButton(
                            text = "当天记一笔",
                            onClick = { onAddEntry(EntryType.EXPENSE, date) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
