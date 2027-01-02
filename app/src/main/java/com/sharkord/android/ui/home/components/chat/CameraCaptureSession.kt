package com.sharkord.android.ui.home.components.chat

import java.io.File

/** One dialog owns the outputs until a single file is handed to chat. All callbacks run on main. */
internal class CameraCaptureSession(private val onCaptured: (String, File) -> Unit) {
    var closed = false
        private set
    private var cancelExport: (() -> Unit)? = null

    fun cancel() {
        if (closed) return
        closed = true
        cancelExport?.invoke()
        cancelExport = null
    }

    fun deliver(name: String, file: File) {
        if (closed) {
            file.delete()
            return
        }
        closed = true
        onCaptured(name, file)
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
