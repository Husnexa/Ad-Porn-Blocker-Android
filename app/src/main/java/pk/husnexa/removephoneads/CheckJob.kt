package pk.husnexa.removephoneads

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.IOException
import kotlin.concurrent.thread

/** Looks every 15 minutes (the shortest Android allows) whether the phone has stopped the filter, and twice a day for a new version. */
class CheckJob : JobService() {
    private val clock = Handler(Looper.getMainLooper())

    override fun onStartJob(params: JobParameters): Boolean {
        if (params.jobId == UPDATE) {
            thread {
                try { Update.check(this); FilterService.tellUpdate(this) } catch (e: IOException) { /* The next one, in half a day, asks again. */ }
                jobFinished(params, false)
            }
            return true
        }
        if (FilterService.running) return false
        // If Android is just bringing the app back, the filter comes back with it: give it a moment.
        clock.postDelayed({
            if (FilterService.wanted(this) && !FilterService.running) FilterService.bringBack(this)
            jobFinished(params, false)
        }, 5000)
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        clock.removeCallbacksAndMessages(null)
        return false
    }

    companion object {
        private const val ID = 1
        private const val UPDATE = 2

        fun set(context: Context, on: Boolean) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            if (!on) { jobs.cancel(ID); jobs.cancel(UPDATE); return }
            if (jobs.getPendingJob(UPDATE) == null) jobs.schedule(
                JobInfo.Builder(UPDATE, ComponentName(context, CheckJob::class.java)).setPeriodic(12 * 60 * 60 * 1000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build(),
            )
            if (jobs.getPendingJob(ID) == null) jobs.schedule(
                JobInfo.Builder(ID, ComponentName(context, CheckJob::class.java)).setPeriodic(15 * 60 * 1000L).setPersisted(true).build(),
            )
        }
    }
}
