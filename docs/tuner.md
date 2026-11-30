# Desktop creature tuner

`:tuner` runs the creature on the PC with **the same code as the phone**. The simulation is `:core`. The drawing is
`:paint`'s `CreaturePainter`, and the shader is the same `creature.agsl` file. Only the thin graphics backend differs:
`AndroidGfx` (Canvas + `RuntimeShader`) on the phone and `SkiaGfx` (Skiko `RuntimeEffect`) here. AGSL is Android's
name for Skia's SkSL, so the shader source compiles unchanged on both.

```
:core ← :paint ← :render (AndroidGfx, CreatureView) ← :app
              ↖ :tuner (SkiaGfx, Swing window, snapshots)      dev only; nothing depends on it
```

## Run

```bash
./gradlew :tuner:run                                   # window
./gradlew :tuner:run --args="--seed 42"                # window, starting at seed 42
./gradlew :tuner:run --args="--seed 7 --context dark"    # window, starting in phone-context mode
./gradlew :tuner:run --args="--snapshot out.png --seed 7 --time 2.5"
./gradlew :tuner:run --args="--montage out.png"        # 16 seeds in phone context, 1:1 phone pixels
./gradlew :tuner:run --args="--help"
```

Skiko (Apache-2.0) comes from Maven Central with its Linux x64 natives. It draws through OpenGL in a Swing `JFrame`,
which runs under XWayland on KDE Wayland.

## The creature in one paragraph

No body: the camera hole is the body. Body space is centred on the hole with the **hole radius as the unit**, so the
creature scales with the calibrated cutout. `core/.../body/Anatomy` turns the `Genome` into positions: a hair ball
(an ellipse containing the hole, hanging a little below it), two eyes in the hair below the hole, two shoulders inside
the hair at the lower sides. The shader draws the hair mass, the hair-lock silhouette and the black hole disc;
`CreaturePainter` adds the arms, the visible DFTL strands (four rings of roots, `HairGroom`) and calls `EyePainter` for
the eyes (one of several `EyeStyle`s, research/eyes.md). The arms
(`body/Arms`) are hands on springs toward a per-mood pose with two-bone IK for the elbows.

## Window

Left: the magnified creature. Right column (with **Real size** on): the creature around a 9 dp and a 7 dp hole at
physical size on your monitor, then around a 9 dp hole at 1:1 phone pixels. Set **Monitor DPI** to your screen's real
DPI for the physical frames, and **Phone density** to `adb shell wm density` / 160 for the 1:1 frame.

**Phone context** (View section) swaps the view for the top of a phone screen: a wallpaper (**Light**, **Dark**,
**Busy**), a status bar with the current time, signal, Wi-Fi and battery, and the punch-hole (**Hole r dp**, 9 by
default) with the creature around it. The top strip is at physical size on your monitor; the one below is the same
strip magnified, and the mouse is the finger there. The gallery renders phone-context cells while it's on.

Side panel:

- **Mode**: Editor, or Gallery (a page of 12 seeds rendered at t = 0; click one to open it).
- **Seed**: type and Enter, ◀ ▶, Random. **Copy genome** puts a Kotlin `Genome(...)` literal of the current
  (overridden) genome on the clipboard and prints it to the console. **Keep overrides across seeds** carries your
  overrides to the next seed.
- **Genome**: a slider for every `Genome` field, plus palette, highlight-style and eye-style pickers (the eye style
  stays when you change seeds, so you can compare styles across creatures). Each row shows the seeded
  value and has ↺ (reset to seed). The value turns blue when overridden and orange when it's outside the range seeds
  can produce (`GenomeRanges`; sliders go half a range past each end). Any change rebuilds the `Creature`, which
  keeps the mood, gravity and hidden state.
- **Mood** buttons (`setMood`); each mood also has an arm pose. **Strands** (0 = shader-only hair, 120, 240 (default),
  480, 960), **Background** (black, grey, white as in the Creature Lab, plus a gradient wallpaper), **Hidden**, and the
  phone-context controls.
- **Time**: speed 0–2×, **Pause** (Space), **Step** (`.`) by one 60 Hz frame. **Phone frame pacing** (on by default)
  steps the creature at its frame state's target rate, as `CreatureView` does. IDLE runs at 30 fps and SLEEP stops
  stepping, so the readout's "sim fps" shows what the phone would draw.
- **State**: frame state, target and measured fps, mood, rest, eyes, body pose, arm pose, genome, and the smoothed CPU
  time of `creature.step` and of the painter's calls (not GPU time), updated 4×/s.

Input, in the creature view:

| Input | Becomes |
|---|---|
| Click | `TouchInput` DOWN/UP: a boop (HAPPY). Three quick clicks: ANNOYED. Holding near a side: that hand reaches for it |
| Drag | MOVE with velocity in hole radii/s: a slow drag strokes (PETTED), a fast one combs the hair |
| `S` | Shake: a 0.12 s `setLinearAcceleration(±30, −12)` pulse in sim time (SURPRISED) |
| ← / → | Tilt gravity ±15° (`setGravity`). ↑ upright, ↓ upside down |

Keys are ignored while a text field has focus, so click the creature first.

## Shader hot reload

`./gradlew :tuner:run` passes the source path `paint/src/main/resources/dev/elay/liveisland/paint/creature.agsl` to
the tuner (`-Dliveisland.shader`). The tuner checks that file every 300 ms. When it changes, the tuner recompiles it
with `RuntimeEffect.makeForShader` and replays every uniform onto the new effect. A compile error appears in the
Shader section and the last good shader keeps drawing, so save as often as you like. **Reload now** forces a reload.
Genome edits need no reload at all.

The file you edit is the one the APK ships. Check every shader change on the phone or the emulator too, because
Android's AGSL compiler can be stricter than desktop Skia (e.g. on `half` precision).

## Snapshot mode (headless)

`--snapshot out.png` renders into a CPU raster surface without opening a window and exits. It works over SSH and
in scripts.

| Flag | Default | |
|---|---|---|
| `--seed N` | 1 | |
| `--time T` | 2.5 | seconds simulated first, in 60 Hz frames (shader noise clock = T) |
| `--size 800` or `1080x940` | 800 | pixels; the creature is fitted like in `CreatureView` |
| `--mood happy` | content | any `Mood` |
| `--strands N` | 240 | 0 = shader-only hair |
| `--bg black` | black | black, grey, white, wallpaper |
| `--gravity 30` | 0 | tilt gravity by this many degrees |
| `--context dark` | off | phone context instead (light, dark, busy) at 1:1 phone pixels, full screen width |
| `--density 3` | 3 | phone px per dp, with `--context` |
| `--height 120` | 120 | strip height in dp, with `--context` |
| `--shader file.agsl` | bundled | |

Contact sheets, also headless:

| Command | Renders |
|---|---|
| `--montage out.png [--from 1] [--count 16] [--cols 4] [--density 3]` | seeds in phone context at 1:1 phone pixels, cycling dark, light and busy wallpapers |
| `--moods out.png [--seed 7] [--context]` | every mood of one seed, caught mid-gesture (eyes and arms); magnified on `--bg grey`, or at 1:1 phone pixels |
| `--closeup out.png [--seed 7] [--size 1000] [--bg grey] [--mood happy]` | one creature magnified |
| `--eyes-sheet out.png [--seed 7] [--palette soot] [--styles a,b] [--coats soot,cocoa,fog] [--coat-styles a,b]` | every `EyeStyle` × face: `out.png` magnified, `out-dark.png`/`out-light.png` at 1:1 phone px, `out-coats.png` per coat (see research/eyes.md) |

Relative paths resolve against the repo root (`:tuner:run` runs there), so use a path outside the repo or delete
the file afterwards.

`--window-shot out.png [--after 5]` is a self-check for the window. It opens the window, saves what the window's
`SkiaLayer` drew after 5 s, prints the render API and the readout, and exits.

## Adding drawing

Put new drawing in `CreaturePainter` against `Gfx` (eye drawing goes in `EyePainter`). `layout` fits the creature into a rect (the same frame,
`FRAME_W` × `FRAME_H` hole radii, for every seed); `layoutHole` puts the hole at a known pixel position and radius. If it needs a new primitive, add the smallest call to `Gfx` and
implement it in both `AndroidGfx` and `SkiaGfx` with the same `android.graphics.Canvas` semantics. The painter must
not allocate per frame, because it runs on the phone's UI thread every frame.
