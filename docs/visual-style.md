# Visual style

How Arrow 1.1.0 A5 keeps its screens alike. The brief is in [A5](A5.md). Nothing here changes a saved value.

## The shared parts

`ArrowStyle` makes the parts that are built in code. XML screens use the resources named beside them.

| Use | In code | In XML |
| --- | --- | --- |
| Colors | `ACCENT`, `TEXT`, `MUTED`, `BG`, `SURFACE`, `TILE`, `SELECTED`, `DANGER` | `colors.xml` |
| Corners | `CONTROL` 12 dp for buttons and rows, `PANEL` 16 dp for cards and floating panels | `ar_card`, `ar_icon_action`, `ar_chip` |
| Anything pressable | `target()`: a ripple for touch, a 2 dp outline for a keyboard or gamepad | the same drawables |
| The open page or tab | `current()`: a brighter fill and a small bar | — |
| A choice, or the main action | `style(button, true)`: pink with dark text | `ar_card_primary` |
| Ends or removes something | `danger()`: an outline and pink-red words. In a dialog, `ArrowConfirm.danger()` | `ar_danger` |
| Not available now | `enabled()`: one level of fading | — |
| Dialog rows and headings | `row()`, `section()` | — |

Rules worth keeping:

- **Never color alone.** An open tab has a bar, a chosen item turns from dark to light, a PC has words, a dangerous action has an outline and names what it does.
- **Say why, legibly.** A blocked row fades its icon, name and switch. The reason stays at full strength.
- **Buttons name the result.** Quit session and Delete PC instead of Yes.
- **Black belongs to the video.** Panels are plum. The toolbar keeps its size.
- Text on every fill above reaches a contrast of at least 4.5, by calculation.

## PC list

- `ArrowPcState` turns a PC's state into words and an action. The card and the tap both read it, so they can't disagree. What a tap does is unchanged: open, pair, or show the options.
- The three dots open the menu that holding a card opens. So do a keyboard's menu key and a controller's X.
- One layout serves every size. The grid fits as many 330 dp cards as it can. When a card has less than 300 dp per unit of text size, its button moves below the name.
- **Local network only** shows its state above the list. Tapping it opens Settings at Connection. It never switches the setting, because that applies to new connections and deserves its explanation.

## Keeping the place

- The PC list remembers the top card and the focused one by PC, so a PC that joins the list doesn't move it. After touch use, Android's grid fails if it is asked for an exact pixel, so the card returns whole.
- Settings remember the page, its scroll position and the list of groups in the activity's view model. A fold that rebuilds the page restores all three. Reading the first page on a wide screen counts as opening it, so folding stays there.
- With a keyboard or gamepad, opening a page moves the focus into it and Back returns it to its row.

## From Quiver

Compared with [Danuskus/Quiver](https://github.com/Danuskus/Quiver) at `2c74803b6338daac70840c383549b0e9824f5bd0`: `Ui`, `SettingsPage`, `LibraryActivity` and `VISUALS.md`. **No code was copied,** so there are no notices to add. Quiver is GPL-3.0, as Arrow is. Its parts draw pixel letters and square panels and share its library's activity, so adapting them would have been more work than extending `ArrowStyle`.

| In Quiver | In Arrow |
| --- | --- |
| One helper gives every pressable view its ripple and focus outline | `target()` everywhere, also in the stream menu, which drew its own |
| A row with an icon, a name and a value | `row()` in dialogs |
| Focus is remembered by name when a screen is rebuilt | The PC list and settings do the same |
| Large text gets wider columns, up to a point | The PC card moves its button below |
| Selection is a solid block with dark text | Already so in Arrow's editor, now also for Resume, Open and Pair |
| Pixel letters, square panels, orange, no standing instructions | Not taken. Arrow keeps its look, and its short hints |

## Left for later

Starting layouts and profile migration, resolution work, protocol changes and upstream backports, as the brief says. The app list keeps its poster grid and gains only the common header with a Back button.
