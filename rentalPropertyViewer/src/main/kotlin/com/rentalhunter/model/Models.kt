package com.rentalhunter.model

data class Listing(
    val id: Int,
    val fbListingId: String,
    val title: String,
    val price: Int?,
    val location: String,
    val description: String,
    val imageUrls: List<String>,
    val listingUrl: String,
    val sourceType: String,      // "marketplace" or "group"
    val sourceName: String,
    val postedAt: String,
    val scrapedAt: String,
    val posterName: String,
    val posterProfileUrl: String,
    val posterHasPhoto: Boolean?,
    val posterJoinYear: Int?,
    val posterFriendsVisible: Boolean?,
    val validationScore: Int?,
    val isValidated: Boolean,
    val isFavorite: Boolean,
    val isDismissed: Boolean,
    val notes: String?,
) {
    val formattedPrice: String
        get() = price?.let { "$${"%,d".format(it)}/mo" } ?: "Contact for price"

    val validationLevel: ValidationLevel
        get() = when {
            validationScore == null || !isValidated -> ValidationLevel.UNKNOWN
            validationScore >= 70 -> ValidationLevel.TRUSTED
            validationScore >= 40 -> ValidationLevel.CAUTION
            else -> ValidationLevel.SUSPICIOUS
        }

    val sourceLabel: String
        get() = when (sourceType) {
            "marketplace" -> "Marketplace"
            "group" -> sourceName
            else -> sourceName
        }
}

enum class ValidationLevel(val label: String) {
    TRUSTED("Trusted"),
    CAUTION("Caution"),
    SUSPICIOUS("Suspicious"),
    UNKNOWN("Not Verified"),
}

data class ScrapeRun(
    val id: Int,
    val startedAt: String,
    val finishedAt: String?,
    val listingsFound: Int,
    val newListings: Int,
    val status: String,
)

enum class SortOption(val label: String, val sqlColumn: String, val descending: Boolean = true) {
    NEWEST("Newest First", "scraped_at", true),
    OLDEST("Oldest First", "scraped_at", false),
    PRICE_LOW("Price: Low → High", "price", false),
    PRICE_HIGH("Price: High → Low", "price", true),
    VALIDATION("Trust Score", "validation_score", true),
}

data class FilterState(
    val minPrice: Int? = null,
    val maxPrice: Int? = null,
    val sourceType: String? = null,       // null = all, "marketplace", "group"
    val sourceName: String? = null,
    val minValidation: Int? = null,
    val searchQuery: String = "",
    val showFavoritesOnly: Boolean = false,
    val hideDismissed: Boolean = true,
    val sort: SortOption = SortOption.NEWEST,
)
