# Changelog

All notable API changes to **orpheum-api** (the Ktor music catalog, playlist and
media service) are documented in this file.

This log is written for two audiences:

- **`[BE]`** — backend services that depend on orpheum-api.
- **`[FE]`** — frontend clients that call this service.

Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

Impact sections used:

- `### Breaking` — incompatible API change (major).
- `### Added` / `### Changed` / `### Deprecated` / `### Removed` — new or changed API (minor).
- `### Fixed` / `### Security` — backward-compatible fixes (patch).

Endpoints are listed relative to the service root (e.g. `/catalog/albums/new`,
`/media/{token}`). Response fields use snake_case, matching the JSON payloads.

---

## [Unreleased]

### Added

- `[ALL]` **`GET /home`** — public homepage feed. Returns `recent_albums`
  (newest-first) and `recent_tracks` (newest pool shuffled per request, ordered by
  parent album date). Optional `?limit=` (default 10, clamped 1–50) controls both
  sections. No auth.
- `[ALL]` **`PUT /admin/tracks/{track_id}`** — partial update of a track
  (`title?`, `track_number?`); only provided fields change. JWT required. Returns
  `200` with the updated `Track`, `400` for an empty body, a blank title, a
  non-positive `track_number`, or a title that duplicates another track in the same
  album, and `404` if the track does not exist.
- `[ALL]` **`PUT /admin/albums/{album_id}/tracks/reorder`** — body
  `{ "track_ids": [...] }` must contain exactly the album's tracks; reassigns
  `track_number = 1..N` following the array order in a single transaction. JWT
  required. Returns `200` with the updated, reordered `Track` list, `400` if the ID
  set does not match the album's tracks, and `404` if the album does not exist.

---

## [1.1.2] - 2026-09-19

### Added

- `[ALL]` **`GET /media/{token}`** — proxies a stored asset (currently album cover
  art) from SeaweedFS. The token is an AES-GCM-encrypted internal storage path, so
  the storage host (`storage.neotica.id`) is never exposed to clients. Returns
  `200` (streamed bytes, content type from upstream), `400` for a missing/invalid
  token, and `502` if storage is unreachable or returns a non-2xx.
- `[ALL]` `Track` responses now include **`album_cover`** — a relative media URL
  (`/media/<token>`) for the parent album's cover, or `null`.

### Changed

- `[FE]` `Album.cover_url` and `Track.album_cover` now return relative `/media/<token>`
  URLs instead of raw storage paths. Resolve them against the API origin the client
  already uses (same as `/stream/{track_id}`).
- `[BE]` CORS now permits the `localhost:8080` host (in addition to `neotica.id`).

---

## [1.1.1] - 2026-06-27

### Changed

- `[BE]` Internal only — removed unused `java-jwt` dependencies and bumped library
  versions. No API impact.

---

## [1.1.0] - 2026-06-24

### Added

- `[ALL]` **`GET /catalog/search?q=<query>`** — case-insensitive search over track
  titles and artist names. Returns `PaginatedResponse<Track>`; `400` if `q` is missing.
- `[ALL]` `Album` responses now include **`artist_name`**.

---

## [1.0.0] - 2026-06-22

### Added

- `[ALL]` `Track` responses now include **`artist_name`** (sourced through the
  parent album's artist).

---

## [0.1.0] - 2026-05-29

### Added

- `[ALL]` Admin routes with JWT auth (`auth-jwt`):
  - `POST /admin/artists`, `POST /admin/albums`
  - `POST /admin/tracks` — multipart upload to SeaweedFS, then DB row creation
  - `PUT /admin/albums/{album_id}`, `DELETE /admin/albums/{album_id}`
  - `DELETE /admin/tracks/{track_id}`
- `[ALL]` Class-based routing and CORS rules.
- `[ALL]` **`GET /stream/{track_id}`** — proxies audio bytes from SeaweedFS.

---

## [0.0.1] - 2026-05-28

### Added

- `[ALL]` Initial catalog, playlist and stream API:
  - `GET /`, `GET /catalog/albums/new`, `GET /catalog/tracks/new`,
    `GET /catalog/new-releases`, `GET /artists/{artist_id}/albums`,
    `GET /albums/{album_id}`
  - `GET /playlists/{slug}`, `GET /playlists`, `POST /playlists`,
    `POST /playlists/{slug}/tracks`, `DELETE /playlists/{slug}/tracks/{track_id}`
- `[ALL]` JWT authentication (`auth-jwt`), with `auth_token` cookie fallback.
- `[ALL]` Paginated responses (`?page=` / `?limit=`).

---

## [0.0.0] - 2026-05-27

### Added

- `[BE]` Initial project scaffold.
