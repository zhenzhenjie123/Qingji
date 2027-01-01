package com.example.qingji.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qingji.data.FieldResult
import com.example.qingji.data.QingjiRepository
import com.example.qingji.data.formatWeight
import com.example.qingji.data.parseHeightCm
import com.example.qingji.data.parseWeightGrams
import com.example.qingji.ui.EditorTopBar
import com.example.qingji.ui.FormField
import com.example.qingji.ui.LoadingState
import com.example.qingji.ui.PrimaryActionButton
import com.example.qingji.ui.QingjiCard
import com.example.qingji.ui.showToast
import com.example.qingji.ui.theme.colors
import com.example.qingji.ui.theme.qingjiPaper
import com.example.qingji.ui.userMessage
import kotlinx.coroutines.launch

@Composable
fun ProfileEditorScreen(
    repository: QingjiRepository,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var targetText by rememberSaveable { mutableStateOf("") }
    var heightText by rememberSaveable { mutableStateOf("") }
    var targetError by rememberSaveable { mutableStateOf<String?>(null) }
    var heightError by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val profile = repository.loadProfile()
        targetText = profile.targetWeightGrams?.let { formatWeight(it) } ?: ""
        heightText = profile.heightCm?.toString() ?: ""
        loaded = true
    }

    fun save() {
        if (busy) return
        var targetGrams: Long? = null
        var heightCm: Int? = null
        targetError = null
        heightError = null
        if (targetText.isNotBlank()) {
            when (val parsed = parseWeightGrams(targetText, "目标体重")) {
                is FieldResult.Valid -> targetGrams = parsed.value
                is FieldResult.Invalid -> targetError = parsed.message
            }
        }
        if (heightText.isNotBlank()) {
            when (val parsed = parseHeightCm(heightText)) {
                is FieldResult.Valid -> heightCm = parsed.value
                is FieldResult.Invalid -> heightError = parsed.message
            }
        }
        if (targetError != null || heightError != null) return
        busy = true
        scope.launch {
            val result = repository.updateProfile(targetWeightGrams = targetGrams, heightCm = heightCm)
            busy = false
            result.fold(
                onSuccess = { onDone() },
                onFailure = { showToast(context, userMessage(it, "资料没有保存成功，请再试一次")) }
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
            title = "身体资料",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            QingjiCard(
                modifier = Modifier.fillMaxWidth(),
                color = colors.copperSoft,
                borderColor = colors.copper.copy(alpha = 0.25f),
                padding = PaddingValues(18.dp)
            ) {
                Text("目标不是压力，是方向。", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                Spacer(Modifier.height(5.dp))
                Text(
                    "填写身高后，体重页会用最近一次体重计算 BMI。目标体重和身高都可以留空。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.subtle,
                    lineHeight = 20.sp
                )
            }
            Spacer(Modifier.height(20.dp))
            FormField(
                value = targetText,
                onValueChange = { raw ->
                    if (raw.length <= 8) {
                        targetText = raw
                        targetError = null
                    }
                },
                label = "目标体重（可选）",
                placeholder = "例如 60",
                error = targetError,
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next,
                suffix = {
                    Text("kg", style = MaterialTheme.typography.titleMedium, color = colors.subtle)
                }
            )
            Spacer(Modifier.height(16.dp))
            FormField(
                value = heightText,
                onValueChange = { raw ->
                    if (raw.length <= 4) {
                        heightText = raw
                        heightError = null
                    }
                },
                label = "身高（可选）",
                placeholder = "例如 170",
                error = heightError,
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
                suffix = {
                    Text("cm", style = MaterialTheme.typography.titleMedium, color = colors.subtle)
                }
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "BMI 只是一个日常参考值，不替代专业的健康建议。",
                style = MaterialTheme.typography.labelSmall,
                color = colors.faint,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(22.dp))
            PrimaryActionButton(
                text = "保存资料",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                busy = busy
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}
