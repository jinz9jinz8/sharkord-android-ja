# Verification for the Compose and Android build update

[PR #40](https://github.com/Vigno04/sharkord-android/pull/40) · `bump/updateCompose`

**All 60 JVM tests and 29 Android 16 instrumentation tests passed.** Kotlin compilation produced no warnings. `lintDebug` reported 0 errors and 1,877 warnings.

**Coverage limits.** On a Samsung SM-F966Q, the avatar and banner uploads succeeded after folding the phone during capture, but the server rejected both profile updates because the images exceeded its size limits. The server logo test used simulated results. The external camera check covered UI controls only. No physical USB camera was tested.

**Revision history.** Testing started at `e0f8444` and physical device checks began at `522124f`. The final review at `a07e526` reran the builds, Kotlin compilation, JVM tests and `lintDebug`. The Android instrumentation results come from the run after the camera changes. The full device checklist was not repeated for each commit.

IDs 01–27 refer to the original checklist. Multiple tests can cover the same ID.

- [Build and static analysis](#build-and-static-analysis)
- [Repository tests](#repository-tests)
- [Additional emulator and local checks](#additional-emulator-and-local-checks)
  - [Input, settings and navigation](#input-settings-and-navigation)
  - [Window and content widths](#window-and-content-widths)
  - [Members sheet height and scrolling](#members-sheet-height-and-scrolling)
  - [Camera availability and switching](#camera-availability-and-switching)
  - [Rear camera binding failure](#rear-camera-binding-failure)
  - [Media, downloads and notifications](#media-downloads-and-notifications)
  - [Content-Range parsing](#content-range-parsing)
- [Device checks](#device-checks)
  - [Japanese input, authentication and window changes](#japanese-input-authentication-and-window-changes)
  - [Settings photos](#settings-photos)
  - [Chat attachments and voice messages](#chat-attachments-and-voice-messages)
  - [Calls and screen sharing](#calls-and-screen-sharing)
  - [Remote media and notification navigation](#remote-media-and-notification-navigation)
  - [Startup and icons](#startup-and-icons)

## Build and static analysis

| Check | Recorded result |
| --- | --- |
| Debug and Release builds with JDK 17 | Both builds succeeded. Gradle reported deprecated features that will be incompatible with Gradle 10. An earlier launch check confirmed that the R8-optimized build reached the login screen. |
| Kotlin compilation | Zero Kotlin warnings across Debug, Release and test sources. The cleanup addressed 59 deprecations, 14 redundant null checks or branches and nine unused return values. These counts exclude duplicate Debug and Release diagnostics. |
| `lintDebug` | 0 errors and 1,877 warnings. The 409 `MissingTranslation` findings remain visible as warnings. No `StringFormatCount` findings remain. |

### Results during development

Two additional tests for external camera detection brought the JVM test count from 58 to 60.

| Change | Recorded result |
| --- | --- |
| Restored fully qualified names | The Debug build, JVM tests, Android test APK build and `lintDebug` completed successfully. |
| Corrected `HomeScreen` panel widths | The Debug app and test APKs built with JDK 17. All 58 JVM tests and 29 Android 16 instrumentation tests passed again. `lintDebug` still reported 0 errors and 1,877 warnings. |
| Updated `MembersBottomSheet` | The Debug app and test APKs built with JDK 17. All 58 JVM tests passed. The APK installed on the Samsung SM-F966Q had the same SHA-256 digest as the arm64 build. |
| Fixed camera switching and external camera detection | The Debug app and test APKs built. All 60 JVM tests and 29 Android 16 instrumentation tests passed. See [check 14](#camera-availability-and-switching) for the additional camera tests. |

## Repository tests

### JVM tests

| ID | Test class | Passed | Coverage |
| --- | --- | ---: | --- |
| 01 | `EmojiFeaturesTest` | 19 | Emoji search and shortcode conversion, HTML and Markdown round trips, links, code blocks, line breaks, animated image detection and explicit JSON nulls. |
| 01 | `MessagePreviewTest` | 20 | Preview visibility, missing metadata, URL extraction, redirect handling, relative URLs, Open Graph, JSON-LD and oEmbed. |
| 02 | `ChatScrollTest` | 8 | Follow new messages at the bottom, preserve position while reading history and count arrivals as rows change. A partially visible tall message does not count as reaching the end. |
| 03 | `MediaTransformTest` | 6 | Fit and center media, track an off-center pinch, clamp zoom to 0.25–5 times the fit scale and stop panning at the visible edges. Rounding at fit must still allow flicks. |
| 03 | `ViewerAttachmentTest` | 1 | Browse in chat order across posts, distinguish reused files and stop at either end. |
| 04 | `CameraAvailabilityTest` | 6 | Check presence, initial selection and switching with no cameras, front only, rear only, both, external only and an external camera paired with either a front or a rear camera. |
| | **Total** | **60** | **0 failures, 0 errors, 0 skipped** |

### Android 16 instrumentation tests

| ID | Test class | Passed | Coverage |
| --- | --- | ---: | --- |
| 05 | `ChatInputBarTest` | 3 | Complete a mention in the middle of a message, replace a reversed selection with an emoji and check the cursor and suffix. Undo in a new draft must not recover earlier text. |
| 12 | `MediaGestureTest` | 11 | Pinch, double-tap, pan, pointer count changes, flick thresholds, panel gestures and seek bar ownership. Check fit and zoom as the panel moves. |
| 12 | `MediaViewerTest` | 8 | Thumbnail transitions, fit and centering, header and navigation visibility, browsing, off-screen playback and scrolling to the selected attachment on dismissal. |
| 12 | `VideoThumbnailTest` | 4 | Inline play versus opening the viewer, long press, playback position, pause state, repeat mode and playback across photos in different posts. |
| 15 | `TakePhotoOptionTest` | 3 | Restore the banner target, deliver the original capture URI exactly once and deliver no URI after cancellation. A test activity result registry simulates the camera. |
| | **Total** | **29** | **All passed** |

## Additional emulator and local checks

These checks used temporary tests, manual interaction or simulated responses. They are separate from the repository totals. All 13 tests in the initial supplemental Android 16 suite passed. Later checks, including the panel width and notification tests, ran separately.

### Input, settings and navigation

| ID | Procedure | Observed result |
| --- | --- | --- |
| 06 | Enter distinct values in the login, recovery and password settings fields. Close and reopen recovery, then try Undo. | Each field retained the intended value during entry. Reopening recovery cleared both the text and undo history. |
| 07 | Toggle password visibility on the login screen. Check the other password fields. | The login password could be revealed and masked again. The other fields stayed masked. |
| 07 | Copy a dummy recovery code from login, user settings and the moderation sheet. Read the clipboard after each copy. | All three values matched. The login flow also showed confirmation and the code pasted correctly into chat. The message was never sent. |
| 08 | Select **Wipe all data** for Alice, cancel and reopen the dialog. Repeat after filtering the user list to Bob. | The checkbox was clear both when reopening Alice’s dialog and when opening Bob’s. The test used fictional users and never confirmed a deletion. |
| 09 | Drag the storage sliders, then change the supplied value and upper bound externally. | The displayed value, thumb and range followed the changes. |
| 10 | Enter and clear a custom emoji query. Paste text containing a newline. Drag the emoji sheet between its partial and full positions. | The field displayed a single line. The check did not inspect the stored text for newline characters. The sheet moved from partial to full expansion and back. |
| 10 | Drag the member, profile, server profile, moderation, role editor and three plugin sheets a short distance and release. | All eight returned to full expansion without stopping halfway. |
| 10 | Switch channel settings tabs, change and cancel an invite expiration, then open and dismiss search. | Tab selection, invite controls and search behaved as expected. |
| 11 | Resolve six channel permission names and six descriptions, disk usage and streaming statistics in English, Japanese, Czech, Spanish, French, Russian, Turkish and Chinese. | The strings resolved with the expected resource IDs and format arguments. |
| 11 | Switch between English, Japanese and French for user-list dates and media times. Switch the app from English to Japanese for profile and moderation dates. Check RTL layout. | Dates and times updated. Month names localized, while the existing month–day–year order remained. The search back arrow and send icon mirrored in RTL. |
| 16 | Exercise Back in a test navigation stack with the viewer over chat. Return from settings and simulate the transition after account deletion. | Back dismissed the viewer before leaving chat. Settings returned to Home. The simulated deletion transition cleared authenticated destinations. |
| 17 / 22d | In the password tab of User Settings, start an edge swipe and cancel it. Complete the next swipe. Repeat Back after disconnecting. | Cancellation preserved the tab and input. Completing Back returned to Home once. After disconnection, Back from login reached the launcher without reopening chat. |
| 18 | Schedule 15-minute sync on the upstream build, install the update over it, change the interval to 60 minutes and cancel. | The existing WorkManager request kept its ID across the update. Rescheduling and cancellation worked. This checked scheduling only. |
| 19 | Launch the login screen, start the foreground voice service and record audio on API 28, 29 and 30. | Each emulator reached login, started the service and produced recording data. These checks did not measure call quality. |
| 19 | Load the standard and round adaptive icon layers. Inspect the launcher and fallback server logo on API 36. | Foreground, background and monochrome layers loaded. The default icon, themed icon and fallback logo rendered. |
| 20e | Keep the keyboard open and scroll the channel and DM lists to the bottom with local test data. Select the last row of each. | Both final rows remained visible and selectable above the keyboard. |
| 22e | In a 720 dp window, vary the horizontal `Scaffold` insets to give `HomeScreen` 640, 600, 599 and then 640 dp. Repeat for a channel and a DM. | At 600 and 640 dp, the list occupied 320 dp and chat filled the remaining width. At 599 dp, chat filled the entire content area. Restoring the width restored the split view. |
| 22f | With 620 dp available, swipe from split view to full-width chat and back in a channel and a DM. | The left edge of each chat snapped to 0 dp and back to 320 dp from the start of the content area. The right edge aligned with the content boundary at both stops. |

Checks 22e and 22f used four temporary instrumentation tests on an Android 16 emulator with local data. On `9b92b49`, all four failed the initial layout check. The chat header extended 80 dp beyond the content area at 640 dp and 100 dp at 620 dp. All four passed with the `HomeScreen` fix.

### Window and content widths

**22g — Three-button navigation.** A temporary instrumentation test ran on Android 14 (API 34) and Android 16 (API 36) emulators. The test app targeted API 37 and reproduced the app's `Scaffold` setup with `WindowInsets.systemBarsIgnoringVisibility` and `innerPadding`. Rotating each emulator between the two landscape orientations moved the system's 126 px navigation bar between the left and right edges. Both orientations gave the same widths.

All widths are in pixels. In the default configuration, the activity omitted the call to `enableEdgeToEdge()`.

| Measurement | Android 14 default | Android 14 with `enableEdgeToEdge()` | Android 16 default | Android 16 with `enableEdgeToEdge()` |
| --- | ---: | ---: | ---: | ---: |
| `Display.getMetrics()` | 2,298 | 2,298 | 2,424 | 2,424 |
| `resources.displayMetrics.widthPixels` | 2,298 | 2,298 | 2,424 | 2,424 |
| `WindowMetrics.bounds.width()` | 2,424 | 2,424 | 2,424 | 2,424 |
| `LocalWindowInfo.current.containerSize.width` | 2,424 | 2,424 | 2,424 | 2,424 |
| Compose root (`Scaffold`) | 2,298 | 2,424 | 2,424 | 2,424 |
| Content after `innerPadding` | 2,298 | 2,298 | 2,298 | 2,298 |
| `BoxWithConstraints` inside the content (`constraints.maxWidth`) | 2,298 | 2,298 | 2,298 | 2,298 |

On Android 14, calling `enableEdgeToEdge()` widened the Compose root by 126 px. On Android 16, the root already spanned the full window. In every case, `LocalWindowInfo` included the navigation bar and `constraints.maxWidth` matched the 2,298 px available for the panels. Subtracting the bar width again would leave the panels 126 px too narrow.

### Members sheet height and scrolling

**22h — Layout and drag behavior.** A temporary instrumented copy of the sheet displayed 40 test members on an Android 16 Pixel 9 emulator at 420 dpi. The test covered portrait (411.43 × 923.43 dp) and two landscape sizes (923.43 × 411.43 dp and 617.14 × 411.43 dp), each with gesture and three-button navigation.

| Configuration | Observed result |
| --- | --- |
| `fillMaxHeight(0.85f)` on the sheet | In portrait, the expanded sheet left a 138.67 dp gap below it. |
| 15% top padding on the sheet and `fillMaxSize()` on the inner column | The sheet occupied the bottom 85% of the window. In portrait, dragging the sheet down 60.19 dp moved its content only 6.10 dp. |
| Same layout with `consumeWindowInsets` for the top padding | The sheet and its content both moved 60.19 dp. The expanded sheet left **0 dp** below it in all six configurations. |

During opening, the top edge briefly overshot its resting position by up to 1.14 dp. The largest transient gap at the bottom was 0.177 dp, less than half a pixel at 420 dpi. The sheet returned to its resting position without overshooting after a drag and stayed in place when scrolling past the last member. See [22i](#japanese-input-authentication-and-window-changes) for the separate check on a physical device.

### Camera availability and switching

**14 — Camera configurations.** These Android 16 emulator checks ran separately from the repository tests. The JVM tests in check 04 also covered rear-only selection and external cameras paired with a front or rear camera.

| Configuration | Procedure | Observed result |
| --- | --- | --- |
| No cameras | Inspect chat attachments, call controls and device settings. | Camera actions were hidden. Chat skipped both camera and microphone permission requests for capture. |
| Front only | Open chat capture and take a photo. | The front camera produced a photo that decoded successfully. |
| Front and rear | Open chat capture, switch to the front camera, take a photo and switch back. | The preview started on the rear camera, switched to the front and returned to the rear. The front photo decoded successfully. |
| External only (simulated) | Supply only `LENS_FACING_EXTERNAL` in a temporary build. Tap the settings photo option and the in-call camera toggle with test callbacks. | Both callbacks ran. The call toggle changed from **Enable Camera** to **Disable Camera**. The front/back switch and chat camera option stayed hidden. |

The external-only check did not exercise a physical USB camera, the system camera app or a live WebRTC video stream.

#### Rear camera binding failure

On the dual-camera emulator, `ProcessCameraProvider.hasCamera()` returned `true` for both directions. A temporary test bound an extra `ImageCapture` and `ImageAnalysis` to the rear camera before opening chat capture. CameraX threw `IllegalArgumentException` when the app tried to bind preview, photo and video together. The test then released the extra use cases and kept the capture screen open.

- **Before the fix**, the **Flip Camera** visibility assertion failed. The user could only close the screen.
- **After the fix**, the error screen showed white close and switch icons on black in the light theme. The shutter was hidden. The front camera stayed idle until the test tapped **Flip Camera**. The front preview reached `STREAMING`, and the saved photo decoded at 1440 × 1920 pixels.

### Media, downloads and notifications

| ID | Procedure | Observed result |
| --- | --- | --- |
| 13 | Move the video host to the paused lifecycle state. | Playback stopped and the player cleared its request to play. |
| 13 | Serve simulated HTTP responses for parallel and partial downloads, then omit the total size. Compare the downloaded bytes. | Range requests returned the expected data. An unknown total triggered a sequential download. |
| 15 | Recreate settings during permission requests and capture for avatars, banners and server logos. Deliver simulated results through a test registry. | The selected target survived recreation. The registry covered result delivery without opening a camera app or contacting a server. See 23b–23c for device coverage. |
| 24b (dismissal) | Close the chat camera with × while recording on both upstream and the PR build. Intercept the capture callback before upload. | **Existing behavior.** CameraX could still invoke `onVideoCaptured` after dismissal when finalization succeeded. The check stopped before any upload. |
| 26d | Grant and then deny `POST_NOTIFICATIONS`. In each state, create the message channel and post a message. With permission, post again under the same ID. | The high-importance channel existed in both cases. With permission, the notification contained plain text, a content intent and one action. The second post replaced the first. Without permission, no message notification appeared. |
| 26e | Start the voice service and trigger mute and deafen with notification permission granted and denied. Capture outgoing requests with a test WebSocket. | Both runs created the low-importance call channel and sent the expected `voice.updateState` values. With permission, the foreground notification and action labels updated. |

The two notification tests passed in each permission state, for four local test executions. The WebSocket recorded outgoing requests without a live voice server.

#### Content-Range parsing

**13 — Parser check.** A separate JVM check called `HttpUtil.getDocumentSize()` from the Media3 1.3.1 AARs. It used a local implementation of Android’s `TextUtils.isEmpty()`. The inputs below are the complete header values.

| `Content-Range` | Parser result |
| --- | ---: |
| `bytes 0-0/2097152` | `2097152` |
| `bytes 9-2/2097152` | `2097152` |
| `broken` | `-1` |
| `bytes 0-0/9223372036854775808` | `NumberFormatException` |

The parser returned the same total for a valid range and a reversed range. `ParallelDownloader` treats an unknown or overflowing total as a reason to download sequentially. This check covered size extraction only. It did not test how the downloader handles invalid responses to later chunk requests.

## Device checks

The Samsung SM-F966Q was used for folding and display changes. The Pixel 7a and Pixel 4a (5G) joined the same voice channel under separate test accounts. Checks 25a and part of 27a–27b used emulators, as indicated below.

### Japanese input, authentication and window changes

| ID | Procedure | Observed result |
| --- | --- | --- |
| 20a | Convert and reconvert Japanese text with the IME, then insert line breaks. | No characters disappeared or appeared twice. |
| 20b | Complete a mention and insert an emoji in the middle of a sentence. | The text after the insertion point remained intact. |
| 20c | Edit a posted message, then cancel an edit. | No unrelated text appeared in the editor. |
| 20d | Start a draft or reply, change channels and return. | The other channel opened with an empty input field. Returning did not restore the draft, even when the reply target remained selected. Draft restoration is outside this PR. |
| 21a | Change a setting, force-stop the app and relaunch it. | The session and the changed setting survived. |
| 21b | Authenticate at startup, then try again and cancel the biometric prompt. | Authentication succeeded. Canceling cleared the saved session and returned to login, matching upstream behavior. |
| 21c | On the Pixel 7a, connect through a test reverse proxy. After **Next**, complete its six-digit challenge in the in-app WebView and continue signing in. | Sharkord reused the verification cookie without repeating the challenge. The proxy recorded HTTP 200 for both `/info` and `/login`. |
| 22a | Start with the side panel half open on the inner display. Fold and unfold the phone. Repeat for chat and DMs. | The panel disappeared on the cover display and returned to the split position on the inner display in both cases. |
| 22b | On an earlier build, open the member list on the inner display, rotate and drag the split-screen divider. | The sheet tracked the window width. At extremely narrow widths the layout degraded slightly. Check 22i did not establish whether this still happens at those widths. |
| 22c | Fold and unfold the phone with the media viewer open. Check fit, zoom and pan boundaries. | The media fit the visible area and panning stopped at the expected edges. |
| 22i | On the Samsung SM-F966Q, open the updated members sheet on a server with 15 members and scroll the list up and down. | **Passed.** The sheet displayed correctly and the list scrolled in both directions. |

### Settings photos

| ID | Procedure | Observed result |
| --- | --- | --- |
| 23a | Cancel avatar capture, then repeat and deny camera permission. | The previous image remained and settings stayed usable in both cases. |
| 23b | On the SM-F966Q, start avatar capture, fold the phone while the system camera is open and accept the photo. Repeat for the banner. Inspect upload and profile update logs. | **Partial.** Each file uploaded successfully. The app called the correct update method exactly once for each target. The server rejected both profile updates and the thumbnails stayed unchanged. |
| 23c | Capture a server logo and confirm the updated logo on a physical device. | **Skipped.** This path also sends the original photo at full size. Simulated restoration passed in check 15. The server’s response to a real logo update remains unknown. |

In check 23b, the server applied its size limits when updating the profile, after accepting the file uploads.

| Target | Update method | Captured size | Server limit | Profile update |
| --- | --- | ---: | ---: | --- |
| Avatar | `users.changeAvatar` | 4,182,478 bytes | 1 MB | Rejected |
| Banner | `users.changeBanner` | 2,618,230 bytes | 2 MB | Rejected |

### Chat attachments and voice messages

**24a — Photos.** Send a front-camera photo, a rear-camera photo and a gallery image as chat attachments. All three appeared once in the correct orientation.

**24b — Video.** Set the device orientation before opening the chat camera. Switch lenses **before** recording. Once the preview changes, hold the shutter, speak for a few seconds, tap the red stop button and send the clip. Play the posted video and check the selected lens, motion, orientation and sound.

| ID | Orientation | Lens sequence before recording | Playback |
| --- | --- | --- | --- |
| 24b-1 | Portrait | Rear → front | Front camera, upright, continuous motion |
| 24b-2 | Portrait | Rear → front → rear | Rear camera, upright, continuous motion |
| 24b-3 | Landscape | Rear → front | Front camera, upright, continuous motion |
| 24b-4 | Landscape | Rear → front → rear | Rear camera, upright, continuous motion |

**24b-5 — Audio.** The posted video contained the recorded speech, but the volume was low. The test did not isolate recording gain from playback volume.

| ID | Voice message procedure | Observed result |
| --- | --- | --- |
| 24c-1 | With no text or attachments, tap the microphone, record and tap Send. | The message was sent. In tap mode, × is the cancel control. |
| 24c-2 | Hold the microphone until the slide-to-cancel hint appears. Keep the finger down and slide left to the middle of the input bar. | Recording stopped and no message was posted. Cancellation has no vibration cue. |
| 24c-3 | Hold the microphone and release in place. | Exactly one voice message appeared, showing 0:01. |
| 24c-3a | Play the sent voice message and check the content and duration. | Both matched the recording. |
| 24c-4 | Check the vibration at recording start and inspect the Pixel 7a vibration history. | Android completed the 50 ms pulse for the tap and the second long press. It suppressed the first long-press pulse because it overlapped a notification vibration. |

### Calls and screen sharing

**25a — Resolution options (emulator).** On an Android 16 Pixel 9 Pro Fold emulator, open Call Settings directly and reopen the resolution menu after each display change. This check covered the available options without an active call. It did not measure the resolution of a live stream.

| Display state | Resolution labeled **Native** (px) | Result |
| --- | --- | --- |
| Folded, portrait | 1080 × 2424 | All four options matched |
| Unfolded | 2076 × 2152 | All four options matched |
| Rotated 90° | 2152 × 2076 | All four options matched |
| Rotated back | 2076 × 2152 | All four options matched |
| Folded again | 1080 × 2424 | All four options matched |

The app derives the **Native** option from the width and height in `displayMetrics`. The other options divided those dimensions by 2, 3 and 4, discarding fractional pixels.

**25b — Two-device call.** In checks 25b and 25c, A is the Pixel 7a and B is the Pixel 4a (5G). In the portrait layout used for this check, output was third from the right in the header and input was second from the right. Keep the receiving phone muted during each one-way audio check.

| ID | Procedure | Observed result |
| --- | --- | --- |
| 25b-1 | Speak while muted and compare with the unmuted state. | The other phone received no speech while the sender was muted. |
| 25b-2 | Speak on B. On A, switch output from **Earpiece** to **Stereo** and back. | A switched between the earpiece and built-in speaker. Audio routing logs confirmed two complete cycles. |
| 25b-3 | Connect a call-capable Bluetooth headset to each phone. Select Bluetooth for input and output on both. Speak from A to B, reverse the mute states and speak from B to A. Then set A's output to **Stereo**. | Both directions were audible through the receiving headset. After the switch, B's speech came through A's built-in speaker. |
| 25b-4 | Mute both microphones. Enable A's camera, watch on B, switch cameras twice on A and turn the camera off. | B showed live motion from both cameras and returned to the original view. Disabling video removed the feed and kept the call connected. |

A's audio logs confirmed Bluetooth microphone use. Switching output to **Stereo** also moved input to the phone's rear microphone. The input later returned to Bluetooth. B's microphone route was not independently verified in logs. Both phones were muted during camera switching, so that check did not establish audio continuity.

**25c — Share the entire screen.** Keep both microphones muted and cameras off. A shares and B watches the participant list.

| Step | Action on A | Observed result |
| --- | --- | --- |
| Start | Tap screen sharing and approve the entire screen in the Android prompt. | A new tile showed A's screen. |
| Background | Go to the Android home screen, open Calculator and enter 123. | The home screen, Calculator and live digit changes appeared. The call stayed connected. |
| Return | Open Sharkord from Recents. | A's Sharkord screen appeared. A did not need to rejoin or grant permission again. |
| Stop | Tap the same sharing control. | The shared tile disappeared and the call continued. A's control returned to its start state. |

### Remote media and notification navigation

| ID | Procedure | Observed result |
| --- | --- | --- |
| 26a-1 | On the SM-F966Q, seek well ahead in a ten-minute remote video. Compare the Media3 cache segments with offsets in the source file. | Seeking worked. The continuous cached prefix ended near 1:02. A new segment started near 8:12 at byte offset 55,342,583, about 32 ms after finger release. This confirms the seek went beyond the cached prefix. |
| 26a-2 | Go Home during playback, return to the app and press Play. | The video was paused on return and resumed from the previous position. |
| 26b | Save the attachment on the SM-F966Q. Retrieve it from Downloads with `adb pull` and compare it with the original. | Both files were 67,384,966 bytes. SHA-256 matched and `cmp` confirmed byte-for-byte equality. |
| 26c | On the Pixel 7a, allow notifications for all messages. Keep one text channel open while the Pixel 4a (5G) posts to another. Go to the home screen and tap the notification body. | The Pixel 7a opened the channel containing the new post. The separate **Mark as read** action was not exercised. |

### Startup and icons

| ID | Procedure | Observed result |
| --- | --- | --- |
| 27a, 27b | Force-stop and launch in light and dark mode after adding `icon_preferred`. | The logo and matching background appeared in both modes on the SM-F966Q. |
| 27a, 27b | **Emulator.** Cold-start the app on Android 9 and Android 16 in both light and dark mode. | All four runs reached the server URL screen. The logo fit within the mask and the system bar icons remained visible. |
| 27c | Enable themed icons on the Pixel 7a. Inspect the home screen and dock in light and dark mode. | The shark outline, dorsal fin, tail and teeth were distinguishable in both modes. |
| 27d | Turn themed icons off again on the physical device. | **Excluded.** The launcher controls that transition. Check 19 covered both icon variants on the emulator. |

On the SM-F966Q running API 37, the initial build went straight to automatic login without a visible logo. Holding the splash screen for 1.5 seconds still showed only the background. After adding only `android:windowSplashScreenBehavior=icon_preferred`, the logo appeared about 62 ms after the activity start event without an artificial delay. This was a single recording per condition. The timing measures the first visible frame relative to `ActivityTaskManager: START`. Logo decoding time was not measured separately.
