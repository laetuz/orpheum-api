package id.neotica.route

import id.neotica.domain.model.catalog.ReorderTracksResult
import id.neotica.domain.model.catalog.UpdateTrackResult
import id.neotica.domain.model.catalog.request.CreateAlbumRequest
import id.neotica.domain.model.catalog.request.CreateArtistRequest
import id.neotica.domain.model.catalog.request.EditAlbumRequest
import id.neotica.domain.model.catalog.request.EditTrackRequest
import id.neotica.domain.model.catalog.request.ReorderTracksRequest
import id.neotica.domain.repository.CatalogRepository
import id.neotica.utils.Constants.AUTH_JWT
import id.neotica.utils.Constants.WEED_URL
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.http.content.streamProvider
import io.ktor.http.isSuccess
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import java.util.UUID

class AdminRoute(
    private val repository: CatalogRepository,
    private val httpClient: HttpClient
) {
    operator fun invoke(route: Route) = route.route("") {
        val seaweedBaseUrl = WEED_URL

        authenticate(AUTH_JWT) {
            route("/admin") {

                post("/artists") {
                    val request = call.receive<CreateArtistRequest>()
                    val artist = repository.createArtist(request.name, request.bio, request.imageUrl)
                    call.respond(HttpStatusCode.Created, artist)
                }

                post("/albums") {
                    val request = call.receive<CreateAlbumRequest>()
                    val album = repository.createAlbum(request.artistId, request.title, request.releaseYear, request.coverUrl)
                    if (album != null) {
                        call.respond(HttpStatusCode.Created, album)
                    } else {
                        call.respond(HttpStatusCode.BadRequest, "Invalid artist ID.")
                    }
                }

                post("/tracks") {
                    var albumId = ""
                    var title = ""
                    var trackNumber = 1
                    var durationSeconds = 0
                    var fileBytes: ByteArray? = null
                    var originalFileName = ""

                    val multipart = call.receiveMultipart()
                    multipart.forEachPart { part ->
                        when (part) {
                            is PartData.FormItem -> {
                                when (part.name) {
                                    "album_id" -> albumId = part.value
                                    "title" -> title = part.value
                                    "track_number" -> trackNumber = part.value.toIntOrNull() ?: 1
                                    "duration_seconds" -> durationSeconds = part.value.toIntOrNull() ?: 0
                                }
                            }
                            is PartData.FileItem -> {
                                originalFileName = part.originalFileName ?: "unknown.mp3"
                                fileBytes = part.streamProvider().readBytes()
                            }
                            else -> Unit
                        }
                        part.dispose()
                    }

                    if (fileBytes == null || albumId.isEmpty() || title.isEmpty()) {
                        return@post call.respond(HttpStatusCode.BadRequest, "Missing required fields or audio file.")
                    }

                    val safeName = originalFileName.replace(Regex("[^a-zA-Z0-9.-]"), "_")
                    val seaweedPath = "orpheum/${UUID.randomUUID()}-$safeName"

                    try {
                        println("▶️ Attempting to upload file to: $seaweedBaseUrl/$seaweedPath")

                        // 🚨 Changed to PUT
                        val uploadResponse = httpClient.put("$seaweedBaseUrl/$seaweedPath") {
                            setBody(ByteArrayContent(fileBytes, ContentType.Audio.MPEG))
                        }

                        if (!uploadResponse.status.isSuccess()) {
                            val errorBody = uploadResponse.bodyAsText()
                            println("❌ Storage Server Rejected Upload. Status: ${uploadResponse.status} Body: $errorBody")
                            return@post call.respond(HttpStatusCode.InternalServerError, "Storage server rejected the file.")
                        }

                        println("✅ File successfully uploaded to storage vault!")

                    } catch (e: Exception) {
                        println("💥 HTTP Client Crash: Failed to connect to storage.")
                        e.printStackTrace()
                        return@post call.respond(HttpStatusCode.InternalServerError, "Failed to connect to storage vault: ${e.message}")
                    }

                    val track = repository.createTrack(albumId, title, trackNumber, durationSeconds, seaweedPath)

                    if (track != null) {
                        call.respond(HttpStatusCode.Created, track)
                    } else {
                        call.respond(HttpStatusCode.BadRequest, "Failed to map track to database. Verify Album ID.")
                    }
                }

                put("/albums/{album_id}") {
                    val albumId = call.parameters["album_id"]
                        ?: return@put call.respond(HttpStatusCode.BadRequest, "Missing album_id.")

                    val request = call.receive<EditAlbumRequest>()

                    val updatedAlbum = repository.updateAlbum(
                        albumId = albumId,
                        title = request.title,
                        releaseYear = request.releaseYear,
                        coverUrl = request.coverUrl
                    )

                    if (updatedAlbum != null) {
                        call.respond(HttpStatusCode.OK, updatedAlbum)
                    } else {
                        call.respond(HttpStatusCode.NotFound, "Album not found or invalid ID.")
                    }
                }

                // PUT /admin/tracks/{track_id} (Update Track)
                put("/tracks/{track_id}") {
                    val trackId = call.parameters["track_id"]
                        ?: return@put call.respond(HttpStatusCode.BadRequest, "Missing track_id.")

                    val request = call.receive<EditTrackRequest>()

                    if (request.title == null && request.trackNumber == null) {
                        return@put call.respond(HttpStatusCode.BadRequest, "No fields to update.")
                    }
                    if (request.title != null && request.title.isBlank()) {
                        return@put call.respond(HttpStatusCode.BadRequest, "Track title cannot be blank.")
                    }
                    if (request.trackNumber != null && request.trackNumber <= 0) {
                        return@put call.respond(HttpStatusCode.BadRequest, "Track number must be positive.")
                    }

                    when (val result = repository.updateTrack(trackId, request.title, request.trackNumber)) {
                        is UpdateTrackResult.Success -> call.respond(HttpStatusCode.OK, result.track)
                        is UpdateTrackResult.NotFound -> call.respond(HttpStatusCode.NotFound, "Track not found or invalid ID.")
                        is UpdateTrackResult.DuplicateTitle -> call.respond(HttpStatusCode.BadRequest, "A track with this title already exists in the album.")
                    }
                }

                // PUT /admin/albums/{album_id}/tracks/reorder (Reorder Album Tracks)
                put("/albums/{album_id}/tracks/reorder") {
                    val albumId = call.parameters["album_id"]
                        ?: return@put call.respond(HttpStatusCode.BadRequest, "Missing album_id.")

                    val request = call.receive<ReorderTracksRequest>()

                    when (val result = repository.reorderAlbumTracks(albumId, request.trackIds)) {
                        is ReorderTracksResult.Success -> call.respond(HttpStatusCode.OK, result.tracks)
                        is ReorderTracksResult.NotFound -> call.respond(HttpStatusCode.NotFound, "Album not found or invalid ID.")
                        is ReorderTracksResult.Mismatch -> call.respond(HttpStatusCode.BadRequest, "track_ids must match exactly the album's tracks.")
                    }
                }

                // DELETE /admin/albums/{album_id} (Delete Album)
                delete("/albums/{album_id}") {
                    val albumId = call.parameters["album_id"]
                        ?: return@delete call.respond(HttpStatusCode.BadRequest, "Missing album_id.")

                    val success = repository.deleteAlbum(albumId)
                    if (success) {
                        call.respond(HttpStatusCode.OK, "Album deleted successfully.")
                    } else {
                        call.respond(HttpStatusCode.NotFound, "Album not found.")
                    }
                }

                // DELETE /admin/tracks/{track_id} (Delete Track & File)
                delete("/tracks/{track_id}") {
                    val trackId = call.parameters["track_id"]
                        ?: return@delete call.respond(HttpStatusCode.BadRequest, "Missing track_id.")

                    // 1. Get the track details to find the SeaweedFS file path
                    val track = repository.getTrackDetails(trackId)
                        ?: return@delete call.respond(HttpStatusCode.NotFound, "Track not found.")

                    // 2. Delete the physical file from SeaweedFS
                    try {
                        println("▶️ Attempting to delete file from storage: $seaweedBaseUrl/${track.fileUrl}")
                        val weedResponse = httpClient.delete("$seaweedBaseUrl/${track.fileUrl}")

                        if (!weedResponse.status.isSuccess()) {
                            println("⚠️ Storage Server Warning: File not found or failed to delete. Status: ${weedResponse.status}")
                        } else {
                            println("✅ File completely erased from storage vault.")
                        }
                    } catch (e: Exception) {
                        println("💥 HTTP Client Crash: Could not connect to storage vault to delete file.")
                    }

                    // 3. Delete the row from PostgreSQL
                    val success = repository.deleteTrack(trackId)
                    if (success) {
                        call.respond(HttpStatusCode.OK, "Track and file deleted successfully.")
                    } else {
                        call.respond(HttpStatusCode.InternalServerError, "Failed to delete track from database.")
                    }
                }
            }
        }
    }
}