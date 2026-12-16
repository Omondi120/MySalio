package app.mysalio.android.ui

import androidx.compose.foundation.layout.height
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.L
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// The pickers work in UTC milliseconds at midnight; the app works in "yyyy-mm-dd"
private fun toMillis(ds: String) = LocalDate.parse(ds).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun toDate(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()

@OptIn(ExperimentalMaterial3Api::class)
private class UpTo(private val max: String) : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long) = toDate(utcTimeMillis) <= max
    override fun isSelectableYear(year: Int) = year <= max.take(4).toInt()
}

/** The phone's calendar for one day, up to [max] (purchases can't be dated after today). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPickerDialog(initial: String, max: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = toMillis(initial), selectableDates = UpTo(max))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { state.selectedDateMillis?.let { onPick(toDate(it)) }; onDismiss() }, enabled = state.selectedDateMillis != null) { Text(L("OK", "Sawa")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L("Cancel", "Ghairi")) } },
    ) { DatePicker(state) }
}

/** The phone's calendar for a from–to range, up to [max]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RangePickerDialog(initial: Pair<String, String>, max: String, onPick: (Pair<String, String>) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = toMillis(initial.first),
        initialSelectedEndDateMillis = toMillis(initial.second),
        selectableDates = UpTo(max),
    )
    val a = state.selectedStartDateMillis
    val b = state.selectedEndDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { if (a != null) onPick(toDate(a) to toDate(b ?: a)); onDismiss() }, enabled = a != null) { Text(L("OK", "Sawa")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L("Cancel", "Ghairi")) } },
    ) { DateRangePicker(state, Modifier.height(480.dp)) }
}
