package id.neotica.domain.model.catalog

sealed interface UpdateTrackResult {
    data class Success(val track: Track) : UpdateTrackResult
    data object NotFound : UpdateTrackResult
    data object DuplicateTitle : UpdateTrackResult
}

sealed interface ReorderTracksResult {
    data class Success(val tracks: List<Track>) : ReorderTracksResult
    data object NotFound : ReorderTracksResult
    data object Mismatch : ReorderTracksResult
}
