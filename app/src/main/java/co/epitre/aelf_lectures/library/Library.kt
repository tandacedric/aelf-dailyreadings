package co.epitre.aelf_lectures.library

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.MainThread
import androidx.annotation.WorkerThread
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.Executors

/**
 * Favorites and "to read" list. The items are kept in memory, the database is only accessed from a
 * background thread.
 */
object Library {
    private const val TAG = "Library"

    var items by mutableStateOf<List<LibraryItem>>(emptyList())
        private set

    var isLoaded by mutableStateOf(false)
        private set

    private val mainThread = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private var helper: LibraryHelper? = null

    val favorites: List<LibraryItem> get() = items.filter { it.isFavorite }
    val toRead: List<LibraryItem> get() = items.filter { it.isToRead && it.doneAt == null }
    val done: List<LibraryItem> get() = items.filter { it.isToRead && it.doneAt != null }.sortedByDescending { it.doneAt }

    @JvmStatic
    fun load(context: Context) {
        val app = context.applicationContext
        executor.execute { reload(app) }
    }

    fun find(key: String?): LibraryItem? = items.firstOrNull { it.key == key }

    //
    // Changes
    //

    /** Returns the new state */
    @MainThread
    fun toggleFavorite(context: Context, item: LibraryItem): Boolean {
        val updated = (find(item.key) ?: item).let { it.copy(isFavorite = !it.isFavorite) }
        save(context, updated)
        return updated.isFavorite
    }

    /** Returns the new state */
    @MainThread
    fun toggleToRead(context: Context, item: LibraryItem): Boolean {
        val current = find(item.key) ?: item
        // Reading something again puts it back in the list
        val isToRead = !current.isToRead || current.doneAt != null
        save(context, current.copy(isToRead = isToRead, doneAt = null))
        return isToRead
    }

    @MainThread
    fun setDone(context: Context, item: LibraryItem, isDone: Boolean) {
        val current = find(item.key) ?: return
        save(context, current.copy(doneAt = if (isDone) System.currentTimeMillis() else null))
    }

    @MainThread
    fun removeFromToRead(context: Context, item: LibraryItem) {
        val current = find(item.key) ?: return
        save(context, current.copy(isToRead = false, doneAt = null))
    }

    /** Used by the "undo" action */
    @MainThread
    fun restore(context: Context, item: LibraryItem) = save(context, item)

    @MainThread
    private fun save(context: Context, item: LibraryItem) {
        val isKept = item.isFavorite || item.isToRead
        val others = items.filter { it.key != item.key }
        items = if (isKept) (others + item).sortedByDescending { it.createdAt } else others

        val app = context.applicationContext
        executor.execute { store(app, item, isKept) }
    }

    /** Add an item to the "to read" list without any interface. Ex: from a notification. */
    @WorkerThread
    fun addToRead(context: Context, item: LibraryItem) {
        val app = context.applicationContext
        executor.submit {
            val existing = database(app).query(TABLE, null, "key = ?", arrayOf(item.key), null, null, null)
                .use { if (it.moveToFirst()) it.toItem() else null }
            store(app, (existing ?: item).copy(isToRead = true, doneAt = null), true)
            reload(app)
        }.get()
    }

    @WorkerThread
    fun loadToRead(context: Context): List<LibraryItem> {
        val app = context.applicationContext
        return executor.submit<List<LibraryItem>> {
            query(app).filter { it.isToRead && it.doneAt == null }
        }.get()
    }

    //
    // Storage. Always called from the executor.
    //

    private const val TABLE = "items"

    private fun database(context: Context): SQLiteDatabase {
        val current = helper ?: LibraryHelper(context).also { helper = it }
        return current.writableDatabase
    }

    private fun reload(context: Context) {
        val loaded = query(context)
        mainThread.post {
            items = loaded
            isLoaded = true
        }
    }

    private fun query(context: Context): List<LibraryItem> {
        val loaded = mutableListOf<LibraryItem>()
        database(context).query(TABLE, null, null, null, null, null, "created_at DESC").use { cursor ->
            while (cursor.moveToNext()) {
                try {
                    loaded.add(cursor.toItem())
                } catch (e: IllegalArgumentException) {
                    Log.e(TAG, "Ignoring an invalid item", e)
                }
            }
        }
        return loaded
    }

    private fun store(context: Context, item: LibraryItem, isKept: Boolean) {
        val database = database(context)
        if (!isKept) {
            database.delete(TABLE, "key = ?", arrayOf(item.key))
            return
        }
        val values = ContentValues().apply {
            put("key", item.key)
            put("kind", item.kind.name)
            put("title", item.title)
            put("source", item.source)
            put("reference", item.reference)
            put("text", item.text)
            put("uri", item.uri)
            put("favorite", if (item.isFavorite) 1 else 0)
            put("to_read", if (item.isToRead) 1 else 0)
            put("created_at", item.createdAt)
            put("done_at", item.doneAt)
        }
        database.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun Cursor.toItem(): LibraryItem {
        fun string(name: String) = getString(getColumnIndexOrThrow(name))
        fun long(name: String) = getColumnIndexOrThrow(name).let { if (isNull(it)) null else getLong(it) }
        return LibraryItem(
            key = string("key"),
            kind = ItemKind.valueOf(string("kind")),
            title = string("title"),
            source = string("source"),
            reference = string("reference"),
            text = string("text"),
            uri = string("uri"),
            isFavorite = long("favorite") == 1L,
            isToRead = long("to_read") == 1L,
            createdAt = long("created_at") ?: 0,
            doneAt = long("done_at")
        )
    }

    private class LibraryHelper(context: Context) : SQLiteOpenHelper(context, "library.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $TABLE (
                    key TEXT PRIMARY KEY NOT NULL,
                    kind TEXT NOT NULL,
                    title TEXT NOT NULL,
                    source TEXT NOT NULL,
                    reference TEXT,
                    text TEXT NOT NULL,
                    uri TEXT NOT NULL,
                    favorite INTEGER NOT NULL DEFAULT 0,
                    to_read INTEGER NOT NULL DEFAULT 0,
                    created_at INTEGER NOT NULL,
                    done_at INTEGER
                )
                """.trimIndent()
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    }
}
