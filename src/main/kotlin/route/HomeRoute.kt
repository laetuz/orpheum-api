package id.neotica.route

import id.neotica.domain.repository.CatalogRepository
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.route

class HomeRoute(
    private val repository: CatalogRepository
) {
    operator fun invoke(route: Route) = route.route("") {
        get("/home") {
            val limit = call.request.queryParameters["limit"]?.toIntOrNull()?.coerceIn(1, 50) ?: 10
            val feed = repository.getHomeFeed(limit)
            call.respond(HttpStatusCode.OK, feed)
        }
    }
}
