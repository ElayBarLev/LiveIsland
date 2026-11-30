# Decisions and context

Running log of what has been decided for LiveIsland and why. **Decided** items were chosen by Elay.
**Proposed** items came from research or planning and haven't been confirmed yet.

## Goal

Started as a tester for Android Live Updates on the ColorOS "island" (Fluid Cloud / Live Alerts).
It is growing into a **fully local "little friend"**: a small, procedurally generated, animated fluffy creature that
lives in an overlay near the camera hole and reacts on-device to what's on screen and how the phone is used.

## Decided

| Topic | Decision |
|---|---|
| Test device | OnePlus 15R (Snapdragon 8 Gen 5 / SM8845, 12 GB), updated from OxygenOS 16 to **ColorOS 17** |
| Platform scope | Must work on ColorOS for testing, **planned for all Android** |
| Rendering route | **Full-control overlay** (not just the notification capsule) |
| Creature | Procedural generator, animated, with a **fluffy hair/fur simulation** |
| Brain | Runs **fully locally** and reacts to screen content |
| Privacy | FOSS and privacy first: on-device only, open-source parts preferred |
| Dev machine | Elay's PC running **CachyOS** (Arch, fish shell), with **Claude Code** on the PC |
| CI | **No GitHub Actions.** Build, test and release from the PC (workflow removed 30 Nov 2026) |
| Distribution | Obtainium from GitHub Releases was used for v1.0.3. Future releases are uploaded manually from the PC |

## Proposed (from research, not yet confirmed)

| Topic | Proposal | Source |
|---|---|---|
| Module split | `core` (pure Kotlin: mood, generator, physics, brain) · `render` (AGSL + Canvas fallback) · `platform` (overlay, accessibility, UsageStats, Live Updates; plain Android only) · `oem/` (optional ColorOS/Samsung/Xiaomi adapters) | chat plan |
| Feature checks | Check capabilities, not brands: AGSL ≥ 33, cutout ≥ 28, frame-rate votes ≥ 35, Live Updates ≥ 36, MetricStyle ≥ 37 | chat plan |
| minSdk | 31 (Android 12, where the overlay touch rules start) | chat plan |
| Overlay host | Accessibility overlay (can draw over the status bar / camera hole); app-overlay mode as fallback, Lagoon-style | research/01, research/02 |
| Fur | One AGSL Paint shader (signed-distance blob + noise-feathered edge) plus 200–1,000 strands driven by 50–200 DFTL guide strands on the CPU | research/02 |
| Battery | Frame-rate state machine: SLEEP 0 / IDLE 30 / ACTIVE 60 / TOUCH boost / HIDDEN | research/02 |
| Brain | Rules → EmbeddingGemma (text the user allows) → hand-written EN+HE quip bank → optional tiny LLM rewrite | research/02 |
| LLM runtime | llama.cpp on CPU (official Kotlin example) first; NPU only for a vision encoder later; Gemini Nano only for in-app chat (it's foreground-only) | research/02 |
| Model shortlist | Qwen3.5-0.8B or Granite 4.0 Nano (Apache-2.0) + LoRA; LFM2.5-230M as the faster option (non-OSI licence) | research/02 |
| Local tooling | `scripts/setup-emulators.sh`, `test-matrix.sh` (API 31/33/36/37 emulators), `phone.sh`, `release.sh` | chat plan |
| Signing | Move from the committed key to a git-ignored local keystore (needs one uninstall) | review.md #8 |

## Key facts that shape the design

- ColorOS 16+/17 shows **any** app's standard Live Update in Fluid Cloud, but only after the user turns on that app's switch,
  which is **off by default**.
- The notification capsule is system-rendered from your data. You control icons, short text, progress and actions,
  not layout. Animation is capped by Android's ~5 updates/s per-package limit.
- Obtainium/sideloaded installs must pass **"Allow restricted settings"** before accessibility, overlay or usage access can be granted.
- ColorOS kills background apps aggressively and there's no developer-side fix. Design for process death and onboard users
  through the auto-launch and battery exemptions.
- Android 17 Advanced Protection (opt-in) revokes accessibility from non-accessibility apps.
