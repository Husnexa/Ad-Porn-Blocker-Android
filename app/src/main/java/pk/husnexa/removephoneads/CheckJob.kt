package pk.husnexa.removephoneads

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper

/** Looks every 15 minutes (the shortest Android allows) whether the phone has stopped the filter. */
class CheckJob : JobService() {
    private val clock = Handler(Looper.getMainLooper())

    override fun onStartJob(params: JobParameters): Boolean {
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

        fun set(context: Context, on: Boolean) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            if (!on) jobs.cancel(ID)
            else if (jobs.getPendingJob(ID) == null) jobs.schedule(
                JobInfo.Builder(ID, ComponentName(context, CheckJob::class.java)).setPeriodic(15 * 60 * 1000L).setPersisted(true).build(),
            )
        }
    }
}
