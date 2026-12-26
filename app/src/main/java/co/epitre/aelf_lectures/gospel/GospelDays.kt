package co.epitre.aelf_lectures.gospel

import co.epitre.aelf_lectures.lectures.data.AelfDate

/** Which Gospels are still to be read. The days are ISO dates: they sort like the days themselves. */
object GospelDays {
    /** Nobody wants to be told about hundreds of texts after a long absence */
    const val MAX_UNREAD = 30

    /** How many days in a row without reading before saying something */
    const val STREAK_TO_NOTIFY = 2

    fun parse(iso: String): AelfDate? {
        val chunks = iso.split("-").map { it.toIntOrNull() ?: return null }
        return if (chunks.size == 3) AelfDate(chunks[0], chunks[1] - 1, chunks[2]) else null
    }

    /**
     * The Gospels of the past days which were not read, the most recent one first. Today is not
     * there: there is still time.
     */
    fun unread(today: String, since: String, read: Set<String>, max: Int = MAX_UNREAD): List<String> =
        previousDays(today, max).takeWhile { it >= since }.filter { it !in read }.toList()

    /** How many days went by, up to yesterday, since the last Gospel */
    fun streak(today: String, since: String, read: Set<String>): Int =
        previousDays(today, MAX_UNREAD).takeWhile { it >= since && it !in read }.count()

    private fun previousDays(today: String, max: Int): Sequence<String> {
        val day = parse(today) ?: return emptySequence()
        return (1..max).asSequence().map {
            day.add(java.util.Calendar.DAY_OF_YEAR, -1)
            day.toIsoString()
        }
    }
}
