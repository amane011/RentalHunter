package com.rentalhunter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun App(viewModel: ListingViewModel) {
    val listings by viewModel.listings.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val selectedListing by viewModel.selectedListing.collectAsState()
    val sourceNames by viewModel.sourceNames.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    MaterialTheme(colorScheme = DarkColorScheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // ── Left: Filter Sidebar ──
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                ) {
                    FilterSidebar(
                        filter = filter,
                        sourceNames = sourceNames,
                        stats = stats,
                        isLoading = isLoading,
                        onFilterChange = { transform -> viewModel.updateFilter(transform) },
                        onRefresh = { viewModel.refresh() },
                    )
                }

                // Divider
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(Outline)
                )

                // ── Center: Listing Feed ──
                ListingFeed(
                    listings = listings,
                    selectedListing = selectedListing,
                    isLoading = isLoading,
                    onSelect = { viewModel.selectListing(it) },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onDismiss = { viewModel.dismissListing(it) },
                    modifier = Modifier.weight(1f),
                )

                // ── Right: Detail Panel ──
                if (selectedListing != null) {
                    // Divider
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                    ) {
                        ListingDetailPanel(
                            listing = selectedListing!!,
                            onToggleFavorite = { viewModel.toggleFavorite(selectedListing!!) },
                            onDismiss = { viewModel.dismissListing(selectedListing!!) },
                            onUpdateNotes = { notes -> viewModel.updateNotes(selectedListing!!, notes) },
                            onClose = { viewModel.selectListing(null) },
                        )
                    }
                }
            }
        }
    }
}
