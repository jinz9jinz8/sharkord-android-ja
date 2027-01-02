package com.sharkord.android.ui.settings

import android.view.KeyEvent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.intl.LocaleList
import androidx.test.platform.app.InstrumentationRegistry
import com.sharkord.android.R
import com.sharkord.android.data.model.SearchResultFile
import com.sharkord.android.data.model.SearchResultFileItem
import com.sharkord.android.data.model.SearchResultMessage
import com.sharkord.android.data.model.UnifiedFileResult
import com.sharkord.android.data.model.UnifiedMessageResult
import com.sharkord.android.data.model.User
import com.sharkord.android.ui.home.components.SearchResultItem
import com.sharkord.android.ui.home.components.chat.AttachmentMenu
import com.sharkord.android.ui.theme.SharkordTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date

class ReviewRegressionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun wipeConsentEndsWithTheDialogOrTarget() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        var target by mutableStateOf<User?>(User(1, "First"))
        val decisions = mutableListOf<Boolean>()
        rule.setContent {
            SharkordTheme {
                target?.let { user ->
                    ModDeleteUserDialog(user, onDismiss = { target = null }) { decisions.add(it) }
                }
            }
        }
        val checkbox = rule.onNode(isToggleable())
        checkbox.assertIsOff().performClick().assertIsOn()
        rule.onNodeWithText(context.getString(R.string.common_cancel)).performClick()
        rule.runOnIdle {
            assertEquals(null, target)
            target = User(1, "First")
        }
        checkbox.assertIsOff().performClick().assertIsOn()
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.runOnIdle {
            assertEquals(null, target)
            target = User(1, "First")
        }
        checkbox.assertIsOff().performClick().assertIsOn()
        rule.runOnIdle { target = User(2, "Second") }
        checkbox.assertIsOff()
        assertTrue(decisions.isEmpty())
        rule.onNodeWithText(context.getString(R.string.common_delete)).performClick()
        rule.runOnIdle { assertEquals(listOf(false), decisions) }
    }

    @Test
    fun chatMenuDoesNotMoveGalleryWhenCameraCheckCompletes() {
        var visible by mutableStateOf(true)
        var available by mutableStateOf(false)
        var galleryClicks = 0
        rule.setContent {
            SharkordTheme {
                if (visible) AttachmentMenu(available, {}, { galleryClicks++ }, {})
            }
        }
        val gallery = rule.onNodeWithText("Gallery")
        val before = gallery.getUnclippedBoundsInRoot()
        rule.runOnIdle { available = true }
        assertEquals(before, gallery.getUnclippedBoundsInRoot())
        gallery.performTouchInput { click() }
        rule.runOnIdle {
            assertEquals(1, galleryClicks)
            visible = false
        }
        rule.runOnIdle { visible = true }
        rule.onNodeWithText("Camera").assertExists()
        rule.runOnIdle { available = false }
        rule.onNodeWithText("Camera").assertIsNotEnabled()
    }

    @Test
    fun sliderDisablesInvalidRangesAndResumesWithTheSuppliedValue() {
        var upper by mutableStateOf(100L)
        var value by mutableStateOf(20L)
        val changes = mutableListOf<Long>()
        rule.setContent {
            SharkordTheme {
                SliderControl(
                    label = "Quality", description = "", value = value, min = 5L, max = upper,
                    unit = "%", enabled = true, onValueChange = { changes.add(it) },
                    foregroundText = Color.White, primaryText = Color.White, accentColor = Color.Blue
                )
            }
        }
        val progress = SemanticsProperties.ProgressBarRangeInfo
        val slider = rule.onNode(SemanticsMatcher.keyIsDefined(progress))
        slider.assertIsEnabled()
        for (max in listOf(5L, 1L)) {
            rule.runOnIdle { upper = max }
            slider.assertIsNotEnabled()
        }
        rule.runOnIdle {
            value = 85L
            upper = 100L
        }
        slider.assertIsEnabled()
        assertEquals(85f, slider.fetchSemanticsNode().config[progress].current, 0.01f)
        rule.runOnIdle { assertTrue(changes.isEmpty()) }
    }

    @Test
    fun searchTimestampsFollowLocaleChanges() {
        var language by mutableStateOf("en-US")
        val message = SearchResultMessage(1, "message", 1, 7, 0, null, "message", "room", false)
        val file = SearchResultFile(SearchResultFileItem("id", "file.txt"), 2, 1, null, 0, "room", false)
        rule.setContent {
            SharkordTheme {
                DeviceConfigurationOverride(DeviceConfigurationOverride.Locales(LocaleList(language))) {
                    Column {
                        SearchResultItem(UnifiedMessageResult("m", 0, message), emptyList(), Color.White, Color.Gray, Color.Black) {}
                        SearchResultItem(UnifiedFileResult("f", 0, file), emptyList(), Color.White, Color.Gray, Color.Black) {}
                    }
                }
            }
        }
        for (tag in listOf("en-US", "ja-JP", "fr-FR")) {
            rule.runOnIdle { language = tag }
            val expected = SimpleDateFormat("MMM d, yyyy HH:mm", java.util.Locale.forLanguageTag(tag)).format(Date(0))
            rule.onAllNodesWithText(expected).assertCountEquals(2)
        }
    }
}
