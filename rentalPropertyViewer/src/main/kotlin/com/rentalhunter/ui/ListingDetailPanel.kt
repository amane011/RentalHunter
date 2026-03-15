package com.rentalhunter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rentalhunter.model.Listing
import java.awt.Desktop
import java.net.URI

@Composable
fun ListingDetailPanel(
    listing: Listing,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
    onUpdateNotes: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(380.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ── Header ──
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                listing.formattedPrice,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                letterSpacing = (-0.5).sp,
                color = Green,
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, "Close", tint = TextSecond)
            }
        }

        // ── Title ──
        Text(
            listing.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            lineHeight = 22.sp,
        )

        // ── Image gallery ──
        if (listing.imageUrls.isNotEmpty()) {
            ImageGallery(listing.imageUrls)
        }

        // ── Location ──
        if (listing.location.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    listing.location,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ── Open on Facebook button ──
        if (listing.listingUrl.isNotBlank()) {
            Button(
                onClick = {
                    try {
                        Desktop.getDesktop().browse(URI(listing.listingUrl))
                    } catch (_: Exception) {}
                },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Green,
                    contentColor = Black,
                ),
            ) {
                Icon(Icons.Outlined.OpenInBrowser, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open on Facebook", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }

        // ── Action buttons ──
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = onToggleFavorite,
                modifier = Modifier.weight(1f).height(40.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                border = androidx.compose.foundation.BorderStroke(1.dp, Outline),
            ) {
                Icon(
                    if (listing.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    null,
                    modifier = Modifier.size(15.dp),
                    tint = if (listing.isFavorite) Color(0xFFEF4444) else TextSecond,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    if (listing.isFavorite) "Saved" else "Save",
                    fontSize = 13.sp,
                    color = TextSecond,
                )
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(40.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecond),
                border = androidx.compose.foundation.BorderStroke(1.dp, Outline),
            ) {
                Icon(Icons.Default.Close, null, modifier = Modifier.size(15.dp), tint = TextSecond)
                Spacer(Modifier.width(5.dp))
                Text("Dismiss", fontSize = 13.sp, color = TextSecond)
            }
        }

        HorizontalDivider(color = Outline)

        // ── Validation ──
        Text(
            "POSTER VALIDATION",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = TextMuted,
            fontWeight = FontWeight.SemiBold,
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = Card),
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Outline),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ValidationBadge(listing.validationLevel)
                    Spacer(Modifier.weight(1f))
                    listing.validationScore?.let {
                        Text(
                            "Score: $it/100",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (listing.isValidated) {
                    ValidationRow("Profile photo", listing.posterHasPhoto)
                    ValidationRow(
                        "Account age",
                        listing.posterJoinYear?.let { it <= 2022 },
                        detail = listing.posterJoinYear?.let { "Joined $it" },
                    )
                    ValidationRow("Friends visible", listing.posterFriendsVisible)
                } else {
                    Text(
                        "Profile not yet validated",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Poster profile link
                if (listing.posterProfileUrl.isNotBlank()) {
                    TextButton(
                        onClick = {
                            try {
                                Desktop.getDesktop().browse(URI(listing.posterProfileUrl))
                            } catch (_: Exception) {}
                        },
                    ) {
                        Text("View ${listing.posterName.ifBlank { "poster" }}'s profile")
                    }
                }
            }
        }

        HorizontalDivider(color = Outline)

        // ── Description ──
        Text(
            "DESCRIPTION",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = TextMuted,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            listing.description.ifBlank { "No description available." },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecond,
            lineHeight = 22.sp,
            fontSize = 13.sp,
        )

        HorizontalDivider(color = Outline)

        // ── Source ──
        Text(
            "SOURCE",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = TextMuted,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "${listing.sourceLabel} · Scraped ${listing.scrapedAt.take(16).replace("T", " ")}",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            fontSize = 12.sp,
        )

        HorizontalDivider(color = Outline)

        // ── Notes ──
        Text(
            "NOTES",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = TextMuted,
            fontWeight = FontWeight.SemiBold,
        )
        var notesText by remember(listing.id) { mutableStateOf(listing.notes ?: "") }
        OutlinedTextField(
            value = notesText,
            onValueChange = { notesText = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
            placeholder = { Text("Add personal notes about this listing...") },
        )
        if (notesText != (listing.notes ?: "")) {
            TextButton(
                onClick = { onUpdateNotes(notesText) },
            ) {
                Text("Save notes")
            }
        }
    }
}

@Composable
private fun ImageGallery(imageUrls: List<String>) {
    var currentIndex by remember { mutableStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(8.dp)),
    ) {
        AsyncImage(
            url = imageUrls[currentIndex],
            contentDescription = "Listing photo ${currentIndex + 1} of ${imageUrls.size}",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )

        if (imageUrls.size > 1) {
            // Left arrow
            IconButton(
                onClick = { currentIndex = (currentIndex - 1 + imageUrls.size) % imageUrls.size },
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Icon(
                    Icons.Default.ChevronLeft,
                    contentDescription = "Previous image",
                    tint = Color.White,
                )
            }

            // Right arrow
            IconButton(
                onClick = { currentIndex = (currentIndex + 1) % imageUrls.size },
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = "Next image",
                    tint = Color.White,
                )
            }

            // Counter
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    "${currentIndex + 1} / ${imageUrls.size}",
                    color = Color.White,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun ValidationRow(
    label: String,
    passed: Boolean?,
    detail: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            when (passed) {
                true -> Icons.Default.CheckCircle
                false -> Icons.Default.Cancel
                null -> Icons.Default.HelpOutline
            },
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = when (passed) {
                true -> TrustedGreen
                false -> SuspiciousRed
                null -> UnknownGray
            },
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall)
        if (detail != null) {
            Spacer(Modifier.weight(1f))
            Text(
                detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
