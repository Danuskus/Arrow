# Arrow for Android

Stream a PC to your phone over your home network. Put the desktop above a touch gamepad, reach a keyboard shortcut with your thumb, or use a supported foldable’s cover screen as a second set of buttons.

**[Download Arrow for Android (ARM64)](https://github.com/Danuskus/Arrow/releases/latest) · [What’s new in 1.1.0](docs/release-1.1.0.md)** · [User guide](ARROW.md) · [Build from source](BUILDING.md) · [Test results](VALIDATION.md) · [Roadmap](ROADMAP.md)

![Arrow's in-stream menu with gamepad, cover controls, pinned actions and three ways to leave the menu](docs/images/handheld-menu.png)

## Install Arrow

Open the [latest release](https://github.com/Danuskus/Arrow/releases/latest) on your Android device and download the ARM64 APK. Open it to install. Android may ask you to allow installs from the browser or file manager you used. You can turn that permission back off afterward.

Already using Arrow? Install over your existing copy to keep pairings and layouts. If Android asks you to uninstall or reports a signature conflict, stop. Uninstalling deletes local data. Arrow installs separately from Artemis and Moonlight.

You can use the on-screen gamepad on a regular phone. Cover controls need a compatible foldable. Hardware testing focused on the Galaxy Z Fold7 with Apollo.

## Connect to your PC

1. Start [Apollo](https://github.com/ClassicOldSong/Apollo) or [Sunshine](https://github.com/LizardByte/Sunshine) on the PC. Connect your phone to the same network. Ethernet on the PC and a strong Wi-Fi connection on the phone work well.
2. Open Arrow. Tap your PC, or use **+** to enter its local IP address or hostname. Enter the pairing PIN in the host’s control panel.
3. In Apollo, check **PIN → Device Management** for this client. Allow **Launch Apps** and the input types you plan to use. If Desktop returns error 403, check this permission first.
4. Start **Desktop** or a game. Use **Disconnect** to leave it running. **Quit session** closes the host app after confirmation. Save your work first.

Existing testers can install a matching signed update over Arrow. For a local build, follow the [build guide](BUILDING.md). A locally signed copy cannot update an installation signed by someone else.

## Keep PC connections local

In **Settings → Connection**, turn on **Local network only**. Arrow uses discovered private addresses or a private IP you enter. Turn it off for hostnames or remote connections. See [network behavior](ARROW.md#local-network-only).

Use **Settings → Diagnostics → Report an issue** to open the [Arrow issue tracker](https://github.com/Danuskus/Arrow/issues).

## Make the controls yours

| To do this | Start here |
| --- | --- |
| Learn the toolbar without connecting | PC list → **? → Replay tutorial** |
| Move or collapse the toolbar | Drag the six dots, or hold them to collapse. Tap to expand. |
| Pin controls or switch monitors | Open the stream menu and pin an action. Look under **Display** for monitors on supported hosts. |
| Arrange controls and add shortcuts | **Controls → Edit gamepad**. Use **Select** for a group. Save the layout in a control profile. |
| Use the other side of a foldable | Turn on **Cover controls** and choose **Edit cover**. Availability depends on the device, posture and Android support. |
| Save resolution or frame rate | Use **Stream profiles** on the PC list. **Control profiles** store button layouts and shortcuts separately. |

<table>
<tr><td width="48%"><img src="docs/images/practice.png" alt="Practice moving and opening the toolbar without a live connection"></td><td width="52%"><img src="docs/images/buttons-editor.png" alt="Gamepad layout editor showing the snap grid and a selected custom key"><br><br><b>Two layouts, one profile</b><br>Put the sticks and face buttons on the inner screen. Assign shoulder buttons or keyboard shortcuts to the cover. Regular phones can use the main-screen gamepad on its own.</td></tr>
</table>

Screens shown here come from Android UI tests. See the [device test record](VALIDATION.md) for coverage and remaining checks.

## Contributing

See [how to report a bug or propose a change](.github/CONTRIBUTING.md). Keep PINs, PC addresses, private keys, profile exports and unredacted logs out of reports.

## Credits and license

Arrow is an independent fork of [Artemis for Android 20.2.6](https://github.com/ClassicOldSong/moonlight-android/tree/v20.2.6) by ClassicOldSong, built on [Moonlight Android](https://github.com/moonlight-stream/moonlight-android). Original Moonlight authors include Cameron Gutman, Diego Waxemberg, Aaron Neyer and Andrew Hennessy. Moonlight began at MHacks as a project by Case Western Reserve University students.

[GPL version 3](LICENSE.txt) · [Source revisions and third-party notices](THIRD_PARTY.md)
