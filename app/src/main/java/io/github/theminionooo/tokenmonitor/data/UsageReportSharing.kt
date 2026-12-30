package io.github.theminionooo.tokenmonitor.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UsageReportFileProvider : FileProvider()

internal suspend fun shareUsageReport(context: Context, bitmap: Bitmap, end: LocalDate, title: String) =
    shareUsageFile(context, "token-monitor-$end-", ".png", "image/png", title) { file ->
        file.outputStream().use { if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("PNG encode failed") }
    }

/** Each chooser gets its own temporary file so a later share cannot replace an earlier one. */
internal suspend fun shareUsageFile(context: Context, prefix: String, suffix: String, mimeType: String, title: String, write: (File) -> Unit) {
    val file = withContext(Dispatchers.IO) {
        newReportFile(context, prefix, suffix).also { file ->
            try {
                write(file)
            } catch (error: Exception) {
                file.delete()
                throw error
            }
        }
    }
    shareReportFile(context, file, mimeType, title)
}

/** An empty file that a later share may hand to another app. Files older than a day are cleared. */
internal fun newReportFile(context: Context, prefix: String, suffix: String): File {
    val directory = File(context.cacheDir, "usage-reports")
    if (!directory.isDirectory && !directory.mkdirs() && !directory.isDirectory) {
        throw IOException("Could not create report cache")
    }
    val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
    directory.listFiles()?.forEach { if (it.isFile && it.lastModified() < cutoff) it.delete() }
    return File.createTempFile(prefix, suffix, directory)
}

internal fun shareReportFile(context: Context, file: File, mimeType: String, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.reports", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newUri(context.contentResolver, title, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}
