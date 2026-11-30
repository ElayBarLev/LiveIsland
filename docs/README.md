# LiveIsland docs

| File | What it is |
|---|---|
| [decisions.md](decisions.md) | What's decided vs proposed, plus the key facts that shape the design. **Start here.** |
| [plan-wave-1.md](plan-wave-1.md) | Wave 1: a first version of every module, milestones M0–M6, out-of-scope list, risks |
| [review.md](review.md) | Code review of the v1.0.3 tester: bugs, missing checks, hygiene |
| [rig.md](rig.md) | How the creature's rig works today: body space, seed → genome → anatomy, hair (DFTL), eyes, arms, moods and springs, inputs, frame states, and a table of every tunable. For Elay and animators |
| [tuner.md](tuner.md) | The desktop creature tuner |
| [research/01-island-capabilities.md](research/01-island-capabilities.md) | What an app can do with the ColorOS / Android island: capability matrix, 12 ranked ideas, Live Update code next steps |
| [research/02-mascot-fur-and-tiny-llms.md](research/02-mascot-fur-and-tiny-llms.md) | Mascot design system, fur rendering and simulation, small-model shortlist, OnePlus 15R runtimes, two-day build plan, 14-item phone checklist |
| [research/03-procedural-animation.md](research/03-procedural-animation.md) | Procedural motion maths (springs, f/ζ/r second-order dynamics, easing, noise, secondary motion), the 12 principles as parameters, the circle ↔ pill morph, personality and behaviour models, working with a pro animator, tuner-as-workbench plan, ranked build plan |
| [research/04-island-shape-detection.md](research/04-island-shape-detection.md) | Can the app tell when the system island (Fluid Cloud capsule) shows and how big it is: signal comparison, ColorOS capsule internals and motion, tiered detection plan, 15-item phone checklist |
| [research/eyes.md](research/eyes.md) | What makes tiny eyes cute rather than creepy, and the seven prototyped eye styles compared (the pick is pending) |

## Research notes

These are the per-topic source notes behind each report: cited findings, inferences and gaps.
Use them to check a claim or go deeper.

**Island (behind report 01)** — `research/notes/island/`
- `android_live_updates_api.md`: Live Update styles, chip rules, rate limits, user controls
- `coloros_fluid_cloud_and_oem_islands.md`: ColorOS per-app toggle, OPPO partner API, Xiaomi/Huawei/Samsung
- `overlay_islands_and_usage_apis.md`: overlay islands (Lagoon, DynamicSpot), restricted settings, usage sensing
- `notification_games_and_pets.md`: AOSP rate limiter, notification/widget games and pets
- `apple_dynamic_island_prior_art.md`: iOS Live Activity limits, Pixel Pals, Mac notch apps

**Mascot (behind report 02)** — `research/notes/mascot/`
- `mascot_design_references.md`: baby schema, Vector/Cozmo eyes, procedural animation, Clippy lessons
- `fur_rendering_simulation.md`: AGSL vs GLES, shells vs fuzzy-edge shaders, DFTL hair, battery
- `tiny_llms_and_alternatives.md`: 2026 small models, licences, embeddings + quip bank alternative
- `oneplus15r_inference_runtimes.md`: 15R specs, llama.cpp / LiteRT-LM / ExecuTorch / Gemini Nano

Reports 01–02 and their notes date from 29 Nov 2026; reports 03–04 from 30 Nov 2026 (03–04 have no separate notes: their sources are cited inline). Speed numbers were measured on other phones, not the 15R. Measure before relying on them.
