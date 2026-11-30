# LiveIsland docs

| File | What it is |
|---|---|
| [decisions.md](decisions.md) | What's decided vs proposed, plus the key facts that shape the design. **Start here.** |
| [plan-wave-1.md](plan-wave-1.md) | Wave 1: a first version of every module, milestones M0–M6, out-of-scope list, risks |
| [review.md](review.md) | Code review of the v1.0.3 tester: bugs, missing checks, hygiene |
| [research/01-island-capabilities.md](research/01-island-capabilities.md) | What an app can do with the ColorOS / Android island: capability matrix, 12 ranked ideas, Live Update code next steps |
| [research/02-mascot-fur-and-tiny-llms.md](research/02-mascot-fur-and-tiny-llms.md) | Mascot design system, fur rendering and simulation, small-model shortlist, OnePlus 15R runtimes, two-day build plan, 14-item phone checklist |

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

All research dates from 29 Nov 2026. Speed numbers were measured on other phones, not the 15R. Measure before relying on them.
