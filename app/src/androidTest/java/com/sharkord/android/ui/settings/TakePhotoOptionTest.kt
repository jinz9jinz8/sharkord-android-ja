package com.sharkord.android.ui.settings

import android.content.ActivityNotFoundException
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.platform.app.InstrumentationRegistry
import com.sharkord.android.data.network.SharkordClient
import com.sharkord.android.ui.theme.SharkordTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class TakePhotoOptionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun restoredProfilePickerKeepsBannerTarget() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        rule.runOnUiThread { SharkordClient.initialize(context) }
        val restorer = StateRestorationTester(rule)
        restorer.setContent {
            SharkordTheme {
                Column {
                    ProfileTabContent(viewModel(), Color.White, Color.Black, Color.Black, Color.Blue) {}
                }
            }
        }
        rule.onNodeWithContentDescription("Change Banner").performClick()
        rule.onNodeWithText("Update Banner").assertExists()
        restorer.emulateSavedInstanceStateRestore()
        rule.onNodeWithText("Update Banner").assertExists()
    }

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val camera = TestCamera()
    private val received = mutableListOf<Pair<ImageTarget, SettingsImage>>()
    private var target by mutableStateOf<ImageTarget?>(ImageTarget.BANNER)
    private var hasCamera by mutableStateOf(true)
    private val photo get() = rule.onNodeWithText("Take Photo")
    private val gallery get() = rule.onNodeWithText("Choose from Gallery")

    private fun openPicker(): StateRestorationTester {
        val restorer = StateRestorationTester(rule)
        restorer.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides camera) {
                SettingsImagePicker(target, hasCamera, Color.White, Color.Black, Color.Black, { target = null }) { dest, image ->
                    received.add(dest to image)
                }
            }
        }
        return restorer
    }

    private fun dismiss() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(null, target) }
    }

    @Test
    fun restoredCaptureDeliversOriginalUriOnce() {
        val restorer = openPicker()
        for ((index, requested) in ImageTarget.entries.withIndex()) {
            rule.runOnIdle { target = requested }
            photo.performTouchInput { doubleClick() }
            assertEquals(index + 1, camera.permissions)
            restorer.emulateSavedInstanceStateRestore()
            rule.runOnIdle { camera.grant(true) }
            photo.assertIsNotEnabled()
            photo.performTouchInput { doubleClick() }
            assertEquals(index + 1, camera.captures)
            val output = camera.output
            output.writeText("photo")
            restorer.emulateSavedInstanceStateRestore()
            rule.runOnIdle { camera.finish(true) }
            restorer.emulateSavedInstanceStateRestore()
            val (destination, image) = received.single()
            assertEquals(requested, destination)
            assertEquals(camera.uri, image.uri)
            assertTrue(output.exists())
            assertArrayEquals("photo".toByteArray(), runBlocking { image.readBytes(context) })
            assertFalse(output.exists())
            received.clear()
        }
    }

    @Test
    fun cancelledCaptureAfterRestoreDoesNotDeliverUri() {
        val restorer = openPicker()
        photo.performClick()
        rule.runOnIdle { camera.grant(true) }
        val output = camera.output
        assertTrue(output.exists())
        restorer.emulateSavedInstanceStateRestore()
        rule.runOnIdle { camera.finish(false) }
        assertFalse(output.exists())
        assertTrue(received.isEmpty())
        photo.performClick()
        assertEquals(2, camera.permissions)
    }

    @Test
    fun denialAllowsRetryAndGalleryAndDoesNotDeleteGalleryFile() {
        openPicker()
        repeat(2) {
            photo.performClick()
            rule.runOnIdle { camera.grant(false) }
        }
        assertEquals(2, camera.permissions)
        assertEquals(0, camera.captures)
        gallery.performClick()
        val file = File.createTempFile("gallery", ".jpg", context.cacheDir)
        try {
            file.writeText("gallery")
            rule.runOnIdle { camera.pick(Uri.fromFile(file)) }
            val image = received.single().second
            assertArrayEquals("gallery".toByteArray(), runBlocking { image.readBytes(context) })
            assertTrue(file.exists())
        } finally {
            file.delete()
        }
    }

    @Test
    fun dismissWhileAwaitingPermissionDoesNotLaunchForReopenedSheet() {
        openPicker()
        photo.performClick()
        dismiss()
        rule.runOnIdle { target = ImageTarget.BANNER }
        rule.runOnIdle { camera.grant(true) }
        assertEquals(0, camera.captures)
        photo.performClick()
        assertEquals(2, camera.permissions)
    }

    @Test
    fun latePhotoCannotReachAnotherTarget() {
        openPicker()
        photo.performClick()
        rule.runOnIdle { camera.grant(true) }
        val output = camera.output
        dismiss()
        rule.runOnIdle { target = ImageTarget.AVATAR }
        rule.runOnIdle { camera.finish(true) }
        assertTrue(received.isEmpty())
        assertFalse(output.exists())
        photo.performClick()
        rule.runOnIdle { camera.grant(true) }
        rule.runOnIdle { camera.finish(false) }
        assertEquals(2, camera.captures)
    }

    @Test
    fun launchFailureDeletesOutputAndReleasesLock() {
        target = ImageTarget.SERVER_LOGO
        openPicker()
        for (failure in listOf(ActivityNotFoundException(), SecurityException())) {
            camera.failure = failure
            photo.performClick()
            rule.runOnIdle { camera.grant(true) }
            assertFalse(camera.output.exists())
        }
        assertEquals(2, camera.captures)
        assertTrue(received.isEmpty())
    }

    @Test
    fun readFailureStillDeletesTheOwnedFile() {
        val file = File.createTempFile("photo_", ".jpg", context.cacheDir)
        val missing = Uri.fromFile(File(file.parentFile, file.name + ".missing"))
        val image = SettingsImage(missing, file)
        val result = runCatching { runBlocking { image.readBytes(context) } }
        assertTrue(result.isFailure)
        assertFalse(file.exists())
    }

    @Test
    fun lateCameraDiscoveryKeepsTheGalleryTargetStableUntilReopen() {
        hasCamera = false
        openPicker()
        val before = gallery.getUnclippedBoundsInRoot()
        rule.runOnIdle { hasCamera = true }
        assertEquals(before, gallery.getUnclippedBoundsInRoot())
        photo.assertDoesNotExist()
        gallery.performClick()
        rule.runOnIdle { camera.pick(null) }
        assertEquals(1, camera.galleryLaunches)
        dismiss()
        rule.runOnIdle { target = ImageTarget.SERVER_LOGO }
        photo.assertExists()
        rule.runOnIdle { hasCamera = false }
        photo.assertIsNotEnabled()
        dismiss()
        rule.runOnIdle { target = ImageTarget.AVATAR }
        photo.assertDoesNotExist()
    }

    /** Hold each result until the test explicitly delivers it, without launching another app. */
    private inner class TestCamera : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override val activityResultRegistry: ActivityResultRegistry get() = this
        lateinit var uri: Uri
        val output get() = File(context.cacheDir, requireNotNull(uri.lastPathSegment))
        var failure: RuntimeException? = null
        var permissions = 0
        var captures = 0
        var galleryLaunches = 0
        private var permissionCode = 0
        private var captureCode = 0
        private var galleryCode = 0

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            when (contract) {
                is ActivityResultContracts.RequestPermission -> {
                    permissionCode = requestCode
                    permissions++
                }
                is ActivityResultContracts.TakePicture -> {
                    captureCode = requestCode
                    uri = input as Uri
                    captures++
                    failure?.let { throw it }
                }
                is ActivityResultContracts.GetContent -> {
                    galleryCode = requestCode
                    galleryLaunches++
                }
                else -> error("Unexpected activity result contract")
            }
        }

        fun grant(allowed: Boolean) = check(dispatchResult(permissionCode, allowed))
        fun finish(success: Boolean) = check(dispatchResult(captureCode, success))
        fun pick(value: Uri?) = check(dispatchResult(galleryCode, value))
    }
}
