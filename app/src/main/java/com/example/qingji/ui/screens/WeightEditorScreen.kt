package com.example.qingji.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.qingji.data.appendDecimalToken
import com.example.qingji.data.backspaceInput
import com.example.qingji.data.FieldResult
import com.example.qingji.data.QingjiRepository
import com.example.qingji.data.WeightRecord
import com.example.qingji.data.formatDateLong
import com.example.qingji.data.formatTime
import com.example.qingji.data.parseWeightGrams
import com.example.qingji.data.validateNote
import com.example.qingji.data.validateWeightFields
import com.example.qingji.ui.AppDatePickerDialog
import com.example.qingji.ui.AppTimePickerDialog
import com.example.qingji.ui.DeleteConfirmDialog
import com.example.qingji.ui.EditorTopBar
import com.example.qingji.ui.EmptyState
import com.example.qingji.ui.FormField
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.NumericInputDisplay
import com.example.qingji.ui.PrimaryActionButton
import com.example.qingji.ui.QingjiKeypad
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.SecondaryActionButton
import com.example.qingji.ui.SectionLabel
import com.example.qingji.ui.showToast
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.userMessage
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun WeightEditorScreen(
    repository: QingjiRepository,
    weightId: Long?,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = remember { LocalTime.now() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var loaded by remember { mutableStateOf(weightId == null) }
    var existing by remember { mutableStateOf<WeightRecord?>(null) }
    var weightText by rememberSaveable { mutableStateOf("") }
    var dateEpoch by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var minuteOfDay by rememberSaveable { mutableIntStateOf(now.hour * 60 + now.minute) }
    var note by rememberSaveable { mutableStateOf("") }
    var weightError by rememberSaveable { mutableStateOf<String?>(null) }
    var noteError by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var noteFocused by remember { mutableStateOf(false) }

    val date = LocalDate.ofEpochDay(dateEpoch)

    LaunchedEffect(weightId) {
        if (weightId != null) {
            val record = repository.getWeight(weightId)
            existing = record
            if (record != null) {
                weightText = formatWeightInput(record.grams)
                dateEpoch = record.date.toEpochDay()
                minuteOfDay = record.minuteOfDay
                note = record.note
            }
            loaded = true
        }
    }
    val showKeypad = !noteFocused

    fun setWeightToken(token: String) {
        weightText = appendDecimalToken(
            current = weightText,
            token = token,
            maxIntegerDigits = 3,
            maxDecimals = 2,
            maxLength = 8
        )
        weightError = null
    }

    fun clearWeight() {
        weightText = ""
        weightError = null
    }

    fun backspaceWeight() {
        weightText = backspaceInput(weightText)
        weightError = null
    }

    fun save() {
        if (busy) return
        val parsed = parseWeightGrams(weightText)
        weightError = when (parsed) {
            is FieldResult.Valid -> null
            is FieldResult.Invalid -> parsed.message
        }
        noteError = validateNote(note)
        if (weightError != null || noteError != null) return
        if (parsed !is FieldResult.Valid) return
        val fieldError = validateWeightFields(parsed.value, date, minuteOfDay)
        if (fieldError != null) {
            showToast(context, fieldError)
            return
        }
        busy = true
        scope.launch {
            val result = repository.saveWeight(
                id = weightId,
                grams = parsed.value,
                date = date,
                minuteOfDay = minuteOfDay,
                note = note
            )
            busy = false
            result.fold(
                onSuccess = { onDone() },
                onFailure = { showToast(context, userMessage(it, "保存没有成功，请再试一次")) }
            )
        }
    }

    fun delete() {
        if (busy || weightId == null) return
        busy = true
        scope.launch {
            val result = repository.deleteWeight(weightId)
            busy = false
            result.fold(
                onSuccess = { onDone() },
                onFailure = { showToast(context, userMessage(it, "删除没有成功，请再试一次")) }
            )
        }
    }

    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            title = "删除这条体重记录？",
            message = "删除后无法恢复，体重趋势和变化值也会随之更新。",
            onConfirm = {
                showDeleteConfirm = false
                delete()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
    if (showDatePicker) {
        AppDatePickerDialog(
            initialDate = date,
            onDismiss = { showDatePicker = false },
            onSelect = { picked -> dateEpoch = picked.toEpochDay() }
        )
    }
    if (showTimePicker) {
        AppTimePickerDialog(
            initialMinuteOfDay = minuteOfDay,
            onDismiss = { showTimePicker = false },
            onSelect = { picked -> minuteOfDay = picked }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .qingjiPaper()
            .imePadding()
    ) {
        EditorTopBar(
            title = if (weightId == null) "记录体重" else "编辑体重",
            onBack = onDone,
            actionLabel = "保存",
            onAction = { save() },
            actionEnabled = !busy && loaded,
            actionBusy = busy
        )
        if (!loaded) {
            LoadingState()
            return@Column
        }
        if (weightId != null && existing == null) {
            QingjiCard(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                padding = PaddingValues(4.dp)
            ) {
                EmptyState(
                    glyph = "空",
                    title = "这条记录不存在",
                    body = "它可能已经被删除了，返回体重页看看其他记录。",
                    actionLabel = "返回",
                    onAction = onDone
                )
            }
            return@Column
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            NumericInputDisplay(
                label = "体重",
                value = weightText,
                placeholder = "例如 62.5",
                activeLabel = "数字键盘",
                hint = "支持 20–300 kg，最多两位小数",
                error = weightError,
                active = showKeypad,
                suffix = "kg",
                onClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QingjiCard(
                    modifier = Modifier.weight(1f),
                    onClick = { showDatePicker = true },
                    padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    SectionLabel("日期")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatDateLong(date),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                        maxLines = 1
                    )
                }
                QingjiCard(
                    modifier = Modifier.weight(1f),
                    onClick = { showTimePicker = true },
                    padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)
                ) {
                    SectionLabel("时间")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatTime(minuteOfDay),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.ink,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            FormField(
                value = note,
                onValueChange = { raw ->
                    if (raw.length <= 120) {
                        note = raw
                        noteError = validateNote(raw)
                    }
                },
                label = "备注（可选）",
                placeholder = "例如：晨起空腹、运动后",
                error = noteError,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                singleLine = false,
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.onFocusChanged { state ->
                    noteFocused = state.isFocused
                }
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${note.trim().length}/100",
                style = MaterialTheme.typography.labelSmall,
                color = colors.faint,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.End
            )
            Spacer(Modifier.height(22.dp))
            PrimaryActionButton(
                text = if (weightId == null) "保存记录" else "保存修改",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                busy = busy
            )
            if (weightId != null) {
                Spacer(Modifier.height(12.dp))
                SecondaryActionButton(
                    text = "删除这条记录",
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    contentColor = colors.expense
                )
            }
            Spacer(Modifier.height(32.dp))
        }
        if (showKeypad) {
            QingjiKeypad(
                value = weightText,
                allowArithmetic = false,
                onToken = { setWeightToken(it) },
                onClear = { clearWeight() },
                onBackspace = { backspaceWeight() },
                onEquals = {}
            )
        }
    }
}

private fun formatWeightInput(grams: Long): String = com.example.qingji.data.formatWeight(grams)
