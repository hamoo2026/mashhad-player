package app.mashhad.player.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.playbackDataStore by preferencesDataStore(name = "mashhad_playback")

/**
 * Remembers where each video stopped and which speed the viewer prefers.
 * Positions are kept as "mediaId:millis" pairs, newest 200 only.
 */
class PlaybackStore(private val context: Context) {

    private val positionsKey = stringPreferencesKey("positions")
    private val speedKey = floatPreferencesKey("speed")

    val speedFlow = context.playbackDataStore.data.map { it[speedKey] ?: 1f }

    suspend fun speed(): Float = speedFlow.first()

    suspend fun setSpeed(value: Float) {
        context.playbackDataStore.edit { it[speedKey] = value }
    }

    suspend fun positions(): Map<Long, Long> =
        parse(context.playbackDataStore.data.first()[positionsKey])

    suspend fun positionFor(mediaId: Long): Long = positions()[mediaId] ?: 0L

    suspend fun savePosition(mediaId: Long, positionMs: Long) {
        context.playbackDataStore.edit { prefs ->
            val map = parse(prefs[positionsKey]).toMutableMap()
            if (positionMs < MIN_KEEP_MS) {
                map.remove(mediaId)
            } else {
                map[mediaId] = positionMs
            }
            val trimmed = map.entries
                .sortedByDescending { it.value }
                .take(MAX_ENTRIES)
                .joinToString(",") { "${it.key}:${it.value}" }
            prefs[positionsKey] = trimmed
        }
    }

    private fun parse(raw: String?): Map<Long, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<Long, Long>()
        raw.split(',').forEach { entry ->
            val parts = entry.split(':')
            if (parts.size == 2) {
                val id = parts[0].toLongOrNull()
                val ms = parts[1].toLongOrNull()
                if (id != null && ms != null) out[id] = ms
            }
        }
        return out
    }

    private companion object {
        const val MAX_ENTRIES = 200
        const val MIN_KEEP_MS = 3_000L
    }
}
