package com.harshvani.expensetracker

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.OutputStream
import kotlin.time.Duration.Companion.days

/** Exports to the same file every day, so that losing the phone doesn't mean losing the expenses. */
object AutoBackup {

    private const val FILE = "backup_file"
    private const val SAVED_AT = "backup_saved_at"
    private const val HAS_FAILED = "backup_has_failed"
    private const val IS_LAST_COPY = "backup_is_last_copy"
    private const val JOB_ID = 1

    /** [isLastCopy] means that the file has expenses that the app has lost. */
    class Status(val savedAt: Long, val hasFailed: Boolean, val isLastCopy: Boolean)

    /** Null if it's turned off. */
    fun status(context: Context): Status? = with(context.settings) {
        if (contains(FILE)) Status(getLong(SAVED_AT, 0), getBoolean(HAS_FAILED, false), getBoolean(IS_LAST_COPY, false)) else null
    }

    /** Throws a [SecurityException] if the app that holds the file only lets it be written once. */
    fun start(file: Uri, context: Context) {
        context.contentResolver.takePersistableUriPermission(file, PERMISSIONS)
        context.settings.edit { putString(FILE, file.toString()).remove(SAVED_AT).remove(HAS_FAILED).remove(IS_LAST_COPY) }
        schedule(context)
    }

    fun stop(context: Context) {
        val file = context.settings.getString(FILE, null) ?: return
        context.settings.edit { remove(FILE) }
        context.getSystemService(JobScheduler::class.java).cancel(JOB_ID)
        runCatching { context.contentResolver.releasePersistableUriPermission(file.toUri(), PERMISSIONS) }
    }

    /** Android forgets the job when the phone restarts, so this has to be called whenever the app starts. */
    fun schedule(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java)
        if (status(context) == null || scheduler.getPendingJob(JOB_ID) != null) return
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, BackupJob::class.java))
        scheduler.schedule(job.setPeriodic(1.days.inWholeMilliseconds).build())
    }

    fun isDue(context: Context): Boolean =
        status(context)?.let { System.currentTimeMillis() - it.savedAt > 1.days.inWholeMilliseconds } == true

    /**
     * With the backup on, a new database means that Android deleted the old one because it was damaged. The inbox brings
     * back only a part of it, so the file has to stay the way it is.
     */
    fun onNewDatabase(context: Context) {
        if (status(context) != null) context.settings.edit { putBoolean(IS_LAST_COPY, true) }
    }

    /** Returns false if the file couldn't be saved. */
    suspend fun run(app: ExpenseApp): Boolean = oneAtATime.withLock {
        val file = app.settings.getString(FILE, null) ?: return true
        val backup = app.repository.export()
        val isLastCopy = app.settings.getBoolean(IS_LAST_COPY, false)
        // An empty app must not wipe out a good backup.
        if (!isLastCopy && backup.expenses.all { it.isDeleted }) return true
        val isSaved = !isLastCopy && withContext(Dispatchers.IO) {
            runCatching { app.contentResolver.openForReplacing(file.toUri()).use(backup::write) }.isSuccess
        }
        app.settings.edit {
            putBoolean(HAS_FAILED, !isSaved)
            if (isSaved) putLong(SAVED_AT, System.currentTimeMillis())
        }
        return isSaved
    }

    /** The daily job can start while the app is saving too. */
    private val oneAtATime = Mutex()

    private const val PERMISSIONS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
}

class BackupJob : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        CoroutineScope(Dispatchers.IO).launch {
            AutoBackup.run(application as ExpenseApp)
            jobFinished(params, false)
        }
        return true
    }

    /** It runs again the next day anyway. */
    override fun onStopJob(params: JobParameters) = false
}

/** Opens a file that may have something in it already, which is replaced. */
fun ContentResolver.openForReplacing(file: Uri): OutputStream =
    // The "t" empties the file. Google Drive refuses "wt", and others may refuse "rwt".
    listOf("wt", "rwt", "w").firstNotNullOfOrNull { mode -> runCatching { openOutputStream(file, mode) }.getOrNull() }
        ?: throw FileNotFoundException("$file")
