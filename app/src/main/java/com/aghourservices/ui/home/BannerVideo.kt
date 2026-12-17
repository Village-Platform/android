package com.aghourservices.ui.home

import android.content.Context
import android.net.ConnectivityManager
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import java.io.File

/**
 * A banner video starts by itself only on Wi-Fi (an unmetered network) with Data Saver off.
 * Many people here are on prepaid mobile data: a clip that loops on every Home visit would eat it.
 * On mobile data the banner shows its image with a play button instead.
 */
internal fun autoplayBannerVideo(videoUrl: String?, metered: Boolean, dataSaver: Boolean): Boolean =
    !videoUrl.isNullOrBlank() && !metered && !dataSaver

/** The banner's text under its image, or null when the dashboard left it empty. */
internal fun bannerDescription(description: String?): String? = description?.trim()?.takeIf { it.isNotEmpty() }

/** Reads the phone's network: true when a video may start without being asked. */
internal fun Context.mayAutoplayVideo(videoUrl: String?): Boolean {
    val cm = getSystemService(ConnectivityManager::class.java)
    val metered = cm?.isActiveNetworkMetered ?: true
    val dataSaver = cm?.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
    return autoplayBannerVideo(videoUrl, metered, dataSaver)
}

/**
 * Banner clips kept on the phone (50 MB, least recently used goes first), so a banner seen
 * yesterday doesn't download again, and the next loop of a clip is free. One cache per folder per
 * process is a SimpleCache rule, hence the single instance.
 */
@OptIn(UnstableApi::class)
private object BannerVideoCache {
    @Volatile private var cache: SimpleCache? = null

    fun get(context: Context): SimpleCache = cache ?: synchronized(this) {
        cache ?: SimpleCache(
            File(context.cacheDir, "banner-videos"),
            LeastRecentlyUsedCacheEvictor(50L * 1024 * 1024),
            StandaloneDatabaseProvider(context.applicationContext),
        ).also { cache = it }
    }
}

/**
 * One banner's video, muted, filling the banner (cropped like the image). [poster] shows until
 * the first frame, and stays if the clip can't play. [loop] repeats it forever (a lone banner);
 * otherwise [onEnded] fires at the end so the carousel can move on. The player exists only while
 * this composable does (the carousel shows it on the current page only), pauses with the screen,
 * and is released when it leaves.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun BannerVideo(
    url: String,
    loop: Boolean,
    onEnded: () -> Unit,
    modifier: Modifier = Modifier,
    poster: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val ended by rememberUpdatedState(onEnded)
    val player = remember(url) {
        // Rails streams Active Storage files chunked, without Content-Length, and ExoPlayer won't
        // cache a download of unknown length. Asking for "bytes=0-" gets a 206 whose Content-Range
        // carries the size, so the clip is cached. Seeks still send their own Range (it overrides).
        val http = DefaultHttpDataSource.Factory().setDefaultRequestProperties(mapOf("Range" to "bytes=0-"))
        val upstream = DefaultDataSource.Factory(context, http)
        val cached = CacheDataSource.Factory()
            .setCache(BannerVideoCache.get(context))
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cached))
            .build()
            .apply {
                volume = 0f
                setMediaItem(MediaItem.fromUri(url))
                prepare()
            }
    }
    LaunchedEffect(player, loop) { player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) ended()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    // Plays while the screen is in front; pauses when the user leaves it or the app.
    LifecycleResumeEffect(player) {
        player.play()
        onPauseOrDispose { player.pause() }
    }
    ContentFrame(
        player = player,
        modifier = modifier,
        surfaceType = SURFACE_TYPE_TEXTURE_VIEW, // a SurfaceView would ignore the banner's rounded corners
        contentScale = ContentScale.Crop,
        shutter = poster,
    )
}
