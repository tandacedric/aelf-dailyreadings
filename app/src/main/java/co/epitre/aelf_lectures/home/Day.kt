package co.epitre.aelf_lectures.home

import android.content.Context
import android.util.Log
import androidx.annotation.WorkerThread
import co.epitre.aelf_lectures.lectures.data.AelfDate
import co.epitre.aelf_lectures.lectures.data.LecturesController
import co.epitre.aelf_lectures.lectures.data.OfficeTypes
import co.epitre.aelf_lectures.lectures.data.office.Lecture
import co.epitre.aelf_lectures.lectures.data.office.Office
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.library.Readings
import co.epitre.aelf_lectures.speech.SpeechText
import co.epitre.aelf_lectures.speech.SpeechTrack
import co.epitre.aelf_lectures.ui.LiturgicalColor
import java.io.IOException

data class Celebration(val name: String, val degree: String?, val color: LiturgicalColor?)

data class DayReading(
    val shortTitle: String,
    val longTitle: String?,
    val excerpt: String,
    val item: LibraryItem,
    val track: SpeechTrack
)

/** What is needed to present a day: what is celebrated, and the readings of the mass. */
data class Day(
    val date: AelfDate,
    val name: String,
    /** Ex: "Année B · Semaine Ⅱ" */
    val details: String,
    val celebrations: List<Celebration>,
    val readings: List<DayReading>
) {
    val gospel: DayReading? get() = readings.lastOrNull { it.shortTitle == "Évangile" }
    val color: LiturgicalColor? get() = celebrations.firstNotNullOfOrNull { it.color }
}

object DayLoader {
    private const val TAG = "DayLoader"

    /** Returns null when the day can not be loaded. */
    @WorkerThread
    fun load(context: Context, date: AelfDate, useCache: Boolean = true): Day? {
        val office = loadOffice(context, OfficeTypes.MESSE, date, useCache) ?: return null
        return toDay(context, date, office)
    }

    @WorkerThread
    fun loadOffice(context: Context, what: OfficeTypes, date: AelfDate, useCache: Boolean = true): Office? {
        val controller = LecturesController.getInstance(context.applicationContext)
        fun tryLoad(useCache: Boolean): Office? = try {
            controller.loadLectures(what, date, useCache)
        } catch (e: IOException) {
            Log.w(TAG, "Failed to load ${what.urlName()} for ${date.toIsoString()}", e)
            null
        }

        var office = tryLoad(useCache)
        val region = office?.informations?.region
        if (useCache && region != null && region != Readings.region(context)) {
            // Loaded before the reader changed their region
            office = tryLoad(false) ?: office
        }
        // An office without information is an error message
        return office?.takeIf { it.informations != null }
    }

    private fun toDay(context: Context, date: AelfDate, office: Office): Day {
        val informations = office.informations
        val celebrations = informations.liturgyOptions.map {
            Celebration(capitalize(it.name.orEmpty()), it.degree?.takeIf(String::isNotBlank), LiturgicalColor.fromKey(it.color))
        }
        val details = listOfNotNull(
            informations.liturgicalYear?.let { "Année ${capitalize(it)}" },
            informations.romanPsalterWeek?.let { "Semaine $it" }
        )
        return Day(
            date = date,
            name = capitalize(informations.liturgicalDay),
            details = details.joinToString(" · "),
            celebrations = celebrations,
            readings = massReadings(office).map { reading(context, OfficeTypes.MESSE, date, it) }
        )
    }

    /**
     * There may be many masses the same day, for Christmas for instance: keep the last one, which is
     * the mass of the day itself.
     */
    fun massReadings(office: Office): List<Lecture> {
        val lectures = office.lectures.map { it.get(0) }.filter { it.key != null && it.key != "navigation" }
        val massId = lectures.lastOrNull()?.key?.substringBefore('_') ?: return emptyList()
        return lectures.filter { it.key.substringBefore('_') == massId }
    }

    fun reading(context: Context, what: OfficeTypes, date: AelfDate, lecture: Lecture) = DayReading(
        shortTitle = Readings.shortTitle(lecture),
        longTitle = Readings.longTitle(lecture),
        excerpt = SpeechText.excerpt(lecture.toHtml()),
        item = Readings.item(context, what, date, lecture, 0),
        track = Readings.track(context, what, date, lecture, 0)
    )

    private fun capitalize(text: String): String = text.trim().replaceFirstChar { it.uppercase() }
}
