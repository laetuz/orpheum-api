package id.neotica.domain.model.home

import id.neotica.domain.model.catalog.Album
import id.neotica.domain.model.catalog.Track
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HomeFeed(
    @SerialName("recent_tracks") val recentTracks: List<Track>,
    @SerialName("recent_albums") val recentAlbums: List<Album>
)
