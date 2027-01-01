package com.novicedata.twin

import android.content.pm.PackageInstaller

/** What Android's installer told Twin about an install it was handed, boiled down to what Twin does next. */
internal enum class InstallOutcome { NEEDS_CONFIRM, SUCCESS, CANCELLED, FAILED }

/** Tapping Cancel on Android's install prompt is an answer, not a failure, so it gets its own outcome. */
internal fun installOutcome(status: Int): InstallOutcome = when (status) {
    PackageInstaller.STATUS_PENDING_USER_ACTION -> InstallOutcome.NEEDS_CONFIRM
    PackageInstaller.STATUS_SUCCESS -> InstallOutcome.SUCCESS
    PackageInstaller.STATUS_FAILURE_ABORTED -> InstallOutcome.CANCELLED
    else -> InstallOutcome.FAILED
}
