# Major changes by file

[PR #40](https://github.com/Vigno04/sharkord-android/pull/40) · `45b4a0f` → `a07e526`

This summary covers **104 of the 110 changed files**. The verification report covers the six test files. To focus on the code changes, enable **Hide whitespace** in the GitHub diff.

- [Debug manifest, audio and data services](#debug-manifest-audio-and-data-services)
- [Shared UI and emoji](#shared-ui-and-emoji)
- [Chat input and capture](#chat-input-and-capture)
- [Home, media and calls](#home-media-and-calls)
- [Login and settings](#login-and-settings)
- [Voice, utilities and startup](#voice-utilities-and-startup)
- [Resources, translations and manifest](#resources-translations-and-manifest)
- [Build and documentation](#build-and-documentation)

## Debug manifest, audio and data services

### `app/src/debug/AndroidManifest.xml`

- Declare `ACCESS_LOCAL_NETWORK` only in debug builds for LAN testing on Android 17 and later.
- After installing the debug APK, grant access on the test device with `adb shell pm grant com.sharkord.android android.permission.ACCESS_LOCAL_NETWORK`.

### `app/src/main/java/com/sharkord/android/audio/SoundEngine.kt`

- Replace the deprecated `Context.VIBRATOR_SERVICE` lookup with `Context.vibrateBriefly()` from `Vibration.kt`.
- Remove an unused `AudioManager` lookup.

### `app/src/main/java/com/sharkord/android/data/model/Models.kt`

- Add `nameId` and `descriptionId` to each `ChannelPermission` entry so callers can reference string resources directly without looking up IDs by name at runtime.

### `app/src/main/java/com/sharkord/android/data/network/HttpClient.kt`

- Remove redundant null checks and flatten the response handling code. OkHttp guarantees a non-null `Response.body`.
- Replace `Uri.parse()` with the AndroidX KTX extension `toUri()`.

### `app/src/main/java/com/sharkord/android/data/network/MessageSyncWorker.kt`

- Use the AndroidX KTX extension `SharedPreferences.edit {}` to save the latest unread message count for each channel.

### `app/src/main/java/com/sharkord/android/data/network/ParallelDownloader.kt`

- Centralize request construction in `downloadRequest()`. It encodes spaces in URLs as `%20`, sets the `User-Agent` header and adds a `Range` header when needed.
- Opt in to Media3's `UnstableApi` to use `HttpUtil.buildRangeRequestHeader()` and `HttpUtil.getDocumentSize()`.
- If the initial `Range: bytes=0-0` request returns `200 OK`, save the response body directly. For a partial response, read the total size from `Content-Range`. This does not validate the start and end offsets.
- Fall back to a sequential download if the total is unknown, exceeds the range of `Long` or is at most `minChunkSize` (1 MiB by default).
- Remove redundant null checks on OkHttp's `Response.body`.

### `app/src/main/java/com/sharkord/android/data/network/SharkordClient.kt`

- On the first call to `initialize(context: Context)`, resolve and validate the `Application` instance. Use that same instance to initialize `SessionManager` and `VoiceEngine` and to create the notification channel.
- Keep the public API unchanged.
- Replace `Uri.parse()` with the AndroidX KTX extension `toUri()`.

### `app/src/main/java/com/sharkord/android/data/network/SharkordMediaDataSource.kt`

- Build the `Range` header with Media3's `HttpUtil.buildRangeRequestHeader()`.
- Annotate `mediaCache: SimpleCache?` with `@UnstableApi`.
- Replace `Uri.parse()` with the AndroidX KTX extension `toUri()`.

### `app/src/main/java/com/sharkord/android/data/network/VoiceEngine.kt`

- Store an `Application` reference to avoid retaining a shorter-lived `Context`.
- Remove audio focus branches for API levels below `minSdk`.
- Retrieve `AudioManager` with the AndroidX KTX extension `getSystemService<T>()`.

### `app/src/main/java/com/sharkord/android/data/network/VoiceService.kt`

- On Android 10 and later, set the `MEDIA_PROJECTION` foreground service type only while sharing the screen. On Android 11 and later, also set `MICROPHONE` and, when the camera is active, `CAMERA`.
- Remove API checks for versions below `minSdk`.
- Migrate notification updates and channel creation to `NotificationManagerCompat` and `NotificationChannelCompat`.
- Obtain the call overlay's `WindowManager` with the AndroidX KTX extension `getSystemService<WindowManager>()`.
- Check `POST_NOTIFICATIONS` before refreshing the call notification on Android 13 and later. Continue sending mute and deafen changes to the server even when permission is denied.

### `app/src/main/java/com/sharkord/android/data/session/SessionManager.kt`

- Use the AndroidX KTX extension `SharedPreferences.edit {}` for preference writes.

## Shared UI and emoji

### `app/src/main/java/com/sharkord/android/ui/components/CameraAvailability.kt`

- Read lens directions asynchronously with `CameraManager`. Count multiple cameras facing the same way as one direction. Include `LENS_FACING_EXTERNAL` in `fromLensFacings()`.
- Use `hasCamera` for calls and system photo capture, including external cameras. Chat capture requires `hasFrontOrBack`. Switching requires both a front and a rear camera (`canSwitch`).
- Use `selectLens()` to honor the selected direction when available. Chat prefers the rear camera and uses the front camera when no rear camera is detected.

### `app/src/main/java/com/sharkord/android/ui/components/CopyRecoveryCode.kt`

- Add `rememberCopyRecoveryCode()` to share the copy action across `LoginScreen`, `ModViewSheet` and `UserSettingsScreen`.
- Replace the deprecated clipboard API with `LocalClipboard`. Call its suspending `setClipEntry()` function from a coroutine.

### `app/src/main/java/com/sharkord/android/ui/components/ImageUtils.kt`

- `UseKtx` — Use AndroidX KTX for bitmap scaling and pixel access.

### `app/src/main/java/com/sharkord/android/ui/components/ProxyAuthWebViewDialog.kt`

- Replace `Uri.parse()` with the AndroidX KTX extension `toUri()`.
- Suppress `SetJavaScriptEnabled` where reverse-proxy authentication and CAPTCHA pages may require JavaScript.

### `app/src/main/java/com/sharkord/android/ui/components/TextFieldStateUtils.kt`

- Add `TextFieldState.resetText()` to replace the field contents, move the cursor to the end and clear the undo history. The default value is an empty string.
- Use it in `LoginScreen`, `LoginViewModel`, `ChatPanel` and `UserSettingsViewModel`.

### `app/src/main/java/com/sharkord/android/ui/emojipicker/data/EmojiRepositoryImpl.kt`

- Save recent emoji with the AndroidX KTX extension `SharedPreferences.edit {}`.

### `app/src/main/java/com/sharkord/android/ui/emojipicker/presentation/EmojiPicker.kt`

- Replace the deprecated `rememberModalBottomSheetState()` with `rememberBottomSheetState(initialValue = SheetValue.Hidden)`.
- Migrate the `BasicTextField` in `EmojiSearchBar` to `TextFieldState` and keep it single-line. This private function already had no callers upstream, so the migration has no visible effect.

## Chat input and capture

### `app/src/main/java/com/sharkord/android/ui/home/components/chat/AttachmentMenu.kt`

- Check `hasFrontOrBack` before showing **Camera**. On a device with only an external camera, the chat menu still offers **Gallery** and **Files**.
- Use the `AutoMirrored` file icon.

### `app/src/main/java/com/sharkord/android/ui/home/components/chat/CameraCaptureScreen.kt`

- Recheck camera availability before requesting capture permissions. If Android reports neither a front nor a rear camera, show a toast and close the screen.
- Show a progress indicator while CameraX initializes and an inline error if initialization or binding fails.
- Set `canSwitch` from CameraX’s lens checks before calling `bindToLifecycle()`. If CameraX detects both directions but cannot bind preview, photo and video on the selected camera, **Flip Camera** stays available. The user can try the other lens without closing the screen. The shutter stays hidden until binding succeeds.
- Draw the close and switch icons in white against the black background while the preview is unavailable, including in the light theme.
- Manage binding with `DisposableEffect` so a late callback cannot bind the camera after the screen closes. Replace `unbindAll()` with a call that releases only this screen's preview, photo and video use cases.
- Hide the switch during recording, finalization and compression. Guard against starting another recording before the previous one finishes.
- Remove the unused `cameraExecutor`. Camera initialization, photo capture and video recording callbacks already used `ContextCompat.getMainExecutor(context)`.
- `DEPRECATION` — Use `androidx.lifecycle.compose.LocalLifecycleOwner`.
- `UnsafeOptInUsageError` — Address 25 findings by adding `@OptIn(UnstableApi::class)` to the code that compresses video with Media3.
- `AutoboxingStateCreation` — Replace `mutableStateOf` with `mutableIntStateOf`.

### `app/src/main/java/com/sharkord/android/ui/home/components/chat/ChatBottomPanel.kt`

- Use the shared `TextFieldState` and remove the `onInputTextChanged` and `onType` parameters. The parent `ChatPanel` now handles typing notifications.
- Use `insertChatText()` for both standard and custom emoji. Handle selections made in either direction.
- `UseKtx` — Save the keyboard height with `SharedPreferences.edit {}`.

### `app/src/main/java/com/sharkord/android/ui/home/components/chat/ChatInputBar.kt`

- Replace `TextFieldValue` with `TextFieldState` and remove the `onInputTextChanged` parameter.
- Use `insertChatText()` for mention, channel and emoji completions. Handle selections made in either direction.
- Use `vibrateBriefly()` when recording starts.
- `DEPRECATION` — Update the `BasicTextField` and `CircularProgressIndicator` calls and replace the deprecated `VIBRATOR_SERVICE` lookup.
- Unused return values — Declare the lambdas that start and cancel recording as `() -> Unit`.
- `LocalContextGetResourceValueCall` — Pass string resource IDs directly to `Toast`.
- `DefaultLocale` — Format recording time with `formatMediaTime()`.
- `UseKtx` — Replace `Uri.parse()` with `toUri()`.
- Suppress `ModifierParameter`.

### Chat toolbar and message menu

`app/src/main/java/com/sharkord/android/ui/home/components/chat/ChatTopBar.kt`<br>
`app/src/main/java/com/sharkord/android/ui/home/components/chat/MessageContextMenu.kt`

- Suppress `ModifierParameter` in both files.

### `app/src/main/java/com/sharkord/android/ui/home/components/chat/RecentEmojiPrefs.kt`

- `UseKtx` — Use `SharedPreferences.edit {}` to save recent reactions and recently used custom emoji.

## Home, media and calls

### `app/src/main/java/com/sharkord/android/ui/home/components/AudioPlayer.kt`

- Use the AndroidX KTX extension `getSystemService<T>()` for `SensorManager`, `AudioManager` and `PowerManager`.
- `UseKtx` — Replace `Uri.parse()` with `toUri()`.
- `DefaultLocale` — Format playback time with `formatMediaTime()`.
- `ObsoleteSdkInt` — Remove the branch for API levels below `minSdk` and the associated null checks.
- The `Wakelock` and `WakelockTimeout` warnings remain out of scope. Handling unavailable system services still needs review.

### `app/src/main/java/com/sharkord/android/ui/home/components/CategorySection.kt`

- `AutoboxingStateCreation` — Use `mutableFloatStateOf` for the drag offset and `mutableIntStateOf` for the starting index.

### `app/src/main/java/com/sharkord/android/ui/home/components/ChannelItem.kt`

- Use the `AutoMirrored` volume icon for voice channels.

### `app/src/main/java/com/sharkord/android/ui/home/components/ChatPanel.kt`

- Replace `TextFieldValue` with a `TextFieldState` shared by `ChatInputBar` and `ChatBottomPanel`.
- Collect text changes with `snapshotFlow` to send typing notifications from one place. Skip the initial value.
- Use `resetText()` when entering or leaving edit mode and after a successful send or edit. The field resets at the same points as before. Clearing its undo history prevents Undo from restoring an earlier draft or message.
- **Known limitation.** A successful send or edit still clears text typed while the request was pending. Undo can no longer recover that text. This PR leaves the timing of the reset unchanged.
- `DEPRECATION` — Replace `Divider` with `HorizontalDivider`.
- Unused return value — Declare `dismissInputPanel` as `() -> Unit`.
- `LocalContextGetResourceValueCall` — Pass string resource IDs directly to `Toast`.
- `UseKtx` — Replace `Uri.parse()` with `toUri()`.
- Suppress `ModifierParameter`.

### `app/src/main/java/com/sharkord/android/ui/home/components/CustomEmojiPicker.kt`

- Migrate the search field from the deprecated `String` overload of `BasicTextField` to `TextFieldState`.
- Replace `singleLine = true` with `TextFieldLineLimits.SingleLine`.
- Clear the query with `clearText()`.

### `app/src/main/java/com/sharkord/android/ui/home/components/CustomVideoPlayer.kt`

- Pause playback on `ON_PAUSE` with `LifecycleEventEffect`. This replaces manual registration and removal of a `LifecycleEventObserver`.
- `DefaultLocale` — Format playback time with `formatMediaTime()`.
- `UseKtx` — Replace `Uri.parse()` with `toUri()` and `bitmap.getPixel(x, y)` with `bitmap[x, y]`.
- Suppress `InflateParams` because the `AndroidView` factory receives no parent view and Compose controls the player size.

### `app/src/main/java/com/sharkord/android/ui/home/components/DmsListPanel.kt`

- Use the `AutoMirrored` back arrow.
- Suppress `ModifierParameter`.

### `app/src/main/java/com/sharkord/android/ui/home/components/FullscreenScreenShareDialog.kt`

- `AutoboxingStateCreation` — Store the scale with `mutableFloatStateOf`.

### `app/src/main/java/com/sharkord/android/ui/home/components/LinkPreviewEnricher.kt`

- Read up to 512 KiB with OkHttp's `response.peekBody()`. Change `MAX_HTML_BYTES` to `Long` to match the parameter type.
- Decode the returned byte array with `String(bytes, Charsets.UTF_8)`. The constructor needs no explicit offset or length and works on Android 9 and later.

### `app/src/main/java/com/sharkord/android/ui/home/components/MediaTime.kt`

- Share `formatMediaTime()` across playback and recording. Treat negative durations as zero and retain total minutes, so one hour displays as `60:00`.
- Pass `LocalLocale.current.platformLocale` explicitly, preserving the use of localized digits in locales such as Arabic and Persian.

### `app/src/main/java/com/sharkord/android/ui/home/components/MembersBottomSheet.kt`

- Use `Color.Transparent` directly when the banner color is `null`.
- `DEPRECATION` — Replace `rememberModalBottomSheetState()` with `rememberBottomSheetState()` and `Divider` with `HorizontalDivider`.
- `ConfigurationScreenWidthHeight` — Set the top padding on `ModalBottomSheet` to 15% of `LocalWindowInfo.current.containerDpSize.height`. The inner `Column` uses `fillMaxSize()` so the handle, list and bottom inset fit in the lower 85% of the window.
- Consume the top padding with `consumeWindowInsets` so the handle and content move with the sheet during a drag. Let Material 3 handle the bottom inset.
- Apply horizontal `safeDrawing` insets before the sheet's width limit to keep the sheet clear of side navigation bars and display cutouts.
- `UseKtx` — Replace `Color.parseColor()` with `toColorInt()`.

### `app/src/main/java/com/sharkord/android/ui/home/components/MessageItem.kt`

- Obtain `ClipboardManager` with the AndroidX KTX extension `getSystemService<T>()`.
- `UseKtx` — Replace `Uri.parse()` with `toUri()` in three places.
- Suppress `ModifierParameter`.

### `app/src/main/java/com/sharkord/android/ui/home/components/ProfileBottomSheet.kt`

- Format dates with `LocalLocale.current.platformLocale` so Compose can observe locale changes. Reads of `Locale.getDefault()` do not trigger recomposition.
- Skip color parsing when the banner color is `null`.
- `DEPRECATION` — Update the bottom sheet and divider APIs and use the `AutoMirrored` send icon.
- Remove a redundant non-null assertion (`!!`).
- `UseKtx` — Replace `Color.parseColor()` with `toColorInt()` in two places.

### `app/src/main/java/com/sharkord/android/ui/home/components/SearchPanel.kt`

- `DEPRECATION` — Use the `AutoMirrored` back arrow.
- `UseOfNonLambdaOffsetOverload` — Remove an animation whose offset was always `0.dp`, along with its state.
- The two `Locale.getDefault()` calls inside `remember` remain unchanged. Lint reports no `NonObservableLocale` finding here.

### `app/src/main/java/com/sharkord/android/ui/home/components/ServerProfileBottomSheet.kt`

- `DEPRECATION` — Replace `rememberModalBottomSheetState()` with `rememberBottomSheetState()` and keep partial expansion disabled.
- Replace `Divider` with `HorizontalDivider`.

### Voice grid and video renderer

`app/src/main/java/com/sharkord/android/ui/home/components/VoiceGridItem.kt`<br>
`app/src/main/java/com/sharkord/android/ui/home/components/WebRtcVideoRenderer.kt`

- Suppress `ModifierParameter` in both files.

### `app/src/main/java/com/sharkord/android/ui/home/components/VoicePanel.kt`

- Show **Enable Camera** even when Android reports only an external camera. Keep **Disable Camera** available while video is on. Show **Switch Camera** only when video is on and both front and rear cameras are present.
- Use the AndroidX KTX extension `getSystemService<T>()` for `MediaProjectionManager`, `SensorManager` and `AudioManager`. The UI still assumes all three services are available.
- `DEPRECATION` — Use `AutoMirrored` icons for audio output and screen sharing.
- `AutoboxingStateCreation` — Replace `mutableStateOf` with `mutableIntStateOf`.
- `ObsoleteSdkInt` — Remove a branch for API levels below `minSdk`.
- Suppress `ModifierParameter`.

### `app/src/main/java/com/sharkord/android/ui/home/ChatViewModel.kt`

- Wrap the OkHttp `Response` in `use` so it closes even on HTTP errors.
- Retrieve `DownloadManager` with the AndroidX KTX extension `getSystemService<T>()`. The existing exception handler covers lookup failures.
- Remove redundant null checks on OkHttp's non-null `Response.body`.
- `UseKtx` — Replace `Uri.parse()` with `toUri()`.
- `EmptySuperCall` — Remove the call to the empty `super.onCleared()` implementation.

### `app/src/main/java/com/sharkord/android/ui/home/HomeScreen.kt`

- `ConfigurationScreenWidthHeight` — Use `BoxWithConstraints` to measure the width available after applying `Scaffold`'s `innerPadding`. Use `maxWidth` for the 600 dp split-view threshold and `constraints.maxWidth` for panel widths and swipe positions in pixels.
- Add `splitOffset` to the `LaunchedEffect` keys and update the `pointerInput` keys so swipe detection and panel snap positions track changes in the available width and split position.
- Apply `imePadding()` to the channel and DM lists to keep the bottom items accessible above the keyboard.
- Replace `RequestMultiplePermissions` with `RequestPermission` for the in-call camera. Skip the permission request when turning the camera off.
- `LocalContextGetResourceValueCall` — Pass the string resource ID directly to `Toast`.
- Remove the redundant `if (isDm)` when choosing the display name. The lookup already limits `otherUser` to DMs.

### `app/src/main/java/com/sharkord/android/ui/home/HomeViewModel.kt`

- Remove the redundant `else` branch from an exhaustive `when` expression.
- `EmptySuperCall` — Remove the call to the empty `super.onCleared()` implementation.

## Login and settings

### `app/src/main/java/com/sharkord/android/ui/login/LoginScreen.kt`

- Use the view model’s `TextFieldState` for all three password fields. Keep the visibility toggle on the login field and mask the recovery fields.
- Populate the password with `resetText()` after successful biometric authentication to clear the undo history.
- Share the recovery code copy action through `rememberCopyRecoveryCode()`.
- `DEPRECATION` — Migrate password fields from `OutlinedTextField` with `PasswordVisualTransformation` to `OutlinedSecureTextField`. Migrate from `LocalClipboardManager` to `LocalClipboard`.
- `LocalContextGetResourceValueCall` — Read biometric prompt strings from `LocalResources`.

### `app/src/main/java/com/sharkord/android/ui/login/LoginViewModel.kt`

- Store the password, new password and confirmation in `TextFieldState` fields. Update validation, authentication and credential storage to read the text from those fields.
- Use `resetText()` when clearing or replacing passwords to discard the undo history.

### `app/src/main/java/com/sharkord/android/ui/settings/ChannelSettingsScreen.kt`

- Iterate over `ChannelPermission.entries` in place of `ChannelPermission.values()`.
- `DEPRECATION` — Update the scrollable tab row and indicator APIs and use the `AutoMirrored` back arrow.
- `AutoboxingStateCreation` — Replace `mutableStateOf` with `mutableIntStateOf`.
- `DiscouragedApi` — Replace `Resources.getIdentifier()` lookups with `ChannelPermission.nameId` and `descriptionId`.
- `LocalContextResourcesRead` and `LocalContextGetResourceValueCall` — Resolve permission names and descriptions with `stringResource()`.

### `app/src/main/java/com/sharkord/android/ui/settings/InvitesSettingsTab.kt`

- Obtain `ClipboardManager` with the AndroidX KTX extension `getSystemService<T>()`.
- `DEPRECATION` — Pass `ExposedDropdownMenuAnchorType.PrimaryNotEditable` to both `menuAnchor()` calls.
- `AutoboxingStateCreation` — Replace `mutableStateOf` with `mutableIntStateOf`.
- `LocalContextGetResourceValueCall` — Pass the string resource ID directly to `Toast`.

### `app/src/main/java/com/sharkord/android/ui/settings/ModViewSheet.kt`

- Share the recovery code copy action through `rememberCopyRecoveryCode()`.
- Skip color parsing when the banner color is `null`.
- `DEPRECATION` — Update the bottom sheet API, use the `AutoMirrored` back arrow and migrate from `LocalClipboardManager` to `LocalClipboard`.
- `NonObservableLocale` — Format dates with `LocalLocale.current.platformLocale` in place of `Locale.getDefault()`.
- `DefaultLocale` — Add a locale parameter to `formatBytes()` and use it for storage and file sizes.
- `UseKtx` — Replace `Color.parseColor()` with `toColorInt()`.

### `app/src/main/java/com/sharkord/android/ui/settings/PluginModals.kt`

- `DEPRECATION` — Replace `rememberModalBottomSheetState()` with `rememberBottomSheetState()` in all three sheets. Limit `enabledValues` to `Hidden` and `Expanded` to keep partial expansion disabled.

### `app/src/main/java/com/sharkord/android/ui/settings/ServerPluginsTab.kt`

- `UseKtx` — Replace `Uri.parse()` with `toUri()`.
- `LocalContextGetResourceValueCall` — Pass the string resource ID directly to `Toast`.

### `app/src/main/java/com/sharkord/android/ui/settings/ServerSettingsScreen.kt`

- Use `rememberTakePhotoLauncher()` for server logo capture and `TakePhotoOption()` to show the capture option only when a camera is available.
- Rename `showAvatarPicker` to `showLogoPicker`.
- Save the logo picker state with `rememberSaveable`. The shared launcher restores the pending capture URI after screen recreation.
- Route camera and gallery results through the same `uploadImage()` function.
- `DEPRECATION` — Replace `rememberModalBottomSheetState()` with `rememberBottomSheetState()` and keep partial expansion disabled.

### `app/src/main/java/com/sharkord/android/ui/settings/ServerStorageTab.kt`

- `DEPRECATION` — Migrate both `Slider` calls to `SliderState`. Keep each state in `remember(range)` and synchronize it with the value supplied by the caller.

### `app/src/main/java/com/sharkord/android/ui/settings/ServerUsersTab.kt`

- Key `items()` by user ID so filtering the list cannot transfer one user's row state to another user.
- Move `wipeData` into the deletion confirmation dialog so the checkbox starts unchecked each time the dialog opens.
- `NonObservableLocale` — Format dates with `LocalLocale.current.platformLocale` in place of `Locale.getDefault()`.

### `app/src/main/java/com/sharkord/android/ui/settings/TakePhotoOption.kt`

- Add shared photo capture controls for `UserSettingsScreen` and `ServerSettingsScreen`.
- `TakePhotoOption()` uses `hasCamera` to offer system capture even when the only camera is external.
- Register the permission and capture callbacks in the settings tab so they can receive pending results even if the picker is closed or camera detection is still in progress.
- `rememberTakePhotoLauncher()` requests permission if needed, creates a temporary file and launches the system camera.
  - Store temporary photos in the app's internal `cacheDir`. Previously they went to the app-specific `Pictures` directory on external storage.
  - Restore the pending URI with `rememberSaveable`. Clear it when the result arrives and deliver it to the caller only on success.
  - Show a toast if no camera app is available, a security restriction prevents capture or temporary file creation fails.

### `app/src/main/java/com/sharkord/android/ui/settings/UserSettingsScreen.kt`

- Use `rememberTakePhotoLauncher()` for avatar and banner photos. Preserve the selected `ProfileImageTarget` across screen recreation with `rememberSaveable`.
- Skip the WebRTC format lookup for front and rear camera settings when `hasFrontOrBack` is false. The profile photo action uses the separate system capture check.
- Recalculate screen sharing resolutions when the width or height in `LocalResources.current.displayMetrics` changes. Cache frame rate options with `remember(display)` so they update when the view moves to another display.
- Share the recovery code copy action through `rememberCopyRecoveryCode()`.
- Refresh battery optimization status on resume with `LifecycleEventEffect`, replacing the `DisposableEffect` and manual `LifecycleEventObserver`. Obtain `PowerManager` with the AndroidX KTX extension `getSystemService<T>()`.
- Format the disk cache size with Kotlin's `String.format()` extension.
- `DEPRECATION` — Replace `WindowManager.defaultDisplay` with `LocalView.current.display`.
- `DEPRECATION` — Migrate all four password fields to `TextFieldState` and `OutlinedSecureTextField`.
- `DEPRECATION` — Migrate from `LocalClipboardManager` to `LocalClipboard` and use the `SliderState` overload of `Slider` for the cache size.
- Unused return value — Declare `updateWorkManager` as `(String) -> Unit`.
- `LocalContextResourcesRead` — Replace `context.resources` with `LocalResources.current`.
- `LocalContextGetResourceValueCall` — Obtain the crash log share dialog title with `stringResource()`.
- `UseKtx` — Use `SharedPreferences.edit {}` in six places and replace `Uri.parse()` with `toUri()` in four.

### `app/src/main/java/com/sharkord/android/ui/settings/UserSettingsViewModel.kt`

- Migrate all four password fields from `MutableStateFlow<String>` to `TextFieldState`.
- Read values for API requests with `.text.toString()` in place of `.value`.
- Use `resetText()` after a successful password change or recovery code generation to clear both the fields and their undo history.

## Voice, utilities and startup

### `app/src/main/java/com/sharkord/android/ui/voice/VoiceViewModel.kt`

- `EmptySuperCall` — Remove the call to the empty `super.onCleared()` implementation. Keep the existing resource cleanup.

### `app/src/main/java/com/sharkord/android/utils/ColorUtils.kt`

- `UseKtx` — Migrate color parsing and bitmap operations to AndroidX KTX.
  - `Color.parseColor()` → `toColorInt()`
  - `Bitmap.createScaledBitmap()` → `bitmap.scale()`
  - `bitmap.getPixel(x, y)` → `bitmap[x, y]`

### `app/src/main/java/com/sharkord/android/utils/NotificationHelper.kt`

- Create notification channels with `NotificationManagerCompat` and `NotificationChannelCompat`.
- `ObsoleteSdkInt` — Remove the API check for versions below `minSdk` 28.

### `app/src/main/java/com/sharkord/android/utils/UpdateManager.kt`

- Wrap the HTTP response in `use {}` so it closes even if an exception occurs.
- Remove the redundant safe call and null check on OkHttp's non-null `Response.body`.

### `app/src/main/java/com/sharkord/android/utils/Vibration.kt`

- Add `Context.vibrateBriefly()` for `SoundEngine` and `ChatInputBar`. Keep the existing 50 ms duration and `DEFAULT_AMPLITUDE`.
- Use the AndroidX KTX extension `getSystemService<T>()` and skip vibration if the service is unavailable.
- `DEPRECATION` — Use `VibratorManager.defaultVibrator` on Android 12 and later and `Vibrator` on earlier versions.

### `app/src/main/java/com/sharkord/android/MainActivity.kt`

- Call `installSplashScreen()` before `super.onCreate()` to initialize AndroidX SplashScreen.
- Match the updated AndroidX signature by changing the `onNewIntent()` parameter from `Intent?` to `Intent` and removing the redundant null check.
- `UseKtx` — Use `SharedPreferences.edit {}` in two places and replace `Uri.parse()` with `toUri()`.

## Resources, translations and manifest

### `app/src/main/res/drawable-nodpi/logo.webp`

- `IconLocation` — Move the unchanged image from `drawable` to `drawable-nodpi` to disable automatic density scaling.

### Themed launcher icons

`app/src/main/res/drawable/ic_launcher_monochrome.xml`<br>
`app/src/main/res/mipmap-anydpi/ic_launcher.xml`<br>
`app/src/main/res/mipmap-anydpi/ic_launcher_round.xml`

- Add a monochrome vector drawable for themed launcher icons on Android 13 and later.
- Reference it from both `ic_launcher.xml` and `ic_launcher_round.xml`.

### `app/src/main/res/drawable/ic_splash.xml`

- Add a vector logo for AndroidX SplashScreen and position it inside the circular mask.
- Suppress `VectorRaster` for this drawable. The 288 dp canvas specified by SplashScreen for icons without a background exceeds the 200 dp lint guideline.

### Camera messages

`app/src/main/res/values-cs/camera_strings.xml`<br>
`app/src/main/res/values-es/camera_strings.xml`<br>
`app/src/main/res/values-fr/camera_strings.xml`<br>
`app/src/main/res/values-it/camera_strings.xml`<br>
`app/src/main/res/values-ja/camera_strings.xml`<br>
`app/src/main/res/values-ru/camera_strings.xml`<br>
`app/src/main/res/values-tr/camera_strings.xml`<br>
`app/src/main/res/values-zh/camera_strings.xml`<br>
`app/src/main/res/values/camera_strings.xml`

- Add `camera_unavailable` (“Camera unavailable”) in all nine supported languages for `CameraCaptureScreen` and `TakePhotoOption`.

### Translated format strings

`app/src/main/res/values-cs/strings.xml`<br>
`app/src/main/res/values-es/strings.xml`<br>
`app/src/main/res/values-fr/strings.xml`<br>
`app/src/main/res/values-ru/strings.xml`<br>
`app/src/main/res/values-tr/strings.xml`<br>
`app/src/main/res/values-zh/strings.xml`

- `StringFormatCount` — Restore the format arguments in 16 translations to match the English originals.
  - Czech, Spanish, French, Russian and Chinese — one disk usage string per language.
  - Turkish — 11 statistics strings covering bitrate, resolution, packet counts and related metrics.

### Translation overrides

`scripts/auto-translation/custom_strings/cs.json`<br>
`scripts/auto-translation/custom_strings/es.json`<br>
`scripts/auto-translation/custom_strings/fr.json`<br>
`scripts/auto-translation/custom_strings/ru.json`<br>
`scripts/auto-translation/custom_strings/zh.json`<br>
`scripts/auto-translation/custom_strings/tr.json`

- Register the `StringFormatCount` fixes as custom translations so subsequent translation syncs preserve them.
- Append 11 entries to `tr.json`, leaving its 345 existing translations unchanged. Add one new file for each of the other five languages.

### Splash screen theme and colors

`app/src/main/res/values/themes.xml`<br>
`app/src/main/res/values-night/colors.xml`<br>
`app/src/main/res/values/colors.xml`

- Add `Theme.Sharkord.Starting` for AndroidX SplashScreen and use `ic_splash` as the logo.
- Match the splash background and system bar icon colors to the system theme. Use `#F4F5F7` for the light background and `#1C1C1C` for the dark background.
- Request `icon_preferred` on Android 13 and later to favor showing the logo even on fast launches.
- Switch to the existing `Theme.Sharkord` after the splash screen.

### `app/src/main/AndroidManifest.xml`

- Set the `MainActivity` launch theme to `Theme.Sharkord.Starting` for AndroidX SplashScreen.
- `PermissionImpliesUnsupportedChromeOsHardware` — Set `android:required="false"` on `android.hardware.camera` to support devices with no camera or only a front-facing camera.
- `RedundantLabel` — Remove `android:label` from `MainActivity` so it inherits the application label.

## Build and documentation

### Build configuration and dependencies

`app/build.gradle.kts`<br>
`gradle/libs.versions.toml`

- Raise `compileSdk` from `37` to `37.1` to meet the updated Compose dependencies' requirements. Keep `minSdk` at `28` and `targetSdk` at `37`.
- Use one version catalog entry for Lifecycle Runtime KTX and ViewModel Compose.
- Change `MissingTranslation` from a lint error to a warning so missing translations remain visible without blocking the build.

| Component | Previous | Updated |
| --- | --- | --- |
| Android Gradle Plugin | `9.2.1` | `9.4.1` |
| Compose compiler Gradle plugin (`org.jetbrains.kotlin.plugin.compose`) | `2.2.10` | `2.5.0` |
| Compose BOM | `2026.02.01` | `2026.12.00` |
| Core KTX | `1.10.1` | `1.20.0` |
| Activity Compose | `1.8.0` | `1.13.1` |
| Lifecycle Runtime KTX | `2.6.1` | `2.11.1` |
| Lifecycle ViewModel Compose | `2.8.5` | `2.11.1` |
| Navigation Compose | `2.8.5` | `2.10.2` |
| Fragment KTX | `1.8.5` | `1.9.2` |
| AppCompat | `1.7.0` | `1.8.0` |
| WorkManager | `2.10.0` | `2.12.0` |
| Core SplashScreen | — | `1.2.0` |
| AndroidX Test Ext JUnit | `1.1.5` | `1.3.0` |
| Espresso Core | `3.5.1` | `3.7.0` |

### Gradle Wrapper

`gradle/wrapper/gradle-wrapper.properties`<br>
`gradlew`<br>
`gradlew.bat`<br>
`gradle/wrapper/gradle-wrapper.jar`

- Upgrade the Gradle Wrapper from `9.4.1` to `9.9.4`. Update the wrapper JAR and distribution SHA-256 checksum and regenerate both launch scripts.
- Add `retries=0` and `retryBackOffMs=500` to the distribution download settings. Retries remain disabled.
- Make `gradlew` executable (`644` → `755`).

### Build instructions

`README.md`<br>
`README.it.md`<br>
`README.tr.md`

- Update the Android SDK build requirement from API 37 to 37.1 in the English, Italian and Turkish READMEs to match `compileSdk`.
