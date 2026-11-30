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
./gradlew :tuner:run --args="--snapshot out.png --seed 7 --time 2.5"
./gradlew :tuner:run --args="--help"
```

Skiko (Apache-2.0) comes from Maven Central with its Linux x64 natives. It draws through OpenGL in a Swing `JFrame`,
which runs under XWayland on KDE Wayland.

## Window

Left: the magnified creature. Right column (with **Real size** on): 110 dp and 64 dp frames at physical size on your
monitor, then a 64 dp frame at 1:1 phone pixels. Set **Monitor DPI** to your screen's real DPI for the physical
frames, and **Phone density** to `adb shell wm density` / 160 for the 1:1 frame.

Side panel:

- **Mode**: Editor, or Gallery (a page of 12 seeds rendered at t = 0; click one to open it).
- **Seed**: type and Enter, ◀ ▶, Random. **Copy genome** puts a Kotlin `Genome(...)` literal of the current
  (overridden) genome on the clipboard and prints it to the console. **Keep overrides across seeds** carries your
  overrides to the next seed.
- **Genome**: a slider for every `Genome` field, plus palette, appendage and feet pickers. Each row shows the seeded
  value and has ↺ (reset to seed). The value turns blue when overridden and orange when it's outside the range seeds
  can produce (`GenomeRanges`; sliders go half a range past each end). Any change rebuilds the `Creature`, which
  keeps the mood, gravity and hidden state.
- **Mood** buttons (`setMood`), **Strands** (0 = shader-only fur, 48, 96, 200, 500), **Background** (black, grey,
  white as in the Creature Lab, plus a gradient wallpaper), **Hidden**.
- **Time**: speed 0–2×, **Pause** (Space), **Step** (`.`) by one 60 Hz frame. **Phone frame pacing** (on by default)
  steps the creature at its frame state's target rate, as `CreatureView` does. IDLE runs at 30 fps and SLEEP stops
  stepping, so the readout's "sim fps" shows what the phone would draw.
- **State**: frame state, target and measured fps, mood, rest, eyes, body pose and genome, updated 4×/s.

Input, in the creature view:

| Input | Becomes |
|---|---|
| Click | `TouchInput` DOWN/UP: a boop (HAPPY). Three quick clicks: ANNOYED |
| Drag | MOVE with velocity in body units/s: a slow drag strokes (PETTED), a fast one combs the fur |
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
| `--strands N` | 96 | 0 = shader-only fur |
| `--bg black` | black | black, grey, white, wallpaper |
| `--shader file.agsl` | bundled | |

Relative paths resolve against the repo root (`:tuner:run` runs there), so use a path outside the repo or delete
the file afterwards.

`--window-shot out.png [--after 5]` is a self-check for the window. It opens the window, saves what the window's
`SkiaLayer` drew after 5 s, prints the render API and the readout, and exits.

## Adding drawing

Put new drawing in `CreaturePainter` against `Gfx`. If it needs a new primitive, add the smallest call to `Gfx` and
implement it in both `AndroidGfx` and `SkiaGfx` with the same `android.graphics.Canvas` semantics. The painter must
not allocate per frame, because it runs on the phone's UI thread every frame.
