package com.example.qingji.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.qingji.ui.theme.colors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSelect: (LocalDate) -> Unit
) {
    val today = LocalDate.now()
    val todayUtc = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= todayUtc
            override fun isSelectableYear(year: Int): Boolean = year <= today.year
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { millis ->
                    onSelect(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                }
                onDismiss()
            }) {
                Text("选择", color = colors.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = colors.subtle)
            }
        },
        colors = DatePickerDefaults.colors(containerColor = colors.surface)
    ) {
        DatePicker(
            state = pickerState,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = colors.surface,
                titleContentColor = colors.ink,
                headlineContentColor = colors.ink,
                weekdayContentColor = colors.subtle,
                subheadContentColor = colors.subtle,
                navigationContentColor = colors.ink,
                yearContentColor = colors.ink,
                currentYearContentColor = colors.primary,
                selectedYearContainerColor = colors.primary,
                selectedYearContentColor = colors.onPrimary,
                dayContentColor = colors.ink,
                selectedDayContainerColor = colors.primary,
                selectedDayContentColor = colors.onPrimary,
                todayContentColor = colors.primary,
                todayDateBorderColor = colors.primary
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTimePickerDialog(
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialMinuteOfDay / 60,
        initialMinute = initialMinuteOfDay % 60,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择时间", style = MaterialTheme.typography.titleMedium, color = colors.ink) },
        text = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = colors.surfaceAlt,
                        clockDialSelectedContentColor = colors.ink,
                        clockDialUnselectedContentColor = colors.ink,
                        selectorColor = colors.primary,
                        containerColor = colors.surface,
                        timeSelectorSelectedContainerColor = colors.primarySoft,
                        timeSelectorSelectedContentColor = colors.ink,
                        timeSelectorUnselectedContainerColor = colors.surfaceAlt,
                        timeSelectorUnselectedContentColor = colors.ink
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSelect(state.hour * 60 + state.minute)
                onDismiss()
            }) {
                Text("确定", color = colors.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = colors.subtle)
            }
        },
        containerColor = colors.surface
    )
}
