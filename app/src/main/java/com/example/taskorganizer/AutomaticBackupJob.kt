package com.example.taskorganizer

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.PersistableBundle
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AutomaticBackupJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val profile = params.extras.getString(PROFILE) ?: return false
        running?.cancel()
        running = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    AutomaticBackup.copy(applicationContext, profile, fromSchedule = true) { ensureActive() }
                }
            } catch (_: CancellationException) {
                // A stopped job or a profile switch must not finish writing a backup.
            } finally {
                if (coroutineContext[Job]?.isActive == true) jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return true
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        internal const val JOB_ID = 7_042
        private const val PROFILE = "profile"

        internal fun sync(context: Context, profile: String, configuring: Boolean = false): Boolean = try {
            schedule(context, profile, configuring)
        } catch (_: RuntimeException) { false }

        private fun schedule(context: Context, profile: String, configuring: Boolean): Boolean {
            if (!LocalProfiles.mayAccess(profile, LocalProfiles.currentId(), LocalProfiles.isSwitching())) return false
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (!AutomaticBackup.hasAccess(context) || (!configuring && AutomaticBackup.status(context, profile).folder == null)) {
                scheduler.cancel(JOB_ID)
                return false
            }
            if (scheduler.getPendingJob(JOB_ID)?.extras?.getString(PROFILE) == profile) return true
            val job = JobInfo.Builder(JOB_ID, ComponentName(context, AutomaticBackupJob::class.java))
                .setPeriodic(AutomaticBackup.PERIOD_MILLIS)
                .setPersisted(true)
                .setExtras(PersistableBundle().apply { putString(PROFILE, profile) })
                .build()
            return scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS
        }

        internal fun cancel(context: Context, profile: String) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (scheduler.getPendingJob(JOB_ID)?.extras?.getString(PROFILE) == profile) scheduler.cancel(JOB_ID)
        }
    }
}
