package app.mashhad.player.data

import android.net.Uri

/** One video that already lives on the phone. */
data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val folder: String,
    val addedAtSeconds: Long,
)
