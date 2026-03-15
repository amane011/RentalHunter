package com.rentalhunter.db

import com.rentalhunter.model.*
import org.json.JSONArray
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet

class ListingDatabase(private val dbPath: String) {

    // Single shared connection — SQLite handles concurrent reads fine with WAL.
    // All writes/reads go through this one connection to avoid SQLITE_BUSY.
    private val conn: Connection = DriverManager
        .getConnection("jdbc:sqlite:$dbPath")
        .also { c ->
            c.createStatement().execute("PRAGMA journal_mode=WAL")
            c.createStatement().execute("PRAGMA busy_timeout=5000")
        }

    @Synchronized
    private fun <T> withConn(block: (Connection) -> T): T = block(conn)

    fun getListings(filter: FilterState): List<Listing> {
        val conditions = mutableListOf<String>()
        val params = mutableListOf<Any>()

        if (filter.hideDismissed) {
            conditions += "is_dismissed = 0"
        }
        if (filter.showFavoritesOnly) {
            conditions += "is_favorite = 1"
        }
        filter.minPrice?.let {
            conditions += "price >= ?"
            params += it
        }
        filter.maxPrice?.let {
            conditions += "price <= ?"
            params += it
        }
        filter.sourceType?.let {
            conditions += "source_type = ?"
            params += it
        }
        filter.sourceName?.let {
            conditions += "source_name = ?"
            params += it
        }
        filter.minValidation?.let {
            conditions += "validation_score >= ?"
            params += it
        }
        if (filter.searchQuery.isNotBlank()) {
            conditions += "(title LIKE ? OR description LIKE ? OR location LIKE ?)"
            val q = "%${filter.searchQuery}%"
            params += q; params += q; params += q
        }

        val where = if (conditions.isNotEmpty()) "WHERE ${conditions.joinToString(" AND ")}" else ""

        // Handle NULL prices in sorting — push them to the end
        val orderBy = when (filter.sort) {
            SortOption.PRICE_LOW -> "ORDER BY price IS NULL, price ASC"
            SortOption.PRICE_HIGH -> "ORDER BY price IS NULL, price DESC"
            else -> {
                val dir = if (filter.sort.descending) "DESC" else "ASC"
                "ORDER BY ${filter.sort.sqlColumn} $dir"
            }
        }

        val sql = "SELECT * FROM listings $where $orderBy LIMIT 500"

        return withConn { conn ->
            conn.prepareStatement(sql).use { stmt ->
                params.forEachIndexed { i, param ->
                    when (param) {
                        is Int -> stmt.setInt(i + 1, param)
                        is String -> stmt.setString(i + 1, param)
                    }
                }
                stmt.executeQuery().use { rs ->
                    val listings = mutableListOf<Listing>()
                    while (rs.next()) {
                        listings += rs.toListing()
                    }
                    listings
                }
            }
        }
    }

    fun toggleFavorite(listingId: Int, isFavorite: Boolean) {
        withConn { conn ->
            conn.prepareStatement("UPDATE listings SET is_favorite = ? WHERE id = ?").use { stmt ->
                stmt.setInt(1, if (isFavorite) 1 else 0)
                stmt.setInt(2, listingId)
                stmt.executeUpdate()
            }
        }
    }

    fun dismissListing(listingId: Int) {
        withConn { conn ->
            conn.prepareStatement("UPDATE listings SET is_dismissed = 1 WHERE id = ?").use { stmt ->
                stmt.setInt(1, listingId)
                stmt.executeUpdate()
            }
        }
    }

    fun undismissListing(listingId: Int) {
        withConn { conn ->
            conn.prepareStatement("UPDATE listings SET is_dismissed = 0 WHERE id = ?").use { stmt ->
                stmt.setInt(1, listingId)
                stmt.executeUpdate()
            }
        }
    }

    fun updateNotes(listingId: Int, notes: String) {
        withConn { conn ->
            conn.prepareStatement("UPDATE listings SET notes = ? WHERE id = ?").use { stmt ->
                stmt.setString(1, notes)
                stmt.setInt(2, listingId)
                stmt.executeUpdate()
            }
        }
    }

    fun getSourceNames(): List<String> {
        return withConn { conn ->
            conn.createStatement().use { stmt ->
                stmt.executeQuery("SELECT DISTINCT source_name FROM listings ORDER BY source_name").use { rs ->
                    val names = mutableListOf<String>()
                    while (rs.next()) {
                        names += rs.getString("source_name")
                    }
                    names
                }
            }
        }
    }

    fun getStats(): Map<String, Any> {
        return withConn { conn ->
            conn.createStatement().use { stmt ->
                val total = stmt.executeQuery("SELECT COUNT(*) as c FROM listings")
                    .use { if (it.next()) it.getInt("c") else 0 }

                val newToday = stmt.executeQuery(
                    "SELECT COUNT(*) as c FROM listings WHERE date(scraped_at) = date('now')"
                ).use { if (it.next()) it.getInt("c") else 0 }

                val favorites = stmt.executeQuery(
                    "SELECT COUNT(*) as c FROM listings WHERE is_favorite = 1"
                ).use { if (it.next()) it.getInt("c") else 0 }

                val lastRun = stmt.executeQuery(
                    "SELECT * FROM scrape_runs ORDER BY started_at DESC LIMIT 1"
                ).use {
                    if (it.next()) {
                        ScrapeRun(
                            id = it.getInt("id"),
                            startedAt = it.getString("started_at") ?: "",
                            finishedAt = it.getString("finished_at"),
                            listingsFound = it.getInt("listings_found"),
                            newListings = it.getInt("new_listings"),
                            status = it.getString("status") ?: "",
                        )
                    } else null
                }

                mapOf(
                    "total" to total,
                    "newToday" to newToday,
                    "favorites" to favorites,
                    "lastRun" to (lastRun as Any? ?: "Never"),
                )
            }
        }
    }

    private fun ResultSet.toListing(): Listing {
        val imageUrlsJson = getString("image_urls") ?: "[]"
        val imageUrls = try {
            val arr = JSONArray(imageUrlsJson)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }

        return Listing(
            id = getInt("id"),
            fbListingId = getString("fb_listing_id") ?: "",
            title = getString("title") ?: "",
            price = getObject("price")?.let { (it as? Number)?.toInt() },
            location = getString("location") ?: "",
            description = getString("description") ?: "",
            imageUrls = imageUrls,
            listingUrl = getString("listing_url") ?: "",
            sourceType = getString("source_type") ?: "",
            sourceName = getString("source_name") ?: "",
            postedAt = getString("posted_at") ?: "",
            scrapedAt = getString("scraped_at") ?: "",
            posterName = getString("poster_name") ?: "",
            posterProfileUrl = getString("poster_profile_url") ?: "",
            posterHasPhoto = getObject("poster_has_photo")?.let { it as? Boolean ?: ((it as? Number)?.toInt() == 1) },
            posterJoinYear = getObject("poster_join_year")?.let { (it as? Number)?.toInt() },
            posterFriendsVisible = getObject("poster_friends_visible")?.let { it as? Boolean ?: ((it as? Number)?.toInt() == 1) },
            validationScore = getObject("validation_score")?.let { (it as? Number)?.toInt() },
            isValidated = (getObject("is_validated")?.let { (it as? Number)?.toInt() } ?: 0) == 1,
            isFavorite = (getObject("is_favorite")?.let { (it as? Number)?.toInt() } ?: 0) == 1,
            isDismissed = (getObject("is_dismissed")?.let { (it as? Number)?.toInt() } ?: 0) == 1,
            notes = getString("notes"),
        )
    }
}
