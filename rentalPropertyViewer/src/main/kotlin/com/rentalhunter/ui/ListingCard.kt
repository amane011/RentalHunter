package com.rentalhunter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rentalhunter.model.Listing
import com.rentalhunter.model.ValidationLevel

@Composable
fun ListingCard(
    listing: Listing,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(10.dp)
    val containerColor = if (isSelected) SurfaceVar else Card

    Box(
        modifier = modifier
            .clip(cardShape)
            .background(containerColor)
            .then(
                if (isSelected)
                    Modifier.border(1.dp, Green.copy(alpha = 0.5f), cardShape)
                else
                    Modifier.border(1.dp, Outline, cardShape)
            )
            .clickable { onSelect() },
    ) {
        Column {
            // ── Thumbnail ──
            if (listing.imageUrls.isNotEmpty()) {
                AsyncImage(
                    url = listing.imageUrls.first(),
                    contentDescription = "Listing photo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)),
                    contentScale = ContentScale.Crop,
                )
            }

            Column(modifier = Modifier.padding(14.dp)) {
                // ── Top row: Price + action buttons ──
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        listing.formattedPrice,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = Green,
                        letterSpacing = (-0.3).sp,
                    )
                    Spacer(Modifier.width(8.dp))
                    ValidationBadge(listing.validationLevel)
                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            if (listing.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (listing.isFavorite) Color(0xFFEF4444) else TextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Dismiss",
                            tint = TextMuted,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                Spacer(Modifier.height(5.dp))

                // ── Title ──
                Text(
                    listing.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = TextPrimary,
                    lineHeight = 20.sp,
                )

                if (listing.location.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        listing.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecond,
                        fontSize = 12.sp,
                    )
                }

                Spacer(Modifier.height(10.dp))

                // ── Bottom row: Source chip + Poster ──
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Outline)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(
                            listing.sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = TextSecond,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    if (listing.posterName.isNotBlank()) {
                        Text(
                            listing.posterName,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 120.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ValidationBadge(level: ValidationLevel) {
    val (color, text) = when (level) {
        ValidationLevel.TRUSTED   -> TrustedGreen    to "Trusted"
        ValidationLevel.CAUTION   -> CautionAmber    to "Caution"
        ValidationLevel.SUSPICIOUS -> SuspiciousRed  to "Risk"
        ValidationLevel.UNKNOWN   -> UnknownGray     to "Unverified"
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            letterSpacing = 0.2.sp,
        )
    }
}
