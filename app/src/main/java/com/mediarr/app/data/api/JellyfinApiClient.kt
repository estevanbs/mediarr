package com.mediarr.app.data.api

import com.mediarr.app.BuildConfig
import com.mediarr.app.core.model.JellyfinAuthRequest
import com.mediarr.app.core.model.JellyfinAuthResponse
import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinItemsResponse
import com.mediarr.app.core.model.JellyfinMediaSegment
import com.mediarr.app.core.model.JellyfinMediaSegmentsResponse
import com.mediarr.app.core.model.JellyfinPlaybackInfoResponse
import com.mediarr.app.core.model.JellyfinPublicInfo
import com.mediarr.app.core.model.JellyfinSessionInfo
import com.mediarr.app.core.model.JellyfinUser
import com.mediarr.app.core.model.OfflineDownloadQuality
import com.mediarr.app.core.model.ServiceEndpointConfig
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class JellyfinApiClient(
    private val clientProvider: () -> OkHttpClient,
    private val deviceId: String = "mediarr-android-device",
) {

    fun buildAuthHeader(token: String? = null): String {
        val base = "MediaBrowser Client=\"Mediarr\", Device=\"Android\", DeviceId=\"$deviceId\", Version=\"${BuildConfig.VERSION_NAME}\""
        return if (!token.isNullOrBlank()) "$base, Token=\"$token\"" else base
    }

    private fun effectiveToken(config: ServiceEndpointConfig): String {
        return config.accessToken.ifBlank { config.apiKey }.trim()
    }

    private fun Request.Builder.withJellyfinAuth(config: ServiceEndpointConfig): Request.Builder {
        val token = effectiveToken(config)
        header("Authorization", buildAuthHeader(token))
        return this
    }

    suspend fun getPublicInfo(baseUrl: String): ApiResult<JellyfinPublicInfo> {
        val request = Request.Builder()
            .url("$baseUrl/System/Info/Public")
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinPublicInfo>(body)
        }
    }

    suspend fun authenticateByName(
        baseUrl: String,
        username: String,
        password: String,
    ): ApiResult<JellyfinAuthResponse> {
        val payload = ApiJson.instance.encodeToString(
            JellyfinAuthRequest.serializer(),
            JellyfinAuthRequest(username = username, pw = password),
        )
        val request = Request.Builder()
            .url("$baseUrl/Users/AuthenticateByName")
            .header("Authorization", buildAuthHeader())
            .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinAuthResponse>(body)
        }
    }

    suspend fun getUsers(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<List<JellyfinUser>> {
        val request = Request.Builder()
            .url("$baseUrl/Users")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(JellyfinUser.serializer()), body)
        }
    }

    suspend fun getLibraries(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
    ): ApiResult<List<JellyfinItem>> {
        val request = Request.Builder()
            .url("$baseUrl/Users/$userId/Views")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getResumeItems(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        limit: Int = 12,
    ): ApiResult<List<JellyfinItem>> {
        val url = "$baseUrl/Users/$userId/Items/Resume?Limit=$limit&Recursive=true&Fields=PrimaryImageAspectRatio,Overview,MediaSources&MediaTypes=Video"
        val request = Request.Builder()
            .url(url)
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getNextUpItems(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        limit: Int = 12,
    ): ApiResult<List<JellyfinItem>> {
        val url = "$baseUrl/Shows/NextUp?UserId=$userId&Limit=$limit&Fields=PrimaryImageAspectRatio,Overview,MediaSources"
        val request = Request.Builder()
            .url(url)
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getFavoriteItems(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        limit: Int = 60,
    ): ApiResult<List<JellyfinItem>> {
        val url = "$baseUrl/Users/$userId/Items?Recursive=true&Filters=IsFavorite" +
            "&IncludeItemTypes=Movie,Series&Fields=Overview,PrimaryImageAspectRatio,Genres&SortBy=SortName&Limit=$limit"
        val request = Request.Builder()
            .url(url)
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getCollections(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        limit: Int = 60,
    ): ApiResult<List<JellyfinItem>> {
        val url = "$baseUrl/Users/$userId/Items?Recursive=true&IncludeItemTypes=BoxSet" +
            "&Fields=Overview,PrimaryImageAspectRatio&SortBy=SortName&Limit=$limit"
        val request = Request.Builder()
            .url(url)
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getItemsByPerson(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        personId: String,
        limit: Int = 30,
    ): ApiResult<List<JellyfinItem>> {
        val url = "$baseUrl/Users/$userId/Items?Recursive=true&PersonIds=${urlEncode(personId)}" +
            "&IncludeItemTypes=Movie,Series&Fields=Overview,PrimaryImageAspectRatio" +
            "&SortBy=ProductionYear&SortOrder=Descending&Limit=$limit"
        val request = Request.Builder()
            .url(url)
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getLatestItems(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        parentId: String? = null,
        limit: Int = 16,
    ): ApiResult<List<JellyfinItem>> {
        val parentParam = if (!parentId.isNullOrBlank()) "&ParentId=$parentId" else ""
        val url = "$baseUrl/Users/$userId/Items/Latest?Limit=$limit&Fields=Overview,PrimaryImageAspectRatio$parentParam"
        val request = Request.Builder()
            .url(url)
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(JellyfinItem.serializer()), body)
        }
    }

    suspend fun getLibraryItems(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        parentId: String? = null,
        searchTerm: String? = null,
        limit: Int = 60,
    ): ApiResult<List<JellyfinItem>> {
        val params = buildList {
            add("Recursive=true")
            add("IncludeItemTypes=Movie,Series,Episode")
            add("Fields=Overview,PrimaryImageAspectRatio,Genres")
            add("SortBy=SortName")
            add("SortOrder=Ascending")
            add("Limit=$limit")
            if (!parentId.isNullOrBlank()) add("ParentId=$parentId")
            if (!searchTerm.isNullOrBlank()) add("SearchTerm=${urlEncode(searchTerm)}")
        }.joinToString("&")
        val request = Request.Builder()
            .url("$baseUrl/Users/$userId/Items?$params")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getItemDetail(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        itemId: String,
    ): ApiResult<JellyfinItem> {
        val request = Request.Builder()
            .url("$baseUrl/Users/$userId/Items/$itemId")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItem>(body)
        }
    }

    suspend fun getSimilarItems(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        itemId: String,
        limit: Int = 12,
    ): ApiResult<List<JellyfinItem>> {
        val request = Request.Builder()
            .url("$baseUrl/Items/$itemId/Similar?UserId=$userId&Limit=$limit&Fields=PrimaryImageAspectRatio,Genres")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getSeasons(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        seriesId: String,
    ): ApiResult<List<JellyfinItem>> {
        val request = Request.Builder()
            .url("$baseUrl/Shows/$seriesId/Seasons?UserId=$userId&Fields=Overview")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getEpisodes(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        seriesId: String,
        seasonId: String? = null,
    ): ApiResult<List<JellyfinItem>> {
        val seasonParam = if (!seasonId.isNullOrBlank()) "&SeasonId=$seasonId" else ""
        val request = Request.Builder()
            .url("$baseUrl/Shows/$seriesId/Episodes?UserId=$userId&Fields=Overview,MediaSources$seasonParam")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinItemsResponse>(body).items
        }
    }

    suspend fun getPlaybackInfo(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        itemId: String,
    ): ApiResult<JellyfinPlaybackInfoResponse> {
        val request = Request.Builder()
            .url("$baseUrl/Items/$itemId/PlaybackInfo?UserId=$userId")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinPlaybackInfoResponse>(body)
        }
    }

    suspend fun stopActiveEncoding(
        baseUrl: String,
        config: ServiceEndpointConfig,
        playSessionId: String?,
    ): ApiResult<Unit> {
        if (playSessionId.isNullOrBlank()) return ApiResult.Success(Unit)
        val encodedSession = urlEncode(playSessionId)
        val request = Request.Builder()
            .url("$baseUrl/Videos/ActiveEncodings?deviceId=${urlEncode(deviceId)}&playSessionId=$encodedSession")
            .withJellyfinAuth(config)
            .delete()
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun reportPlaybackStart(
        baseUrl: String,
        config: ServiceEndpointConfig,
        itemId: String,
        mediaSourceId: String,
        positionTicks: Long,
        playSessionId: String?,
        isPaused: Boolean = false,
    ): ApiResult<Unit> {
        val bodyJson = buildJsonObject {
            put("ItemId", itemId)
            put("MediaSourceId", mediaSourceId)
            put("PositionTicks", positionTicks)
            put("IsPaused", isPaused)
            put("CanSeek", true)
            if (!playSessionId.isNullOrBlank()) {
                put("PlaySessionId", playSessionId)
            }
        }.toString()
        val request = Request.Builder()
            .url("$baseUrl/Sessions/Playing")
            .withJellyfinAuth(config)
            .post(bodyJson.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun reportPlaybackProgress(
        baseUrl: String,
        config: ServiceEndpointConfig,
        itemId: String,
        mediaSourceId: String,
        positionTicks: Long,
        isPaused: Boolean,
        playSessionId: String?,
        stopped: Boolean = false,
    ): ApiResult<Unit> {
        val bodyJson = buildJsonObject {
            put("ItemId", itemId)
            put("MediaSourceId", mediaSourceId)
            put("PositionTicks", positionTicks)
            put("IsPaused", isPaused)
            if (!playSessionId.isNullOrBlank()) {
                put("PlaySessionId", playSessionId)
            }
        }.toString()
        val endpoint = if (stopped) "/Sessions/Playing/Stopped" else "/Sessions/Playing/Progress"
        val request = Request.Builder()
            .url("$baseUrl$endpoint")
            .withJellyfinAuth(config)
            .post(bodyJson.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun setPlayedStatus(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        itemId: String,
        played: Boolean,
    ): ApiResult<Unit> {
        val builder = Request.Builder()
            .url("$baseUrl/Users/$userId/PlayedItems/$itemId")
            .withJellyfinAuth(config)
        val request = if (played) {
            builder.post("".toRequestBody(null)).build()
        } else {
            builder.delete().build()
        }
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun setFavoriteStatus(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        itemId: String,
        favorite: Boolean,
    ): ApiResult<Unit> {
        val builder = Request.Builder()
            .url("$baseUrl/Users/$userId/FavoriteItems/$itemId")
            .withJellyfinAuth(config)
        val request = if (favorite) {
            builder.post("".toRequestBody(null)).build()
        } else {
            builder.delete().build()
        }
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun refreshLibrary(
        baseUrl: String,
        config: ServiceEndpointConfig,
    ): ApiResult<Unit> {
        val request = Request.Builder()
            .url("$baseUrl/Library/Refresh")
            .withJellyfinAuth(config)
            .post("".toRequestBody(null))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun getMediaSegments(
        baseUrl: String,
        config: ServiceEndpointConfig,
        itemId: String,
    ): ApiResult<List<JellyfinMediaSegment>> {
        val request = Request.Builder()
            .url("$baseUrl/MediaSegments/$itemId?includeSegmentTypes=Intro,Outro")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinMediaSegmentsResponse>(body)
                .items
                .filter {
                    (it.type.equals("Intro", ignoreCase = true) || it.type.equals("Outro", ignoreCase = true)) &&
                        it.endTicks > it.startTicks
                }
        }
    }

    suspend fun getIntroSegments(
        baseUrl: String,
        config: ServiceEndpointConfig,
        itemId: String,
    ): ApiResult<List<JellyfinMediaSegment>> {
        val request = Request.Builder()
            .url("$baseUrl/MediaSegments/$itemId?includeSegmentTypes=Intro")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<JellyfinMediaSegmentsResponse>(body)
                .items
                .filter { it.type.equals("Intro", ignoreCase = true) && it.endTicks > it.startTicks }
        }
    }

    fun buildPrimaryImageUrl(baseUrl: String, itemId: String, maxWidth: Int = 400): String {
        return "$baseUrl/Items/$itemId/Images/Primary?fillWidth=$maxWidth&quality=88"
    }

    fun buildBackdropImageUrl(baseUrl: String, itemId: String, maxWidth: Int = 960): String {
        return "$baseUrl/Items/$itemId/Images/Backdrop/0?maxWidth=$maxWidth&quality=85"
    }

    fun buildDirectStreamUrl(
        baseUrl: String,
        itemId: String,
        mediaSourceId: String,
        token: String,
    ): String {
        val encodedToken = urlEncode(token)
        return "$baseUrl/Videos/$itemId/stream?static=true&MediaSourceId=$mediaSourceId&api_key=$encodedToken"
    }

    fun buildOfflineTranscodeUrl(
        baseUrl: String,
        itemId: String,
        mediaSourceId: String,
        token: String,
        quality: OfflineDownloadQuality,
        audioStreamIndex: Int? = null,
    ): String {
        val bitrate = quality.maxBitrateBps
        if (!quality.isTranscoded || bitrate == null) {
            return buildDirectStreamUrl(baseUrl, itemId, mediaSourceId, token)
        }
        val encodedToken = urlEncode(token)
        val widthParam = quality.maxWidth?.let { "&MaxWidth=$it" }.orEmpty()
        val audioParam = audioStreamIndex?.let { "&AudioStreamIndex=$it" }.orEmpty()
        return "$baseUrl/Videos/$itemId/stream.mp4" +
            "?static=false&MediaSourceId=$mediaSourceId&DeviceId=$deviceId&api_key=$encodedToken" +
            "&VideoCodec=h264&AudioCodec=aac&VideoBitRate=$bitrate$widthParam" +
            "&AudioBitRate=192000&AudioChannels=2$audioParam"
    }

    fun buildHlsTranscodeUrl(
        baseUrl: String,
        itemId: String,
        mediaSourceId: String,
        token: String,
        playSessionId: String?,
        audioStreamIndex: Int? = null,
        maxBitrate: Int = 12_000_000,
    ): String {
        val encodedToken = urlEncode(token)
        val sessionParam = if (!playSessionId.isNullOrBlank()) "&PlaySessionId=$playSessionId" else ""
        val audioParam = if (audioStreamIndex != null) "&AudioStreamIndex=$audioStreamIndex" else ""
        return "$baseUrl/Videos/$itemId/master.m3u8" +
            "?MediaSourceId=$mediaSourceId&DeviceId=$deviceId&api_key=$encodedToken" +
            "&VideoCodec=h264&AudioCodec=aac,mp3&MaxStreamingBitrate=$maxBitrate" +
            "&TranscodingMaxAudioChannels=2$audioParam$sessionParam"
    }

    fun buildSubtitleVttUrl(
        baseUrl: String,
        itemId: String,
        mediaSourceId: String,
        streamIndex: Int,
        token: String,
    ): String {
        return "$baseUrl/Videos/$itemId/$mediaSourceId/Subtitles/$streamIndex/0/Stream.vtt?api_key=${urlEncode(token)}"
    }

    // ==================== Remote Control / Sessions ====================

    suspend fun getControllableSessions(
        baseUrl: String,
        config: ServiceEndpointConfig,
        userId: String,
        activeWithinSeconds: Int = 900,
    ): ApiResult<List<JellyfinSessionInfo>> {
        val userParam = if (userId.isNotBlank()) "controllableByUserId=${urlEncode(userId)}&" else ""
        val request = Request.Builder()
            .url("$baseUrl/Sessions?${userParam}activeWithinSeconds=$activeWithinSeconds")
            .withJellyfinAuth(config)
            .get()
            .build()
        return clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString(ListSerializer(JellyfinSessionInfo.serializer()), body)
                .filter { it.isControllable && it.deviceId != deviceId }
        }
    }

    suspend fun playOnSession(
        baseUrl: String,
        config: ServiceEndpointConfig,
        sessionId: String,
        itemId: String,
        startPositionTicks: Long? = null,
    ): ApiResult<Unit> {
        val posParam = if (startPositionTicks != null && startPositionTicks > 0L) {
            "&startPositionTicks=$startPositionTicks"
        } else {
            ""
        }
        val url = "$baseUrl/Sessions/${urlEncode(sessionId)}/Playing?playCommand=PlayNow&itemIds=${urlEncode(itemId)}$posParam"
        val request = Request.Builder()
            .url(url)
            .withJellyfinAuth(config)
            .post("".toRequestBody(null))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun sendPlaystateCommand(
        baseUrl: String,
        config: ServiceEndpointConfig,
        sessionId: String,
        command: String,
        seekPositionTicks: Long? = null,
    ): ApiResult<Unit> {
        val seekParam = if (seekPositionTicks != null) "?seekPositionTicks=$seekPositionTicks" else ""
        val url = "$baseUrl/Sessions/${urlEncode(sessionId)}/Playing/${urlEncode(command)}$seekParam"
        val request = Request.Builder()
            .url(url)
            .withJellyfinAuth(config)
            .post("".toRequestBody(null))
            .build()
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }

    suspend fun sendGeneralCommand(
        baseUrl: String,
        config: ServiceEndpointConfig,
        sessionId: String,
        command: String,
        arguments: Map<String, String> = emptyMap(),
    ): ApiResult<Unit> {
        val request = if (arguments.isEmpty()) {
            Request.Builder()
                .url("$baseUrl/Sessions/${urlEncode(sessionId)}/Command/${urlEncode(command)}")
                .withJellyfinAuth(config)
                .post("".toRequestBody(null))
                .build()
        } else {
            val payload = buildJsonObject {
                put("Name", command)
                put("Arguments", buildJsonObject {
                    arguments.forEach { (k, v) -> put(k, v) }
                })
            }.toString()
            Request.Builder()
                .url("$baseUrl/Sessions/${urlEncode(sessionId)}/Command")
                .withJellyfinAuth(config)
                .post(payload.toRequestBody(ApiJson.JSON_MEDIA_TYPE))
                .build()
        }
        return clientProvider().executeApiCall(request) { _, _ -> Unit }
    }
}
