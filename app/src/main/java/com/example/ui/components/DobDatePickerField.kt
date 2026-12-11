package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Automatic Material 3 Calendar Date Picker for Date of Birth — no manual typing required.
 * Formats selected date cleanly as DD-MM-YYYY.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DobDatePickerField(
    value: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Date of Birth (Optional)",
    supportingText: String? = "Tap to select birth date for birthday wishes",
    testTagName: String = "dob_date_picker_field",
    enabled: Boolean = true
) {
    var showDialog by remember { mutableStateOf(false) }

    val initialMillis = remember(value) {
        parseDobToUtcMillis(value) ?: defaultStudentDobMillis()
    }

    if (showDialog) {
        val todayEndUtc = remember { System.currentTimeMillis() }
        val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            yearRange = 1950..currentYear,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= todayEndUtc
                }

                override fun isSelectableYear(year: Int): Boolean {
                    return year in 1950..currentYear
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis
                        if (picked != null) {
                            onDateSelected(formatUtcMillisToDob(picked))
                        }
                        showDialog = false
                    },
                    modifier = Modifier.testTag("${testTagName}_confirm")
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                showModeToggle = false
            )
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = { /* Read-only: chosen via DatePicker */ },
            readOnly = true,
            enabled = false,
            label = { Text(label) },
            placeholder = { Text("Tap to pick Date of Birth") },
            supportingText = if (supportingText != null) {
                { Text(supportingText) }
            } else null,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = "Select Date of Birth",
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                Row {
                    if (value.isNotBlank() && enabled) {
                        IconButton(onClick = { onDateSelected("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear Date of Birth"
                            )
                        }
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledLeadingIconColor = MaterialTheme.colorScheme.primary,
                disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledSupportingTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTagName)
                .clickable(enabled = enabled) { showDialog = true },
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )
    }
}

private fun defaultStudentDobMillis(): Long {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.set(2002, Calendar.JANUARY, 1, 12, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun parseDobToUtcMillis(dob: String): Long? {
    val cleaned = dob.trim().replace('/', '-')
    val parts = cleaned.split('-')
    if (parts.size != 3) return null
    val nums = parts.mapNotNull { it.toIntOrNull() }
    if (nums.size != 3) return null
    val (day, month, year) = if (parts[0].length == 4) {
        Triple(nums[2], nums[1], nums[0])
    } else {
        Triple(nums[0], nums[1], nums[2])
    }
    if (day !in 1..31 || month !in 1..12 || year !in 1950..2035) return null
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.set(year, month - 1, day, 12, 0, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun formatUtcMillisToDob(utcMillis: Long): String {
    val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(utcMillis))
}
