package com.sharkord.android.ui.home.components.chat

import java.io.File

/** One dialog owns the outputs until a single file is handed to chat. All callbacks run on main. */
internal class CameraCaptureSession(
    private val channelId: Int,
    private val onFinish: (Int) -> Boolean,
    private val onCaptured: (String, File) -> Unit
) {
    var closed = false
        private set
    private var cancelExport: (() -> Unit)? = null

    private fun finish(): Boolean {
        if (closed) return false
        closed = true
        return onFinish(channelId)
    }

    fun cancel() {
        finish()
        val cancel = cancelExport
        cancelExport = null
        cancel?.invoke()
    }

    fun deliver(name: String, file: File) {
        // Deletion can arrive before Compose disposes the dialog.
        if (finish()) onCaptured(name, file) else file.delete()
    }

    fun startExport(original: File, compressed: File, cancel: () -> Unit) {
        cancelExport = {
            try {
                cancel()
            } finally {
                original.delete()
                compressed.delete()
            }
        }
    }

    fun finishExport(name: String, original: File, compressed: File, success: Boolean) {
        cancelExport = null
        if (success && compressed.length() in 1 until original.length()) {
            original.delete()
            deliver("compressed_$name", compressed)
        } else {
            compressed.delete()
            deliver(name, original)
        }
    }
}
