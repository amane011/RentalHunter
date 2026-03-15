package com.rentalhunter.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rentalhunter.model.Listing

@Composable
fun ListingFeed(
    listings: List<Listing>,
    selectedListing: Listing?,
    isLoading: Boolean,
    onSelect: (Listing) -> Unit,
    onToggleFavorite: (Listing) -> Unit,
    onDismiss: (Listing) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (isLoading && listings.isEmpty()) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Green,
            )
        } else if (listings.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "No listings found",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecond,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Try adjusting your filters or run the scraper",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 230.dp),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(listings, key = { it.id }) { listing ->
                    ListingCard(
                        listing = listing,
                        isSelected = selectedListing?.id == listing.id,
                        onSelect = { onSelect(listing) },
                        onToggleFavorite = { onToggleFavorite(listing) },
                        onDismiss = { onDismiss(listing) },
                    )
                }
            }
        }

        if (isLoading && listings.isNotEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                color = Green,
                trackColor = Outline,
            )
        }
    }
}
