package com.rentalhunter.ui

import com.rentalhunter.db.ListingDatabase
import com.rentalhunter.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ListingViewModel(private val db: ListingDatabase) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _listings = MutableStateFlow<List<Listing>>(emptyList())
    val listings: StateFlow<List<Listing>> = _listings.asStateFlow()

    private val _filter = MutableStateFlow(FilterState())
    val filter: StateFlow<FilterState> = _filter.asStateFlow()

    private val _selectedListing = MutableStateFlow<Listing?>(null)
    val selectedListing: StateFlow<Listing?> = _selectedListing.asStateFlow()

    private val _sourceNames = MutableStateFlow<List<String>>(emptyList())
    val sourceNames: StateFlow<List<String>> = _sourceNames.asStateFlow()

    private val _stats = MutableStateFlow<Map<String, Any>>(emptyMap())
    val stats: StateFlow<Map<String, Any>> = _stats.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var refreshJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            _isLoading.value = true
            try {
                _listings.value = db.getListings(_filter.value)
                _sourceNames.value = db.getSourceNames()
                _stats.value = db.getStats()
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateFilter(transform: (FilterState) -> FilterState) {
        _filter.update(transform)
        refresh()
    }

    fun selectListing(listing: Listing?) {
        _selectedListing.value = listing
    }

    fun toggleFavorite(listing: Listing) {
        scope.launch {
            val newState = !listing.isFavorite
            db.toggleFavorite(listing.id, newState)
            // Update local state
            _listings.update { list ->
                list.map { if (it.id == listing.id) it.copy(isFavorite = newState) else it }
            }
            _selectedListing.update { sel ->
                if (sel?.id == listing.id) sel.copy(isFavorite = newState) else sel
            }
        }
    }

    fun dismissListing(listing: Listing) {
        scope.launch {
            db.dismissListing(listing.id)
            _listings.update { list -> list.filter { it.id != listing.id } }
            if (_selectedListing.value?.id == listing.id) {
                _selectedListing.value = null
            }
        }
    }

    fun updateNotes(listing: Listing, notes: String) {
        scope.launch {
            db.updateNotes(listing.id, notes)
            _listings.update { list ->
                list.map { if (it.id == listing.id) it.copy(notes = notes) else it }
            }
            _selectedListing.update { sel ->
                if (sel?.id == listing.id) sel.copy(notes = notes) else sel
            }
        }
    }

    fun dispose() {
        scope.cancel()
    }
}
