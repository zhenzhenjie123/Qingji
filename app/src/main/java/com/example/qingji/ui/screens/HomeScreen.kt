package com.example.qingji.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qingji.data.HomeData
import com.example.qingji.data.QingjiRepository
import com.example.qingji.data.WeightRecord
import com.example.qingji.data.bmiText
import com.example.qingji.data.formatFen
import com.example.qingji.data.formatWeight
import com.example.qingji.data.formatWeightDelta
import com.example.qingji.data.goalStatus
import com.example.qingji.ui.CircleButton
import com.example.qingji.ui.EmptyState
import com.example.qingji.ui.LoadFailedState
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.Resource
import com.example.qingji.ui.TerracottaPanel
import com.example.qingji.ui.loadResource
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.theme.weightChangeColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@Composable
fun HomeScreen(
    repository: QingjiRepository,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onAddWeight: () -> Unit,
    onOpenWeight: () -> Unit,
    onOpenStats: () -> Unit
) {
    val today = LocalDate.now()
    val month = YearMonth.from(today)
    val loaded = loadResource(repository, month) { repository.loadHome(month) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .qingjiPaper()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        JournalMasthead(today = today, month = month)
        Spacer(Modifier.height(22.dp))

        when (val state = loaded.state) {
            is Resource.Loading -> LoadingState()
            is Resource.Failed -> LoadFailedState(state.message, loaded.retry)
            is Resource.Ready -> HomeContent(
                data = state.value,
                onAddExpense = onAddExpense,
                onAddIncome = onAddIncome,
                onAddWeight = onAddWeight,
                onOpenWeight = onOpenWeight,
                onOpenStats = onOpenStats
            )
        }
        Spacer(Modifier.height(20.dp))
        JournalFooterQuote()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun JournalMasthead(today: LocalDate, month: YearMonth) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LeafSprig(
                modifier = Modifier.size(width = 15.dp, height = 13.dp),
                tint = colors.primary
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "轻记",
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "QINGJI · DAILY NOTES",
                style = MaterialTheme.typography.labelSmall,
                color = colors.copper,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.35.sp,
                maxLines = 1
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "VOL.${month.monthValue.toString().padStart(2, '0')} / ${today.year}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.copper,
                letterSpacing = 0.9.sp,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = greeting(),
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 38.sp, lineHeight = 44.sp),
                        color = colors.ink
                    )
                    Spacer(Modifier.width(8.dp))
                    LeafSprig(
                        modifier = Modifier.size(width = 25.dp, height = 21.dp),
                        tint = colors.primary
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "把日子，过成喜欢的样子。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.subtle,
                    letterSpacing = 0.5.sp
                )
            }
            JournalDateStamp(date = today, modifier = Modifier.size(72.dp))
        }
    }
}

@Composable
private fun JournalDateStamp(date: LocalDate, modifier: Modifier = Modifier) {
    val c = colors
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = 4f },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = c.copperSoft, radius = r)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        c.heroOn.copy(alpha = if (c.isDark) 0.05f else 0.72f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.34f, size.height * 0.32f),
                    radius = r * 1.2f
                ),
                radius = r,
                center = center
            )
            drawCircle(
                color = c.copper.copy(alpha = 0.68f),
                radius = r - 1.2.dp.toPx(),
                center = center,
                style = Stroke(1.4.dp.toPx())
            )
            drawCircle(
                color = c.copper.copy(alpha = 0.50f),
                radius = r * 0.78f,
                center = center,
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        intervals = floatArrayOf(3.dp.toPx(), 2.5.dp.toPx()),
                        phase = 0f
                    )
                )
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${date.monthValue.toString().padStart(2, '0')}.${date.dayOfMonth.toString().padStart(2, '0')}",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 22.sp),
                color = colors.ink,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${date.year} · ${weekdayShort(date)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 11.sp),
                color = colors.copper,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LeafSprig(modifier: Modifier = Modifier, tint: Color) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stem = tint
        drawLine(
            color = stem,
            start = Offset(w * 0.10f, h * 0.88f),
            end = Offset(w * 0.80f, h * 0.16f),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        rotate(degrees = -28f, pivot = Offset(w * 0.43f, h * 0.52f)) {
            drawOval(
                color = tint,
                topLeft = Offset(w * 0.20f, h * 0.37f),
                size = Size(w * 0.44f, h * 0.26f)
            )
        }
        rotate(degrees = 24f, pivot = Offset(w * 0.67f, h * 0.35f)) {
            drawOval(
                color = tint.copy(alpha = 0.78f),
                topLeft = Offset(w * 0.57f, h * 0.21f),
                size = Size(w * 0.34f, h * 0.22f)
            )
        }
    }
}

@Composable
private fun HomeContent(
    data: HomeData,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onAddWeight: () -> Unit,
    onOpenWeight: () -> Unit,
    onOpenStats: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MonthlyHeroCard(
            data = data,
            onAddExpense = onAddExpense,
            onAddIncome = onAddIncome,
            onOpenStats = onOpenStats
        )
        WeightOverviewCard(
            data = data,
            onAddWeight = onAddWeight,
            onOpenWeight = onOpenWeight
        )
    }
}

@Composable
private fun MonthlyHeroCard(
    data: HomeData,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onOpenStats: () -> Unit
) {
    val summary = data.summary
    TerracottaPanel(
        shape = RoundedCornerShape(32.dp),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 21.dp, bottom = 21.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(colors.heroAccent.copy(alpha = 0.9f))
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "本月结余",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = colors.heroOn.copy(alpha = 0.88f),
                letterSpacing = 0.6.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.heroOn.copy(alpha = 0.10f))
                    .border(1.dp, colors.heroOn.copy(alpha = 0.36f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = journalMonthLabel(data.month.monthValue),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.heroOn,
                    letterSpacing = 0.4.sp,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = formatFen(summary.balanceFen),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 43.sp, lineHeight = 51.sp),
            color = colors.heroOn,
            maxLines = 1
        )
        Spacer(Modifier.height(11.dp))
        if (data.entries.isEmpty()) {
            Text(
                text = "这个月还没有流水，从第一笔开始。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.heroMuted
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroMetric(
                    arrow = "↑",
                    label = "收入",
                    amount = formatFen(summary.incomeFen),
                    modifier = Modifier.weight(1f)
                )
                HeroMetric(
                    arrow = "↓",
                    label = "支出",
                    amount = formatFen(summary.expenseFen),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(17.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAddExpense,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.heroOn,
                    contentColor = colors.heroBg
                ),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Text("＋ 记支出", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onAddIncome,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.heroOn.copy(alpha = 0.34f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.heroOn.copy(alpha = 0.07f),
                    contentColor = colors.heroOn
                ),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Text("↑ 记收入", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onOpenStats,
                modifier = Modifier
                    .height(52.dp)
                    .width(52.dp)
                    .semantics { contentDescription = "打开收支日历" },
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.heroOn.copy(alpha = 0.34f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.heroOn.copy(alpha = 0.07f),
                    contentColor = colors.heroOn
                ),
                contentPadding = PaddingValues(0.dp)
            ) {
                CalendarGlyph(tint = colors.heroOn, modifier = Modifier.size(21.dp))
            }
        }
    }
}

@Composable
private fun HeroMetric(
    arrow: String,
    label: String,
    amount: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(colors.heroOn.copy(alpha = 0.11f))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = arrow,
            style = MaterialTheme.typography.labelMedium,
            color = colors.heroAccent,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "$label $amount",
            style = MaterialTheme.typography.labelSmall,
            color = colors.heroOn,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CalendarGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.08f, h * 0.18f),
            size = Size(w * 0.84f, h * 0.74f),
            cornerRadius = CornerRadius(4.dp.toPx()),
            style = Stroke(stroke)
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.08f, h * 0.39f),
            end = Offset(w * 0.92f, h * 0.39f),
            strokeWidth = stroke
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.32f, h * 0.08f),
            end = Offset(w * 0.32f, h * 0.28f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.68f, h * 0.08f),
            end = Offset(w * 0.68f, h * 0.28f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        val dot = 1.45.dp.toPx()
        drawCircle(tint, dot, Offset(w * 0.33f, h * 0.62f))
        drawCircle(tint, dot, Offset(w * 0.50f, h * 0.62f))
        drawCircle(tint, dot, Offset(w * 0.67f, h * 0.62f))
        drawCircle(tint.copy(alpha = 0.55f), dot, Offset(w * 0.33f, h * 0.78f))
        drawCircle(tint.copy(alpha = 0.55f), dot, Offset(w * 0.50f, h * 0.78f))
    }
}

@Composable
private fun WeightOverviewCard(
    data: HomeData,
    onAddWeight: () -> Unit,
    onOpenWeight: () -> Unit
) {
    val latest = data.latestWeight
    if (latest == null) {
        QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(4.dp)) {
            EmptyState(
                glyph = "重",
                title = "还没有体重记录",
                body = "第一条记录，是了解自己的起点。",
                actionLabel = "记一次体重",
                onAction = onAddWeight
            )
        }
        return
    }
    val bmi = bmiText(latest.grams, data.profile.heightCm)
    val goal = goalStatus(data.profile.targetWeightGrams, latest.grams)
    val previous = data.previousWeight
    val delta = previous?.let { latest.grams - it.grams }
    val changeColor = if (delta == null || delta == 0L) colors.subtle else weightChangeColor(delta)
    QingjiCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpenWeight,
        padding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(29.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.incomeSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "♡",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.income,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "最近体重",
                style = MaterialTheme.typography.labelMedium,
                color = colors.subtle,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = journalWeightStamp(latest),
                style = MaterialTheme.typography.labelSmall,
                color = colors.faint,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatWeight(latest.grams),
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 38.sp, lineHeight = 44.sp),
                        color = colors.ink
                    )
                    Text(
                        text = " kg",
                        modifier = Modifier.padding(bottom = 5.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.subtle
                    )
                }
                Spacer(Modifier.height(5.dp))
                val deltaText = when {
                    previous == null || delta == null -> "第一条记录"
                    delta == 0L -> "与上次持平"
                    else -> "较上次 ${formatWeightDelta(delta)}"
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(changeColor.copy(alpha = if (colors.isDark) 0.20f else 0.12f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (delta != null && delta != 0L) {
                        Text(
                            text = if (delta > 0L) "↑" else "↓",
                            style = MaterialTheme.typography.labelMedium,
                            color = changeColor,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = changeColor,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            CircleButton(
                text = "+",
                onClick = onAddWeight,
                contentDescription = "记录体重",
                size = 50.dp,
                containerColor = colors.incomeSoft,
                contentColor = colors.income
            )
        }
        if (bmi != null || goal != null) {
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (bmi != null) InfoChip("BMI $bmi")
                if (goal != null) InfoChip(goal)
            }
        }
    }
}

@Composable
private fun InfoChip(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.copperSoft.copy(alpha = if (colors.isDark) 0.85f else 0.75f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        color = colors.copper,
        maxLines = 1
    )
}

@Composable
private fun JournalFooterQuote() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(1.dp)
                .background(colors.copper.copy(alpha = 0.45f))
        )
        Spacer(Modifier.width(10.dp))
        Text("✦", style = MaterialTheme.typography.labelSmall, color = colors.primary, fontSize = 8.sp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = "每一笔，都算数。",
            style = MaterialTheme.typography.labelSmall,
            color = colors.subtle,
            letterSpacing = 1.6.sp
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(1.dp)
                .background(colors.copper.copy(alpha = 0.45f))
        )
    }
}

private fun weekdayShort(date: LocalDate): String = when (date.dayOfWeek) {
    DayOfWeek.MONDAY -> "周一"
    DayOfWeek.TUESDAY -> "周二"
    DayOfWeek.WEDNESDAY -> "周三"
    DayOfWeek.THURSDAY -> "周四"
    DayOfWeek.FRIDAY -> "周五"
    DayOfWeek.SATURDAY -> "周六"
    DayOfWeek.SUNDAY -> "周日"
}

private fun journalMonthLabel(month: Int): String = listOf(
    "一月 · JAN",
    "二月 · FEB",
    "三月 · MAR",
    "四月 · APR",
    "五月 · MAY",
    "六月 · JUN",
    "七月 · JUL",
    "八月 · AUG",
    "九月 · SEP",
    "十月 · OCT",
    "十一月 · NOV",
    "十二月 · DEC"
)[month.coerceIn(1, 12) - 1]

private fun journalWeightStamp(record: WeightRecord): String {
    val month = record.date.monthValue.toString().padStart(2, '0')
    val day = record.date.dayOfMonth.toString().padStart(2, '0')
    val hour = (record.minuteOfDay / 60).toString().padStart(2, '0')
    val minute = (record.minuteOfDay % 60).toString().padStart(2, '0')
    return "$month.$day · $hour:$minute"
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 0..5 -> "夜深了"
    in 6..10 -> "早上好"
    in 11..13 -> "中午好"
    in 14..17 -> "午后好"
    else -> "晚上好"
}
