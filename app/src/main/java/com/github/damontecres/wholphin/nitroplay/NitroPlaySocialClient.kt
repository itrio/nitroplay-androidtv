package com.github.damontecres.wholphin.nitroplay

import com.github.damontecres.wholphin.NitroPlayConfig
import com.github.damontecres.wholphin.data.ServerRepository
import com.github.damontecres.wholphin.services.hilt.AuthOkHttpClient
import com.github.damontecres.wholphin.util.WholphinDispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import timber.log.Timber
import java.net.URLEncoder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NitroPlaySocialClient
    @Inject
    constructor(
        @param:AuthOkHttpClient private val okHttpClient: OkHttpClient,
        private val serverRepository: ServerRepository,
        private val deviceInfo: DeviceInfo,
        private val clientInfo: ClientInfo,
    ) {
        private val json =
            Json {
                ignoreUnknownKeys = true
                isLenient = true
                encodeDefaults = true
            }

        private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        fun baseUrl(): String =
            (serverRepository.current.value?.server?.url ?: NitroPlayConfig.STATIC_SERVER_URL)
                .trimEnd('/')

        fun currentUserId(): String? = serverRepository.current.value?.user?.id?.toString()

        fun resolveImageUrl(url: String?): String? {
            if (url.isNullOrBlank()) return null
            if (url.startsWith("http://") || url.startsWith("https://")) return url
            val path = if (url.startsWith("/")) url else "/$url"
            return "${baseUrl()}$path"
        }

        private suspend inline fun <reified T> get(path: String): T =
            withContext(WholphinDispatchers.IO) {
                val req =
                    Request
                        .Builder()
                        .url("${baseUrl()}$path")
                        .header("Accept", "application/json; profile=\"CamelCase\"")
                        .get()
                        .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("NitroPlay HTTP ${resp.code}: $body")
                    }
                    json.decodeFromString<T>(body)
                }
            }

        private suspend inline fun <reified Req, reified Res> postJson(
            path: String,
            payload: Req,
        ): Res =
            withContext(WholphinDispatchers.IO) {
                val encoded = json.encodeToString(payload)
                val req =
                    Request
                        .Builder()
                        .url("${baseUrl()}$path")
                        .header("Accept", "application/json; profile=\"CamelCase\"")
                        .post(encoded.toRequestBody(jsonMediaType))
                        .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("NitroPlay HTTP ${resp.code}: $body")
                    }
                    json.decodeFromString<Res>(body)
                }
            }

        private suspend inline fun <reified Req, reified Res> putJson(
            path: String,
            payload: Req,
        ): Res =
            withContext(WholphinDispatchers.IO) {
                val encoded = json.encodeToString(payload)
                val req =
                    Request
                        .Builder()
                        .url("${baseUrl()}$path")
                        .header("Accept", "application/json; profile=\"CamelCase\"")
                        .put(encoded.toRequestBody(jsonMediaType))
                        .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("NitroPlay HTTP ${resp.code}: $body")
                    }
                    json.decodeFromString<Res>(body)
                }
            }

        private suspend fun postEmpty(path: String) =
            withContext(WholphinDispatchers.IO) {
                val req =
                    Request
                        .Builder()
                        .url("${baseUrl()}$path")
                        .header("Accept", "application/json; profile=\"CamelCase\"")
                        .post("".toRequestBody(jsonMediaType))
                        .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        Timber.w("NitroPlay POST %s failed: HTTP %d", path, resp.code)
                    }
                }
            }

        suspend fun getDiscover(): NpDiscoverHome = get("/NitroPlay/Discover")

        suspend fun getCatalogDetail(
            mediaType: String,
            tmdbId: Int,
        ): NpCatalogDetail = get("/NitroPlay/Catalog/$mediaType/$tmdbId")

        suspend fun search(query: String): List<NpMediaSummary> {
            val encoded = URLEncoder.encode(query, "UTF-8")
            return get("/NitroPlay/Search?query=$encoded")
        }

        suspend fun getLibraryItemSocial(itemId: UUID): NpCatalogDetail? =
            try {
                get<NpCatalogDetail>("/NitroPlay/LibraryItem/$itemId/Social")
            } catch (ex: Exception) {
                Timber.d(ex, "No social metadata for item %s", itemId)
                null
            }

        suspend fun listRequests(status: String = "all"): List<NpMediaRequest> =
            get("/NitroPlay/Requests?status=$status&limit=50")

        suspend fun createOrVoteRequest(
            tmdbId: Int,
            mediaType: String,
            note: String? = null,
        ): NpMediaRequest =
            postJson("/NitroPlay/Requests", NpCreateMediaRequest(tmdbId, mediaType, note))

        suspend fun toggleRequestVote(requestId: String): NpMediaRequest =
            withContext(WholphinDispatchers.IO) {
                val req =
                    Request
                        .Builder()
                        .url("${baseUrl()}/NitroPlay/Requests/$requestId/Vote")
                        .header("Accept", "application/json; profile=\"CamelCase\"")
                        .post("".toRequestBody(jsonMediaType))
                        .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    json.decodeFromString<NpMediaRequest>(body)
                }
            }

        suspend fun getFeed(limit: Int = 25): List<NpActivityFeedItem> =
            get("/NitroPlay/Feed?limit=$limit")

        suspend fun getDiary(limit: Int = 40): List<NpWatchSession> =
            get("/NitroPlay/Diary?limit=$limit")

        suspend fun getUsers(): List<NpUserSummary> = get("/NitroPlay/Users")

        suspend fun createSession(payload: NpCreateSessionRequest): NpWatchSession =
            postJson("/NitroPlay/Sessions", payload)

        suspend fun rateSession(
            sessionId: String,
            payload: NpRateSessionRequest,
        ): NpWatchSession = putJson("/NitroPlay/Sessions/$sessionId/Rating", payload)

        suspend fun getPendingPrompts(): List<NpPendingWatchPrompt> =
            try {
                get("/NitroPlay/Prompts")
            } catch (ex: Exception) {
                Timber.d(ex, "Could not fetch pending watch prompts")
                emptyList()
            }

        suspend fun dismissPrompt(promptId: String) = postEmpty("/NitroPlay/Prompts/$promptId/Dismiss")

        suspend fun getNotifications(): NpNotificationListResponse =
            try {
                get("/NitroPlay/Notifications?limit=30")
            } catch (ex: Exception) {
                Timber.d(ex, "Could not fetch NitroPlay notifications")
                NpNotificationListResponse()
            }

        suspend fun markAllNotificationsRead() = postEmpty("/NitroPlay/Notifications/ReadAll")

        suspend fun toggleWatchlist(
            mediaType: String,
            tmdbId: Int,
        ): Boolean =
            withContext(WholphinDispatchers.IO) {
                val req =
                    Request
                        .Builder()
                        .url("${baseUrl()}/NitroPlay/Watchlist/$mediaType/$tmdbId/Toggle")
                        .header("Accept", "application/json; profile=\"CamelCase\"")
                        .post("".toRequestBody(jsonMediaType))
                        .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    json.decodeFromString<NpWatchlistToggleResult>(body).inWatchlist
                }
            }

        suspend fun getWatchRoom(): NpActiveWatchRoom {
            val dId = URLEncoder.encode(deviceInfo.id, "UTF-8")
            val dName = URLEncoder.encode(deviceInfo.name, "UTF-8")
            val cName = URLEncoder.encode(clientInfo.name, "UTF-8")
            return get("/NitroPlay/WatchRoom?deviceId=$dId&deviceName=$dName&clientName=$cName")
        }

        suspend fun setWatchRoom(
            companionUserIds: List<String>,
            customLocationName: String? = null,
        ): NpActiveWatchRoom =
            putJson(
                "/NitroPlay/WatchRoom",
                NpUpdateWatchRoomRequest(
                    deviceId = deviceInfo.id,
                    deviceName = deviceInfo.name,
                    clientName = clientInfo.name,
                    customLocationName = customLocationName,
                    companionUserIds = companionUserIds,
                ),
            )
    }
