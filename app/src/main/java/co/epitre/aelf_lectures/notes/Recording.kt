package co.epitre.aelf_lectures.notes

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

/** A voice note */
data class Recording(
    val fileName: String,
    val durationMs: Long,
    /** Loudness along the recording, from 0 to 100 */
    val peaks: List<Int>,
    val createdAt: Long
) {
    val durationLabel: String get() = formatDuration(durationMs)

    fun file(context: Context) = File(folder(context), fileName)

    companion object {
        const val PEAKS = 44

        // Do not draw the noise of a silent room as if it were a voice
        private const val QUIET = 15

        /** Left out of the cloud backup, see "backup_rules.xml": it is limited to a few megabytes */
        fun folder(context: Context) = File(context.filesDir, "recordings").apply { mkdirs() }

        fun formatDuration(ms: Long): String {
            val seconds = (ms + 500) / 1000
            return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
        }

        /** Keep the same number of bars, whatever the duration */
        fun toPeaks(levels: List<Int>): List<Int> {
            if (levels.isEmpty()) {
                return emptyList()
            }
            val loudest = levels.max().coerceAtLeast(QUIET)
            return List(PEAKS) { index ->
                val from = index * levels.size / PEAKS
                val to = ((index + 1) * levels.size / PEAKS).coerceAtLeast(from + 1)
                levels.subList(from, to).max() * 100 / loudest
            }
        }

        fun toJson(recordings: List<Recording>): String? {
            if (recordings.isEmpty()) {
                return null
            }
            val array = JSONArray()
            recordings.forEach {
                array.put(
                    JSONObject()
                        .put("file", it.fileName)
                        .put("duration", it.durationMs)
                        .put("peaks", it.peaks.joinToString(","))
                        .put("created_at", it.createdAt)
                )
            }
            return array.toString()
        }

        fun fromJson(json: String?): List<Recording> = try {
            val array = JSONArray(json ?: "[]")
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                Recording(
                    fileName = item.getString("file"),
                    durationMs = item.getLong("duration"),
                    peaks = item.getString("peaks").split(',').mapNotNull { it.toIntOrNull() },
                    createdAt = item.getLong("created_at")
                )
            }
        } catch (e: JSONException) {
            emptyList()
        }
    }
}
