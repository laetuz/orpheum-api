package id.neotica.domain.model.catalog.request

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EditTrackRequest(
    val title: String? = null,
    @SerialName("track_number") val trackNumber: Int? = null
)
