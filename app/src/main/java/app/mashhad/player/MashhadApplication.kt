package app.mashhad.player

import android.app.Application
import app.mashhad.player.data.MediaLibrary
import app.mashhad.player.data.PlaybackStore
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder

class MashhadApplication : Application(), ImageLoaderFactory {

    lateinit var library: MediaLibrary
        private set

    lateinit var playback: PlaybackStore
        private set

    override fun onCreate() {
        super.onCreate()
        library = MediaLibrary(this)
        playback = PlaybackStore(this)
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
}
