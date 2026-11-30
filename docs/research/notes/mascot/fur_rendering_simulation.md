# Real-time Fluffy Fur Rendering + Simulation for a Small Android Overlay Mascot (~100–300 px, 60–120 fps, low battery)

Research scope note: ~20 tool calls. Shadertoy pages are JS-rendered and could not be fetched; GitHub fetches were partly rate-limited. Items marked "(background knowledge, unverified in this session)" come from prior knowledge, not from a source fetched here; the report writer should treat them as such.

## 1. Which 2D/2.5D fur approaches give the best "fluffy" look per GPU millisecond?

### Takeaway
For a 100–300 px creature, the cheapest convincing fluff is a single fragment shader: an SDF body plus a noise-perturbed, alpha-feathered edge (and optionally a few fake "shells" evaluated as loop iterations inside the same shader), drawn into a small quad. Classic 3D shell texturing (Lengyel/Hoppe; popularized by Acerola) is well documented and FOSS-friendly but costs N full passes with alpha and `discard`, which Adreno guidance specifically warns against. Strand-based fur (short polylines drawn per strand) is the best option when you want visible, physically reacting tufts, and at this pixel size a few hundred to ~2k strands is plenty.

### Cited Findings
- Shells + fins origin: Lengyel, Praun, Finkelstein, Hoppe, "Real-time fur over arbitrary surfaces" (I3D 2001). Hair is pre-simulated into a volume texture and drawn at runtime as concentric semi-transparent shells. Fins are placed perpendicular to the surface to fix silhouettes, where shells alone look poor. The result reaches "interactive rates for models of moderate complexity", with no specific shell count or timings given — [Hoppe project page](https://hhoppe.com/proj/fur/); paper PDF [p227-lengyel](https://people.csail.mit.edu/ericchan/bib/pdf/p227-lengyel.pdf)
- NVIDIA SDK whitepaper "Fur Shells and Fins" (SDK 10.5, D3D10) is the classic GPU reference implementation — [NVIDIA PDF](https://developer.download.nvidia.com/SDK/10.5/direct3d/Source/Fur/doc/FurShellsAndFins.pdf) (not fetched in detail)
- Fin rendering later became popular in games and more efficient with DX10 geometry shaders — [Hoppe project page](https://hhoppe.com/proj/fur/)
- WebGL has no geometry shaders, so a three.js shells+fins implementation had to adapt the method. That limitation also applies to OpenGL ES 3.0 (ES 3.2 has optional geometry shaders) — [piellardj fur-threejs readme](https://piellardj.github.io/fur-threejs/readme)
- Godot "Simplest Fur Shader" (shell texturing): the mesh is duplicated per layer and pushed out along its normal by `fur_length * current_layer`. Fragments above a layer-dependent noise threshold are discarded, and a sine offset gives wind. The author warns it is "expensive to use it on high poly models" and calls it suited to "goofy fluff balls for small games". Code license: CC0 — [godotshaders.com](https://godotshaders.com/shader/simplest-fur-shader-shell-texturing/)
- Acerola's Shell Texturing repo (GarrettGunnell/Shell-Texturing): "Volumetric rendering of fur", Unity built-in pipeline, fully annotated beginner project, **MIT license** — [GitHub](https://github.com/GarrettGunnell/Shell-Texturing)
- Adreno: avoid `discard`. Killed pixels still run the shader, and discard can disable Early-Z. If unavoidable, "the later in the frame a discard operation takes place, the better". Alpha-to-coverage also disables Early-Z. Alpha blending is preferred over the alternatives for transparency — [Qualcomm Adreno Mobile Best Practices](https://docs.qualcomm.com/bundle/publicresource/80-78185-2/topics/mobile_best_practices.md)
- Adreno: half precision can make fragment shaders roughly "twice as power-efficient" and twice as fast. "Use strict half-precision types as much as possible" — [Qualcomm](https://docs.qualcomm.com/bundle/publicresource/80-78185-2/topics/mobile_best_practices.md)
- Adreno: ideal screen-space triangle size is at least 4 pixels. Triangles spanning multiple bins are fully rasterized per tile — [Qualcomm](https://docs.qualcomm.com/bundle/publicresource/80-78185-2/topics/mobile_best_practices.md)
- Strand rendering as camera-facing ribbons of quads, where one ribbon can stand in for a clump of hairs, is used in WebHairSim (WebGPU/WGSL, GPU Verlet strands). No license file is present — [GitHub SiTronXD/WebHairSim](https://github.com/SiTronXD/WebHairSim)
- Other shell-fur references found: [Godot "Fur/Grass with Shell Texturing"](https://godotshaders.com/shader/fur-grass-with-shell-texturing/), [UnityFurShells](https://github.com/Pseudopode/UnityFurShells), [curly-brace/fur_shader](https://www.GitHub.com/curly-brace/fur_shader), [Babylon.js Fur demo](https://www.babylonjs.com/Demos/Fur/source/), [j-2k shell texture write-up](https://j-2k.github.io/shelltexture), [gre-v-el/Shell-Texturing](https://awesome.ecosyste.ms/projects/github.com%2Fgre-v-el%2FShell-Texturing) (licenses not verified)
- GPU raycasting fur, an alternative to shells, is covered in [Berger, CESCG 2010](https://old.cescg.org/CESCG-2010/papers/BergerMartin_final.pdf) (not fetched)

### Inferences
- **Pixel budget is tiny.** A 300×300 px quad is 90k pixels, about 2.5% of a 1080×2400-class screen (~2.6 MP). The OnePlus 15R's exact resolution was not verified. At that size, even a fairly heavy per-pixel shader (say 8–16 noise octaves or layer iterations) is cheap compared with a full-screen effect. Fragment cost per pixel matters far less than (a) how many frames per second you draw and (b) whether the GPU, display pipeline and compositor stay awake.
- **Best fluffy look per millisecond (ranked for this use case):**
  1. **SDF + fuzzy-edge fragment shader (2D or 2.5D).** Compute the body SDF `d` (circles, capsules and smooth-min blobs, à la Inigo Quilez). Perturb `d` near the boundary with directional noise sampled along the outward normal, e.g. fbm of `(angle*K, d*freq)`, to get strand-like streaks. Map that to alpha with a soft falloff. Add "inner fur" by darkening with a noise-based AO term. One pass and no geometry; it runs well in AGSL or GLSL ES. Motion is faked by bending the noise domain with uniforms (velocity, tilt, touch point).
  2. **"Shells in a loop" (2.5D).** Inside one fragment shader, loop i = 0..N (N ≈ 8–24) over virtual shells. Each shell scales the SDF outward by i·h, offsets it by a per-shell displacement (gravity, wind, velocity), and tests a hashed cell noise for strand presence. Accumulate front-to-back. This mimics Acerola-style shell texturing without N draw calls or `discard`.
  3. **Strand fur (polylines/ribbons).** Roughly 300–2,000 short strands of 3–6 segments drawn as tapered lines (Canvas `drawLines`, or GL line strips/quads) along the outline normals plus some interior tufts. It looks the most "alive" under physics, but per-strand draw overhead on Canvas grows quickly. Batch everything into one vertex buffer and draw call in GL. Strands under ~1 px wide alias, so draw at 2× and downscale, or use alpha.
  4. **True 3D shells + fins.** Overkill for a 2D mascot unless the creature is a rotating 3D model. It needs N passes over the mesh with alpha, and the Adreno discard/Early-Z guidance applies.
  5. **Hair cards / particle fur.** Hair cards suit 3D characters. Particle fur (many alpha sprites) causes overdraw-heavy blending, the worst case on tilers at a fixed pixel area.
- **Hybrid (likely best).** Use an SDF shader for the body and soft fuzzy silhouette, plus a modest number (100–500) of simulated "guide tufts" that drive the shader's noise-domain displacement (bending fur toward gravity, touch and motion). Optionally draw a few hundred visible strands on top for the silhouette.
- **Write fur shaders in mediump/half** (AGSL `half4`, GLSL `mediump`) per the Adreno guidance.

### Gaps
- Could not fetch Shadertoy (JS-rendered). Specific shader IDs, authors and licenses for "fur", "fluffy" and "fuzzy ball" shaders are unverified. Known lead (background knowledge, unverified): Simon Green's (simesgreen) "Fur ball" on Shadertoy, a ray-marched volumetric fur sphere. Shadertoy's default license is CC BY-NC-SA 3.0 unless the author states otherwise (background knowledge). The NC clause rules out commercial use without permission, so port the ideas, not the code, or contact the author.
- No measured ms/frame numbers for any of these techniques on Adreno 8xx at ~300 px. Benchmarking on the device is needed.
- Did not watch Acerola's video directly, so its specific parameters (shell counts, etc.) were not extracted.

## 2. Simulation: making fur react (springs, FTL, accelerometer wind, petting, jiggle) and achievable strand counts

### Takeaway
Use Dynamic Follow-The-Leader (DFTL, Müller et al. 2012) or plain Verlet/PBD distance constraints on short strands. DFTL guarantees zero stretch with one iteration per frame, which suits a phone CPU. For a 100–300 px creature, a few hundred to a couple of thousand strands with 3–6 particles each is trivial on one CPU core (tens of thousands of particle updates per frame). GPU compute is unnecessary at this scale and Adreno-specific downsides apply. Accelerometer tilt becomes a gravity vector, linear acceleration becomes an inertial force, touch becomes a radial push/comb force, and body "jiggle" is a damped spring on the root transform.

### Cited Findings
- DFTL algorithm (per step): predict p ← x + Δt·v + Δt²·f. Do one FTL pass that moves each particle toward its predecessor to restore rest length. Derive velocity with a correction, v_i ← (p_i − x_i)/Δt + s_damping·(−d_{i+1})/Δt. Then set x ← p — [Müller, Kim, Chentanez, "Fast Simulation of Inextensible Hair and Fur" (VRIPHYS 2012)](https://matthias-research.github.io/pages/publications/FTLHairFur.pdf)
- Plain FTL behaves as if each particle were infinitely heavier than its successor, which produces unnatural swinging. s_damping = 1 fully compensates but adds damping; ~0.9 reduces damping with barely noticeable artifacts — [Müller et al. 2012](https://matthias-research.github.io/pages/publications/FTLHairFur.pdf)
- DFTL guarantees zero stretch with a single iteration per frame. In a 30-particle rope test, matching it needed 25 PBD iterations, or symplectic Euler at k = 3000 N/m with 20 substeps. PBD with 2 iterations stretched noticeably — [Müller et al. 2012](https://matthias-research.github.io/pages/publications/FTLHairFur.pdf)
- Performance on a GTX 480 (CUDA): 47k strands / 776k particles at ~25 fps, including rendering, collisions with 8 ellipsoids and hair-hair repulsion. A "furry monster" scene had 100k strands / 684k particles. For short dense fur, body collision can be ignored once hair-hair repulsion is on — [Müller et al. 2012](https://matthias-research.github.io/pages/publications/FTLHairFur.pdf)
- Hair-hair friction and repulsion via a density grid: velocities are blended with the local grid velocity, and particles are pushed along the density gradient — [Müller et al. 2012](https://matthias-research.github.io/pages/publications/FTLHairFur.pdf)
- WebHairSim uses GPU Verlet strands with sphere colliders and **state interpolation, so the simulation can update at a different frequency than the frame rate** — [GitHub SiTronXD/WebHairSim](https://github.com/SiTronXD/WebHairSim)
- Other hair-sim references: [Realtime Vulkan Hair (UPenn CIS 565)](https://github.com/clach/Realtime-Vulkan-Hair), [Augmented Mass-Spring hair (arXiv 2412.17144)](https://arxiv.org/html/2412.17144), [PBD hair solver in Houdini 21 (80.lv)](https://80.lv/articles/implementing-hair-simulation-solver-in-houdini-21-using-pbd), [hair sim blog by K. Iyer](https://karthikriyer.github.io/blog/2023/hair-sim), [Real-time dynamic fur using Verlet integration (MPI record)](https://www.mpi.nl/publications/item3564099/real-time-dynamic-fur-and-hair-simulation-using-verlet-integration) (none fetched in detail)
- Adreno: compute shaders (and mutable images) disable UBWC, which otherwise improves memory bus throughput and reduces battery power — [Qualcomm](https://docs.qualcomm.com/bundle/publicresource/80-78185-2/topics/mobile_best_practices.md)

### Inferences
- **Strand budget (CPU).** DFTL costs a handful of flops per particle per frame. 2,000 strands × 5 particles is 10k particles; at 60 Hz that is 600k particle updates per second, a tiny fraction of one modern big core. Use flat `FloatArray`s (SoA) in Kotlin, or JNI/C++ with NEON if you want headroom, and avoid per-strand object allocation to keep the GC quiet. Practical target: **200–1,000 visible strands** for a 300 px creature, since more becomes sub-pixel noise. Alternatively, simulate **50–200 guide strands** and interpolate render strands or shader displacement from them.
- **GPU compute isn't worth it here.** At this scale, dispatch and sync overhead plus losing UBWC likely outweigh the gains. Keep simulation on the CPU and upload one small vertex buffer (or a uniform array of guide offsets) per frame.
- **Forces:**
  - **Tilt/gravity:** `Sensor.TYPE_GRAVITY` (or a low-passed accelerometer) gives a screen-space gravity vector.
  - **Shake/inertia:** `TYPE_LINEAR_ACCELERATION`, applied as −a to the strands (a pseudo-force in the body frame), gives the "fur sloshes when the phone moves" effect. When the overlay is dragged, apply the drag acceleration the same way.
  - **Wind:** low-frequency noise plus an accelerometer magnitude term.
  - **Petting/combing:** while a finger moves, apply a force along the finger velocity to particles within radius R, and optionally push the strands' rest direction toward the stroke direction. A slow spring back to the default groom gives a "combed fur" memory.
  - **Jiggle:** a damped spring (critically damped or slightly under-damped) on the body center and scale (squash and stretch). Strand roots are attached to the body, so fur lags naturally.
- **Use a fixed sim timestep (e.g. 60 Hz) with interpolation** (as WebHairSim does), so the sim stays stable whether the display runs at 30, 60 or 120 Hz.
- **Sleep detection:** when the max particle velocity and sensor deltas fall below thresholds for ~0.5–1 s, freeze the sim and stop requesting frames (see section 4).
- **Matthias Müller's "Ten Minute Physics"** (matthias-research.github.io) has open JS demos of PBD/XPBD, and the FTL paper is his. No Ten Minute Physics episode dedicated to FTL hair was confirmed in this session.

### Gaps
- No mobile-specific benchmark of DFTL/Verlet strand counts on Snapdragon CPUs was found; the CPU budget above is an estimate.
- No confirmed Ten Minute Physics hair/FTL episode or code license was found. The site's demo code is reportedly open, but this was not verified here.

## 3. Android rendering paths (Canvas, AGSL RuntimeShader, GLES via GLSurfaceView/TextureView, Vulkan, Compose, Filament, libGDX) and overlay-window issues

### Takeaway
The simplest, lowest-friction path is a custom `View` in a `TYPE_APPLICATION_OVERLAY` window with `PixelFormat.TRANSLUCENT`, drawn by the hardware-accelerated Canvas with an AGSL `RuntimeShader` set as the Paint shader (`paint.shader = ...; canvas.drawRect(...)`). It is transparent by default, composited by HWUI, and gets ARR frame-rate voting for free. Avoid `RenderEffect` for the fur (Google says it is more expensive than drawing a custom View). If you need many strands or full GLSL control, use a `TextureView` with `setOpaque(false)` plus your own EGL/GLES 3 context. Skip Filament: it has open, unresolved transparent-background regressions. libGDX and Vulkan are overkill.

### Cited Findings
- A RuntimeShader can be used anywhere an Android Shader can: as a Paint shader in a custom View (`paint.shader = shader; canvas.drawPaint(paint)`), in Compose via `ShaderBrush`, or as a `RenderEffect` (`RenderEffect.createRuntimeShaderEffect(shader, "background")`) — [developer.android.com: Using AGSL](https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl)
- Uniforms are updated from code via `setFloatUniform` / `setColorUniform`. The official example animates an `iTime` uniform from a `ValueAnimator` update listener — [Using AGSL](https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl)
- "RenderEffect … is more expensive than drawing a custom View", but it lets the shader sample the View's own content via `uniform shader background; background.eval(fragCoord)` — [Using AGSL](https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl)
- AGSL quick reference (language limits, types): [AGSL quick reference](https://developer.android.com/develop/ui/views/graphics/agsl/agsl-quick-reference) (not fetched in detail). Deep dive on Skia compilation: [xckevin blog](https://xckevin.github.io/en/blog/android-agsl-runtimeshader-skia/) (not fetched)
- **TextureView transparency:** call `TextureView.setOpaque(false)` — [StackOverflow (mirror)](https://kiwix.lema.org/stackoverflow.com_en_all_2023-11/questions/35354265/textureview-with-transparency). AOSP architecture doc on TextureView: [source.android.com arch-tv](https://source.android.com/docs/core/graphics/arch-tv)
- **Floating GL overlay precedent:** jaime4d/Android-FloatingGLView shows a transparent OpenGL surface floating over other apps. A Service adds the view to WindowManager with `PixelFormat.TRANSLUCENT` and FLAG_NOT_FOCUSABLE / FLAG_NOT_TOUCH_MODAL / FLAG_WATCH_OUTSIDE_TOUCH. It uses the old `TYPE_SYSTEM_ALERT` window type and needs `SYSTEM_ALERT_WINDOW`. License not stated — [GitHub](https://github.com/jaime4d/Android-FloatingGLView)
- GLTextureView (a GLSurfaceView-style helper on TextureView): [wtao901231/GLTextureView](https://github.com/wtao901231/GLTextureView) (license not verified)
- **Filament transparency regression:** a user reported that a transparent TextureView background worked in Filament 1.34.0 but shows black from 1.35.0 onward, even with `isOpaque = false`, a null skybox, `clearOptions.clear = true` and TRANSLUCENT blend mode. The discussion is unanswered — [google/filament discussion #7220](https://github.com/google/filament/discussions/7220); related issue [#7794](https://www.Github.com/google/filament/issues/7794) (not fetched)
- SurfaceView and TextureView frame-rate votes set explicitly are respected — [Adaptive refresh rate docs](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate)

### Inferences
- **Recommended path A (AGSL Canvas, weekend-friendly):**
  - Use `WindowManager.addView` with `TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_FOCUSABLE` and `PixelFormat.TRANSLUCENT`, and size the window to the creature (~320×320 px), not full-screen.
  - In `onDraw`, set uniforms (time, gravity vector, velocity, touch point, an array of guide offsets packed into float uniforms) and draw one rect with `paint.shader = runtimeShader`.
  - Draw visible strands on top with `canvas.drawLines(floatArray, paint)` (one batched call).
  - Drive frames with `postInvalidateOnAnimation()` or a `Choreographer` callback only while awake.
  - RuntimeShader requires API 33 / Android 13+ (background knowledge, matches the user's Android 17 target).
  - Pros: HWUI handles transparency; no EGL/surface lifecycle; ARR voting via `view.requestedFrameRate` works. Cons: AGSL has no vertex stage and only limited texture access (via child shaders/BitmapShader), so it suits per-pixel SDF fur, not geometry fur.
- **Path B (GLES 3.x in TextureView):**
  - Set `setOpaque(false)` and use an EGL config with an alpha channel (8888). Clear to (0,0,0,0) and output **premultiplied alpha**, since Android composites premultiplied; straight alpha gives dark fringes on the fuzzy edge (background knowledge).
  - TextureView is composited through the app's HWUI layer, so it behaves like a normal View inside the overlay window (transparency and translation work). It costs an extra GPU copy versus SurfaceView, which matters little at 300 px.
  - SurfaceView inside an overlay window is a separate SurfaceFlinger layer. It needs `setZOrderOnTop(true)` / `holder.setFormat(PixelFormat.TRANSLUCENT)` for transparency and can be fiddly with window moves and animation (background knowledge, not verified in this session).
- **Vulkan:** best control and the FIFO/minImageCount guidance applies, but too much boilerplate for a weekend mascot.
- **Compose Canvas + ShaderBrush:** works too (Compose 1.9 adds `Modifier.preferredFrameRate`). A plain View is simpler inside a WindowManager overlay, since Compose in a Service-owned window needs a manual LifecycleOwner/SavedStateRegistryOwner (background knowledge).
- **libGDX:** heavy for an overlay. Its Android backend expects an Activity/GLSurfaceView lifecycle (background knowledge).
- **TYPE_ACCESSIBILITY_OVERLAY:** rendering-wise it is the same View pipeline. The differences are permission and policy (needs an AccessibilityService; Play policy restricts non-accessibility use). Not verified in this session.
- **ColorOS caveat:** OEM skins may kill or restrict background overlay services (battery optimization), so a foreground service with a notification is likely required (background knowledge, not verified for ColorOS 17).

### Gaps
- No source confirmed specific bugs with TextureView/SurfaceView in TYPE_APPLICATION_OVERLAY windows on Android 15–17 or ColorOS.
- No AGSL performance benchmarks (ms per frame for SDF shaders) on Adreno were found.
- Filament: no confirmed fix for the transparent-background regression. Status as of late 2026 is unknown.

## 4. Battery/thermal: continuous 60/120 fps vs lower rates, render-on-change, ARR, idle sleep

### Takeaway
The dominant battery lever is not shader cost but keeping the display at high refresh and the GPU awake. Vote for a low frame rate (`view.requestedFrameRate = 30f`, or the NORMAL category) for idle breathing and 60 Hz for active physics. Never force HIGH/120 Hz except briefly during touch. Stop scheduling frames entirely when the sim is asleep (or show a baked bitmap). Android 15+ ARR helps automatically when the app doesn't force high rates.

### Cited Findings
- ARR was introduced in Android 15 (requires 15-QPR1+ and HAL support). Check with `Display.hasArrSupport()`. It is on by default — [Adaptive refresh rate](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate)
- When an animation starts the display often boosts to max refresh. For small animations such as progress bars this is unnecessary and wastes power. ARR renders at lower rates by default and makes display refresh track content rate — [ARR docs](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate)
- Per-View votes: `REQUESTED_FRAME_RATE_CATEGORY_NO_PREFERENCE` / `NORMAL` (~60 Hz) / `HIGH`, or explicit `view.requestedFrameRate = 30f/60f/120f`. Views vote only when they redraw, and the highest vote wins. Votes above 60 Hz count as High. For small or idle animations, "avoid forcing High". For slow animations, set a rate below Normal (e.g. 30) — [ARR docs](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate)
- Touch boost is per window (`window.isFrameRateBoostOnTouchEnabled`). Google advises against disabling it. `window.isFrameRatePowerSavingsBalanced` toggles ARR (keep it true) — [ARR docs](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate)
- Compose 1.9 adds `Modifier.preferredFrameRate(...)` (the doc's example text says `requestedFrameRate`, so check the reference). Explicit frame rates on TextureView/SurfaceView are respected — [ARR docs](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate)
- The ARR doc gives no quantified power savings — [ARR docs](https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate)
- `Surface.setFrameRate` / frame-rate API guidance for surfaces and games: [Frame rate (media)](https://developer.android.com/media/optimize/performance/frame-rate), [Optimize refresh rates (games)](https://developer.android.com/games/optimize/display-refresh-rate-change), [AOSP multiple refresh rate](https://source.android.com/docs/core/graphics/multiple-refresh-rate), [2020 blog: high refresh rate rendering](https://android-developers.googleblog.com/2020/04/high-refresh-rate-rendering-on-android.html) (not fetched in detail)
- Adreno: in Vulkan use FIFO present mode with minImageCount = 3. Mailbox mode wastes "significant battery" and generates heat for little benefit — [Qualcomm](https://docs.qualcomm.com/bundle/publicresource/80-78185-2/topics/mobile_best_practices.md)
- Adreno: framerate extrapolation can "nearly double a fragment-bound application's framerate". Rendering at lower resolution and letting SurfaceFlinger's bilinear rescale upscale is efficient. Invalidate/clear framebuffers early (`glInvalidateFramebuffer`, `glClear`) to avoid GMEM loads and stores — [Qualcomm](https://docs.qualcomm.com/bundle/publicresource/80-78185-2/topics/mobile_best_practices.md)
- Qualcomm blog on low-power gaming on Adreno: [Qualcomm developer blog 2025](https://www.qualcomm.com/developer/blog/2025/08/optimize-performance-and-graphics-for-adreno-gpu-low-power-gaming) (not fetched)

### Inferences
- **State machine:**
  - **SLEEP:** no frames; the last frame stays on screen because the overlay keeps its content, or a baked bitmap is shown. Wake on a sensor threshold or touch.
  - **IDLE:** 20–30 fps "breathing" and blink, sim frozen or very low-rate, shader using only time-based noise.
  - **ACTIVE:** 60 fps while phone motion, drag or petting is detected.
  - **TOUCH:** let the system's touch boost handle 120 Hz. Don't request HIGH yourself.
- **Render on change:** with `postInvalidateOnAnimation()`, simply not invalidating stops the frame pipeline. With TextureView + GL, stop the Choreographer loop and don't call `eglSwapBuffers`. Unregister or slow sensor listeners in SLEEP (use `SENSOR_DELAY_UI`/`NORMAL`, not `GAME`/`FASTEST`), because sensor wakeups also cost power.
- **Bake:** when asleep, optionally render the fur at its rest pose into a Bitmap once and display it with a cheap `drawBitmap`. In IDLE, animate only cheap transforms (scale/translate "breathing") on the bitmap, re-running the fur shader only when the pose changes noticeably.
- **Respect screen-off and power-saver:** stop everything on `ACTION_SCREEN_OFF`, and reduce to IDLE caps when `PowerManager.isPowerSaveMode` or thermal status (`PowerManager.getCurrentThermalStatus()`, API 29+) is elevated (background knowledge).
- **An always-on overlay that redraws continuously can keep the display out of its lowest refresh mode (LTPO 1–10 Hz) and prevent GPU idle**, so periods with zero frames are the real battery win. This is an inference, not measured.

### Gaps
- No quantified mW numbers for 30 vs 60 vs 120 fps small-overlay rendering on Snapdragon/OnePlus were found; measure with Android Studio Power Profiler / ODPM rails, or `dumpsys batterystats`.
- Not verified whether ColorOS 17 honors per-View frame-rate votes the same way as AOSP ARR, or whether OnePlus's own refresh-rate management overrides them.

## 5. Open-source references (repos, shaders, licenses)

### Takeaway
Best FOSS starting points: Acerola's Shell-Texturing (MIT, Unity) for the shell concept, Godot "Simplest Fur Shader" (CC0) for a minimal shell shader, Müller's DFTL paper for the strand sim (an algorithm, implement it yourself), and WebHairSim for GPU Verlet strands and ribbon rendering (no license, read only). Shadertoy fur shaders are by default CC BY-NC-SA, so study them rather than copying them into a potentially commercial app.

### Cited Findings
- **GarrettGunnell/Shell-Texturing** (Acerola): volumetric fur via shells, Unity built-in RP, annotated, **MIT** — [GitHub](https://github.com/GarrettGunnell/Shell-Texturing)
- **Godot "Simplest Fur Shader | Shell texturing"**: code **CC0**; noise threshold plus discard per layer, sine wind — [godotshaders.com](https://godotshaders.com/shader/simplest-fur-shader-shell-texturing/)
- **Godot "Fur/Grass with Shell Texturing"** — [godotshaders.com](https://godotshaders.com/shader/fur-grass-with-shell-texturing/) (license not fetched; godotshaders posts typically state CC0 or MIT per post)
- **SiTronXD/WebHairSim**: WebGPU/WGSL GPU Verlet strands, sphere colliders, ribbons, sim/render rate decoupling; **no license file** — [GitHub](https://github.com/SiTronXD/WebHairSim)
- **piellardj/fur-threejs**: shells + fins adapted to WebGL without geometry shaders; license not stated on the readme page — [readme](https://piellardj.github.io/fur-threejs/readme)
- **jaime4d/Android-FloatingGLView**: transparent GL overlay sample; license not stated — [GitHub](https://github.com/jaime4d/Android-FloatingGLView)
- **Müller et al. DFTL paper** — [PDF](https://matthias-research.github.io/pages/publications/FTLHairFur.pdf)
- **Lengyel et al. 2001 shells and fins** — [project](https://hhoppe.com/proj/fur/); NVIDIA "Fur Shells and Fins" whitepaper — [PDF](https://developer.download.nvidia.com/SDK/10.5/direct3d/Source/Fur/doc/FurShellsAndFins.pdf)
- **Other fur repos/demos** (licenses unverified): [Pseudopode/UnityFurShells](https://github.com/Pseudopode/UnityFurShells), [curly-brace/fur_shader](https://www.GitHub.com/curly-brace/fur_shader), [przemyslawzaworski FurTextureGenerator.shader](https://www.Github.com/przemyslawzaworski/Unity3D-CG-programming/blob/master/FurTextureGenerator.shader), [robert-leitl/boris](https://github.com/robert-leitl/boris), [aespinosadev/webgl-realtimefur-seddi](https://github.com/aespinosadev/webgl-realtimefur-seddi), [Babylon.js Fur demo](https://www.babylonjs.com/Demos/Fur/source/), [GitHub topic: fur](https://www.GitHub.com/topics/fur), [clach/Realtime-Vulkan-Hair](https://github.com/clach/Realtime-Vulkan-Hair)
- **Shell-texturing write-ups:** [j-2k](https://j-2k.github.io/shelltexture), [stan4dbunny](https://stan4dbunny.github.io/Shell-Texturing), [dmaerzendorfer](https://dmaerzendorfer.github.io/projects/shellTexturing)
- **Rain World procedural creatures:** Unity blog "Exploring procedural design in Rain World: The Watcher" — [unity.com](https://unity.com/blog/exploring-procedural-design-rain-world); GDC-sourced video article on animating Rain World's "squishy, stretchy creatures" — [gamedeveloper.com](https://gamedeveloper.com/art/video-animating-i-rain-world-i-and-its-many-squishy-stretchy-creatures); University of Tartu CG course project on procedural animation — [courses.cs.ut.ee](https://courses.cs.ut.ee/2025/cg/fall/Main/Project-ProceduralAnimation) (none fetched in detail)
- **SDF technique references:** Inigo Quilez raymarching SDF article — [iquilezles.org](https://iquilezles.org/articles/raymarchingdf)

### Inferences
- **For a FOSS-licensed app, the safest reuse** is CC0/MIT code (Godot CC0 shader, Acerola MIT repo) plus implementing published algorithms (DFTL, shells) yourself. Algorithms are not copyrightable, but code is.
- **Rain World-style procedural bodies** (chains of circles/capsules driven by verlet/IK, drawn as smooth hulls) pair naturally with the SDF approach: a chain of physics circles becomes a smooth-min SDF, and the fuzzy-edge shader goes on top.

### Gaps
- No Android-native fur demo (Kotlin/AGSL or GLES) with a clear FOSS license was found.
- Shadertoy fur shader IDs, authors and licenses were not verified (site not fetchable).
- Licenses of most GitHub repos listed under "Other" were not checked (rate limiting and tool budget).
- No Ten Minute Physics hair-specific code link was confirmed.
