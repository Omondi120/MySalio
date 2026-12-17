package app.mysalio.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/*
 * TalkBack helpers, so screens say what things are: headings to jump between, rows read as one, toggles with their
 * label, bars with their value, and changing numbers announced.
 */

/** A section or screen title: TalkBack can jump from heading to heading. */
fun Modifier.asHeading(): Modifier = semantics { heading() }

/** Read the children as one item (label and value together). */
fun Modifier.readTogether(): Modifier = semantics(mergeDescendants = true) {}

/** Replace what TalkBack reads with [text] (e.g. "KES 1,200" in place of two separate pieces). */
fun Modifier.says(text: String): Modifier = clearAndSetSemantics { contentDescription = text }

/** Gives a control its name, keeping what it does (a Checkbox or Switch with no text of its own). */
fun Modifier.named(text: String): Modifier = semantics { contentDescription = text }

/** Not read at all: decoration whose meaning is already in the text next to it (emoji, "›", charts with a legend). */
fun Modifier.silent(): Modifier = clearAndSetSemantics {}

/** Announced when it changes, without moving focus. */
fun Modifier.announced(): Modifier = semantics { liveRegion = LiveRegionMode.Polite }

/** A bar: TalkBack reads how full it is ([frac] 0–1, more than 1 when over). */
fun Modifier.progress(frac: Float, state: String? = null): Modifier = semantics {
    progressBarRangeInfo = ProgressBarRangeInfo(frac.coerceIn(0f, 1f), 0f..1f)
    if (state != null) stateDescription = state
}

/** A whole row that switches something on or off; put the Switch/Checkbox inside with onCheckedChange = null. */
fun Modifier.toggleRow(value: Boolean, switch: Boolean = true, onChange: (Boolean) -> Unit): Modifier =
    toggleable(value = value, role = if (switch) Role.Switch else Role.Checkbox, onValueChange = onChange)

/** One choice of several (a radio button, a tab, a swatch). */
fun Modifier.choice(selected: Boolean, enabled: Boolean = true, tab: Boolean = false, onClick: () -> Unit): Modifier =
    selectable(selected = selected, enabled = enabled, role = if (tab) Role.Tab else Role.RadioButton, onClick = onClick)

/** A tappable row or card: announced as a button, with what a double tap does. */
fun Modifier.tap(label: String? = null, onClick: () -> Unit): Modifier = clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
