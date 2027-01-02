package com.sharkord.android.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.sharkord.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

internal enum class ImageTarget { AVATAR, BANNER, SERVER_LOGO }

/** Only the camera output belongs to this picker. Gallery content must never be deleted. */
internal class SettingsImage(val uri: Uri, private val cameraFile: File? = null) {
    suspend fun displayName(context: Context): String? = cameraFile?.name ?: withContext(Dispatchers.IO) {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            val column = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (column >= 0 && it.moveToFirst()) it.getString(column) else null
        }
    }

    suspend fun readBytes(context: Context): ByteArray? = try {
        withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.takeIf { it.isNotEmpty() }
        }
    } finally {
        cameraFile?.delete()
    }
}

private enum class PendingAction { PERMISSION, CAMERA, GALLERY }

/** Keep result handlers registered for the lifetime of the tab, including during restoration. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsImagePicker(
    target: ImageTarget?,
    hasCamera: Boolean,
    cardColor: Color,
    foregroundText: Color,
    primaryText: Color,
    onDismiss: () -> Unit,
    onSelected: (ImageTarget, SettingsImage) -> Unit
) {
    val context = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<PendingAction?>(null) }
    var destination by rememberSaveable { mutableStateOf<ImageTarget?>(null) }
    var output by rememberSaveable { mutableStateOf<File?>(null) }

    fun clearPending() {
        pending = null
        destination = null
        output?.delete()
        output = null
    }

    fun deliver(uri: Uri?) {
        val intended = destination
        if (uri == null || intended == null || intended != target) {
            clearPending()
            return
        }
        val image = SettingsImage(uri, output)
        // Transfer ownership to the ViewModel until its asynchronous read completes.
        output = null
        clearPending()
        onDismiss()
        onSelected(intended, image)
    }

    fun cameraUri(file: File) =
        FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)

    val capture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (pending == PendingAction.CAMERA) {
            deliver(if (success) output?.let(::cameraUri) else null)
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (pending == PendingAction.GALLERY) deliver(uri)
    }

    fun launchCameraAction(action: () -> Unit) {
        try {
            action()
            return
        } catch (_: IOException) {
            // Cannot create the output file.
        } catch (_: ActivityNotFoundException) {
            // A lens can be present without a camera app.
        } catch (_: SecurityException) {
            // A device policy can still block camera access.
        }
        clearPending()
        Toast.makeText(context, R.string.camera_unavailable, Toast.LENGTH_SHORT).show()
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (pending != PendingAction.PERMISSION) return@rememberLauncherForActivityResult
        if (destination == null || destination != target) {
            clearPending()
        } else if (!granted) {
            clearPending()
            Toast.makeText(context, R.string.camera_permissionRequired, Toast.LENGTH_SHORT).show()
        } else {
            launchCameraAction {
                val file = File.createTempFile("photo_", ".jpg", context.cacheDir)
                output = file
                pending = PendingAction.CAMERA
                capture.launch(cameraUri(file))
            }
        }
    }

    if (target == null) return
    // A late camera check must not move the gallery row under the user's finger.
    val showCamera = rememberSaveable(target) { hasCamera }
    ModalBottomSheet(
        onDismissRequest = {
            // Drain any outstanding result before accepting another request, even for the same target.
            destination = null
            onDismiss()
        },
        containerColor = cardColor
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val title = when (target) {
                ImageTarget.AVATAR -> "Update Avatar"
                ImageTarget.BANNER -> "Update Banner"
                ImageTarget.SERVER_LOGO -> stringResource(R.string.settings_updateServerLogo)
            }
            Text(title, color = foregroundText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(16.dp))
            if (showCamera) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = hasCamera && pending == null) {
                        if (pending != null) return@clickable
                        destination = target
                        pending = PendingAction.PERMISSION
                        launchCameraAction { permission.launch(Manifest.permission.CAMERA) }
                    }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = primaryText)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(stringResource(R.string.settings_takePhoto), color = primaryText)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().clickable(enabled = pending == null) {
                    if (pending != null) return@clickable
                    destination = target
                    pending = PendingAction.GALLERY
                    try {
                        gallery.launch("image/*")
                    } catch (_: ActivityNotFoundException) {
                        clearPending()
                    } catch (_: SecurityException) {
                        clearPending()
                    }
                }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Image, contentDescription = null, tint = primaryText)
                Spacer(modifier = Modifier.width(16.dp))
                Text(stringResource(R.string.settings_chooseFromGallery), color = primaryText)
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
