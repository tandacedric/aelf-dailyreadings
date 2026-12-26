package co.epitre.aelf_lectures.shell

/** Links to the screens which only exist in the application. */
object Links {
    private const val BASE = "aelf://app.epitre.co"
    const val HOME = "$BASE/home"
    const val PRAY = "$BASE/pray"
    const val NOTES = "$BASE/notes"
    const val LIBRARY = "$BASE/library"
    const val REMINDERS = "$BASE/reminders"

    /** The Gospels of the last days which were not read */
    const val UNREAD = "$BASE/unread"
    const val VOICE = "$BASE/voice"
    const val APPEARANCE = "$BASE/appearance"
    const val MOOD = "$BASE/mood"
    const val BIBLE = "https://www.aelf.org/bible/home"

    fun note(id: Long) = "$NOTES/$id"

    /** Open the note and speak at once */
    fun noteToDictate(id: Long) = "${note(id)}?start=dictate"

    fun noteToRecord(id: Long) = "${note(id)}?start=record"

    fun mood(id: String) = "$MOOD/$id"
}
