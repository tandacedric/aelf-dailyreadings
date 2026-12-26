package co.epitre.aelf_lectures.notes

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import androidx.annotation.MainThread
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import co.epitre.aelf_lectures.library.LibraryItem
import co.epitre.aelf_lectures.ui.Huge
import java.util.concurrent.Executors

/** What a note is about. The order is the one of the screens. */
enum class NoteKind(val title: String, val invitation: String, val icon: ImageVector) {
    UNDERSTOOD("Ce que j’ai compris", "Aujourd’hui, j’ai compris que…", Huge.Idea),
    NOT_UNDERSTOOD("Ce que je n’ai pas compris", "Ce passage m’échappe parce que…", Huge.Question),
    TO_CLARIFY("À éclaircir", "J’aimerais demander, chercher, relire…", Huge.Search),
    MASS("Ma messe, ma journée", "Ce que j’ai vécu, ce que j’ai entendu, ce que je veux changer…", Huge.Church),
    FREE("Note libre", "Écris ce qui te vient…", Huge.Quill);

    /** Something remains to be found out */
    val isQuestion: Boolean get() = this == NOT_UNDERSTOOD || this == TO_CLARIFY
}

data class Note(
    val id: Long,
    val kind: NoteKind,
    /** Content with its formatting, written by "editor.js" */
    val html: String,
    /** Same content, without the formatting */
    val text: String,
    val sourceTitle: String? = null,
    val sourceReference: String? = null,
    val sourceUri: String? = null,
    val isClarified: Boolean = false,
    val recordings: List<Recording> = emptyList(),
    val createdAt: Long = id,
    val updatedAt: Long = id
) {
    val isBlank: Boolean get() = text.isBlank() && recordings.isEmpty()
    val isOpenQuestion: Boolean get() = kind.isQuestion && !isClarified

    /** The first line is the title */
    val title: String get() = text.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim()
        ?: if (recordings.isEmpty()) kind.title else "Note audio"
    val preview: String get() = text.trim().removePrefix(title).replace(Regex("\\s+"), " ").trim()

    val source: String? get() = listOfNotNull(sourceTitle, sourceReference?.takeIf { it !in sourceTitle.orEmpty() })
        .joinToString(" · ").ifEmpty { null }
}

/** The notebook. The notes never leave the phone, unless the reader shares them. */
object Notes {
    private const val TABLE = "notes"
    private const val ORPHAN_AGE_MS = 24 * 60 * 60 * 1000L

    var items by mutableStateOf<List<Note>>(emptyList())
        private set

    var isLoaded by mutableStateOf(false)
        private set

    private val mainThread = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private var helper: NotesHelper? = null

    val openQuestions: List<Note> get() = items.filter { it.isOpenQuestion }

    @JvmStatic
    fun load(context: Context) {
        val app = context.applicationContext
        executor.execute {
            deleteAbandoned(app)
            val loaded = query(app)
            deleteOrphans(app, loaded)
            mainThread.post {
                // Keep what may have been written in the meantime
                val known = items.map { it.id }.toSet()
                items = (items + loaded.filter { it.id !in known }).sortedByDescending { it.createdAt }
                isLoaded = true
            }
        }
    }

    fun find(id: Long): Note? = items.firstOrNull { it.id == id }

    fun about(uri: String?): List<Note> = if (uri == null) emptyList() else items.filter { it.sourceUri == uri }

    /** The note is stored at once: nothing is lost, even when the phone closes the application. */
    @MainThread
    fun create(context: Context, kind: NoteKind, about: LibraryItem? = null, quote: String? = null): Note {
        val now = System.currentTimeMillis()
        val quoteText = quote?.trim().orEmpty()
        val note = Note(
            id = now,
            kind = kind,
            html = if (quoteText.isEmpty()) "" else "<blockquote>" + escape(quoteText).replace("\n", "<br>") + "</blockquote><div><br></div>",
            text = quoteText,
            sourceTitle = about?.title,
            sourceReference = about?.reference,
            sourceUri = about?.uri
        )
        save(context, note)
        return note
    }

    @MainThread
    fun save(context: Context, note: Note) {
        items = (items.filter { it.id != note.id } + note).sortedByDescending { it.createdAt }
        val app = context.applicationContext
        executor.execute { store(app, note) }
    }

    @MainThread
    fun delete(context: Context, note: Note) {
        items = items.filter { it.id != note.id }
        val app = context.applicationContext
        executor.execute { database(app).delete(TABLE, "id = ?", arrayOf(note.id.toString())) }
    }

    private fun escape(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    //
    // Storage. Always called from the executor.
    //

    private fun database(context: Context): SQLiteDatabase =
        (helper ?: NotesHelper(context).also { helper = it }).writableDatabase

    private fun query(context: Context): List<Note> {
        val loaded = mutableListOf<Note>()
        database(context).query(TABLE, null, null, null, null, null, "created_at DESC").use { cursor ->
            while (cursor.moveToNext()) {
                loaded.add(cursor.toNote())
            }
        }
        return loaded
    }

    // Pages which were opened, but never written: the application was stopped before they were closed
    private fun deleteAbandoned(context: Context) {
        val limit = System.currentTimeMillis() - ORPHAN_AGE_MS
        query(context).filter { it.isBlank && it.updatedAt < limit }.forEach {
            database(context).delete(TABLE, "id = ?", arrayOf(it.id.toString()))
        }
    }

    // The deletion of a note can be undone: its recordings are only removed the next time
    private fun deleteOrphans(context: Context, notes: List<Note>) {
        val known = notes.flatMap { it.recordings }.map { it.fileName }.toSet()
        val limit = System.currentTimeMillis() - ORPHAN_AGE_MS
        Recording.folder(context).listFiles().orEmpty()
            .filter { it.name !in known && it.lastModified() < limit }
            .forEach { it.delete() }
    }

    private fun store(context: Context, note: Note) {
        val values = ContentValues().apply {
            put("id", note.id)
            put("kind", note.kind.name)
            put("html", note.html)
            put("text", note.text)
            put("source_title", note.sourceTitle)
            put("source_reference", note.sourceReference)
            put("source_uri", note.sourceUri)
            put("clarified", if (note.isClarified) 1 else 0)
            put("recordings", Recording.toJson(note.recordings))
            put("created_at", note.createdAt)
            put("updated_at", note.updatedAt)
        }
        database(context).insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun Cursor.toNote(): Note {
        fun string(name: String): String? = getString(getColumnIndexOrThrow(name))
        fun long(name: String): Long = getLong(getColumnIndexOrThrow(name))
        val kindName = string("kind")
        return Note(
            id = long("id"),
            kind = NoteKind.entries.firstOrNull { it.name == kindName } ?: NoteKind.FREE,
            html = string("html").orEmpty(),
            text = string("text").orEmpty(),
            sourceTitle = string("source_title"),
            sourceReference = string("source_reference"),
            sourceUri = string("source_uri"),
            isClarified = long("clarified") == 1L,
            recordings = Recording.fromJson(string("recordings")),
            createdAt = long("created_at"),
            updatedAt = long("updated_at")
        )
    }

    private class NotesHelper(context: Context) : SQLiteOpenHelper(context, "notes.db", null, 2) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $TABLE (
                    id INTEGER PRIMARY KEY NOT NULL,
                    kind TEXT NOT NULL,
                    html TEXT NOT NULL,
                    text TEXT NOT NULL,
                    source_title TEXT,
                    source_reference TEXT,
                    source_uri TEXT,
                    clarified INTEGER NOT NULL DEFAULT 0,
                    recordings TEXT,
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                db.execSQL("ALTER TABLE $TABLE ADD COLUMN recordings TEXT")
            }
        }
    }
}
