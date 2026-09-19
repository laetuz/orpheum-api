package id.neotica.route

import id.neotica.utils.Constants.WEED_URL
import id.neotica.utils.MediaToken
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.copyAndClose

class MediaRoute(
    private val httpClient: HttpClient
) {
    operator fun invoke(route: Route) = route.route("") {
        val seaweedBaseUrl = WEED_URL

        get("/media/{token}") {
            val token = call.parameters["token"]
                ?: return@get call.respond(HttpStatusCode.BadRequest, "Missing token.")

            val path = try {
                MediaToken.decrypt(token)
            } catch (e: Exception) {
                return@get call.respond(HttpStatusCode.BadRequest, "Invalid or expired token.")
            }

            // Album covers live under the S3-bucket namespace; DB still stores root-relative paths.
            // (Temporary until storage directories are normalized by the other service.)
            val storagePath = if (path.startsWith("buckets/")) path else "buckets/$path"
            val seaweedResponse = httpClient.get("$seaweedBaseUrl/$storagePath")

            if (!seaweedResponse.status.isSuccess()) {
                return@get call.respond(HttpStatusCode.BadGateway, "Failed to fetch asset from storage.")
            }

            call.respond(object : OutgoingContent.WriteChannelContent() {
                override val contentLength = seaweedResponse.contentLength()
                override val contentType = ContentType.parse(
                    seaweedResponse.contentType()?.toString() ?: "application/octet-stream"
                )

                override suspend fun writeTo(channel: ByteWriteChannel) {
                    seaweedResponse.bodyAsChannel().copyAndClose(channel)
                }
            })
        }
    }
}