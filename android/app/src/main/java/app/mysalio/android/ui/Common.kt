package app.mysalio.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mysalio.android.data.L

@Composable
fun SectionCard(modifier: Modifier = Modifier, pad: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        // A soft lift, as in the one-file app; flat in dark mode
        elevation = CardDefaults.cardElevation(defaultElevation = if (P.dark) 0.dp else 1.dp),
    ) {
        if (pad) Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        else Column(content = content)
    }
}

/** The one-file app's empty-state sprout: a small drawn plant on a soft circle. */
@Composable
fun Sprout(modifier: Modifier = Modifier) {
    val leaf = P.ok
    val soil = P.okSoft
    val stem = P.okInk
    androidx.compose.foundation.Canvas(modifier.size(72.dp)) {
        val w = size.width
        drawCircle(soil, radius = w * 0.46f)
        val base = androidx.compose.ui.geometry.Offset(w * 0.5f, w * 0.74f)
        drawLine(stem, base, androidx.compose.ui.geometry.Offset(w * 0.5f, w * 0.40f), strokeWidth = w * 0.045f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        val l = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.5f, w * 0.50f); quadraticTo(w * 0.22f, w * 0.48f, w * 0.24f, w * 0.30f); quadraticTo(w * 0.44f, w * 0.30f, w * 0.5f, w * 0.50f); close()
        }
        val r = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.5f, w * 0.42f); quadraticTo(w * 0.80f, w * 0.40f, w * 0.78f, w * 0.20f); quadraticTo(w * 0.56f, w * 0.20f, w * 0.5f, w * 0.42f); close()
        }
        drawPath(l, leaf); drawPath(r, leaf)
        drawLine(stem.copy(alpha = 0.5f), androidx.compose.ui.geometry.Offset(w * 0.3f, w * 0.75f), androidx.compose.ui.geometry.Offset(w * 0.7f, w * 0.75f), strokeWidth = w * 0.04f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

@Composable
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun AmountRow(label: String, value: String, strong: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = if (strong) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** A field for shillings: digits only. */
@Composable
fun KesField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(12)) },
        label = { Text(label) },
        prefix = { Text("KES ") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Asks before something that can't be undone. */
@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L("Cancel", "Ghairi")) } },
    )
}

/** A simple form dialog: [content] holds the fields; Save is enabled while [canSave]. */
@Composable
fun FormDialog(title: String, canSave: Boolean, onSave: () -> Unit, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content) },
        confirmButton = { TextButton(onClick = { onSave(); onDismiss() }, enabled = canSave) { Text(L("Save", "Hifadhi")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L("Cancel", "Ghairi")) } },
    )
}

/** Remembers a text field's value, starting from [initial]. */
@Composable
fun rememberText(initial: String = "") = remember { mutableStateOf(initial) }

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}
