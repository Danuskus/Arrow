# Arrow 1.1.0

Arrow is an Android streaming client based on Artemis. Use an existing Apollo pairing to stream your PC and play on the inner screen of a Fold with optional controls on the cover.

## Local network only

**Settings → Connection → Local network only** is a device setting. It starts off so existing remote configurations keep working. Turn it on before connecting. It limits new PC requests, discovery candidates, streams and wake packets to private IPv4 addresses, IPv4 link-local addresses, IPv6 unique-local addresses and unscoped IPv6 link-local addresses. Numeric addresses avoid a DNS lookup for a saved name. Local discovery still works. If your usual host is saved by name, try its private IP in the **+** screen. Turning this off restores remote access without removing saved hosts.

Local mode skips automatic public address discovery and external connection tests. This is an address filter. A VPN can route private networks. It does not end existing connections or stop external links you choose to open. Disconnect first if you want a current stream to use the new setting.

## Pairing and support

An in-place update keeps pairing files. Android backup and device transfer rules exclude the PC database, client key, certificate and device identity. Pair a new device separately. Use **Diagnostics → Report an issue** for Arrow. Performance logging is optional. The share sheet lets you choose where the log goes. Check device details before sharing.

See [device checks](VALIDATION.md) and the [release checklist](RELEASE-CHECKLIST.md).

## Your PCs

Each PC has a card that says what it is doing: **Online**, **App running**, **Not paired**, **Offline** or **Checking**. The button on the card names what a tap does.

- **Open** shows the PC's apps. **Pair** starts pairing. **Options** appears while a PC can't answer, and leads to Wake-On-LAN and other actions.
- The three dots open those options at any time. So does holding the card, a keyboard's menu key or X on a controller.
- **Local network only** above the list shows whether that setting is on. Tap it to open the setting.

## Install and start

Install the ARM64 APK over the previous Arrow build. Keep the existing app installed so Android retains the pairing and preferences. Check your saved profiles, layouts and shortcuts after the update. Older installations first copy their old layouts into **My controls**. The Profiles button starts with your previous visibility setting. Changes now apply to the current profile.

On a fresh installation, open Arrow from its app icon to see a short tutorial. Use **Skip** at any point, or finish with **Done**. Arrow remembers either choice. Upgrades go straight to your PCs. To review the tour, tap **? → Replay tutorial** on the PC list, open **Settings → About → Replay tutorial** or search for **tutorial** in Settings.

The second page has a practice toolbar. Drag the six dots, hold them to collapse the strip and tap to expand. Try the menu tabs or open the gear. Use × or Android Back to close the example. You can continue at any time. Practice uses the same grip gestures as a stream and keeps its own temporary position. It never connects to a PC, edits a profile or opens the cover screen. The display tip uses Android’s reported rear presentation support.

To pair, run Apollo on your Windows PC and put both devices on the same network. Tap the PC in Arrow. If it does not appear, tap **+** and enter the PC’s local IP address or hostname. Enter the code on Apollo’s **PIN** page. Under **PIN → Device Management**, select the Arrow client, enable **Launch Apps** and choose the inputs you want to allow. Save with the checkmark. Start Desktop or a game in Arrow.

If every app on a PC is hidden, tap **View All Apps** to see the full list for this visit. Hold an app and uncheck **Hide App** to make it visible next time. If the PC returns an empty list, check which apps and permissions it offers Arrow.

In **Stream profiles**, tap **+** to start a draft. The pencil changes its name and the check mark saves it. Back clears a search and returns from a group before it leaves the editor. If the draft changed, choose **Keep editing** to return to it or **Discard** to exit. Leaving a draft with no changes needs no confirmation.

## Find a setting

During a stream, choose **Disconnect** to leave the PC app running. If you see the games list, go Back once. From the PC list, tap the gear in the upper right for **Arrow settings**. Hold any of the four PC list icons for about a second, then lift your finger. A label such as **Arrow settings** or **Add a PC manually** stays visible briefly. Holding leaves you on the PC list. The floating gear during play customizes the toolbar.

Settings fills the usable window in portrait, landscape and split screen. Starting at 660 dp of available width, the group list sits beside the options. In a smaller window, choose a group and use Back to return. Type in Search to filter across groups. Dismiss the keyboard and press Back to clear the search, or use the clear icon. Disabled results include their controlling switch. Search for **Advanced** to see the four video controls that moved.

| Group | Contents |
| --- | --- |
| Video | Resolution, frame rate limits, refresh rate, bitrate, codec, HDR and scaling |
| Audio | Channels, equalizer and PC playback |
| Controls | On-screen controller, physical gamepads, mouse, gestures and touch sensitivity |
| Profiles | Manage layouts or streaming presets and reset the current front layout |
| Keyboard | On-screen keys, hardware keyboard, clipboard and layout files |
| Interface | Floating controls, zoom, language, warnings and picture-in-picture |
| Connection | Virtual display, automatic resume and host optimization |
| Diagnostics | Performance overlay, logging and device information. Test builds also include the release checklist. |
| About | Replay tutorial, installed Arrow version and upstream releases |

The PC list settings save defaults on this device. An active **stream profile** overrides its saved options. Edit a stream profile and choose Save to apply the draft. A **control profile** stores your layout, toolbar and button assignments. The monitor cycle belongs to a specific PC. Choose it during a stream under **Display → Switch monitor**.

## Controller Start shortcuts

On the PC list, open **Settings → Controls** and scroll to **Gamepad**, or search for **controller start**. Set these switches before you start a stream. If a stream profile has its own values, edit that profile.

| Switch | What to do on an Android-paired controller |
| --- | --- |
| Tap then hold Start for menu | Tap Start, then immediately press it again. Hold for one second and release. |
| Hold Start for mouse mode | Hold Start once for one second and release. Repeat to switch back. |

On an Xbox controller, Start is the Menu button with three horizontal lines. The second press needs to start within 200 ms of releasing the first tap. Arrow recognizes a hold from 750 ms. Each action runs on release. Disabling the menu shortcut prevents the double gesture from toggling mouse mode. Android Back has its own switch. The new menu shortcut starts enabled and Arrow keeps your existing mouse preference.

Try these gestures in **Desktop** first. Start presses still reach the PC in gamepad mode, so the game may respond as well. This change applies to Android controller key events. The touch layout, cover buttons and direct USB driver keep their existing mappings.

## Controller and keyboard recovery

Controller lighting is automatic when Android reports a usable RGB light. If the light service fails, input remains available. Reconnect the controller to establish a fresh light session. If a controller is unplugged while holding a mouse button, Arrow releases the emulated click. Mouse input and touch gamepad input can share the same player.

Extended function keys work through the physical keyboard and custom buttons. A programmable keyboard can send F13–F24 directly. Arrow also accepts scan codes for those keys. Print and Print Screen are distinct. Android or the keyboard firmware may consume a key before Arrow can forward it.

## In a stream

Tap the three lines on the floating strip. Android Back opens the same menu when enabled. The active control profile appears at the top. In handheld mode the panel uses the space below the video, with a minimum height for small windows. In Classic it opens on the right. The remote game continues to run. Opening this menu does not pause the PC.

| Tab | What it controls |
| --- | --- |
| Controls | Gamepad, cover, both layout editors, mouse mode, local cursor, touch sensitivity and control profiles |
| Keyboard | Phone keyboard, PC keyboard, special key overlay, saved and imported shortcuts, clipboard direction |
| Display | Pan and zoom, rotation, performance overlay and monitor switching |
| Session | Toolbar visibility and customization, Task Manager, server commands and cover status |

Switches apply in place. Tap a pin to add or remove that action on the current toolbar. Pink indicates a pinned action. Tap the row itself to use the action. The arrow on a row opens more options. Disabled rows explain what is unavailable. Mouse mode, shortcuts, monitor selection and server commands have a Back button. A profile picker or layout editor opens its own screen.

Use the D-pad and A to select. B goes back. The bumpers change tabs. The last main tab is remembered. Tap outside, close or choose Resume to return to the game. Disconnect leaves the host app running. Quit session opens a confirmation. Choose **Cancel** to keep streaming. Confirming **Quit session** asks Apollo to close the running application. Save your progress first.

## Control profiles

- Tap the **stacked layers** icon on the floating strip or the active profile at the top of the menu. You can also open **Control profiles** from the strip’s settings. Scroll the strip sideways if needed.
- Choose **New profile**, enter a name, pick an icon and choose how it starts. **Create & use** makes the profile and switches to it. Until then nothing is saved, also when you fold the phone.
  - **Fullscreen** draws the controls over the video. The profile editor calls this layout Classic overlay.
  - **Handheld** puts the video above the controls. The video uses 50% of the screen by default and can use 40% to 65%.
  - **Desktop** starts without the gamepad. The toolbar has the keyboard, the mouse mode and the gamepad button that brings the controls back.
  - **Custom** starts from Fullscreen or Handheld and opens the editor as soon as the profile exists. **Discard** there drops your edits and keeps the profile.
- The start is only a beginning. You can change everything later. Each profile keeps a separate front layout for Classic overlay and Xbox handheld. To copy a setup you already have, use **Edit → Duplicate profile**.
- Tap a profile to switch during play. The star marks the profile used when the next stream starts. To change it, use **Edit → Use at stream start → Save**. Choose **Edit** to rename or delete a profile. You must keep at least one.
- Each profile remembers front and cover layouts, touch feedback, grid settings, gamepad visibility, quick actions up to eight reusable keyboard shortcuts and up to 16 additional buttons in each front layout. Toolbar order, pins, button size and opacity are saved per profile. Grip position and collapse state stay shared. Pairing and stream quality stay separate.
- The **gamepad icon** shows or hides the on-screen controller. The **folding screen icon** starts or stops the rear panel while unfolded. Each session starts with the physical cover panel off.

## Layout, picture and resolution

Three things sound alike and don't affect each other.

| What | Where | What it changes |
| --- | --- | --- |
| **Desktop** profile | **New profile → Desktop** | Which controls you start with. No gamepad, with the keyboard and mouse on the toolbar |
| **Picture** | Layout editor → **Picture** | Where and how large the video is on your phone. The PC doesn't notice |
| **Resolution** | **Settings → Video** or a stream profile | How many pixels the PC sends. This decides how much detail there is |

A larger picture shows the same pixels bigger. For more detail, raise the resolution and start the stream again. Text size on the PC is a Windows setting.

## Edit the gamepad or cover

Hold the **gamepad icon** or tap the controller gear to edit the gamepad. Hold the **folding screen icon** to edit the rear controls. Both editors also open from the floating settings. To edit without a PC, open **Settings → Profiles → Control profiles** and tap **Edit gamepad layout**. That opens the selected profile in a window shaped like the stream. A new stream starts with the starred profile. To compare a different layout, select the same profile in the stream menu. The top line names the profile and layout you are changing. A star there marks the startup profile. If another profile is starred, the line below names it. The editor works on a draft and releases held touch inputs. Tap **Save** to apply changes. With unsaved changes, **Cancel** or Back asks whether to **Keep editing** or **Discard**. Switching profiles also asks before discarding changes.

1. Drag in **Move** to reposition a button. To move a group, choose **Select**, tap the buttons, choose **Move** and drag one of them. **Resize** scales a group together.
2. For a quick size match in **Resize**, tap the button to change and then the reference. For several buttons, choose **Select** and tap the reference first. If you selected A first, select the remaining buttons and choose **Arrange → Match size to A (first selection)**. Arrange also aligns rows and columns, spaces controls evenly and mirrors a group.
3. Choose **Properties** for one button to set width, height, X and Y in dp, adjust opacity, lock proportions or change visibility. Cover pads also support a circular shape. **Visibility** toggles controls directly. Use the row of labels to reach hidden or overlapping buttons.
4. **Grid** offers 4, 8, 12, 16 and 24 dp spacing. The grid display and snap options for grid lines, centers, edges and matching sizes work independently. **Haptics** changes touch feedback on the screen being edited.
5. Drag the dots on the editor strip to move it. Swipe tools sideways on narrow screens. **Undo** and **Redo** retain up to 30 changes per editing session. A drag counts as one change. **Reset** restores the selected layout in the draft and can be undone before saving. For Classic, it uses the new Fullscreen button positions. Existing profiles keep their positions until you edit or reset them.
6. **Picture** moves the video. Drag it, or drag a corner to resize. It keeps its proportions unless you turn off **Video shape**. **Grid** turns snapping to centers and edges on or off. **Automatic** resets only the picture. The line below the preview names the layout and screen you are changing. Folded, unfolded, landscape and portrait each keep their own picture. Controls stay where they are, also on top of the video. The stream's resolution doesn't change.
7. **Style** colors and fades the selected controls. Pick a color or drag the opacity, and the preview follows. The two samples show the first selected control at rest and held. For several controls, choose **Select** first. Values that differ stay as they are until you change that one. **Default style** restores the original gray at full opacity. A held or latched button is always easy to see, even when it is faded.
8. **Whole profile**, in the Style row, gives every control in Classic, Xbox handheld and the cover the same look. It lists them first, and you can cancel or undo. Positions, actions, hidden buttons and the picture stay the same.
9. **Try** swaps the preview for the real controls from your draft. They light up and name what you hold, but nothing goes to the PC and nothing is saved. Tap **Done** or Back to continue editing. A USB controller that Arrow drives directly still reaches the PC during a stream.

With direct touch, only the picture clicks the desktop. The black space around it does nothing. The trackpad works there too, except between the buttons of Xbox handheld. Hiding the gamepad gives Xbox handheld the whole screen. Classic keeps your picture.

## Add a custom button

**My controls** is ready for a first stream. Tap the gamepad icon to play. There is no setup step for the cover. Open it only on a phone that offers a separate rear display while unfolded. To experiment without changing the first layout, duplicate the profile first.

1. Hold the gamepad on the strip or choose **Controls → Edit gamepad**. Tap the plus beside the drag handle. The same plus in **Edit cover** brings a hidden pad into use.
2. Choose a **Controller** input or **Keyboard**. Try a single key like Shift, a combination such as Ctrl+M, or a saved shortcut. Selecting a saved shortcut copies its assignment. Editing the original later leaves placed buttons intact.
3. Set **Tap** for one short press, **Hold** until you lift or slide off, or **Toggle** for a latched press. An illuminated outline and dot indicate a latched button. Tap again to turn it off. Opening the in-stream menu, editing a layout, switching profiles or leaving the stream clears latched inputs.
4. Choose a caption of up to 16 characters or a symbol, then a circle, rounded rectangle or square. Tap **Apply**. Move the button into place. **Properties** sets size and opacity. Circles and squares keep equal sides.
5. Tap **Save** to commit the layout. To change a custom control, select it in Move mode and tap **Assign**. Use **Remove** on the front or **Hide** on the cover. Undo and Redo include these changes.

To reuse a button, select it and tap **Duplicate**. The copy keeps its input, name, shape, behavior and look, and lands in a free spot. Changing one never changes the other. You can hold two buttons with the same input, and it is released when you let go of the last one.

For example, create a Keyboard button named Sprint, enter Shift, use Hold and put it near the left stick. The PC game must accept simultaneous keyboard and gamepad input. Games that switch between input methods may work better using a controller button for sprint.

On short landscape windows the control selector moves into the top row next to Cancel and Save. Swipe it horizontally to reach additional controls. Each profile keeps separate custom buttons for Classic and Xbox handheld. The cover layout belongs to the profile and works in both views.

## Fold cover

Open the cover panel once for the most accurate preview dimensions. Face the unfolded inner screen while editing. L1 and L2 belong to the left hand. R1 and R2 belong to the right. Arrow mirrors the physical rear panel, so looking directly at the back reverses those columns.

Four pads are active by default. Use **+** to assign one of the four additional positions. Use **Fit pads** to arrange all visible pads in two columns, or move them yourself. The editor checks for overlapping pad bounds before saving. Choose **Assign** on any pad to change its behavior, shape or input. Existing rear shortcuts default to Tap and controller inputs default to Hold.

Both screens can hold multiple controls together. Trigger buttons send full press or release. A slide between cover pads can engage a controller hold. Keyboard commands and toggles require a fresh press. Taps can produce a system vibration when device settings allow it. After editing or switching profiles, lift and press again to resume. Touch input merges into Player 1 alongside the existing controller. Physical player assignments follow Artemis multiplayer settings.

## Transfer a profile

From the PC list, open **Settings → Profiles → Control profiles**. Tap a profile to select it, then tap **Export** and choose a destination. **Import JSON** creates a separate copy after you name it. Review keyboard shortcuts before activating a shared profile. Files contain control settings and shortcuts. They exclude PC credentials, pairing data and connection settings. The system file picker opens outside of gameplay because leaving the streaming activity can end a session.

### Interruptions

When the stream window loses focus or Arrow pauses, Arrow releases custom holds and toggles and clears queued keyboard text. Check the last line before continuing an interrupted paste. When you fold or rotate during an edit, the preview takes the shape play will use. It keeps completed moves and undo history and drops an unfinished drag. Folding back restores the first screen's positions exactly. Save before leaving a stream. Android can close an activity when you fold the phone.

## Floating controls

Hold the six dots to collapse the strip. Drag the dots to move it. Tap the collapsed grip to expand. Tap the expanded grip to reset the position. Scroll sideways to reach additional symbols. The three-line menu and settings gear remain available when expanded.

Open the gear and select **Toolbar order**. Drag a grip or use the arrows. Switch actions on or off. The gear also controls size from 40 to 64 dp, expanded opacity from 35% to 100%, and collapsed opacity from 15% to 100%. These settings apply to the current profile.

### Monitor hot-switch

Tap the pin beside **Display → Switch monitor**. Tap the resulting toolbar icon to request the number shown. Hold it to open the picker. Open **Choose cycle for this PC**, then uncheck and reselect the numbers in the order you want. Choose at least two and tap Apply. The initial cycle requests monitor 2 and then 1. Your selected order and next target stay on this phone for that PC and are excluded from profile exports.

Apollo uses Ctrl+Alt+Shift with F1 through F12 in its own display order. It does not report which display is active to this shortcut. Arrow shows the next request and advances even if Apollo ignores it. Tap a numbered row to request that display directly and get back in sync. Pin individual numbers for direct access. Neither option needs a keyboard shortcut slot.

### Keyboard shortcuts

Use **Keyboard → Shortcuts → Add shortcut** to create one of eight reusable keyboard assignments. Pinning is optional. Tap a saved name to run it, the pencil to edit or delete it, or the pin to change its visibility. Holding a pinned shortcut also opens its editor. Existing imported Artemis key combinations remain accessible in the same menu.

When a profile is activated, Arrow converts standard numbered 0.7 monitor pins to direct pins without changing their position. Renamed, unpinned or custom-symbol monitor shortcuts stay in the keyboard list. To reclaim such a slot, first pin that number under Display, then remove the old keyboard entry if you no longer need it.

For cover diagnostics, open **Session → Cover status**. The panel uses Jetpack WindowManager’s rear-facing presentation. Status reports touch counts without recording touch coordinates.

## Release checks for testers

Each tester comes with a standalone HTML test form. Open it in your browser, mark the checks and tap the copy button, named after the build. No report is sent automatically. Check the in-place update, release interface, local network mode, game controls and recovery after interruption. Skip fresh pairing unless a separate device or Android user is available. Keep the original installation intact.

Developers can also run the checks from a debug build under **Settings → Diagnostics → Release checklist**. Only a release build can verify the absence of that entry.

The public release omits the checklist activity, questions, results and settings entry. Performance information, diagnostic logs and the tutorial remain available.

For testing during a live stream, open the portable HTML form on a second device or on your PC before connecting. It has the same checks. Copy results from the browser where you filled it out. The app and browser keep separate answers. Some browsers restrict storage for local files, so check the footer before closing the form.

For each development build, update `app/src/debug/assets/arrow-tests.json`. Use stable identifiers for repeat checks and describe exactly what to press and what to expect. Mark optional hardware or existing setups explicitly. Keep `version` and `build` equal to the Gradle values. The unit tests check the version, steps, unique identifiers and expected outcomes. Run `python3 tools/make_release_form.py build` to generate the matching offline HTML file. Then run `python3 tools/check_release_form.py` on that file. It needs Playwright and tests one-tap copying, reloads, sizes and the match with the app's report. Open the file on a phone and paste once before packaging.

See [the roadmap](ROADMAP.md) for upcoming device checks and release plans.

## Pinned base

- Artemis repository: https://github.com/ClassicOldSong/moonlight-android
- Release: `v20.2.6`
- Commit: `4de0227fb6ae5c9ad9f7cc486aed7c3571f5f62f`
- moonlight-common-c: `ad329b240f18826f320ce6a99226b36354b86b59`
- enet: `115a10baa1d7f291ff5b870765610fd3b4a6e43c`

Arrow 0.9.2 adapts the Moonlight Android fixes for [late window callbacks](https://github.com/moonlight-stream/moonlight-android/commit/28f26d2a3fcf6c036ef68b0b7bace79f67379eec) and [the dedicated plus key](https://github.com/moonlight-stream/moonlight-android/commit/b9c5edddef6081b5b68d4a780e7a0d87565552d8). The [Artemis menu change](https://github.com/ClassicOldSong/moonlight-android/commit/75c38231b393856dfccfc2ed663c462a2fe4149d) informed the two Start switches. The [profile button change](https://github.com/ClassicOldSong/moonlight-android/commit/0e0e3b4b02291745ad2025a376882fe654213384) informed the local margin fix on the PC and app lists. Settings already accounts for Android navigation space.

Arrow 0.9.3 adapts the Moonlight Android [controller lighting changes](https://github.com/moonlight-stream/moonlight-android/commit/abde6021e83e4689fcbd3872afb86998aff16f2f), [exception handling](https://github.com/moonlight-stream/moonlight-android/commit/51fc9c2b7048226ef51da3d256cbdd9a5e1d064e) and [extended keyboard mappings](https://github.com/moonlight-stream/moonlight-android/commit/8974dcda6e448a0abb9281af4349aa4f992f6743). The light session uses Arrow's controller worker. [Android key events](https://developer.android.com/reference/android/view/KeyEvent) and [Windows virtual keys](https://learn.microsoft.com/en-us/windows/win32/inputdev/virtual-key-codes) distinguish Print from Print Screen.

Arrow 0.9.3.1 replaces the inherited native OpenSSL 1.1.1q build with [OpenSSL 3.5.10 LTS](app/src/main/jni/moonlight-core/openssl/README.md). The Android pairing and HTTPS implementations and the Moonlight stream protocol are unchanged.

The Java namespace remains `com.limelight` for native-code compatibility. Android's application ID is independent. Original licenses, authors and upstream credits remain in the project.

## Build

See [Building Arrow](BUILDING.md) for the Android toolchain, local builds, testing and signing.
