package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.bangladesh.BanglaUtils
import com.example.data.model.SearchFilter
import com.example.ui.theme.DangerBg
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerTint
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldTint
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldDark
import com.example.ui.theme.GoldTint
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMid
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.StepBlueEnd
import com.example.ui.theme.StepBlueStart
import com.example.ui.theme.StepIndigoEnd
import com.example.ui.theme.StepIndigoStart
import com.example.ui.theme.StepNavyEnd
import com.example.ui.theme.StepNavyStart
import com.example.ui.theme.StepOceanEnd
import com.example.ui.theme.StepOceanStart
import com.example.ui.theme.StepPurpleEnd
import com.example.ui.theme.StepPurpleStart
import com.example.ui.theme.SuccessBg
import com.example.ui.theme.SuccessBorder
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceAlt
import com.example.ui.theme.TealDark
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.TealSoft
import com.example.ui.theme.TealTint
import com.example.ui.theme.TextPlaceholder
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.MainUiState

@Composable
fun FilterPanel(
    state: MainUiState,
    onSelectDivision: (String) -> Unit,
    onSelectDistrict: (String) -> Unit,
    onSelectSeat: (String) -> Unit,
    onSelectUpazila: (String) -> Unit,
    onSelectUnion: (String) -> Unit,
    onSelectGender: (String) -> Unit,
    onUpdateField: (SearchFilter.() -> SearchFilter) -> Unit,
    onToggleExtra: () -> Unit,
    onSearch: () -> Unit,
    onReset: () -> Unit,
    onRetryUnions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var activePicker by remember { mutableStateOf<String?>(null) }
    val cardBg = MaterialTheme.colorScheme.surface
    val titleColor = MaterialTheme.colorScheme.primary

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        shadowElevation = 6.dp,
    ) {
        Column {
            // Top amber-orange accent bar matching the first design
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(GoldBright, Color(0xFFFB923C), GoldBright),
                        ),
                    ),
            )

            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = titleColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.filter_panel_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = titleColor,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SuccessBg)
                            .border(1.dp, SuccessBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 11.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = when {
                                state.filter.union.isNotBlank() && state.loadedRecordsCount > 0 ->
                                    "⚡ ${BanglaUtils.toBnNum(state.loadedRecordsCount)} ভোটার"
                                state.loadedRecordsCount > 0 ->
                                    "${BanglaUtils.toBnNum(state.loadedRecordsCount)} ভোটার"
                                else -> "ধাপ ১→৪ বাছাই"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = SuccessGreen,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }

                // Remote bd_unions warning pill (never silently swallow failure!)
                if (state.unionState.errorMessage != null && !state.unionState.remoteLoaded) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(GoldTint)
                            .border(1.dp, Color(0xFFFDE68A), RoundedCornerShape(12.dp))
                            .clickable(onClick = onRetryUnions)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = GoldDark,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "রিমোট ইউনিয়ন তালিকা ব্যর্থ — স্থানীয় ডাটা চালু",
                                style = MaterialTheme.typography.labelSmall.copy(color = GoldDark),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "পুনরায় চেষ্টা করুন",
                            tint = GoldDark,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                StepPickerCard(
                    headerText = "🌍 ধাপ ১ : বিভাগ নির্বাচন",
                    headerGradient = listOf(StepNavyStart, StepNavyEnd),
                    valueText = state.filter.division.ifBlank { "বিভাগ নির্বাচন করুন (৮টি)" },
                    enabled = true,
                    onClick = { activePicker = "division" },
                    testTag = "division_picker",
                )

                StepPickerCard(
                    headerText = "🏛️ ধাপ ২ : জেলা নির্বাচন",
                    headerGradient = listOf(StepBlueStart, StepBlueEnd),
                    valueText = state.filter.district.ifBlank {
                        if (state.filter.division.isBlank()) "আগে বিভাগ নির্বাচন করুন"
                        else "জেলা নির্বাচন করুন (${BanglaUtils.toBnNum(state.districtOptions.size)}টি)"
                    },
                    enabled = state.filter.division.isNotBlank() || state.districtOptions.isNotEmpty(),
                    onClick = { activePicker = "district" },
                    testTag = "district_picker",
                )

                StepPickerCard(
                    headerText = if (state.seatOptions.isNotEmpty()) {
                        "📁 এলাকা / আসন (${BanglaUtils.toBnNum(state.seatOptions.size)}টি)"
                    } else "📁 এলাকা / আসন",
                    headerGradient = listOf(StepIndigoStart, StepIndigoEnd),
                    valueText = state.filter.seat.ifBlank {
                        when {
                            state.seatOptions.isNotEmpty() -> "সকল আসন (${BanglaUtils.toBnNum(state.seatOptions.size)}টি)"
                            state.filter.district.isBlank() -> "আগে জেলা নির্বাচন করুন"
                            else -> "উপজেলা নির্বাচন করুন (আসন ম্যাপ নেই)"
                        }
                    },
                    enabled = state.seatOptions.isNotEmpty(),
                    onClick = { activePicker = "seat" },
                    testTag = "seat_picker",
                )

                StepPickerCard(
                    headerText = "🏞️ ধাপ ৩ : উপজেলা",
                    headerGradient = listOf(StepPurpleStart, StepPurpleEnd),
                    valueText = state.filter.upazila.ifBlank {
                        if (state.upazilaOptions.isNotEmpty()) "উপজেলা নির্বাচন করুন (${BanglaUtils.toBnNum(state.upazilaOptions.size)}টি)"
                        else "আগে জেলা নির্বাচন করুন"
                    },
                    enabled = state.upazilaOptions.isNotEmpty(),
                    onClick = { activePicker = "upazila" },
                    testTag = "upazila_picker",
                )

                StepPickerCard(
                    headerText = if (state.unionOptions.isNotEmpty()) {
                        "📍 ধাপ ৪ : ইউনিয়ন (${BanglaUtils.toBnNum(state.unionOptions.size)}টি)"
                    } else "📍 ধাপ ৪ : ইউনিয়ন",
                    headerGradient = listOf(StepOceanStart, StepOceanEnd),
                    valueText = state.filter.union.ifBlank {
                        when {
                            state.filter.upazila.isBlank() -> "আগে উপজেলা নির্বাচন করুন"
                            state.unionOptions.isNotEmpty() -> "ইউনিয়ন নির্বাচন করুন (${BanglaUtils.toBnNum(state.unionOptions.size)}টি)"
                            else -> "ইউনিয়ন তালিকা লোড হচ্ছে..."
                        }
                    },
                    enabled = state.filter.upazila.isNotBlank() && state.unionOptions.isNotEmpty(),
                    onClick = { activePicker = "union" },
                    testTag = "union_picker",
                )

                Spacer(Modifier.height(4.dp))

                ClearableField(
                    label = "👤 নাম",
                    placeholder = "নাম লিখুন (বাংলা বা ইংরেজি)",
                    value = state.filter.name,
                    onValueChange = { v -> onUpdateField { copy(name = v) } },
                    onSearchAction = onSearch,
                    testTag = "name_input",
                )

                ClearableField(
                    label = "👨 পিতার নাম",
                    placeholder = "পিতার নাম",
                    value = state.filter.father,
                    onValueChange = { v -> onUpdateField { copy(father = v) } },
                    onSearchAction = onSearch,
                    testTag = "father_input",
                )

                ClearableField(
                    label = "👩 মাতার নাম",
                    placeholder = "মাতার নাম",
                    value = state.filter.mother,
                    onValueChange = { v -> onUpdateField { copy(mother = v) } },
                    onSearchAction = onSearch,
                    testTag = "mother_input",
                )

                // Extra options toggle
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .testTag("extra_options_toggle"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                    onClick = onToggleExtra,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.extraOpen) {
                                "− আরও সার্চ অপশন বন্ধ করুন"
                            } else {
                                "+ আরও সার্চ অপশন (ওয়ার্ড, এলাকা, জন্ম তারিখ, ভোটার নম্বর, লিঙ্গ)"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = if (state.extraOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = state.extraOpen) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                ClearableField(
                                    label = "ওয়ার্ড নম্বর",
                                    placeholder = "যেমন: 03 বা ৩",
                                    value = state.filter.ward,
                                    onValueChange = { v -> onUpdateField { copy(ward = v) } },
                                    onSearchAction = onSearch,
                                    testTag = "ward_input",
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "লিঙ্গ",
                                    style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                    modifier = Modifier.padding(bottom = 6.dp, start = 2.dp),
                                )
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                                    onClick = { activePicker = "gender" },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = state.filter.gender.ifBlank { "সকল" },
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = if (state.filter.gender.isBlank()) TextPlaceholder else TextPrimary,
                                                fontWeight = FontWeight.Medium,
                                            ),
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            tint = TealDark,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        ClearableField(
                            label = "এলাকা / গ্রাম",
                            placeholder = "গ্রাম বা পাড়ার নাম",
                            value = state.filter.area,
                            onValueChange = { v -> onUpdateField { copy(area = v) } },
                            onSearchAction = onSearch,
                            testTag = "area_input",
                        )
                        ClearableField(
                            label = "জন্ম তারিখ / সাল",
                            placeholder = "15/08/1990 বা 1990",
                            value = state.filter.dob,
                            onValueChange = { v -> onUpdateField { copy(dob = v) } },
                            onSearchAction = onSearch,
                            testTag = "dob_input",
                        )
                        ClearableField(
                            label = "ভোটার নম্বর",
                            placeholder = "ভোটার নম্বর লিখুন",
                            value = state.filter.voterNo,
                            onValueChange = { v -> onUpdateField { copy(voterNo = v) } },
                            onSearchAction = onSearch,
                            testTag = "voter_no_input",
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Action buttons row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("reset_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, SlateBorder),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.reset_button),
                            style = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        )
                    }

                    Button(
                        onClick = onSearch,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("search_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(
                                    Brush.horizontalGradient(listOf(StepNavyStart, StepIndigoStart)),
                                    RoundedCornerShape(14.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.search_button),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Searchable Picker Dialog
    activePicker?.let { kind ->
        val showAll = kind == "seat" || kind == "gender"
        val (title, allLabel, items, selected) = when (kind) {
            "division" -> PickerConfig("বিভাগ নির্বাচন করুন", "সব বিভাগ", state.divisions, state.filter.division)
            "district" -> PickerConfig("জেলা নির্বাচন করুন", "সকল জেলা", state.districtOptions, state.filter.district)
            "seat" -> PickerConfig("আসন নির্বাচন করুন", "সকল আসন", state.seatOptions, state.filter.seat)
            "upazila" -> PickerConfig("উপজেলা নির্বাচন করুন", "সকল উপজেলা", state.upazilaOptions, state.filter.upazila)
            "union" -> PickerConfig("ইউনিয়ন নির্বাচন করুন", "সকল ইউনিয়ন", state.unionOptions, state.filter.union)
            else -> PickerConfig("লিঙ্গ নির্বাচন করুন", "সকল", listOf("পুরুষ", "মহিলা"), state.filter.gender)
        }
        SearchablePickerDialog(
            title = title,
            allOptionLabel = allLabel,
            showAllOption = showAll,
            options = items,
            selected = selected,
            onSelect = { value ->
                activePicker = null
                when (kind) {
                    "division" -> onSelectDivision(value)
                    "district" -> onSelectDistrict(value)
                    "seat" -> onSelectSeat(value)
                    "upazila" -> onSelectUpazila(value)
                    "union" -> onSelectUnion(value)
                    "gender" -> onSelectGender(value)
                }
            },
            onDismiss = { activePicker = null },
        )
    }
}

private data class PickerConfig(
    val title: String,
    val allLabel: String,
    val options: List<String>,
    val selected: String,
)

@Composable
private fun StepPickerCard(
    headerText: String,
    headerGradient: List<Color>,
    valueText: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 1.dp,
        onClick = onClick,
        enabled = enabled,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(headerGradient))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = headerText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ClearableField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    onSearchAction: () -> Unit,
    testTag: String,
) {
    Column(modifier = Modifier.padding(bottom = 10.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            ),
            modifier = Modifier.padding(start = 2.dp, bottom = 5.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.4.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge.copy(color = TextPlaceholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .testTag(testTag),
                )
            }
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(DangerTint)
                            .border(1.dp, DangerBorder, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "মুছুন",
                            tint = DangerRed,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchablePickerDialog(
    title: String,
    allOptionLabel: String,
    showAllOption: Boolean = true,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        if (query.isBlank()) options
        else options.filter { it.contains(query.trim(), ignoreCase = true) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.primary),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = DangerRed)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                if (options.size > 6) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text("খুঁজুন...", style = MaterialTheme.typography.bodyMedium.copy(color = TextPlaceholder))
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                ) {
                    if (showAllOption) {
                        item {
                            PickerRow(
                                label = allOptionLabel,
                                selected = selected.isBlank(),
                                onClick = { onSelect("") },
                            )
                        }
                    }
                    items(filtered) { option ->
                        PickerRow(
                            label = option,
                            selected = option == selected,
                            onClick = { onSelect(option) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            ),
        )
        if (selected) {
            Text(
                text = "✓",
                style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.primary),
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
}
