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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qingji.data.CATEGORY_COLOR_COUNT
import com.example.qingji.data.Category
import com.example.qingji.data.EntryType
import com.example.qingji.data.QingjiRepository
import com.example.qingji.data.validateCategoryName
import com.example.qingji.ui.EditorTopBar
import com.example.qingji.ui.EmptyState
import com.example.qingji.ui.FormField
import com.example.qingji.ui.IconBadge
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.PrimaryActionButton
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.SectionLabel
import com.example.qingji.ui.showToast
import com.example.qingji.ui.theme.categoryTone
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.userMessage
import kotlinx.coroutines.launch

@Composable
fun CategoryEditorScreen(
    repository: QingjiRepository,
    categoryId: Long?,
    initialType: EntryType,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(categoryId == null) }
    var existing by remember { mutableStateOf<Category?>(null) }
    var typeText by rememberSaveable { mutableStateOf(initialType.name) }
    var name by rememberSaveable { mutableStateOf("") }
    var colorIndex by rememberSaveable { mutableIntStateOf(0) }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val type = runCatching { EntryType.valueOf(typeText) }.getOrDefault(EntryType.EXPENSE)

    LaunchedEffect(categoryId) {
        if (categoryId != null) {
            val category = repository.loadCategories().firstOrNull { it.id == categoryId }
            existing = category
            if (category != null) {
                typeText = category.type.name
                name = category.name
                colorIndex = category.colorIndex
            }
            loaded = true
        }
    }

    fun save() {
        if (busy) return
        val error = validateCategoryName(name)
        nameError = error
        if (error != null) return
        busy = true
        scope.launch {
            val result = if (categoryId == null) {
                repository.addCategory(type, name, colorIndex).map { }
            } else {
                repository.updateCategory(categoryId, name, colorIndex)
            }
            busy = false
            result.fold(
                onSuccess = { onDone() },
                onFailure = { showToast(context, userMessage(it, "分类没有保存成功，请再试一次")) }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .qingjiPaper()
            .imePadding()
    ) {
        EditorTopBar(
            title = if (categoryId == null) "新建分类" else "编辑分类",
            onBack = onDone,
            actionLabel = "保存",
            onAction = { save() },
            actionEnabled = loaded && !busy,
            actionBusy = busy
        )
        if (!loaded) {
            LoadingState()
            return@Column
        }
        if (categoryId != null && existing == null) {
            QingjiCard(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                padding = PaddingValues(4.dp)
            ) {
                EmptyState(
                    glyph = "空",
                    title = "这个分类不存在",
                    body = "它可能已经不在分类列表里了。",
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
            QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        glyph = name.trim().take(1).ifEmpty { "记" },
                        colorIndex = colorIndex,
                        size = 54.dp
                    )
                    Spacer(Modifier.padding(horizontal = 8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = name.trim().ifEmpty { "分类预览" },
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.ink,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${type.label}分类",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.subtle
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            FormField(
                value = name,
                onValueChange = { raw ->
                    if (raw.length <= 20) {
                        name = raw
                        nameError = null
                    }
                },
                label = "分类名称",
                placeholder = "给这个分类起个名字",
                error = nameError,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                onImeAction = { save() }
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${name.trim().length}/16 字以内，名称不能与同类型分类重复",
                style = MaterialTheme.typography.labelSmall,
                color = colors.faint,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(20.dp))
            SectionLabel("选择颜色")
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                (0 until CATEGORY_COLOR_COUNT).toList().chunked(5).forEach { rowIndices ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowIndices.forEach { index ->
                            val tone = categoryTone(index, colors.isDark)
                            val selected = colorIndex == index
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        colorIndex = index
                                    }
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(tone.background)
                                    .then(
                                        if (selected) {
                                            Modifier.border(2.5.dp, colors.ink, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Text(
                                        text = "✓",
                                        color = tone.foreground,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            PrimaryActionButton(
                text = if (categoryId == null) "创建分类" else "保存修改",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                busy = busy
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}
