package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** An option used by the app's web-aligned searchable selects. */
data class WebOption(
    val value: String,
    val label: String,
    val supportingText: String? = null,
)

private val WebControlShape = RoundedCornerShape(12.dp)
private val WebMenuShape = RoundedCornerShape(16.dp)

/**
 * A compact button-like select matching the web FilterSelect/Select control:
 * rounded 12dp trigger, chevron, floating rounded menu, optional search, check mark,
 * and an accent-tinted selected row. Search is enabled automatically for long lists.
 */
@Composable
fun WebDropdownField(
    value: String,
    options: List<WebOption>,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    searchable: Boolean = options.size > 10,
    minMenuWidth: Dp = 220.dp,
    testTag: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember(expanded) { mutableStateOf("") }
    val selected = remember(options, value) { options.firstOrNull { it.value == value } }
    val filtered = remember(options, query) {
        val q = query.trim()
        if (q.isEmpty()) options else options.filter { option ->
            option.label.contains(q, ignoreCase = true) ||
                option.supportingText.orEmpty().contains(q, ignoreCase = true)
        }
    }
    val shape = WebControlShape
    // FilterSelect uses an accent-tinted trigger for a non-default selection.
    val activeSelection = value.isNotBlank() && value != "all"

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Box {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    .clickable(enabled = enabled) { expanded = true },
                shape = shape,
                color = if (activeSelection) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
                contentColor = if (activeSelection) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(
                    1.dp,
                    when {
                        expanded -> MaterialTheme.colorScheme.primary
                        activeSelection -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                ),
                shadowElevation = 1.dp,
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = selected?.label ?: placeholder,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selected == null) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        else if (activeSelection) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Close options" else "Show options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .widthIn(min = minMenuWidth, max = 360.dp)
                    .heightIn(max = 340.dp),
                shape = WebMenuShape,
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 15.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)),
            ) {
                Column(
                    modifier = Modifier
                        .padding(6.dp)
                        .heightIn(max = 328.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (searchable) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            placeholder = { Text("Search options…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = WebControlShape,
                            textStyle = MaterialTheme.typography.bodySmall,
                            colors = webTextFieldColors(),
                        )
                    }
                    if (filtered.isEmpty()) {
                        Text(
                            text = "No matches",
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 13.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = if (searchable) 265.dp else 310.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            filtered.forEach { option ->
                                val isSelected = option.value == value
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                                            else MaterialTheme.colorScheme.surface,
                                        )
                                        .clickable {
                                            onValueChange(option.value)
                                            expanded = false
                                        }
                                        .padding(horizontal = 11.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            option.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        )
                                        option.supportingText?.takeIf { it.isNotBlank() }?.let {
                                            Text(
                                                it,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Segmented pill strip matching the web dashboard's preset/action controls. */
@Composable
fun WebSegmentedControl(
    options: List<WebOption>,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String? = null,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { option ->
                val selected = option.value == value
                Surface(
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onValueChange(option.value) }
                        .then(if (testTagPrefix != null) Modifier.testTag("${testTagPrefix}_${option.value.lowercase()}") else Modifier),
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(
                        option.label,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Editable text + suggestion menu for the web ComboInput pattern. Strict mode is used
 * for configured names; free-text mode (for example Received From) keeps arbitrary input.
 */
@Composable
fun WebComboInput(
    value: String,
    onValueChange: (String) -> Unit,
    options: List<String>,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    strict: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    var showAll by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val uniqueOptions = remember(options) {
        val seen = linkedSetOf<String>()
        options.mapNotNull { it.trim().takeIf(String::isNotEmpty) }.filter { seen.add(it.lowercase()) }
    }
    val filtered = remember(uniqueOptions, value, showAll) {
        if (showAll || value.isBlank()) uniqueOptions
        else uniqueOptions.filter { it.contains(value.trim(), ignoreCase = true) }
    }
    val isNew = value.isNotBlank() && uniqueOptions.none { it.equals(value.trim(), ignoreCase = true) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        label?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        }
        Box {
            OutlinedTextField(
                value = value,
                onValueChange = {
                    onValueChange(it)
                    showAll = false
                    expanded = true
                },
                isError = strict && isNew,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged {
                        if (it.isFocused) {
                            showAll = true
                            expanded = true
                        }
                    }
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                placeholder = { Text(placeholder) },
                trailingIcon = {
                    IconButton(onClick = {
                        showAll = true
                        expanded = !expanded
                    }) {
                        Icon(Icons.Rounded.ExpandMore, contentDescription = "Show suggestions", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                singleLine = true,
                enabled = enabled,
                shape = WebControlShape,
                textStyle = MaterialTheme.typography.bodyMedium,
                colors = webTextFieldColors(isError = strict && isNew),
                keyboardOptions = KeyboardOptions.Default,
            )
            DropdownMenu(
                expanded = expanded && enabled && (filtered.isNotEmpty() || isNew),
                onDismissRequest = { expanded = false },
                modifier = Modifier.widthIn(min = 220.dp, max = 360.dp).heightIn(max = 300.dp),
                shape = WebMenuShape,
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 15.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)),
            ) {
                Column(
                    modifier = Modifier.padding(6.dp).heightIn(max = 288.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (strict && isNew && filtered.isEmpty()) {
                        Text("No match in the configured list", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (!strict && isNew) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { expanded = false; focusManager.clearFocus() }
                                .padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Use “${value.trim()}”",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    filtered.forEach { item ->
                        val selected = item.equals(value.trim(), ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f) else MaterialTheme.colorScheme.surface)
                                .clickable {
                                    onValueChange(item)
                                    showAll = true
                                    expanded = false
                                    focusManager.clearFocus()
                                }
                                .padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(item, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                        }
                    }
                    if (filtered.isEmpty() && !(strict && isNew)) {
                        Text("No suggestions", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}



/**
 * ID-backed version of the web ComboInput. The user searches by the visible label while
 * the callback receives the configured option value (usually a database ID). Typing never
 * accidentally commits an unrecognised label; only choosing an actual option changes value.
 */
@Composable
fun WebComboSelect(
    value: String,
    options: List<WebOption>,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val selected = remember(options, value) { options.firstOrNull { it.value == value } }
    var expanded by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var query by remember(value, options) { mutableStateOf(selected?.label.orEmpty()) }
    var showAll by remember(value, options) { mutableStateOf(true) }
    val focusManager = LocalFocusManager.current
    val filtered = remember(options, query, showAll) {
        if (showAll || query.isBlank()) options
        else options.filter { option ->
            option.label.contains(query.trim(), ignoreCase = true) ||
                option.supportingText.orEmpty().contains(query.trim(), ignoreCase = true)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        label?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        }
        Box {
            OutlinedTextField(
                value = if (editing) query else selected?.label.orEmpty(),
                onValueChange = {
                    query = it
                    showAll = false
                    editing = true
                    expanded = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focus ->
                        if (focus.isFocused && enabled && !editing) {
                            editing = true
                            query = selected?.label.orEmpty()
                            showAll = true
                            expanded = true
                        }
                    }
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                placeholder = { Text(placeholder) },
                trailingIcon = {
                    IconButton(enabled = enabled, onClick = {
                        if (!editing) {
                            editing = true
                            query = selected?.label.orEmpty()
                            showAll = true
                        }
                        expanded = !expanded
                    }) {
                        Icon(Icons.Rounded.ExpandMore, contentDescription = "Show suggestions", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                singleLine = true,
                enabled = enabled,
                shape = WebControlShape,
                textStyle = MaterialTheme.typography.bodyMedium,
                colors = webTextFieldColors(),
                keyboardOptions = KeyboardOptions.Default,
            )
            DropdownMenu(
                expanded = expanded && enabled,
                onDismissRequest = {
                    expanded = false
                    editing = false
                    query = selected?.label.orEmpty()
                    showAll = true
                    focusManager.clearFocus()
                },
                modifier = Modifier.widthIn(min = 220.dp, max = 360.dp).heightIn(max = 300.dp),
                shape = WebMenuShape,
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 15.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)),
            ) {
                Column(
                    modifier = Modifier.padding(6.dp).heightIn(max = 288.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (filtered.isEmpty()) {
                        Text("No matches", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    filtered.forEach { option ->
                        val isSelected = option.value == value
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f) else MaterialTheme.colorScheme.surface)
                                .clickable {
                                    onValueChange(option.value)
                                    expanded = false
                                    editing = false
                                    query = option.label
                                    showAll = true
                                    focusManager.clearFocus()
                                }
                                .padding(horizontal = 11.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(option.label, style = MaterialTheme.typography.bodySmall, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                option.supportingText?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (isSelected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Web's selected/unselected choice tiles, used only for fixed workflow choices. */
@Composable
fun WebChoiceGrid(
    options: List<WebOption>,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 2,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(columns.coerceAtLeast(1)).forEach { rowOptions ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowOptions.forEach { option ->
                    val selected = option.value == value
                    Surface(
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp).clickable { onValueChange(option.value) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(option.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                option.supportingText?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                repeat((columns - rowOptions.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}



@Composable
private fun WebMonthGrid(
    monthNames: List<String>,
    selectedIndex: Int,
    todayIndex: Int?,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        monthNames.chunked(3).forEachIndexed { rowIndex, monthRow ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                monthRow.forEachIndexed { columnIndex, monthName ->
                    val index = rowIndex * 3 + columnIndex
                    val selected = index == selectedIndex
                    val isCurrent = index == todayIndex
                    Surface(
                        modifier = Modifier.weight(1f).height(36.dp).clickable { onSelect(index) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(
                            if (selected) 1.dp else 0.75.dp,
                            when {
                                selected -> MaterialTheme.colorScheme.primary
                                isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            },
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(monthName, style = MaterialTheme.typography.bodySmall, fontWeight = if (selected || isCurrent) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
                repeat((3 - monthRow.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Compact anchored calendar picker matching the web DatePicker; stores YYYY-MM-DD in Dhaka business-date terms. */
@Composable
fun WebDatePickerField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Date",
    placeholder: String = "Select date",
    enabled: Boolean = true,
    clearable: Boolean = true,
    testTag: String? = null,
) {
    var open by remember { mutableStateOf(false) }
    var view by remember(open) { mutableStateOf("days") }
    val today = remember { LocalDate.now(ZoneId.of("Asia/Dhaka")) }
    val selectedDate = remember(value) { runCatching { LocalDate.parse(value) }.getOrNull() }
    var shownMonth by remember(value, open) { mutableStateOf((selectedDate ?: today).withDayOfMonth(1)) }
    val displayValue = remember(value) {
        runCatching { LocalDate.parse(value).format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)) }.getOrDefault(value)
    }
    val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val weekdays = listOf("Sa", "Su", "Mo", "Tu", "We", "Th", "Fr")
    val firstOffset = (shownMonth.dayOfWeek.value + 1) % 7
    val dayCount = shownMonth.lengthOfMonth()
    val cells = buildList<LocalDate?> {
        repeat(firstOffset) { add(null) }
        for (day in 1..dayCount) add(shownMonth.withDayOfMonth(day))
        while (size < 42) add(null)
    }

    Box(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    .clickable(enabled = enabled) { open = true },
                shape = WebControlShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 1.dp,
            ) {
                Row(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                    Text(displayValue.ifBlank { placeholder }, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                    Icon(Icons.Rounded.ExpandMore, contentDescription = "Choose date", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.widthIn(min = 280.dp, max = 340.dp).heightIn(max = 440.dp),
            shape = WebMenuShape,
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 18.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (view == "days") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { shownMonth = shownMonth.minusMonths(1) }) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month") }
                        TextButton(onClick = { view = "months" }, modifier = Modifier.weight(1f)) {
                            Text(
                                shownMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = { shownMonth = shownMonth.plusMonths(1) }) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                        weekdays.forEach { day ->
                            Text(day, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    cells.chunked(7).forEach { week ->
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                            week.forEach { date ->
                                if (date == null) {
                                    Spacer(Modifier.weight(1f).height(36.dp))
                                } else {
                                    val selected = selectedDate == date
                                    val isToday = today == date
                                    Box(
                                        modifier = Modifier.weight(1f).height(36.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                            .then(if (isToday && !selected) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f), RoundedCornerShape(9.dp)) else Modifier)
                                            .clickable {
                                                onValueChange(date.toString())
                                                open = false
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            date.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (selected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { shownMonth = shownMonth.minusYears(1) }) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous year") }
                        TextButton(onClick = { view = "days" }, modifier = Modifier.weight(1f)) {
                            Text(shownMonth.year.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = { shownMonth = shownMonth.plusYears(1) }) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Next year") }
                    }
                    WebMonthGrid(
                        monthNames = monthNames,
                        selectedIndex = shownMonth.monthValue - 1,
                        todayIndex = (today.monthValue - 1).takeIf { shownMonth.year == today.year },
                        onSelect = { monthIndex ->
                            shownMonth = shownMonth.withMonth(monthIndex + 1)
                            view = "days"
                        },
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { onValueChange(today.toString()); open = false }) { Text("Today") }
                    if (clearable && value.isNotBlank()) {
                        TextButton(onClick = { onValueChange(""); open = false }) { Text("Clear") }
                    } else {
                        TextButton(onClick = { open = false }) { Text("Cancel") }
                    }
                }
            }
        }
    }
}

/** Anchored month/year picker matching the web MonthPicker; returns YYYY-MM. */
@Composable
fun WebMonthPickerField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Month",
    placeholder: String = "Select month",
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val today = remember { LocalDate.now(ZoneId.of("Asia/Dhaka")) }
    val initialYear = value.take(4).toIntOrNull() ?: today.year
    var year by remember(value) { mutableStateOf(initialYear) }
    var open by remember { mutableStateOf(false) }
    val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val display = remember(value) {
        val parts = value.split('-')
        val month = parts.getOrNull(1)?.toIntOrNull()?.minus(1)
        val y = parts.firstOrNull()?.toIntOrNull()
        if (y != null && month != null && month in 0..11) "${monthNames[month]} $y" else ""
    }
    Box(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    .clickable(enabled = enabled) { year = value.take(4).toIntOrNull() ?: today.year; open = true },
                shape = WebControlShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 1.dp,
            ) {
                Row(Modifier.padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                    Text(display.ifBlank { placeholder }, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (display.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                    Icon(Icons.Rounded.ExpandMore, contentDescription = "Choose month", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.widthIn(min = 280.dp, max = 340.dp),
            shape = WebMenuShape,
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 18.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { year-- }) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous year") }
                    Text(year.toString(), modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { year++ }) { Icon(Icons.Rounded.ChevronRight, contentDescription = "Next year") }
                }
                val selectedMonth = value.split('-').getOrNull(1)?.toIntOrNull()?.minus(1)
                WebMonthGrid(
                    monthNames = monthNames,
                    selectedIndex = selectedMonth?.takeIf { value.startsWith("$year-") } ?: -1,
                    todayIndex = (today.monthValue - 1).takeIf { year == today.year },
                    onSelect = { monthIndex ->
                        onValueChange("${year}-${(monthIndex + 1).toString().padStart(2, '0')}")
                        open = false
                    },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = {
                        onValueChange("${today.year}-${today.monthValue.toString().padStart(2, '0')}")
                        open = false
                    }) { Text("This month") }
                    TextButton(onClick = { open = false }) { Text("Cancel") }
                }
            }
        }
    }
}

@Composable
fun webTextFieldColors(isError: Boolean = false) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    focusedBorderColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
    errorBorderColor = MaterialTheme.colorScheme.error,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
    cursorColor = MaterialTheme.colorScheme.primary,
)
