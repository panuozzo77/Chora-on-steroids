package com.craftworks.music.data.datasource.trending

import androidx.media3.common.MediaItem
import com.craftworks.music.managers.settings.MediaProviderSettingsManager
import com.craftworks.music.providers.trending.TrendingProvider
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrendingDataSource @Inject constructor(
    private val trendingProvider: TrendingProvider,
    private val mediaProviderSettingsManager: MediaProviderSettingsManager
) {
    suspend fun isTrendingEnabled(): Boolean {
        return mediaProviderSettingsManager.trendingEnabledFlow.first()
    }

    suspend fun getTrendingSongs(limit: Int = 50): List<MediaItem> {
        if (!isTrendingEnabled()) return emptyList()
        return trendingProvider.getTrendingSongs(limit)
    }

    suspend fun getTrendingAlbums(limit: Int = 50): List<MediaItem> {
        if (!isTrendingEnabled()) return emptyList()
        return trendingProvider.getTrendingAlbums(limit)
    }

    suspend fun searchTrendingSongs(query: String): List<MediaItem> {
        if (!isTrendingEnabled()) return emptyList()
        return trendingProvider.searchTrendingSongs(query)
    }

    suspend fun searchTrendingAlbums(query: String): List<MediaItem> {
        if (!isTrendingEnabled()) return emptyList()
        return trendingProvider.searchTrendingAlbums(query)
    }

    suspend fun getTrendingAlbum(albumId: String): List<MediaItem>? {
        // We always allow retrieving tracks of an album even if the provider is disabled globally,
        // so that selected/cached albums still function properly.
        return trendingProvider.getTrendingAlbum(albumId)
    }

    suspend fun getTrendingSong(songId: String): MediaItem? {
        return trendingProvider.getTrendingSong(songId)
    }
}
