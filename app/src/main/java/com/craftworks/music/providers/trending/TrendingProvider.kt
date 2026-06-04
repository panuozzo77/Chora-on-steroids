package com.craftworks.music.providers.trending

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class DeezerChartResponse(
    val tracks: DeezerTrackListData? = null,
    val albums: DeezerAlbumListData? = null
)

@Serializable
data class DeezerTrackListData(
    val data: List<DeezerTrack> = emptyList()
)

@Serializable
data class DeezerAlbumListData(
    val data: List<DeezerAlbum> = emptyList()
)

@Serializable
data class DeezerTrack(
    val id: Long,
    val title: String,
    val duration: Int,
    val preview: String? = "",
    val artist: DeezerArtist,
    val album: DeezerAlbumShort? = null,
    @SerialName("track_position") val trackPosition: Int? = 0
)

@Serializable
data class DeezerArtist(
    val id: Long,
    val name: String
)

@Serializable
data class DeezerAlbumShort(
    val id: Long,
    val title: String,
    @SerialName("cover_medium") val coverMedium: String? = "",
    val cover: String? = ""
)

@Serializable
data class DeezerAlbum(
    val id: Long,
    val title: String,
    @SerialName("cover_medium") val coverMedium: String? = "",
    val cover: String? = "",
    val artist: DeezerArtist
)

@Serializable
data class DeezerAlbumDetails(
    val id: Long,
    val title: String,
    @SerialName("cover_medium") val coverMedium: String? = "",
    val cover: String? = "",
    @SerialName("release_date") val releaseDate: String? = "",
    val artist: DeezerArtist,
    @SerialName("nb_tracks") val nbTracks: Int? = 0,
    val duration: Int? = 0
)

@Singleton
class TrendingProvider @Inject constructor() {
    private val jsonConfig = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(jsonConfig)
        }
    }

    private val baseUrl = "https://api.deezer.com"

    suspend fun getTrendingSongs(limit: Int = 50): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val responseText = client.get("$baseUrl/chart/0/tracks?limit=$limit").bodyAsText()
            val parsed = jsonConfig.decodeFromString<DeezerTrackListData>(responseText)
            parsed.data.map { it.toMediaItem() }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun getTrendingAlbums(limit: Int = 50): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val responseText = client.get("$baseUrl/chart/0/albums?limit=$limit").bodyAsText()
            val parsed = jsonConfig.decodeFromString<DeezerAlbumListData>(responseText)
            parsed.data.map { it.toMediaItem() }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun searchTrendingSongs(query: String, limit: Int = 50): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val responseText = client.get("$baseUrl/search?q=${query}&limit=$limit").bodyAsText()
            val parsed = jsonConfig.decodeFromString<DeezerTrackListData>(responseText)
            parsed.data.map { it.toMediaItem() }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun searchTrendingAlbums(query: String, limit: Int = 50): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val responseText = client.get("$baseUrl/search/album?q=${query}&limit=$limit").bodyAsText()
            val parsed = jsonConfig.decodeFromString<DeezerAlbumListData>(responseText)
            parsed.data.map { it.toMediaItem() }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun getTrendingAlbum(albumId: String): List<MediaItem>? = withContext(Dispatchers.IO) {
        try {
            val cleanId = albumId.removePrefix("Trending_")
            val albumResponseText = client.get("$baseUrl/album/$cleanId").bodyAsText()
            val albumDetails = jsonConfig.decodeFromString<DeezerAlbumDetails>(albumResponseText)

            val tracksResponseText = client.get("$baseUrl/album/$cleanId/tracks").bodyAsText()
            val tracksList = jsonConfig.decodeFromString<DeezerTrackListData>(tracksResponseText)

            val albumMediaItem = albumDetails.toMediaItem()
            val year = albumDetails.releaseDate?.split("-")?.firstOrNull()?.toIntOrNull() ?: 0
            val trackMediaItems = tracksList.data.map {
                it.toMediaItem(
                    overrideAlbumTitle = albumDetails.title,
                    overrideCoverMedium = albumDetails.coverMedium ?: albumDetails.cover,
                    overrideYear = year
                )
            }

            listOf(albumMediaItem) + trackMediaItems
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun getTrendingSong(songId: String): MediaItem? = withContext(Dispatchers.IO) {
        try {
            val cleanId = songId.removePrefix("Trending_")
            val responseText = client.get("$baseUrl/track/$cleanId").bodyAsText()
            val track = jsonConfig.decodeFromString<DeezerTrack>(responseText)
            track.toMediaItem(
                overrideAlbumTitle = track.album?.title,
                overrideCoverMedium = track.album?.coverMedium ?: track.album?.cover
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun DeezerTrack.toMediaItem(
        overrideAlbumTitle: String? = null,
        overrideCoverMedium: String? = null,
        overrideYear: Int? = 0
    ): MediaItem {
        val trendingSongId = "Trending_${id}"
        val albumTitle = overrideAlbumTitle ?: album?.title ?: "Trending Single"
        val artworkUriString = overrideCoverMedium ?: album?.coverMedium ?: album?.cover ?: ""
        val artworkUri = if (artworkUriString.isNotEmpty()) artworkUriString.toUri() else "".toUri()
        val mediaUriString = preview ?: ""
        val mediaUri = if (mediaUriString.isNotEmpty()) mediaUriString.toUri() else "".toUri()

        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist.name)
            .setAlbumTitle(albumTitle)
            .setArtworkUri(artworkUri)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setDurationMs(duration.toLong() * 1000)
            .setTrackNumber(trackPosition ?: 0)
            .setRecordingYear(overrideYear ?: 0)
            .setExtras(Bundle().apply {
                putString("navidromeID", trendingSongId)
                putString("lyricsArtist", artist.name)
                putInt("duration", duration)
                putString("format", "mp3")
                putLong("bitrate", 128)
                putBoolean("isRadio", false)
            })
            .build()

        return MediaItem.Builder()
            .setMediaId(mediaUriString)
            .setUri(mediaUri)
            .setMediaMetadata(mediaMetadata)
            .build()
    }

    private fun DeezerAlbum.toMediaItem(): MediaItem {
        val trendingAlbumId = "Trending_${id}"
        val artworkUri = if (!coverMedium.isNullOrEmpty()) coverMedium.toUri() else if (!cover.isNullOrEmpty()) cover.toUri() else "".toUri()
        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist.name)
            .setAlbumTitle(title)
            .setAlbumArtist(artist.name)
            .setArtworkUri(artworkUri)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_ALBUM)
            .setExtras(Bundle().apply {
                putString("navidromeID", trendingAlbumId)
            })
            .build()

        return MediaItem.Builder()
            .setMediaId(trendingAlbumId)
            .setMediaMetadata(mediaMetadata)
            .build()
    }

    private fun DeezerAlbumDetails.toMediaItem(): MediaItem {
        val trendingAlbumId = "Trending_${id}"
        val artworkUri = if (!coverMedium.isNullOrEmpty()) coverMedium.toUri() else if (!cover.isNullOrEmpty()) cover.toUri() else "".toUri()
        val year = releaseDate?.split("-")?.firstOrNull()?.toIntOrNull() ?: 0
        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist.name)
            .setAlbumTitle(title)
            .setAlbumArtist(artist.name)
            .setArtworkUri(artworkUri)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_ALBUM)
            .setDurationMs((duration ?: 0).toLong() * 1000)
            .setRecordingYear(year)
            .setExtras(Bundle().apply {
                putString("navidromeID", trendingAlbumId)
            })
            .build()

        return MediaItem.Builder()
            .setMediaId(trendingAlbumId)
            .setMediaMetadata(mediaMetadata)
            .build()
    }
}
