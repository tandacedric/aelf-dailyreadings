package co.epitre.aelf_lectures.reminders

import co.epitre.aelf_lectures.lectures.data.OfficeTypes
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

enum class ReminderKind(val title: String, val what: OfficeTypes?, val defaultHour: Int) {
    GOSPEL("Évangile du jour", OfficeTypes.MESSE, 8),
    MASS("Messe du jour", OfficeTypes.MESSE, 9),
    READINGS("Office des lectures", OfficeTypes.LECTURES, 7),
    LAUDS("Laudes", OfficeTypes.LAUDES, 7),
    TERCE("Tierce", OfficeTypes.TIERCE, 10),
    SEXT("Sexte", OfficeTypes.SEXTE, 12),
    NONE("None", OfficeTypes.NONE, 15),
    VESPERS("Vêpres", OfficeTypes.VEPRES, 18),
    COMPLINE("Complies", OfficeTypes.COMPLIES, 21),
    TO_READ("Ma liste à lire", null, 20),
    UNREAD("Évangiles pas encore lus", null, 19),
    SHARE("Partager l’Évangile", null, 9);

    /** These ones stay silent when there is nothing to say */
    val condition: String?
        get() = when (this) {
            GOSPEL -> "Seulement si tu ne l’as pas encore lu"
            TO_READ -> "Seulement s’il reste des textes à lire"
            UNREAD -> "Après 2 jours sans lire l’Évangile"
            SHARE -> "Seulement si tu ne l’as pas encore partagé"
            else -> null
        }
}

data class Reminder(
    val id: Int,
    val kind: ReminderKind,
    val hour: Int,
    val minute: Int,
    /** Days of the week, as defined by [Calendar.DAY_OF_WEEK] */
    val days: Set<Int> = ALL_DAYS,
    val isEnabled: Boolean = true
) {
    /** Ex: "8 h 05" */
    val timeLabel: String get() = "$hour h ${String.format(Locale.US, "%02d", minute)}"

    val daysLabel: String
        get() = when (days) {
            ALL_DAYS -> "Tous les jours"
            WEEK_DAYS -> "Du lundi au vendredi"
            WEEK_END -> "Samedi et dimanche"
            else -> ORDERED_DAYS.filter { it in days }.joinToString(", ") { DAY_NAMES.getValue(it) }
                .replaceFirstChar { it.uppercase() }
        }

    /** Next time to ring, strictly after "now". Null if there is no such day. */
    fun nextTrigger(now: Calendar): Calendar? {
        if (days.isEmpty()) {
            return null
        }
        for (offset in 0..7) {
            val candidate = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (candidate.after(now) && candidate.get(Calendar.DAY_OF_WEEK) in days) {
                return candidate
            }
        }
        return null
    }

    /** Is there another reminder of the same kind earlier in the day ? */
    fun comesAgain(all: List<Reminder>, dayOfWeek: Int): Boolean = all.any {
        it.isEnabled && it.kind == kind && it.id != id && dayOfWeek in it.days && it.minuteOfDay < minuteOfDay
    }

    val minuteOfDay: Int get() = hour * 60 + minute

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("kind", kind.name)
        .put("hour", hour)
        .put("minute", minute)
        .put("days", JSONArray(days.sorted()))
        .put("enabled", isEnabled)

    companion object {
        /** From monday to sunday */
        val ORDERED_DAYS = listOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
            Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
        )
        val ALL_DAYS = ORDERED_DAYS.toSet()
        val WEEK_END = setOf(Calendar.SATURDAY, Calendar.SUNDAY)
        val WEEK_DAYS = ALL_DAYS - WEEK_END

        val DAY_NAMES = mapOf(
            Calendar.MONDAY to "lundi", Calendar.TUESDAY to "mardi", Calendar.WEDNESDAY to "mercredi",
            Calendar.THURSDAY to "jeudi", Calendar.FRIDAY to "vendredi", Calendar.SATURDAY to "samedi",
            Calendar.SUNDAY to "dimanche"
        )

        fun fromJson(json: JSONObject): Reminder {
            val days = json.getJSONArray("days")
            return Reminder(
                id = json.getInt("id"),
                kind = ReminderKind.valueOf(json.getString("kind")),
                hour = json.getInt("hour"),
                minute = json.getInt("minute"),
                days = (0 until days.length()).map { days.getInt(it) }.toSet(),
                isEnabled = json.getBoolean("enabled")
            )
        }

        fun listToJson(reminders: List<Reminder>): String =
            JSONArray(reminders.map { it.toJson() }).toString()

        /** Invalid reminders are ignored: better lose one of them than all of them */
        fun listFromJson(json: String?): List<Reminder> {
            if (json.isNullOrEmpty()) {
                return emptyList()
            }
            return try {
                val array = JSONArray(json)
                (0 until array.length()).mapNotNull { index ->
                    try {
                        fromJson(array.getJSONObject(index))
                    } catch (e: JSONException) {
                        null
                    } catch (e: IllegalArgumentException) {
                        null
                    }
                }
            } catch (e: JSONException) {
                emptyList()
            }
        }
    }
}
