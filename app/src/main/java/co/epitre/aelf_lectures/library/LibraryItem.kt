package co.epitre.aelf_lectures.library

enum class ItemKind { READING, CHAPTER, PASSAGE }

/** Something the reader wants to keep, along with its text: it remains readable offline. */
data class LibraryItem(
    val key: String,
    val kind: ItemKind,
    val title: String,
    /** Where it comes from. Ex: "Messe du samedi 26 décembre" */
    val source: String,
    val reference: String?,
    val text: String,
    val uri: String,
    val isFavorite: Boolean = false,
    val isToRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** When it was read, for the "to read" list only */
    val doneAt: Long? = null
) {
    /** Text to share or copy: title, reference and content */
    fun toShareText(): String {
        val header = if (reference.isNullOrEmpty() || title.contains(reference)) title else "$title ($reference)"
        return "$header\n\n$text"
    }

    companion object {
        /** A passage is identified by its text: the same page may have many of them. */
        fun passageKey(uri: String, text: String): String = "$uri|" + Integer.toHexString(text.hashCode())
    }
}
