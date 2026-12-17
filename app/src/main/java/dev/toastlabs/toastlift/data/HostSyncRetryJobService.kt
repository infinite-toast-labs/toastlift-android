package dev.toastlabs.toastlift.data

import android.app.job.JobParameters
import android.app.job.JobService
import dev.toastlabs.toastlift.ToastLiftApplication
import java.util.concurrent.Executors

/**
 * Network-constrained background retry job (registered ONLY in debug and zstore manifests).
 * Drains a pending encrypted backup snapshot once connectivity returns, then terminates.
 */
class HostSyncRetryJobService : JobService() {
    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "toastlift-host-sync-job").apply { isDaemon = true }
    }

    override fun onStartJob(params: JobParameters): Boolean {
        if (!HostSyncAvailability.isEnabledForBuildType()) {
            jobFinished(params, false)
            return false
        }
        val app = application as? ToastLiftApplication
        if (app == null) {
            jobFinished(params, false)
            return false
        }
        worker.execute {
            val outcome = runCatching {
                app.container.hostSnapshotSyncClient.drainPendingNow()
            }.getOrElse {
                HostSyncOutcome.RetryableFailure("Retry failed")
            }
            jobFinished(params, outcome.shouldRetry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}
