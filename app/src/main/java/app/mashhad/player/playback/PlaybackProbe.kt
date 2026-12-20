package app.mashhad.player.playback

/**
 * A tiny, dependency-free mirror of the live player state.
 * The player screen publishes to it every few hundred milliseconds, which lets
 * an instrumented test assert that real playback is advancing on a device.
 */
object PlaybackProbe {
    @Volatile
    var isPlaying: Boolean = false
        private set

    @Volatile
    var positionMs: Long = 0L
        private set

    @Volatile
    var title: String? = null
        private set

    fun report(title: String?, playing: Boolean, positionMs: Long) {
        this.title = title
        this.isPlaying = playing
        this.positionMs = positionMs
    }

    fun reset() {
        isPlaying = false
        positionMs = 0L
        title = null
    }
}
