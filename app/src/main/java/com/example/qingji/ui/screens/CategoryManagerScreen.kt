package com.example.qingji.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.qingji.data.Category
import com.example.qingji.data.EntryType
import com.example.qingji.data.QingjiRepository
import com.example.qingji.ui.EditorTopBar
import com.example.qingji.ui.EmptyState
import com.example.qingji.ui.IconBadge
import com.example.qingji.ui.LoadFailedState
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.Resource
import com.example.qingji.ui.SecondaryActionButton
import com.example.qingji.ui.SegmentedToggle
import com.example.qingji.ui.loadResource
import com.example.qingji.ui.showToast
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.userMessage
import kotlinx.coroutines.launch

@Composable
fun CategoryManagerScreen(
    repository: QingjiRepository,
    onAddCategory: (EntryType) -> Unit,
    onEditCategory: (Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var typeText by rememberSaveable { mutableStateOf(EntryType.EXPENSE.name) }
    var busyId by remember { mutableStateOf<Long?>(null) }
    val loaded = loadResource(repository) { repository.loadCategories() }
    val type = runCatching { EntryType.valueOf(typeText) }.getOrDefault(EntryType.EXPENSE)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .qingjiPaper()
            .navigationBarsPadding()
    ) {
        EditorTopBar(title = "分类管理", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Text(
                "停用后的分类不会出现在新记录里，但历史账目仍会完整保留。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.subtle,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(14.dp))
            SegmentedToggle(
                options = listOf(EntryType.EXPENSE, EntryType.INCOME),
                selected = type,
                label = { it.label },
                onSelect = { typeText = it.name },
                modifier = Modifier.fillMaxWidth(),
                selectedColor = if (type == EntryType.EXPENSE) colors.expense else colors.income,
                selectedContentColor = if (type == EntryType.EXPENSE && !colors.isDark) Color.White else colors.onPrimary
            )
            Spacer(Modifier.height(16.dp))
            when (val state = loaded.state) {
                is Resource.Loading -> LoadingState()
                is Resource.Failed -> LoadFailedState(state.message, loaded.retry)
                is Resource.Ready -> {
                    val items = state.value
                        .filter { it.type == type }
                        .sortedWith(compareBy<Category> { it.archived }.thenBy { it.sortOrder }.thenBy { it.id })
                    if (items.isEmpty()) {
                        QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(4.dp)) {
                            EmptyState(
                                glyph = "类",
                                title = "还没有${type.label}分类",
                                body = "添加一个常用分类，记账时就能快速选择。"
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items.forEach { category ->
                                QingjiCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(CircleShape)
                                                .clickable { onEditCategory(category.id) }
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconBadge(
                                                glyph = category.glyph,
                                                colorIndex = category.colorIndex,
                                                size = 38.dp,
                                                selected = category.archived
                                            )
                                            Spacer(Modifier.padding(horizontal = 5.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = category.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = if (category.archived) colors.subtle else colors.ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = if (category.archived) "已停用 · 点击编辑名称或颜色" else "点击编辑名称或颜色",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.faint
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = !category.archived,
                                            enabled = busyId == null,
                                            onCheckedChange = { active ->
                                                if (busyId != null) return@Switch
                                                busyId = category.id
                                                scope.launch {
                                                    val result = repository.setCategoryArchived(category.id, !active)
                                                    busyId = null
                                                    result.onFailure {
                                                        showToast(
                                                            context,
                                                            userMessage(it, if (active) "启用没有成功，请再试一次" else "停用没有成功，请再试一次")
                                                        )
                                                    }
                                                }
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = colors.onPrimary,
                                                checkedTrackColor = colors.primary,
                                                uncheckedThumbColor = colors.subtle,
                                                uncheckedTrackColor = colors.surfaceAlt,
                                                uncheckedBorderColor = colors.hairline
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    SecondaryActionButton(
                        text = "添加${type.label}分类",
                        onClick = { onAddCategory(type) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
