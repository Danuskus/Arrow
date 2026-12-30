# Control styles and copies

How Arrow 1.1.0 A4 stores looks, copies buttons and limits what an edit touches. The brief is in [A4](A4.md).

## Decisions

- **Audit first.** Move, Resize, Select, Properties, Assign, Arrange, Grid and Try stay as they were. Style and Duplicate join the existing action row. Style replaces that row while it is open, so there is one set of tools and the preview stays visible. Tool rows fade at the edge when there is more to swipe to.
- **Seven colors by name.** Original gray, rose, plum, lavender, blue, teal and amber. Each has a deep tone for rest, a pale one for held and one between them for outlines and drawn artwork. Light text on the deep tone reaches a contrast of at least 4.5. An unknown name is drawn as original gray.
- **Held and latched stay visible.** A held or latched control is drawn at 55% opacity or more, whatever its resting opacity. Held turns pale. Latched keeps its color and gains an outline and a dot. At 100% opacity, controls without a color look exactly as before.
- **A look is not a position.** A built-in control that was never moved gets only an entry in `styles`. Its place keeps following each screen's default. Custom buttons and cover pads store `color` with their other values, and only when they have one.
- **Mixed values stay mixed.** Color and opacity are separate edits. A slider drag, a color, a copy and a whole-profile look are each one undo step.
- **Copies are front only.** The cover has eight fixed pads, and + already brings a spare one into use. A copy goes to the nearest free space, or where it covers the least. A full layout changes nothing and says how to make room.
- **Whole profile is a separate step.** It uses the color and opacity the selection shares, lists Classic, Xbox handheld and Cover, and waits for **Style all**. The other layouts are written only on Save. `ArrowRestyle` holds a color and an opacity and nothing else, so nothing else can spread. Damaged layouts are left alone.
- **Reset** restores the open layout. It doesn't cancel a whole-profile look waiting for the others. Undo does.
- **Scope in the title.** The editor names the profile and layout. A star marks the startup profile. Otherwise the line below says which profile streams start with. Editing never changes the star.

## Buttons that share an input

Each button already counted its own press, on the front, the cover and the toolbar. Tests confirm one press and one release for two held copies. Two **Tap** copies of the same controller button pressed within 55 ms reach the PC as one press.

One fault was found and repaired. While a control was held, a second finger in the empty corner of a round button was handed to the held control. That one then stayed pressed until the second finger lifted. `ArrowTouchTarget` now lets round buttons and sticks say what is really on them.

## Files

Exports gain `styles` in each front layout and `color` on custom buttons and pads. Older versions read these files and ignore both. Opening, trying, cancelling and exporting never add them to a profile.

## From Quiver

Compared with [Danuskus/Quiver](https://github.com/Danuskus/Quiver) at `06f114c`. **No code was copied.** Quiver's `Style` belongs to its immutable profiles and layout contexts, so adapting it would have been larger than Arrow's own. These tested ideas were followed: one step per slider drag, showing Mixed until someone changes it, a separate choice for the whole profile, and not counting that choice as an edit.
