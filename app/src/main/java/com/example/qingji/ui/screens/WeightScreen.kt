package com.example.qingji.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qingji.data.QingjiRepository
import com.example.qingji.data.WeightData
import com.example.qingji.data.WeightChangeDirection
import com.example.qingji.data.WeightPointAnnotation
import com.example.qingji.data.WeightPointRole
import com.example.qingji.data.WeightRecord
import com.example.qingji.data.WeightTrend
import com.example.qingji.data.WeightTrendDateTick
import com.example.qingji.data.WeightTrendRange
import com.example.qingji.data.bmiText
import com.example.qingji.data.buildWeightTrendAnnotations
import com.example.qingji.data.buildWeightTrend
import com.example.qingji.data.formatDateLong
import com.example.qingji.data.formatTime
import com.example.qingji.data.formatWeight
import com.example.qingji.data.formatWeightDelta
import com.example.qingji.data.formatWeightTrendAxisDate
import com.example.qingji.data.formatWeightTick
import com.example.qingji.data.goalStatus
import com.example.qingji.data.weightChangeDirection
import com.example.qingji.data.weightTrendDateTicks
import com.example.qingji.ui.CircleButton
import com.example.qingji.ui.DeleteConfirmDialog
import com.example.qingji.ui.LoadFailedState
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.PrimaryActionButton
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.RecordDeleteButton
import com.example.qingji.ui.Resource
import com.example.qingji.ui.ScreenTitle
import com.example.qingji.ui.SegmentedToggle
import com.example.qingji.ui.TerracottaPanel
import com.example.qingji.ui.loadResource
import com.example.qingji.ui.showToast
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.theme.weightChangeColor
import com.example.qingji.ui.userMessage
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun WeightScreen(
    repository: QingjiRepository,
    onAddWeight: () -> Unit,
    onEditWeight: (Long) -> Unit,
    onEditProfile: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<WeightRecord?>(null) }
    var deletingId by remember { mutableStateOf<Long?>(null) }
    val loaded = loadResource(repository) { repository.loadWeightData() }

    pendingDelete?.let { record ->
        DeleteConfirmDialog(
            title = "删除这条体重记录？",
            message = "${formatDateLong(record.date)} ${formatTime(record.minuteOfDay)} · ${formatWeight(record.grams)} kg\n" +
                "删除后无法恢复，体重趋势和变化值也会同步更新。",
            confirmLabel = "确认删除",
            onConfirm = {
                pendingDelete = null
                if (deletingId == null) {
                    deletingId = record.id
                    scope.launch {
                        val result = repository.deleteWeight(record.id)
                        deletingId = null
                        result.fold(
                            onSuccess = { showToast(context, "体重记录已删除，趋势已更新") },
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
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        ScreenTitle(
            title = "体重",
            subtitle = "看趋势，不和数字较劲",
            trailing = {
                CircleButton(
                    text = "+",
                    onClick = onAddWeight,
                    contentDescription = "记录体重",
                    size = 48.dp
                )
            }
        )
        Spacer(Modifier.height(18.dp))
        when (val state = loaded.state) {
            is Resource.Loading -> LoadingState()
            is Resource.Failed -> LoadFailedState(state.message, loaded.retry)
            is Resource.Ready -> WeightContent(
                data = state.value,
                onAddWeight = onAddWeight,
                onEditWeight = onEditWeight,
                onEditProfile = onEditProfile,
                deleteEnabled = deletingId == null,
                onDeleteRequest = { pendingDelete = it }
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun WeightContent(
    data: WeightData,
    onAddWeight: () -> Unit,
    onEditWeight: (Long) -> Unit,
    onEditProfile: () -> Unit,
    deleteEnabled: Boolean,
    onDeleteRequest: (WeightRecord) -> Unit
) {
    val latest = data.latest
    val previous = data.previous
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        WeightHeroCard(
            latest = latest,
            previous = previous,
            targetGrams = data.profile.targetWeightGrams,
            onAddWeight = onAddWeight
        )

        BodyProfileCard(
            bmi = bmiText(latest?.grams, data.profile.heightCm),
            targetWeight = data.profile.targetWeightGrams?.let { "${formatWeight(it)} kg" },
            height = data.profile.heightCm?.let { "$it cm" },
            onEditProfile = onEditProfile
        )

        if (data.weights.isNotEmpty()) {
            TrendCard(weights = data.weights)
            HistoryCard(
                weights = data.weights,
                onEditWeight = onEditWeight,
                deleteEnabled = deleteEnabled,
                onDeleteRequest = onDeleteRequest
            )
        } else {
            QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
                Text("记录小建议", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "尽量在相近的时间、相近的状态下测量。比起单次数字，连续几周的趋势更有意义。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.subtle,
                    lineHeight = 21.sp
                )
            }
        }
    }
}

@Composable
private fun WeightHeroCard(
    latest: WeightRecord?,
    previous: WeightRecord?,
    targetGrams: Long?,
    onAddWeight: () -> Unit
) {
    val heroBg = colors.heroBg
    val heroOn = colors.heroOn
    val heroMuted = colors.heroMuted
    val heroAccent = colors.heroAccent
    val delta = if (latest != null && previous != null) latest.grams - previous.grams else null
    val direction = delta?.let(::weightChangeDirection)
    val badgeBackground = when (direction) {
        WeightChangeDirection.INCREASE -> colors.incomeSoft
        WeightChangeDirection.DECREASE -> colors.expenseSoft
        else -> heroAccent.copy(alpha = 0.16f)
    }
    val badgeText = when (direction) {
        WeightChangeDirection.INCREASE -> colors.income
        WeightChangeDirection.DECREASE -> colors.expense
        else -> heroAccent
    }
    TerracottaPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("当前体重", style = MaterialTheme.typography.labelMedium, color = heroMuted)
            Spacer(Modifier.weight(1f))
            if (latest != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeBackground)
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (previous == null) "第一条记录" else formatWeightDelta(latest.grams - previous.grams),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeText
                    )
                }
            }
        }

        if (latest == null) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "还没有记录",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = heroOn,
                fontSize = 30.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "记录第一次，让每一点变化都有迹可循。",
                style = MaterialTheme.typography.bodyMedium,
                color = heroMuted
            )
            Spacer(Modifier.height(18.dp))
            PrimaryActionButton(
                text = "记录第一次体重",
                onClick = onAddWeight,
                containerColor = heroAccent,
                contentColor = heroBg
            )
        } else {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatWeight(latest.grams),
                    style = MaterialTheme.typography.displayLarge,
                    color = heroOn,
                    fontSize = 52.sp,
                    lineHeight = 58.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "kg",
                    style = MaterialTheme.typography.titleMedium,
                    color = heroMuted,
                    modifier = Modifier.padding(bottom = 9.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${formatDateLong(latest.date)} ${formatTime(latest.minuteOfDay)}",
                style = MaterialTheme.typography.bodySmall,
                color = heroMuted
            )
            val status = goalStatus(targetGrams, latest.grams)
            if (status != null) {
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(heroOn.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(status, style = MaterialTheme.typography.labelSmall, color = heroOn)
                }
            }
        }
    }
}

@Composable
private fun BodyProfileCard(
    bmi: String?,
    targetWeight: String?,
    height: String?,
    onEditProfile: () -> Unit
) {
    QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("身体数据", style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onEditProfile, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("编辑资料", style = MaterialTheme.typography.labelMedium, color = colors.primary)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            ProfileMetric(
                label = "BMI",
                value = bmi ?: "—",
                hint = if (bmi == null) "填写身高后计算" else "仅作日常参考",
                modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .width(1.dp)
                    .height(48.dp)
                    .background(colors.hairline)
            )
            Spacer(Modifier.width(16.dp))
            ProfileMetric(
                label = "目标体重",
                value = targetWeight ?: "未设置",
                hint = height?.let { "身高 $it" } ?: "在资料里填写身高",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProfileMetric(label: String, value: String, hint: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.subtle)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, color = colors.ink, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(hint, style = MaterialTheme.typography.labelSmall, color = colors.faint, maxLines = 1)
    }
}

@Composable
private fun TrendCard(weights: List<WeightRecord>) {
    val today = LocalDate.now()
    var selectedRange by rememberSaveable { mutableStateOf(WeightTrendRange.SEVEN_DAYS) }
    val trend = remember(weights, today, selectedRange) { buildWeightTrend(weights, today, selectedRange) }
    val annotations = remember(trend.points) { buildWeightTrendAnnotations(trend.points) }
    val observedMin = trend.points.minOfOrNull { it.grams }
    val observedMax = trend.points.maxOfOrNull { it.grams }
    QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("体重趋势", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.ink)
            if (trend.points.isNotEmpty()) {
                Text(
                    text = "${trend.points.size} 次记录",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.subtle
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (observedMin != null && observedMax != null) {
                "单位 kg · 区间 ${formatWeight(observedMin)}–${formatWeight(observedMax)} kg"
            } else {
                "单位 kg · ${selectedRange.label}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = colors.faint
        )
        Spacer(Modifier.height(12.dp))
        SegmentedToggle(
            options = listOf(WeightTrendRange.SEVEN_DAYS, WeightTrendRange.ONE_MONTH, WeightTrendRange.ALL),
            selected = selectedRange,
            label = { it.label },
            onSelect = { selectedRange = it },
            modifier = Modifier.fillMaxWidth()
        )
        if (trend.points.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when (selectedRange) {
                            WeightTrendRange.ALL -> "还没有体重记录"
                            else -> "${selectedRange.label}还没有记录"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.subtle
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "记录体重后，这里会画出变化趋势。",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.faint
                    )
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
            WeightTrendChart(
                trend = trend,
                range = selectedRange,
                annotations = annotations
            )
        }
    }
}

@Composable
private fun WeightTrendChart(
    trend: WeightTrend,
    range: WeightTrendRange,
    annotations: List<WeightPointAnnotation>
) {
    val primary = colors.primary
    val accent = colors.copper
    val hairline = colors.hairline
    val axisColor = colors.outline
    val surface = colors.surface
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.subtle)
    val markerStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
    val tickLabels = remember(trend.axisTicks, trend.axisStepGrams) {
        trend.axisTicks.map { formatWeightTick(it, trend.axisStepGrams) }
    }
    val tickLayouts = tickLabels.map { textMeasurer.measure(it, labelStyle) }
    val dateLabels = remember(trend.startDate, trend.endDate, trend.periodDays) {
        weightTrendDateTicks(trend)
    }
    val dateLayouts = dateLabels.map { label ->
        label to textMeasurer.measure(formatWeightTrendAxisDate(label.date), labelStyle)
    }
    val markerLayouts = annotations.associate { annotation ->
        annotation.pointIndex to textMeasurer.measure(
            text = trendPointValueLabel(annotation),
            style = markerStyle,
            maxLines = 1,
            softWrap = false
        )
    }
    val axisDescription = trend.axisTicks.joinToString("、") {
        "${formatWeightTick(it, trend.axisStepGrams)} kg"
    }
    val markerDescription = annotations.joinToString("，") {
        "${trendPointDescription(it)} kg"
    }

    val markerPaddingH = with(density) { 3.dp.toPx() }
    val markerPaddingV = with(density) { 2.dp.toPx() }
    val dotGap = with(density) { 5.dp.toPx() }
    val labelCollisionGap = with(density) { 4.dp.toPx() }
    val labelSideSafe = with(density) { 1.dp.toPx() }
    val markerHeight = (markerLayouts.values.maxOfOrNull { it.size.height } ?: 0).toFloat() +
        markerPaddingV * 2f
    // Value labels for the marked readings sit above or below the plot;
    // reserve that outside space so the drawing never gets clipped or covers X labels.
    val extraReserve = markerHeight + dotGap + labelSideSafe
    val chartHeight = with(density) { (190.dp.toPx() + extraReserve * 2f).toDp() }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(chartHeight)
            .semantics {
                contentDescription = "${range.label}体重趋势图，纵轴刻度 $axisDescription，$markerDescription，" +
                    "共 ${trend.points.size} 条记录"
            }
    ) {
        val axisWidth = tickLayouts.maxOf { it.size.width }.toFloat()
        val plotLeft = axisWidth + 12.dp.toPx()
        val plotRight = size.width - 10.dp.toPx()
        val plotTop = 14.dp.toPx() + extraReserve
        val plotBottom = size.height - 30.dp.toPx() - extraReserve
        val plotWidth = (plotRight - plotLeft).coerceAtLeast(1f)
        val plotHeight = (plotBottom - plotTop).coerceAtLeast(1f)
        val axisRange = (trend.axisMaxGrams - trend.axisMinGrams).coerceAtLeast(1L).toFloat()
        val dateMarks = fitTrendDateLayouts(dateLayouts, plotWidth, 10.dp.toPx())

        fun yFor(grams: Long): Float =
            plotBottom - ((grams - trend.axisMinGrams).toFloat() / axisRange).coerceIn(0f, 1f) * plotHeight

        // Horizontal guides and the weight labels on the left.
        trend.axisTicks.forEachIndexed { index, tick ->
            val y = yFor(tick)
            drawLine(
                color = hairline,
                start = Offset(plotLeft, y),
                end = Offset(plotRight, y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = axisColor,
                start = Offset(plotLeft - 4.dp.toPx(), y),
                end = Offset(plotLeft, y),
                strokeWidth = 1.dp.toPx()
            )
            val layout = tickLayouts[index]
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(axisWidth - layout.size.width, y - layout.size.height / 2f)
            )
        }
        drawLine(
            color = axisColor,
            start = Offset(plotLeft, plotTop),
            end = Offset(plotLeft, plotBottom),
            strokeWidth = 1.dp.toPx()
        )

        val startEpochDay = trend.startDate.toEpochDay()
        val windowMinutes = trend.periodDays * 1440.0
        val points = trend.points.map { record ->
            val minutesFromStart = (record.date.toEpochDay() - startEpochDay) * 1440L + record.minuteOfDay
            val xFraction = (minutesFromStart / windowMinutes).toFloat().coerceIn(0f, 1f)
            Offset(plotLeft + plotWidth * xFraction, yFor(record.grams))
        }

        if (points.size >= 2) {
            val fillPath = Path().apply {
                moveTo(points.first().x, plotBottom)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, plotBottom)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(primary.copy(alpha = 0.22f), primary.copy(alpha = 0.01f)),
                    startY = plotTop,
                    endY = plotBottom
                )
            )

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = linePath,
                color = primary,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        data class PendingMarker(val annotation: WeightPointAnnotation, val point: Offset, val layout: androidx.compose.ui.text.TextLayoutResult)
        val pending = annotations.map { annotation ->
            PendingMarker(annotation, points[annotation.pointIndex], markerLayouts.getValue(annotation.pointIndex))
        }.sortedByDescending { it.annotation.roles.contains(WeightPointRole.LATEST) }

        val horizontalStep = 4.dp.toPx()
        val flipPenalty = markerLayouts.values.maxOfOrNull { it.size.width }?.toFloat()?.times(0.7f) ?: (60.dp.toPx())
        val placed = mutableListOf<TrendLabelBox>()

        fun paletteFor(annotation: WeightPointAnnotation): TrendMarkerPalette = when {
            annotation.roles.contains(WeightPointRole.HIGHEST) -> TrendMarkerPalette(accent, accent)
            else -> TrendMarkerPalette(primary, primary)
        }

        fun preferredSideFor(annotation: WeightPointAnnotation, point: Offset): TrendLabelSide {
            // Keep a plain value label off the adjacent line segments. For an
            // endpoint or a local peak/trough the neighbours agree on the clear
            // side, which also keeps the latest reading from sitting on its line.
            fun sideAwayFrom(neighbour: Offset?): TrendLabelSide? = when {
                neighbour == null -> null
                neighbour.y > point.y -> TrendLabelSide.ABOVE
                neighbour.y < point.y -> TrendLabelSide.BELOW
                else -> null
            }
            val neighbourSides = listOfNotNull(
                sideAwayFrom(points.getOrNull(annotation.pointIndex - 1)),
                sideAwayFrom(points.getOrNull(annotation.pointIndex + 1))
            )
            if (neighbourSides.isNotEmpty() && neighbourSides.all { it == neighbourSides.first() }) {
                return neighbourSides.first()
            }
            if (neighbourSides.size == 1) return neighbourSides.first()
            return when {
                annotation.roles.contains(WeightPointRole.HIGHEST) -> TrendLabelSide.ABOVE
                annotation.roles.contains(WeightPointRole.LOWEST) -> TrendLabelSide.BELOW
                point.y < plotTop + plotHeight * 0.38f -> TrendLabelSide.BELOW
                else -> TrendLabelSide.ABOVE
            }
        }

        pending.forEach { marker ->
            val annotation = marker.annotation
            val point = marker.point
            val width = marker.layout.size.width + markerPaddingH * 2f
            val height = markerHeight
            val minLeft = plotLeft
            val maxLeft = (plotRight - width).coerceAtLeast(minLeft)
            val idealLeft = (point.x - width / 2f).coerceIn(minLeft, maxLeft)
            val horizontalOptions = buildList {
                var cursor = minLeft
                while (cursor < maxLeft) {
                    add(cursor)
                    cursor += horizontalStep
                }
                add(maxLeft)
            }
            val preferredSide = preferredSideFor(annotation, point)
            var chosen: TrendLabelBox? = null
            var chosenCost = Float.MAX_VALUE
            listOf(TrendLabelSide.ABOVE, TrendLabelSide.BELOW).forEach { side ->
                val top = if (side == TrendLabelSide.ABOVE) point.y - dotGap - height else point.y + dotGap
                if (top < 0f || top + height > size.height) return@forEach
                val sidePenalty = if (side == preferredSide) 0f else flipPenalty
                val nearestLeft = horizontalOptions.filter { left ->
                    placed.none { other ->
                        left < other.left + other.width + labelCollisionGap &&
                            left + width + labelCollisionGap > other.left &&
                            top < other.top + other.height + labelCollisionGap &&
                            top + height + labelCollisionGap > other.top
                    }
                }.minByOrNull { abs(it - idealLeft) }
                if (nearestLeft != null) {
                    val candidate = TrendLabelBox(
                        annotation = annotation,
                        left = nearestLeft,
                        top = top,
                        width = width,
                        height = height,
                        side = side
                    )
                    val cost = sidePenalty + abs(nearestLeft - idealLeft)
                    if (cost < chosenCost) {
                        chosen = candidate
                        chosenCost = cost
                    }
                }
            }
            val fallbackTop = if (preferredSide == TrendLabelSide.ABOVE) point.y - dotGap - height else point.y + dotGap
            placed.add(
                chosen ?: TrendLabelBox(
                    annotation = annotation,
                    left = idealLeft,
                    top = fallbackTop.coerceIn(0f, (size.height - height).coerceAtLeast(0f)),
                    width = width,
                    height = height,
                    side = preferredSide
                )
            )
        }

        placed.forEach { box ->
            val point = points[box.annotation.pointIndex]
            val anchorX = point.x.coerceIn(box.left, box.left + box.width)
            val anchorY = if (box.side == TrendLabelSide.ABOVE) box.top + box.height else box.top
            drawLine(
                color = paletteFor(box.annotation).connector.copy(alpha = 0.55f),
                start = point,
                end = Offset(anchorX, anchorY),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        points.dropLast(1).forEach { point ->
            drawCircle(color = surface, radius = 3.5.dp.toPx(), center = point)
            drawCircle(color = primary, radius = 2.2.dp.toPx(), center = point)
        }
        val last = points.last()
        drawCircle(color = accent.copy(alpha = 0.20f), radius = 9.dp.toPx(), center = last)
        drawCircle(color = accent, radius = 4.5.dp.toPx(), center = last)

        // Dotted calendar dates remain readable across short and long windows.
        val xLabelTop = plotBottom + extraReserve + 4.dp.toPx()
        dateMarks.forEach { (dateLabel, layout) ->
            val x = plotLeft + (plotWidth - layout.size.width) * dateLabel.fraction
            drawText(layout, topLeft = Offset(x, xLabelTop))
        }

        placed.forEach { box ->
            val layout = markerLayouts.getValue(box.annotation.pointIndex)
            val palette = paletteFor(box.annotation)
            drawText(
                textLayoutResult = layout,
                color = palette.text,
                topLeft = Offset(box.left + markerPaddingH, box.top + (box.height - layout.size.height) / 2f)
            )
        }
    }
}

private enum class TrendLabelSide { ABOVE, BELOW }

private data class TrendLabelBox(
    val annotation: WeightPointAnnotation,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val side: TrendLabelSide
)

private data class TrendMarkerPalette(val text: Color, val connector: Color)

private fun weightPointRoleLabel(role: WeightPointRole): String = when (role) {
    WeightPointRole.HIGHEST -> "最高"
    WeightPointRole.LOWEST -> "最低"
    WeightPointRole.LATEST -> "最新"
}

private fun trendPointValueLabel(annotation: WeightPointAnnotation): String =
    formatWeight(annotation.grams)

private fun trendPointDescription(annotation: WeightPointAnnotation): String =
    "${annotation.roles.joinToString("、") { weightPointRoleLabel(it) }} ${trendPointValueLabel(annotation)}"

private fun fitTrendDateLayouts(
    layouts: List<Pair<WeightTrendDateTick, TextLayoutResult>>,
    plotWidth: Float,
    minGap: Float
): List<Pair<WeightTrendDateTick, TextLayoutResult>> {
    if (layouts.size <= 1) return layouts
    fun fits(candidates: List<Pair<WeightTrendDateTick, TextLayoutResult>>): Boolean {
        var previousRight = Float.NEGATIVE_INFINITY
        return candidates.all { (tick, layout) ->
            val left = (plotWidth - layout.size.width) * tick.fraction
            val right = left + layout.size.width
            val separated = left >= previousRight + minGap
            previousRight = right
            separated
        }
    }
    if (fits(layouts)) return layouts
    val ends = listOf(layouts.first(), layouts.last())
    return if (fits(ends)) ends else listOf(layouts.last())
}

@Composable
private fun HistoryCard(
    weights: List<WeightRecord>,
    onEditWeight: (Long) -> Unit,
    deleteEnabled: Boolean,
    onDeleteRequest: (WeightRecord) -> Unit
) {
    val today = LocalDate.now()
    QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("历史记录", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Text("共 ${weights.size} 条", style = MaterialTheme.typography.labelSmall, color = colors.subtle)
        }
        Spacer(Modifier.height(6.dp))
        weights.forEachIndexed { index, record ->
            val previous = weights.getOrNull(index + 1)
            val delta = previous?.let { record.grams - it.grams }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .clickable { onEditWeight(record.id) }
                    .padding(horizontal = 4.dp, vertical = 11.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = formatDateLong(record.date),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.ink
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = formatTime(record.minuteOfDay) +
                                if (record.note.isNotBlank()) " · ${record.note}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.subtle,
                            maxLines = 1
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${formatWeight(record.grams)} kg",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (previous == null) "首次记录" else formatWeightDelta(record.grams - previous.grams),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (delta == null) colors.faint else weightChangeColor(delta)
                        )
                    }
                    RecordDeleteButton(
                        onClick = { onDeleteRequest(record) },
                        enabled = deleteEnabled,
                        contentDescription = "删除${formatDateLong(record.date)} ${formatWeight(record.grams)} kg体重记录"
                    )
                }
            }
            if (index < weights.lastIndex) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.hairline)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "点击记录可编辑，点右侧「删除」可移除",
            style = MaterialTheme.typography.labelSmall,
            color = colors.faint,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}
