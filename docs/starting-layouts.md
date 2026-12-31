# Starting layouts

How a new control profile starts in Arrow 1.1.0 A6. The brief is in [A6](A6.md).

## No new mode

A start fills in settings that every profile already had. Nothing records which one was chosen, so it can't disagree with later edits. Older builds, exports and imports need no change, and nothing is migrated.

| Start | Video above the controls | Gamepad | Video share | Also |
| --- | --- | --- | --- | --- |
| Fullscreen | No | Shown | 50, unused | |
| Handheld | Yes | Shown | 40 to 65%, starts at 50 | Selected at first, as before |
| Desktop | No | Hidden | 50, unused | Keyboard and mouse buttons on the toolbar |
| Custom | As its base | Shown | As its base | Opens the editor after creation |

- **One step.** `createAndUse` checks the name before it writes anything. The profile's own files come first. The list, the profile in use and, if asked, the star then change in one write. A process that dies in between leaves an unlisted file and no partial profile.
- **The chooser keeps its choices to itself** until Create & use. The settings screen no longer restarts on a fold, which used to close the window and lose the name.
- **Show on-screen gamepad** left the New profile window, because the start decides it. It is still in Edit.
- **Custom** is an ordinary profile from the moment of Create & use, and the window says so. The editor then works on a draft, as always. Discard drops the draft and keeps the profile.
- **Desktop** can show its gamepad from the toolbar or the menu. It then has the same controls as Fullscreen. The profile remembers whether the gamepad was showing, like any other.

## Classic places for new profiles

Classic's built-in places assume a wide screen. Measured on unchanged Build 28 with the Fold7's sizes:

| Screen | What happens |
| --- | --- |
| Unfolded, landscape | View covers 92% of Menu. The trackpad button lies entirely over the right stick. Guide, when enabled, lies mostly on the D-pad and L3 |
| Folded, landscape | L3 lies over the D-pad's corner and R3 over the right stick |
| Folded, upright | Most controls are partly or fully off the screen, or on each other |

Changing the built-in places would move buttons in every existing profile that never saved them. So they stay, and **a new profile gets places of its own**, saved in the form the editor uses, on a 16:9 panel. Play already knows how to fit those to another screen. L3 and R3 move beside the D-pad and right stick, View, Guide and Menu to the bottom center. Every new profile gets them, so Desktop's gamepad and a later switch from Handheld to Classic are usable too.

- On other shapes the distances between buttons stretch, while the buttons keep their proportions. That is how any saved layout adapts.
- **Reset** on a Classic layout uses the same positions as a new Fullscreen profile. In the editor it stays in the draft until Save and supports Undo. The reset in settings takes effect on confirmation and clears the selected front layout's saved edits.
- Opening an older profile keeps its existing positions, including any overlap. Duplicate a customized profile before trying a reset.

## Pictures

`ArrowStartPreview` asks `ArrowPlayLayout` for the window and builds the real controls from a draft, then draws their outlines. During play it uses the stream's own window. In settings it uses the window a stream would open, without the space a camera may take. The Desktop toolbar and the pencil on Custom are drawn larger than life.

## From Quiver

Compared with [Danuskus/Quiver](https://github.com/Danuskus/Quiver) at `2c74803b6338daac70840c383549b0e9824f5bd0`: `Preset`, `Profile`, `ProfileStore` and their tests. Quiver keeps an untouched layout as "preset" and computes it for each screen. Arrow has the same idea in controls that were never saved. **No code was copied.** Its layouts belong to consoles and its store has another format, so nothing would have saved work.
