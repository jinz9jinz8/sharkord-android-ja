package com.sharkord.android.ui.components

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Lens directions exposed by the device. Multiple cameras facing the same way count as one. */
internal data class CameraAvailability(
    val front: Boolean,
    val back: Boolean,
    val external: Boolean = false
) {
    companion object {
        val None = CameraAvailability(front = false, back = false)

        fun fromLensFacings(facings: Collection<Int>) = CameraAvailability(
            front = CameraCharacteristics.LENS_FACING_FRONT in facings,
            back = CameraCharacteristics.LENS_FACING_BACK in facings,
            external = CameraCharacteristics.LENS_FACING_EXTERNAL in facings
        )
    }

    val hasCamera get() = hasFrontOrBack || external
    // Chat capture only offers CameraX's front and back selectors.
    val hasFrontOrBack get() = front || back
    val canSwitch get() = front && back

    /** Select a front or back camera for chat attachments. */
    fun selectLens(preferFront: Boolean): Int? = when {
        front && (preferFront || !back) -> CameraSelector.LENS_FACING_FRONT
        back -> CameraSelector.LENS_FACING_BACK
        else -> null
    }
}

/**
 * Enumerate lenses before offering camera actions or requesting permissions.
 * PackageManager can advertise cameras that the device does not actually expose.
 *
 * @return null while the check is pending, or [CameraAvailability.None] if no lens is accessible.
 */
@Composable
internal fun rememberCameraAvailability(): CameraAvailability? {
    val context = LocalContext.current
    return produceState<CameraAvailability?>(null, context) {
        val manager = context.getSystemService<CameraManager>()
        if (manager == null) {
            value = CameraAvailability.None
            return@produceState
        }
        // Availability also changes when an app opens a lens. Reinspect only when IDs change.
        callbackFlow {
            val callback = object : CameraManager.AvailabilityCallback() {
                override fun onCameraAvailable(cameraId: String) { trySend(Unit) }
                override fun onCameraUnavailable(cameraId: String) { trySend(Unit) }
            }
            manager.registerAvailabilityCallback(callback, Handler(Looper.getMainLooper()))
            trySend(Unit)
            awaitClose { manager.unregisterAvailabilityCallback(callback) }
        }.conflate().map {
            try {
                manager.cameraIdList.toList()
            } catch (e: Exception) {
                Log.w("CameraAvailability", "Cannot list cameras", e)
                emptyList()
            }
        }.distinctUntilChanged().map { ids ->
            val facings = ids.mapNotNull { id ->
                try {
                    manager.getCameraCharacteristics(id)[CameraCharacteristics.LENS_FACING]
                } catch (e: Exception) {
                    Log.w("CameraAvailability", "Cannot inspect camera $id", e)
                    null
                }
            }
            CameraAvailability.fromLensFacings(facings)
        }.flowOn(Dispatchers.IO).collect { value = it }
    }.value
}
