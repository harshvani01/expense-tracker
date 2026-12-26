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
    private const val SIZE = "backup_size"
    private const val JOB_ID = 1

    class Status(val savedAt: Long, val hasFailed: Boolean)

    /** Null if it's turned off. */
    fun status(context: Context): Status? = with(context.settings) {
        if (contains(FILE)) Status(getLong(SAVED_AT, 0), getBoolean(HAS_FAILED, false)) else null
    }

    /** Throws a [SecurityException] if the app that holds the file only lets it be written once. */
    fun start(file: Uri, context: Context) {
        context.contentResolver.takePersistableUriPermission(file, PERMISSIONS)
        context.settings.edit { putString(FILE, file.toString()).remove(SAVED_AT).remove(HAS_FAILED).remove(SIZE) }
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

    /** Returns false if the file couldn't be saved. */
    suspend fun run(app: ExpenseApp): Boolean = oneAtATime.withLock {
        val file = app.settings.getString(FILE, null) ?: return true
        val backup = app.repository.export()
        val size = backup.expenses.size
        // An empty app must not wipe out a good backup.
        if (backup.expenses.all { it.isDeleted }) return true
        // Neither must one that has lost most of its expenses, which Android does to a damaged database.
        val lastSize = app.settings.getInt(SIZE, 0)
        val isSaved = (size > lastSize / 2 || size > lastSize - 50) && withContext(Dispatchers.IO) {
            runCatching { app.contentResolver.openForReplacing(file.toUri()).use(backup::write) }.isSuccess
        }
        app.settings.edit {
            putBoolean(HAS_FAILED, !isSaved)
            if (isSaved) putLong(SAVED_AT, System.currentTimeMillis()).putInt(SIZE, size)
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
