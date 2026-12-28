package com.github.damontecres.wholphin.nitroplay

import kotlinx.serialization.Serializable

@Serializable
data class NpUserSummary(
    val id: String = "",
    val name: String = "",
    val isAdmin: Boolean = false,
    val avatarUrl: String = "",
)

@Serializable
data class NpMediaSummary(
    val tmdbId: Int = 0,
    val mediaType: String = "movie",
    val title: String = "",
    val originalTitle: String? = null,
    val overview: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val releaseYear: Int? = null,
    val runtimeMinutes: Int? = null,
    val tmdbRating: Double? = null,
    val genres: List<String> = emptyList(),
    val isAvailableInLibrary: Boolean = false,
    val jellyfinItemId: String? = null,
    val activeRequest: NpMediaRequest? = null,
    val friendsAverageRating: Double? = null,
    val friendsWatchedCount: Int = 0,
)

@Serializable
data class NpDiscoverHome(
    val tmdbConfigured: Boolean = false,
    val trending: List<NpMediaSummary> = emptyList(),
    val popularMovies: List<NpMediaSummary> = emptyList(),
    val popularSeries: List<NpMediaSummary> = emptyList(),
    val upcomingMovies: List<NpMediaSummary> = emptyList(),
    val topRatedMovies: List<NpMediaSummary> = emptyList(),
    val topRatedSeries: List<NpMediaSummary> = emptyList(),
)

@Serializable
data class NpMediaVideo(
    val key: String = "",
    val name: String = "",
    val site: String = "YouTube",
    val type: String = "Trailer",
    val url: String = "",
)

@Serializable
data class NpCastMember(
    val id: Int = 0,
    val name: String = "",
    val character: String? = null,
    val profileUrl: String? = null,
)

@Serializable
data class NpSeasonSummary(
    val seasonNumber: Int = 0,
    val name: String = "",
    val overview: String? = null,
    val episodeCount: Int = 0,
    val posterUrl: String? = null,
    val airDate: String? = null,
)

@Serializable
data class NpMediaRequest(
    val id: String = "",
    val media: NpMediaSummary = NpMediaSummary(),
    val requestedBy: NpUserSummary = NpUserSummary(),
    val note: String? = null,
    val status: String = "pending",
    val adminNote: String? = null,
    val fulfilledJellyfinItemId: String? = null,
    val voteCount: Int = 0,
    val hasMyVote: Boolean = false,
    val voters: List<NpUserSummary> = emptyList(),
    val createdAtUtc: String = "",
)

@Serializable
data class NpWatchParticipant(
    val user: NpUserSummary = NpUserSummary(),
    val status: String = "confirmed",
    val rating: Double? = null,
    val reviewText: String? = null,
    val hasSpoiler: Boolean = false,
    val liked: Boolean = false,
)

@Serializable
data class NpWatchSession(
    val id: String = "",
    val creator: NpUserSummary = NpUserSummary(),
    val media: NpMediaSummary = NpMediaSummary(),
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val watchedAtUtc: String = "",
    val location: String? = null,
    val isRewatch: Boolean = false,
    val isGroupSession: Boolean = false,
    val participants: List<NpWatchParticipant> = emptyList(),
    val createdAtUtc: String = "",
)

@Serializable
data class NpFriendRatingSummary(
    val user: NpUserSummary = NpUserSummary(),
    val rating: Double? = null,
    val reviewText: String? = null,
    val hasSpoiler: Boolean = false,
    val liked: Boolean = false,
    val watchedAtUtc: String = "",
    val location: String? = null,
    val sessionId: String = "",
)

@Serializable
data class NpCatalogDetail(
    val media: NpMediaSummary = NpMediaSummary(),
    val tagline: String? = null,
    val status: String? = null,
    val certification: String? = null,
    val releaseDate: String? = null,
    val originalLanguage: String? = null,
    val budget: Long? = null,
    val revenue: Long? = null,
    val voteCount: Int? = null,
    val imdbId: String? = null,
    val numberOfSeasons: Int? = null,
    val numberOfEpisodes: Int? = null,
    val directors: List<String> = emptyList(),
    val writers: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val countries: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val cast: List<NpCastMember> = emptyList(),
    val trailers: List<NpMediaVideo> = emptyList(),
    val seasons: List<NpSeasonSummary> = emptyList(),
    val recommendations: List<NpMediaSummary> = emptyList(),
    val similar: List<NpMediaSummary> = emptyList(),
    val inMyWatchlist: Boolean = false,
    val myLatestRating: Double? = null,
    val myWatchCount: Int = 0,
    val friendsSessions: List<NpWatchSession> = emptyList(),
    val friendsRatings: List<NpFriendRatingSummary> = emptyList(),
)

@Serializable
data class NpPendingWatchPrompt(
    val id: String = "",
    val tmdbId: Int = 0,
    val mediaType: String = "movie",
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val title: String = "",
    val posterUrl: String? = null,
    val jellyfinItemId: String? = null,
    val finishedAtUtc: String = "",
    val sessionId: String? = null,
    val location: String? = null,
    val companionsSummary: String? = null,
)

@Serializable
data class NpActiveWatchRoom(
    val deviceId: String = "",
    val deviceName: String? = null,
    val locationLabel: String = "",
    val isCustomLocation: Boolean = false,
    val isActive: Boolean = false,
    val companionUserIds: List<String> = emptyList(),
    val companions: List<NpUserSummary> = emptyList(),
)

@Serializable
data class NpUpdateWatchRoomRequest(
    val deviceId: String? = null,
    val deviceName: String? = null,
    val clientName: String? = null,
    val customLocationName: String? = null,
    val companionUserIds: List<String> = emptyList(),
)

@Serializable
data class NpActivityFeedItem(
    val id: String = "",
    val actor: NpUserSummary = NpUserSummary(),
    val eventType: String = "",
    val targetId: String = "",
    val media: NpMediaSummary? = null,
    val session: NpWatchSession? = null,
    val request: NpMediaRequest? = null,
    val createdAtUtc: String = "",
)

@Serializable
data class NpNotificationItem(
    val id: String = "",
    val type: String = "",
    val title: String = "",
    val body: String = "",
    val actionUrl: String? = null,
    val posterUrl: String? = null,
    val referenceId: String? = null,
    val isRead: Boolean = false,
    val createdAtUtc: String = "",
)

@Serializable
data class NpNotificationListResponse(
    val unreadCount: Int = 0,
    val items: List<NpNotificationItem> = emptyList(),
)

@Serializable
data class NpCreateSessionRequest(
    val tmdbId: Int,
    val mediaType: String,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val jellyfinItemId: String? = null,
    val location: String? = null,
    val companionUserIds: List<String> = emptyList(),
    val rating: Double? = null,
    val reviewText: String? = null,
    val hasSpoiler: Boolean = false,
    val liked: Boolean = false,
    val dismissPromptId: String? = null,
    val fallbackTitle: String? = null,
    val fallbackPosterPath: String? = null,
    val fallbackReleaseYear: Int? = null,
)

@Serializable
data class NpRateSessionRequest(
    val rating: Double? = null,
    val reviewText: String? = null,
    val hasSpoiler: Boolean = false,
    val liked: Boolean = false,
)

@Serializable
data class NpCreateMediaRequest(
    val tmdbId: Int,
    val mediaType: String,
    val note: String? = null,
)

@Serializable
data class NpWatchlistToggleResult(
    val inWatchlist: Boolean = false,
)
