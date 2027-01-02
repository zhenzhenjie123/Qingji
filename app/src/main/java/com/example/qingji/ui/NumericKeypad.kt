package com.example.qingji.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qingji.ui.theme.colors

/**
 * A read-only, tappable number display used with [QingjiKeypad].
 * It is intentionally not a text field, so tapping it never wakes the system IME.
 */
@Composable
fun NumericInputDisplay(
    label: String,
    value: String,
    placeholder: String,
    activeLabel: String,
    hint: String?,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    suffix: String? = null,
    error: String? = null,
    previewText: String? = null,
    active: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val borderColor = when {
        error != null -> colors.expense
        active -> colors.primary
        else -> colors.outline
    }
    val empty = value.isEmpty()
    val scrollState = rememberScrollState()
    LaunchedEffect(value, scrollState.maxValue) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    Column(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(if (active) 7.dp else 0.dp, shape, clip = false)
                .clip(shape)
                .background(colors.surface)
                .border(if (active) 1.5.dp else 1.dp, borderColor, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        error != null -> colors.expense
                        active -> colors.primary
                        else -> colors.subtle
                    }
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (active) activeLabel else "点按输入",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) colors.copper else colors.faint
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (prefix != null) {
                    Text(
                        text = prefix,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (active) colors.copper else colors.subtle
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 36.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(modifier = Modifier.horizontalScroll(scrollState)) {
                        Text(
                            text = if (empty) placeholder else value,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (empty) colors.faint else colors.ink,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                if (suffix != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = suffix,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.subtle
                    )
                }
            }
        }
        val support = error ?: previewText ?: hint
        if (support != null) {
            Text(
                text = support,
                style = if (previewText != null && error == null) {
                    MaterialTheme.typography.labelMedium
                } else {
                    MaterialTheme.typography.labelSmall
                },
                color = when {
                    error != null -> colors.expense
                    previewText != null -> colors.copper
                    else -> colors.faint
                },
                modifier = Modifier.padding(start = 5.dp, top = 6.dp, end = 5.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * In-app numeric keyboard in the Terracotta Journal style.
 * When [allowArithmetic] is true it offers + − × ÷ and an equals key; otherwise only digits and
 * one decimal point are available.
 */
@Composable
fun QingjiKeypad(
    value: String,
    allowArithmetic: Boolean,
    onToken: (String) -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit,
    onEquals: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val canClear = value.isNotEmpty()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(14.dp, shape, clip = false)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.hairline, shape)
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (allowArithmetic) colors.primary else colors.income)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (allowArithmetic) "手帐键盘" else "数字键盘",
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (allowArithmetic) "支持加减乘除，多笔一起算" else "直接输入体重数字",
                style = MaterialTheme.typography.labelSmall,
                color = colors.faint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            KeypadTextAction("清空", enabled = canClear, onClick = onClear)
            if (allowArithmetic) {
                KeypadTextAction("退格", enabled = canClear, onClick = onBackspace)
            }
        }
        Spacer(Modifier.height(3.dp))

        val rows = if (allowArithmetic) {
            listOf(
                listOf(
                    KeySpec("7"), KeySpec("8"), KeySpec("9"),
                    KeySpec("÷", token = "/", kind = KeyKind.OPERATOR, description = "除")
                ),
                listOf(
                    KeySpec("4"), KeySpec("5"), KeySpec("6"),
                    KeySpec("×", token = "*", kind = KeyKind.OPERATOR, description = "乘")
                ),
                listOf(
                    KeySpec("1"), KeySpec("2"), KeySpec("3"),
                    KeySpec("−", token = "-", kind = KeyKind.OPERATOR, description = "减")
                ),
                listOf(
                    KeySpec("0"), KeySpec(".", description = "小数点"),
                    KeySpec("+", kind = KeyKind.OPERATOR, description = "加"),
                    KeySpec("=", kind = KeyKind.EQUALS, action = KeyAction.EQUALS, description = "等于")
                )
            )
        } else {
            listOf(
                listOf(KeySpec("7"), KeySpec("8"), KeySpec("9")),
                listOf(KeySpec("4"), KeySpec("5"), KeySpec("6")),
                listOf(KeySpec("1"), KeySpec("2"), KeySpec("3")),
                listOf(
                    KeySpec(".", description = "小数点"), KeySpec("0"),
                    KeySpec("退格", kind = KeyKind.ACTION, action = KeyAction.BACKSPACE)
                )
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            rows.forEach { keys ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    keys.forEach { key ->
                        QingjiKey(
                            key = key,
                            allowArithmetic = allowArithmetic,
                            onClick = {
                                when (key.action) {
                                    KeyAction.BACKSPACE -> onBackspace()
                                    KeyAction.EQUALS -> onEquals()
                                    KeyAction.TOKEN -> onToken(key.token ?: key.label)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadTextAction(label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        colors = ButtonDefaults.textButtonColors(
            contentColor = colors.primary,
            disabledContentColor = colors.faint.copy(alpha = 0.55f)
        )
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

private enum class KeyKind { DIGIT, OPERATOR, EQUALS, ACTION }

private enum class KeyAction { TOKEN, EQUALS, BACKSPACE }

private data class KeySpec(
    val label: String,
    val token: String? = null,
    val kind: KeyKind = KeyKind.DIGIT,
    val action: KeyAction = KeyAction.TOKEN,
    val description: String? = null
)

@Composable
private fun QingjiKey(
    key: KeySpec,
    allowArithmetic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container: Color
    val content: Color
    val border: Color?
    when (key.kind) {
        KeyKind.OPERATOR -> {
            container = colors.primarySoft
            content = colors.primary
            border = colors.primary.copy(alpha = 0.22f)
        }
        KeyKind.EQUALS -> {
            container = colors.primary
            content = colors.onPrimary
            border = null
        }
        KeyKind.ACTION -> {
            container = colors.primarySoft
            content = colors.primary
            border = colors.primary.copy(alpha = 0.18f)
        }
        KeyKind.DIGIT -> {
            container = if (allowArithmetic) colors.surfaceAlt else colors.copperSoft
            content = colors.ink
            border = colors.hairline
        }
    }
    val semanticsModifier = if (key.description != null) {
        Modifier.semantics { contentDescription = key.description }
    } else {
        Modifier
    }
    Button(
        onClick = onClick,
        modifier = modifier
            .height(52.dp)
            .then(semanticsModifier),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = container,
            disabledContentColor = content
        ),
        contentPadding = PaddingValues(0.dp),
        border = border?.let { BorderStroke(1.dp, it) },
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
            disabledElevation = 0.dp
        )
    ) {
        Text(
            text = key.label,
            style = if (key.kind == KeyKind.ACTION) {
                MaterialTheme.typography.labelMedium
            } else {
                MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        )
    }
}
