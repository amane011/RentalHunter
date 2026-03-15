package com.rentalhunter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rentalhunter.model.FilterState
import com.rentalhunter.model.SortOption

@Composable
fun FilterSidebar(
    filter: FilterState,
    sourceNames: List<String>,
    stats: Map<String, Any>,
    isLoading: Boolean,
    onFilterChange: (FilterState.() -> FilterState) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(210.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // ── Brand header ──
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Text(
                    "RENTAL",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    letterSpacing = 1.sp,
                    color = TextPrimary,
                    lineHeight = 20.sp,
                )
                Text(
                    "HUNTER",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    letterSpacing = 1.sp,
                    color = Green,
                    lineHeight = 22.sp,
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onRefresh,
                enabled = !isLoading,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    Icons.Default.Refresh,
                    "Refresh",
                    tint = if (isLoading) TextMuted else TextSecond,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // ── Stats row ──
        val total = stats["total"] ?: 0
        val newToday = stats["newToday"] ?: 0
        val favorites = stats["favorites"] ?: 0
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatPill(value = total.toString(), label = "total")
            StatPill(value = newToday.toString(), label = "new")
            StatPill(value = favorites.toString(), label = "saved")
        }

        HorizontalDivider(color = Outline)

        // ── Search ──
        OutlinedTextField(
            value = filter.searchQuery,
            onValueChange = { q -> onFilterChange { copy(searchQuery = q) } },
            placeholder = { Text("Search listings…", color = TextMuted, fontSize = 13.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Green,
                unfocusedBorderColor = Outline,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = Green,
                focusedContainerColor = Card,
                unfocusedContainerColor = Card,
            ),
            textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
        )

        // ── Sort ──
        SidebarLabel("SORT BY")
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SortOption.entries.forEach { option ->
                val selected = filter.sort == option
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) Green.copy(alpha = 0.1f) else Black)
                        .clickable { onFilterChange { copy(sort = option) } }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(50))
                            .border(
                                1.5.dp,
                                if (selected) Green else Outline,
                                RoundedCornerShape(50),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Green),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        option.label,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.sp,
                        color = if (selected) TextPrimary else TextSecond,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                    )
                }
            }
        }

        HorizontalDivider(color = Outline)

        // ── Price Range ──
        SidebarLabel("PRICE RANGE")
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = filter.minPrice?.toString() ?: "",
                onValueChange = { v -> onFilterChange { copy(minPrice = v.toIntOrNull()) } },
                placeholder = { Text("Min", color = TextMuted, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Green,
                    unfocusedBorderColor = Outline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = Green,
                    focusedContainerColor = Card,
                    unfocusedContainerColor = Card,
                ),
                textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
            )
            OutlinedTextField(
                value = filter.maxPrice?.toString() ?: "",
                onValueChange = { v -> onFilterChange { copy(maxPrice = v.toIntOrNull()) } },
                placeholder = { Text("Max", color = TextMuted, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Green,
                    unfocusedBorderColor = Outline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = Green,
                    focusedContainerColor = Card,
                    unfocusedContainerColor = Card,
                ),
                textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
            )
        }

        HorizontalDivider(color = Outline)

        // ── Source Filter ──
        SidebarLabel("SOURCE")
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            SourceChip(
                label = "All",
                selected = filter.sourceType == null,
                onClick = { onFilterChange { copy(sourceType = null, sourceName = null) } },
            )
            SourceChip(
                label = "Marketplace",
                selected = filter.sourceType == "marketplace",
                onClick = { onFilterChange { copy(sourceType = "marketplace", sourceName = null) } },
            )
            sourceNames.filter { it != "Marketplace" }.forEach { name ->
                SourceChip(
                    label = name,
                    selected = filter.sourceName == name,
                    onClick = { onFilterChange { copy(sourceType = "group", sourceName = name) } },
                )
            }
        }

        HorizontalDivider(color = Outline)

        // ── Trust Score ──
        SidebarLabel("TRUST SCORE")
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(null to "Any", 70 to "Trusted (70+)", 40 to "Caution+ (40+)").forEach { (score, label) ->
                val selected = filter.minValidation == score
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) Green.copy(alpha = 0.1f) else Black)
                        .clickable { onFilterChange { copy(minValidation = score) } }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(50))
                            .border(1.5.dp, if (selected) Green else Outline, RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Green),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 12.sp,
                        color = if (selected) TextPrimary else TextSecond,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                    )
                }
            }
        }

        HorizontalDivider(color = Outline)

        // ── Toggles ──
        ToggleRow(
            checked = filter.showFavoritesOnly,
            label = "Favorites only",
            onChange = { onFilterChange { copy(showFavoritesOnly = it) } },
        )
        ToggleRow(
            checked = filter.hideDismissed,
            label = "Hide dismissed",
            onChange = { onFilterChange { copy(hideDismissed = it) } },
        )

        // ── Reset ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, Outline, RoundedCornerShape(8.dp))
                .clickable { onFilterChange { FilterState() } }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Reset Filters",
                style = MaterialTheme.typography.labelMedium,
                fontSize = 12.sp,
                color = TextSecond,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp,
            )
        }
    }
}

@Composable
private fun SidebarLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        letterSpacing = 1.2.sp,
        color = TextMuted,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun StatPill(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = TextPrimary,
            letterSpacing = (-0.3).sp,
        )
        Text(
            label,
            fontSize = 10.sp,
            color = TextMuted,
            letterSpacing = 0.3.sp,
        )
    }
}

@Composable
private fun SourceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Green.copy(alpha = 0.12f) else Card)
            .border(1.dp, if (selected) Green.copy(alpha = 0.4f) else Outline, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(
            label,
            fontSize = 12.sp,
            color = if (selected) Green else TextSecond,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
private fun ToggleRow(checked: Boolean, label: String, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            fontSize = 12.sp,
            color = if (checked) TextPrimary else TextSecond,
            fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
        )
        // Compact toggle pill
        Box(
            modifier = Modifier
                .width(32.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (checked) Green else Outline),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .padding(2.dp)
                    .size(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (checked) Black else TextMuted),
            )
        }
    }
}
