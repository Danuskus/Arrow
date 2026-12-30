# Picture placement

How Arrow 1.1.0 A3 places the video and turns touches into clicks. The brief is in [A3](A3.md).

## Decisions

- **A place is optional.** Without one, Arrow draws the picture as before. Nothing is written until someone saves an edit.
- **One place per screen.** Each profile keeps separate places for Classic and Xbox handheld, unfolded and folded, landscape and portrait. The key uses the display's shape and Android's orientation, never the window's size. A keyboard or split screen can't switch to another place.
- **Relative values.** `X` and `Y` are shares of the free room in the usable area: 0 is left or top, 0.5 the middle, 1 right or bottom. `SIZE` is a share of the largest picture that fits, at least 0.2. `STRETCH` is 1 for the video's own shape. An edge stays an edge in any window, and no valid value can hide the picture.
- **One rectangle.** `ArrowPlayLayout.Screen` calculates it for play, Try and both editors. Clicks are measured from the view it placed.
- **The decoder and stream stay alone.** A place only changes the size and position of the existing view. Resolution, bitrate, host settings and session don't change.
- **Hidden gamepad.** Xbox handheld uses the whole screen, as before. Classic keeps its picture. Picture in picture and external displays are always automatic.
- **Usable area.** Placed pictures stay clear of the camera, and of system bars in split screen. The automatic Classic picture still uses the whole window.
- **Snapping** uses the editor's existing Grid options for centers and edges. The top of the handheld pad counts as an edge.

## Who gets a finger

1. `ArrowTouchHost` decides when a finger lands: a control, the video, or neither. It keeps that owner until it lifts or Android cancels the gesture.
2. In handheld, a missed button only reaches the video where there is video.
3. `PictureTouch` then ignores direct touches and pens that land outside the picture. The trackpad still works beside it.
4. A mouse button pressed outside the picture is ignored until released. Moving there still holds the cursor at the nearest edge.
5. `Game.pictureXY` is the only conversion for touch, batched positions, pen and mouse. It undoes place and zoom once.

Zoom starts from the placed picture, always covers its place and returns there exactly.

## From Quiver

Source: [Danuskus/Quiver](https://github.com/Danuskus/Quiver) at `ce6b83b`, `controls/Picture.java` and `controls/PictureEdits.java`. Same owner, GPL-3.0 like Arrow.

| Part | Choice |
| --- | --- |
| Relative place and size | Adapted. Arrow adds stretch, uses doubles and stores JSON with its own names |
| Resize along the diagonal, with every guide compared to the original pull | Adapted to Arrow's usable area and pixels |
| Keeping the old share on an axis without room | Adapted |
| `Snap` | Not used. Arrow only needs the screen's edges and middle, and the top of the pad |
| Frame, profile store, editor and its tests | Not used. They depend on emulator layouts. The test scenarios guided Arrow's own |

No Quiver module or dependency was added.
