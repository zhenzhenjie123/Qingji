package com.example.qingji.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qingji.data.DecodedBackup
import com.example.qingji.data.Profile
import com.example.qingji.data.QingjiRepository
import com.example.qingji.data.formatWeight
import com.example.qingji.data.readBackupFromUri
import com.example.qingji.data.writeBackupToUri
import com.example.qingji.ui.DeleteConfirmDialog
import com.example.qingji.ui.LoadFailedState
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.PrimaryActionButton
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.Resource
import com.example.qingji.ui.ScreenTitle
import com.example.qingji.ui.SecondaryActionButton
import com.example.qingji.ui.SectionLabel
import com.example.qingji.ui.loadResource
import com.example.qingji.ui.showToast
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.userMessage
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private data class SettingsOverview(
    val profile: Profile,
    val weightCount: Int,
    val entryCountThisMonth: Int,
    val activeCategoryCount: Int
)

@Composable
fun SettingsScreen(
    repository: QingjiRepository,
    onOpenProfile: () -> Unit,
    onOpenCategories: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaded = loadResource(repository) {
        val month = YearMonth.now()
        val home = repository.loadHome(month)
        val weights = repository.loadWeightData()
        val categories = repository.loadCategories()
        SettingsOverview(
            profile = home.profile,
            weightCount = weights.weights.size,
            entryCountThisMonth = home.entries.size,
            activeCategoryCount = categories.count { !it.archived }
        )
    }
    var exportBusy by remember { mutableStateOf(false) }
    var restoreBusy by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<DecodedBackup?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                exportBusy = true
                val jsonResult = repository.exportBackup()
                val json = jsonResult.getOrNull()
                if (json == null) {
                    showToast(context, userMessage(jsonResult.exceptionOrNull(), "备份没有导出成功，请再试一次"))
                } else {
                    writeBackupToUri(context, uri, json).fold(
                        onSuccess = { showToast(context, "备份已导出，妥善保管这份文件") },
                        onFailure = {
                            showToast(context, userMessage(it, "备份没有写入成功，请换一个位置再试"))
                        }
                    )
                }
                exportBusy = false
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                restoreBusy = true
                val readResult = readBackupFromUri(context, uri)
                val text = readResult.getOrNull()
                if (text == null) {
                    showToast(context, userMessage(readResult.exceptionOrNull(), "备份文件无法读取，请再试一次"))
                    restoreBusy = false
                    return@launch
                }
                val prepared = repository.prepareRestore(text)
                val decoded = prepared.getOrNull()
                if (decoded == null) {
                    showToast(context, userMessage(prepared.exceptionOrNull(), "这份备份无法恢复"))
                } else {
                    pendingRestore = decoded
                    showRestoreConfirm = true
                }
                restoreBusy = false
            }
        }
    }

    fun performRestore(backup: DecodedBackup) {
        scope.launch {
            restoreBusy = true
            val result = repository.restoreBackup(backup)
            restoreBusy = false
            pendingRestore = null
            result.fold(
                onSuccess = { showToast(context, "已从备份恢复，所有数据已更新") },
                onFailure = { showToast(context, userMessage(it, "恢复没有完成，原有数据未被替换，请再试一次")) }
            )
        }
    }

    if (showRestoreConfirm) {
        val decoded = pendingRestore
        if (decoded != null) {
            DeleteConfirmDialog(
                title = "从备份恢复？",
                message = "备份包含 ${decoded.data.weights.size} 条体重记录、${decoded.data.entries.size} 条收支记录和 ${decoded.data.categories.size} 个分类。" +
                    "恢复后会用这些内容替换当前设备上的全部个人资料、分类、体重和账目，且无法撤销。",
                confirmLabel = "覆盖并恢复",
                onConfirm = {
                    showRestoreConfirm = false
                    performRestore(decoded)
                },
                onDismiss = {
                    showRestoreConfirm = false
                    pendingRestore = null
                }
            )
        } else {
            showRestoreConfirm = false
        }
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
            ScreenTitle(title = "设置", subtitle = "把数据和习惯，都照看妥当")
            Spacer(Modifier.height(18.dp))
            when (val state = loaded.state) {
                is Resource.Loading -> LoadingState()
                is Resource.Failed -> LoadFailedState(state.message, loaded.retry)
                is Resource.Ready -> SettingsContent(
                    overview = state.value,
                    onOpenProfile = onOpenProfile,
                    onOpenCategories = onOpenCategories,
                    exportBusy = exportBusy,
                    restoreBusy = restoreBusy,
                    onExport = {
                        if (!exportBusy && !restoreBusy) {
                            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
                            exportLauncher.launch("qingji-backup-$stamp.json")
                        }
                    },
                    onImport = {
                        if (!exportBusy && !restoreBusy) {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
                        }
                    }
                )
            }
            Spacer(Modifier.height(36.dp))
        }
    }
}

@Composable
private fun SettingsContent(
    overview: SettingsOverview,
    onOpenProfile: () -> Unit,
    onOpenCategories: () -> Unit,
    exportBusy: Boolean,
    restoreBusy: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    val profileHint = buildList {
        overview.profile.targetWeightGrams?.let { add("目标 ${formatWeight(it)} kg") }
        overview.profile.heightCm?.let { add("身高 $it cm") }
    }.joinToString(" · ").ifEmpty { "还没有填写目标体重和身高" }

    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)) {
        QingjiCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenProfile,
            padding = PaddingValues(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.primary)
                        .width(52.dp)
                        .height(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("我", style = MaterialTheme.typography.titleLarge, color = colors.onPrimary)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("我的轻记", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = profileHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.subtle,
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "编辑资料",
                    tint = colors.faint
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                SettingStat(count = overview.weightCount.toString(), label = "体重记录", modifier = Modifier.weight(1f))
                SettingStat(count = overview.entryCountThisMonth.toString(), label = "本月收支", modifier = Modifier.weight(1f))
                SettingStat(count = overview.activeCategoryCount.toString(), label = "可用分类", modifier = Modifier.weight(1f))
            }
        }

        SectionLabel("记录设置", modifier = Modifier.padding(start = 4.dp))
        QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            SettingRow(title = "身体资料", subtitle = "目标体重和身高", onClick = onOpenProfile)
            SettingDivider()
            SettingRow(title = "分类管理", subtitle = "自定义支出和收入分类", onClick = onOpenCategories)
        }

        SectionLabel("数据备份", modifier = Modifier.padding(start = 4.dp))
        QingjiCard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
            Text("你的数据，由你保管", style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "所有记录只保存在这台设备上，不会上传到网络。建议定期导出一份 JSON 备份，换机或重装后可在这里完整恢复。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.subtle,
                lineHeight = 21.sp
            )
            Spacer(Modifier.height(16.dp))
            PrimaryActionButton(
                text = "导出备份文件",
                onClick = onExport,
                modifier = Modifier.fillMaxWidth(),
                enabled = !exportBusy && !restoreBusy,
                busy = exportBusy
            )
            Spacer(Modifier.height(10.dp))
            SecondaryActionButton(
                text = if (restoreBusy) "正在读取备份…" else "从备份恢复",
                onClick = onImport,
                modifier = Modifier.fillMaxWidth(),
                enabled = !exportBusy && !restoreBusy
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "恢复会覆盖当前设备上的全部记录，请在确认前仔细核对文件。",
                style = MaterialTheme.typography.labelSmall,
                color = colors.faint,
                lineHeight = 17.sp
            )
        }

        QingjiCard(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surfaceAlt,
            borderColor = colors.surfaceAlt,
            padding = PaddingValues(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.primarySoft)
                        .width(42.dp)
                        .height(42.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("记", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("轻记 · 版本 1.0.0", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "记录身体，也记录生活。不联网，无广告，不需登录。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.subtle
                    )
                }
            }
        }
        Text(
            text = "每一笔，都算数。",
            style = MaterialTheme.typography.labelSmall,
            color = colors.faint,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun SettingStat(count: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(count, style = MaterialTheme.typography.titleLarge, color = colors.ink)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.subtle)
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.ink)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.subtle)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.faint
        )
    }
}

@Composable
private fun SettingDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colors.hairline)
    )
}
