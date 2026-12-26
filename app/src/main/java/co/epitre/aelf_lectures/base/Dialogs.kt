package co.epitre.aelf_lectures.base

import android.content.Context
import androidx.appcompat.app.AlertDialog
import co.epitre.aelf_lectures.R

fun displayAboutDialog(context: Context) {
    AlertDialog.Builder(context)
        .setTitle(context.getString(R.string.dialog_about_title))
        .setMessage(context.getString(R.string.dialog_about_content))
        .setNeutralButton(R.string.close, null)
        .show()
}

fun displayMajorWhatsNewDialog(context: Context) {
    AlertDialog.Builder(context)
        .setTitle(context.getString(R.string.dialog_whats_new_title))
        .setMessage(context.getString(R.string.dialog_whats_new_major_content))
        .setNeutralButton(R.string.close, null)
        .show()
}

// Minor changelog: changes since the last major release (see changelog_major_breakpoint)
fun displayMinorWhatsNewDialog(context: Context) {
    AlertDialog.Builder(context)
        .setTitle(context.getString(R.string.dialog_whats_new_title))
        .setMessage(context.getString(R.string.dialog_whats_new_minor_content))
        .setNeutralButton(R.string.close, null)
        .show()
}
