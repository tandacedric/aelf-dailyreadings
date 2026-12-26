package co.epitre.aelf_lectures.pray

import androidx.compose.ui.graphics.vector.ImageVector
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.lectures.data.OfficeTypes
import co.epitre.aelf_lectures.ui.Huge
import java.util.Calendar

/** The offices, as they follow each other during the day, in plain words. */
enum class Hour(val what: OfficeTypes, val title: String, val moment: String, val invitation: String, val fromHour: Int) {
    READINGS(OfficeTypes.LECTURES, "Office des lectures", "À toute heure", "Prendre le temps d’une longue lecture", 3),
    LAUDS(OfficeTypes.LAUDES, "Laudes", "Au lever du jour", "Commencer la journée par la louange", 6),
    TERCE(OfficeTypes.TIERCE, "Tierce", "Dans la matinée", "Une courte pause avant la suite", 9),
    SEXT(OfficeTypes.SEXTE, "Sexte", "À midi", "Reprendre souffle au milieu du jour", 12),
    NONE(OfficeTypes.NONE, "None", "Dans l’après-midi", "Un instant pour tenir bon", 14),
    VESPERS(OfficeTypes.VEPRES, "Vêpres", "Le soir", "Remercier pour la journée qui s’achève", 17),
    COMPLINE(OfficeTypes.COMPLIES, "Complies", "Avant de dormir", "Déposer sa journée et s’endormir en paix", 21);

    companion object {
        /** After midnight, the night still belongs to the compline of the day before. */
        fun at(hour: Int): Hour = entries.lastOrNull { hour >= it.fromHour } ?: COMPLINE

        fun of(what: OfficeTypes): Hour? = entries.firstOrNull { it.what == what }

        /** Date of the office to pray now */
        fun currentDate(now: AelfDate = AelfDate()): AelfDate {
            if (now.get(Calendar.HOUR_OF_DAY) < READINGS.fromHour) {
                return AelfDate(now.timeInMillis).apply { add(Calendar.DAY_OF_YEAR, -1) }
            }
            return now
        }
    }
}

val Hour.icon: ImageVector
    get() = when (this) {
        Hour.READINGS -> Huge.Bible
        Hour.LAUDS -> Huge.Sunrise
        Hour.TERCE, Hour.SEXT, Hour.NONE -> Huge.Clock
        Hour.VESPERS -> Huge.Sunset
        Hour.COMPLINE -> Huge.Moon
    }
