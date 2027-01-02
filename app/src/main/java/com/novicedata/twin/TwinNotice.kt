package com.novicedata.twin

import android.content.Context
import android.widget.Toast

internal object TwinNotice {
    /** How long a notice stays up, for a caller that waits one out before showing the next. */
    const val NOTICE_SHOW_MS = 3_500L

    fun show(context: Context, text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }
}
