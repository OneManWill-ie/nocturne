package dev.nocturne.player.update

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import java.util.concurrent.TimeUnit

/** The daily look for a new version, run by Android whether or not the app is open. */
class UpdateJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Updates.check(this, asked = false) { jobFinished(params, false) }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        private const val ID = 7100

        /** Arranges the daily look, or calls it off, as the setting says. */
        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (!UpdateStore(context).enabled) {
                scheduler.cancel(ID)
            } else if (scheduler.getPendingJob(ID) == null) {
                val job =
                    JobInfo.Builder(ID, ComponentName(context, UpdateJob::class.java))
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPeriodic(TimeUnit.DAYS.toMillis(1))
                        .setPersisted(true)
                scheduler.schedule(job.build())
            }
        }
    }
}
