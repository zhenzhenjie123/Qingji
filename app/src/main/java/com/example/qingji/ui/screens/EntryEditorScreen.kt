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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.example.qingji.data.appendCalculatorToken
import com.example.qingji.data.backspaceInput
import com.example.qingji.data.EntryType
import com.example.qingji.data.FieldResult
import com.example.qingji.data.LedgerRecord
import com.example.qingji.data.QingjiRepository
import com.example.qingji.data.formatFen
import com.example.qingji.data.parseAmountExpression
import com.example.qingji.data.prettyAmountExpression
import com.example.qingji.ui.AppDatePickerDialog
import com.example.qingji.ui.CategoryPill
import com.example.qingji.ui.DeleteConfirmDialog
import com.example.qingji.ui.EditorTopBar
import com.example.qingji.ui.EmptyState
import com.example.qingji.ui.FormField
import com.example.qingji.ui.LoadFailedState
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.NumericInputDisplay
import com.example.qingji.ui.PrimaryActionButton
import com.example.qingji.ui.QingjiKeypad
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.Resource
import com.example.qingji.ui.SecondaryActionButton
import com.example.qingji.ui.SectionLabel
import com.example.qingji.ui.SegmentedToggle
import com.example.qingji.ui.loadResource
import com.example.qingji.ui.showToast
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.userMessage
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun EntryEditorScreen(
    repository: QingjiRepository,
    entryId: Long?,
    initialType: EntryType,
    initialDate: LocalDate,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var loaded by remember { mutableStateOf(entryId == null) }
    var existing by remember { mutableStateOf<LedgerRecord?>(null) }
    var typeText by rememberSaveable { mutableStateOf(initialType.name) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var dateEpoch by rememberSaveable { mutableLongStateOf(initialDate.toEpochDay()) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var amountError by rememberSaveable { mutableStateOf<String?>(null) }
    var categoryError by rememberSaveable { mutableStateOf<String?>(null) }
    var noteError by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var noteFocused by remember { mutableStateOf(false) }

    val type = runCatching { EntryType.valueOf(typeText) }.getOrDefault(EntryType.EXPENSE)
    val date = LocalDate.ofEpochDay(dateEpoch)

    LaunchedEffect(entryId) {
        if (entryId != null) {
            val record = repository.getEntry(entryId)
            existing = record
            if (record != null) {
                typeText = record.type.name
                amountText = formatAmountInput(record.amountFen)
                dateEpoch = record.date.toEpochDay()
                categoryId = record.categoryId
                note = record.note
            }
            loaded = true
        }
    }

    val categoriesLoaded = loadResource(repository, type) { repository.loadCategories() }
    val categories = when (val state = categoriesLoaded.state) {
        is Resource.Ready -> state.value.filter {
            it.type == type && (!it.archived || it.id == categoryId)
        }
        else -> emptyList()
    }
    LaunchedEffect(categories, type) {
        if (categories.none { it.id == categoryId }) {
            categoryId = categories.firstOrNull()?.id
        }
    }
    val showKeypad = !noteFocused
    val amountResult = remember(amountText) { parseAmountExpression(amountText) }
    val hasExpression = amountText.any { it == '+' || it == '-' || it == '*' || it == '/' }
    val amountPreview = (amountResult as? FieldResult.Valid)?.takeIf { hasExpression }?.let {
        "= ${formatFen(it.value)}"
    }
    val amountHint = when {
        amountText.isEmpty() -> "支持 + − × ÷，例如 35.5+12.8×2"
        amountText.last() == '+' || amountText.last() == '-' ||
            amountText.last() == '*' || amountText.last() == '/' -> "接着输入下一笔金额"
        else -> "支持 + − × ÷，多笔支出一起算"
    }

    fun setAmountToken(token: String) {
        amountText = appendCalculatorToken(amountText, token)
        amountError = null
    }

    fun clearAmount() {
        amountText = ""
        amountError = null
    }

    fun backspaceAmount() {
        amountText = backspaceInput(amountText)
        amountError = null
    }

    fun evaluateAmount() {
        when (val result = parseAmountExpression(amountText)) {
            is FieldResult.Valid -> {
                amountText = formatAmountInput(result.value)
                amountError = null
            }
            is FieldResult.Invalid -> amountError = result.message
        }
    }

    fun save() {
        if (busy) return
        val amount = parseAmountExpression(amountText)
        amountError = when (amount) {
            is FieldResult.Valid -> null
            is FieldResult.Invalid -> amount.message
        }
        val chosenCategory = categoryId
        categoryError = if (categories.none { it.id == chosenCategory }) "请选择一个分类" else null
        noteError = if (note.trim().length > 100) "备注最多 100 字" else null
        if (amountError != null || categoryError != null || noteError != null) return
        if (amount !is FieldResult.Valid || chosenCategory == null) return

        busy = true
        scope.launch {
            val result = repository.saveEntry(
                id = entryId,
                type = type,
                amountFen = amount.value,
                categoryId = chosenCategory,
                note = note,
                date = date
            )
            busy = false
            result.fold(
                onSuccess = { onDone() },
                onFailure = { showToast(context, userMessage(it, "保存没有成功，请再试一次")) }
            )
        }
    }

    fun delete() {
        if (busy || entryId == null) return
        busy = true
        scope.launch {
            val result = repository.deleteEntry(entryId)
            busy = false
            result.fold(
                onSuccess = { onDone() },
                onFailure = { showToast(context, userMessage(it, "删除没有成功，请再试一次")) }
            )
        }
    }

    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            title = "删除这条记录？",
            message = "删除后无法恢复，相关的月度统计也会随之更新。",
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .qingjiPaper()
            .imePadding()
    ) {
        EditorTopBar(
            title = if (entryId == null) "记一笔" else "编辑记录",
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
        if (entryId != null && existing == null) {
            QingjiCard(modifier = Modifier.padding(20.dp).fillMaxWidth(), padding = PaddingValues(4.dp)) {
                EmptyState(
                    glyph = "空",
                    title = "这条记录不存在",
                    body = "它可能已经被删除了，返回账本看看其他记录。",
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
            SegmentedToggle(
                options = listOf(EntryType.EXPENSE, EntryType.INCOME),
                selected = type,
                label = { it.label },
                onSelect = { next ->
                    if (next != type) {
                        typeText = next.name
                        categoryId = null
                        categoryError = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                selectedColor = if (type == EntryType.EXPENSE) colors.expense else colors.income,
                selectedContentColor = if (type == EntryType.EXPENSE && !colors.isDark) Color.White else colors.onPrimary
            )
            Spacer(Modifier.height(18.dp))
            NumericInputDisplay(
                label = "金额",
                value = prettyAmountExpression(amountText),
                placeholder = "0.00",
                activeLabel = "手帐键盘",
                hint = amountHint,
                error = amountError,
                previewText = amountPreview,
                active = showKeypad,
                prefix = "¥",
                onClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            QingjiCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showDatePicker = true },
                padding = PaddingValues(horizontal = 18.dp, vertical = 15.dp)
            ) {
                Row {
                    Column(Modifier.weight(1f)) {
                        SectionLabel("日期")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = com.example.qingji.data.formatDateLong(date),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink
                        )
                    }
                    Text(
                        text = "更换",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                        modifier = Modifier.padding(top = 18.dp)
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Row {
                SectionLabel("选择分类", modifier = Modifier.weight(1f))
                if (categoryError != null) {
                    Text(categoryError ?: "", style = MaterialTheme.typography.labelSmall, color = colors.expense)
                }
            }
            Spacer(Modifier.height(10.dp))
            when (val state = categoriesLoaded.state) {
                is Resource.Loading -> LoadingState()
                is Resource.Failed -> LoadFailedState(state.message, categoriesLoaded.retry)
                is Resource.Ready -> {
                    if (categories.isEmpty()) {
                        Text(
                            "还没有可用的分类，请先到设置里添加一个。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.subtle
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            categories.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { category ->
                                        CategoryPill(
                                            category = category,
                                            selected = categoryId == category.id,
                                            onClick = {
                                                categoryId = category.id
                                                categoryError = null
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            FormField(
                value = note,
                onValueChange = { raw ->
                    if (raw.length <= 120) {
                        note = raw
                        noteError = if (raw.trim().length > 100) "备注最多 100 字" else null
                    }
                },
                label = "备注（可选）",
                placeholder = "写点什么，方便以后想起来",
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
                text = if (entryId == null) "保存记录" else "保存修改",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                busy = busy
            )
            if (entryId != null) {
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
                value = amountText,
                allowArithmetic = true,
                onToken = { setAmountToken(it) },
                onClear = { clearAmount() },
                onBackspace = { backspaceAmount() },
                onEquals = { evaluateAmount() }
            )
        }
    }
}

private fun formatAmountInput(fen: Long): String {
    val whole = fen / 100
    val fraction = fen % 100
    return if (fraction == 0L) whole.toString() else "$whole.${fraction.toString().padStart(2, '0')}"
}
