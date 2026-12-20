package app.mashhad.player.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Reads the videos MediaStore already knows about on this device.
 * Nothing is uploaded; the app has no network code at all.
 */
class MediaLibrary(private val context: Context) {

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    fun hasPermission(): Boolean = requiredPermissions().all { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    /** Emits the library now and again whenever MediaStore changes. */
    fun videos(): Flow<List<VideoItem>> = callbackFlow {
        trySend(query())
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(query())
            }
        }
        context.contentResolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            true,
            observer,
        )
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }.flowOn(Dispatchers.IO)

    suspend fun find(id: Long): VideoItem? = withContext(Dispatchers.IO) {
        query("${MediaStore.Video.Media._ID} = ?", arrayOf(id.toString())).firstOrNull()
    }

    private fun query(selection: String? = null, selectionArgs: Array<String>? = null): List<VideoItem> {
        if (!hasPermission()) return emptyList()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DATE_ADDED,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.Video.Media.RELATIVE_PATH)
        }

        val result = ArrayList<VideoItem>()
        val cursor = context.contentResolver.query(
            collection,
            projection.toTypedArray(),
            selection,
            selectionArgs,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        ) ?: return emptyList()

        cursor.use { c ->
            val idIndex = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameIndex = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
            val durationIndex = c.getColumnIndex(MediaStore.Video.Media.DURATION)
            val sizeIndex = c.getColumnIndex(MediaStore.Video.Media.SIZE)
            val bucketIndex = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val addedIndex = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)

            while (c.moveToNext()) {
                val id = c.getLong(idIndex)
                val fileName = if (nameIndex >= 0) c.getString(nameIndex) else null
                val displayName = fileName?.takeIf { it.isNotBlank() } ?: "video_$id"
                val title = displayName.substringBeforeLast('.', displayName)
                val folder = if (bucketIndex >= 0) c.getString(bucketIndex) else null
                result.add(
                    VideoItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        title = title,
                        durationMs = if (durationIndex >= 0) c.getLong(durationIndex) else 0L,
                        sizeBytes = if (sizeIndex >= 0) c.getLong(sizeIndex) else 0L,
                        folder = folder?.takeIf { it.isNotBlank() } ?: "Videos",
                        addedAtSeconds = if (addedIndex >= 0) c.getLong(addedIndex) else 0L,
                    ),
                )
            }
        }
        return result
    }
}
