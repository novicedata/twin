package com.novicedata.twin

import android.app.job.JobScheduler
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SoftwareUpdateJobTest {
    @Test fun `Update Tonight queues only the selected version once for idle charging`() {
        val context = RuntimeEnvironment.getApplication()
        val scheduler = requireNotNull(context.getSystemService(JobScheduler::class.java))
        fun installs() = scheduler.allPendingJobs.filter { it.service.className == SoftwareUpdateJob::class.java.name }

        assertTrue(installs().isEmpty())
        assertTrue(SoftwareUpdateJob.scheduleInstall(context, "1.0.24"))
        val request = installs().single()
        assertTrue(request.isRequireCharging)
        assertTrue(request.isRequireDeviceIdle)
        assertFalse(request.isPeriodic)
        assertTrue(SoftwareUpdateJob.scheduled(context, "1.0.24"))
        assertFalse(SoftwareUpdateJob.scheduled(context, "1.0.25"))

        assertTrue(SoftwareUpdateJob.scheduleInstall(context, "1.0.25"))
        assertTrue(installs().size == 1)
        assertFalse(SoftwareUpdateJob.scheduled(context, "1.0.24"))
        assertTrue(SoftwareUpdateJob.scheduled(context, "1.0.25"))
        SoftwareUpdateJob.cancelInstall(context)
        assertTrue(installs().isEmpty())
    }
}
