package co.epitre.aelf_lectures.library

import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

/** Runs the small loads of the reading pages, one after the other, away from the main thread. */
object Background {
    fun interface Work<T> {
        fun run(): T
    }

    fun interface Callback<T> {
        fun onResult(result: T)
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val mainThread = Handler(Looper.getMainLooper())

    /** The callback is called from the main thread */
    @JvmStatic
    fun <T> load(work: Work<T>, callback: Callback<T>) {
        executor.execute {
            val result = work.run()
            mainThread.post { callback.onResult(result) }
        }
    }
}
