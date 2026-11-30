# OnePlus 15R hardware and on-device LLM/VLM runtimes for a background mascot app (as of Nov 2026)

## OnePlus 15R specs: SoC, CPU, GPU, NPU, RAM, OS, launch, availability, AI benchmarks

### Takeaway
The OnePlus 15R exists. It uses the **Snapdragon 8 Gen 5 (SM8845)**, not the 8 Elite Gen 5 (SM8850). Notebookcheck calls it "a cut-down version" of the Elite Gen 5. It has 2x Oryon prime cores at 3.8 GHz plus 6x at 3.32 GHz, a 3 nm process, LPDDR5X, 12 GB of RAM (16 GB in at least India) and a 7,400 mAh battery. It shipped with Android 16 / OxygenOS 16 in December 2025. Qualcomm does not publish the Hexagon generation or a TOPS figure for this chip. That is the biggest unknown for NPU runtimes.

### Cited Findings
- Chipset: Qualcomm SM8845 Snapdragon 8 Gen 5, 3 nm. CPU: 2x 3.8 GHz Oryon V3 Phoenix L plus 6x 3.32 GHz Oryon V3 Phoenix M. GPU: Adreno 829 — [GSMArena specs](https://m.gsmarena.com/oneplus_15r_5g-14358.php)
- GPU naming conflict: Qualcomm did not name the GPU, and an earlier Geekbench listing indicated "Adreno 840" — [Notebookcheck](https://www.notebookcheck.net/Qualcomm-officially-unveils-Snapdragon-8-Gen-5-SoC-with-Oryon-CPU-cores.1171204.0.html). GSMArena lists Adreno 829 — [GSMArena](https://m.gsmarena.com/oneplus_15r_5g-14358.php). Treat Adreno 829 as the likelier shipping name, but it is unconfirmed by Qualcomm.
- Qualcomm product brief for the 8 Gen 5:
  - CPU: 2 prime cores up to 3.8 GHz (4 MB L2) and 6 performance cores up to 3.32 GHz (12 MB L2); GPU described only as a "sliced" Adreno.
  - Hexagon NPU: generation and TOPS not stated. Supports INT2/INT4/INT8/INT16/FP8/FP16 and mixed precision. Configuration is 6 scalar, 8 vector and 1 accelerator, with a "fused AI accelerator", Hexagon Direct Link, Micro Tile Inferencing and 64-bit memory virtualization.
  - Claims "46% improved NPU/AI performance over Snapdragon 8 Gen 3".
  - Memory: LPDDR5x up to 4800 MHz (i.e. 9600 MT/s), up to 24 GB. Sensing Hub with dual micro-NPUs. Modem X80, FastConnect 7900.
  - Source: [Qualcomm 8 Gen 5 product brief](https://www.qualcomm.com/content/dam/qcomm-martech/dm-assets/documents/Product-Brief-Snapdragon-8-Gen-5.pdf)
- Notebookcheck (Nov 26, 2025) also reports LPDDR5X-9600 and UFS 4.1. The modem is X80, versus X85 on the 8 Elite Gen 5. The article does not discuss the NPU — [Notebookcheck](https://www.notebookcheck.net/Qualcomm-officially-unveils-Snapdragon-8-Gen-5-SoC-with-Oryon-CPU-cores.1171204.0.html)
- The 8 Gen 5 debuted with the OnePlus 15R, launched Dec 17 — [Digit](https://www.digit.in/news/general/qualcomm-announces-snapdragon-8-gen-5-soc-to-debut-with-oneplus-15r-on-dec-17.html)
- Phone details from [GSMArena specs](https://m.gsmarena.com/oneplus_15r_5g-14358.php):
  - Announced Dec 17, 2025; released Dec 22, 2025
  - 12 GB RAM; 256/512 GB UFS 4.1; no card slot
  - 7,400 mAh Si/C battery, 80 W charging
  - Android 16 / OxygenOS 16 at launch
  - Models CPH2769 and CPH2767
  - Launch prices: $699.99 / £629 / €699 / ₹47,998
- GSMArena's review says the phone is "now available worldwide". The reviewed variants were 12/256 and 12/512, and the EU box has no charger — [GSMArena review](https://www.gsmarena.com/oneplus_15r-review-2923.php)
- 91mobiles lists a 16 GB/512 GB Indian variant — [91mobiles](https://www.91mobiles.com/oneplus-15r-16gb-512gb-price-in-india?ty=specs). I did not open that page; this comes from the search result title only.
- Qualcomm lists the OnePlus 15R in its device finder — [Qualcomm device finder](https://www.qualcomm.com/smartphones/device-finder/oneplus-15r)
- Benchmark pages exist but I could not retrieve their contents: a Geekbench AI entry ([Geekbench browser](https://browser.geekbench.com/ai/v1/519495), fetch failed), [UL Benchmarks (3DMark)](https://benchmarks.ul.com/en-de/hardware/phone/OnePlus+15R+review), the [91mobiles benchmarks page](https://www.91mobiles.com/oneplus-15r-price-in-india?ty=benchmark-scores), and [Notebookcheck early benchmarks](https://www.notebookcheck.com/OnePlus-15R-uebertrumpft-OnePlus-13R-in-fruehen-Benchmarks-und-laesst-mit-neuem-Snapdragon-8-Gen-5-sogar-das-OnePlus-13-teils-hinter-sich.1180174.0.html). That last headline says the 15R beats the 13R and partly the OnePlus 13.

### Inferences
- **Hexagon generation.** Qualcomm claims +46% NPU over the 8 Gen 3, which is about the same uplift Qualcomm advertised for the original 8 Elite (Hexagon v79). So the 15R's NPU is plausibly 8 Elite-class (v79-ish) rather than Elite Gen 5-class (v81). This is unverified. Runtimes that need SoC-specific NPU binaries (QNN, LiteRT NPU AOT, ExecuTorch QNN) must explicitly support SM8845. Check their SoC tables before relying on the NPU.
- **RAM.** 12 GB is ample for a resident 0.5–1 GB model. LPDDR5X-9600 bandwidth matches the 8 Elite Gen 5, so CPU/GPU decode speed for small models (memory-bound) should be close to flagship numbers.
- **Android 17 / OxygenOS 17.** The phone launched on Android 16. An OxygenOS/ColorOS 17 update by Nov 2026 is plausible but not verified here.

### Gaps
- No official Hexagon version (v79/v81) or TOPS number for SM8845.
- No retrieved Geekbench AI, AI-Benchmark or MLPerf Mobile scores for the 15R.
- No sustained-load thermal results: the GSMArena performance page failed to load.
- Not confirmed: Israel availability (only "worldwide" per GSMArena), the update policy, or whether OxygenOS 17 has shipped.

## Gemini Nano via ML Kit GenAI / AICore on the OnePlus 15R

### Takeaway
Google officially lists the OnePlus 15R as a supported device, with Gemini Nano 4 for the Prompt API. It is the zero-model-download, best-power option. However, Google's docs say inference is **blocked unless the app is the top foreground app**, and a foreground service does not count. It also has per-app and battery quotas. That rules it out for a hidden background mascot.

### Cited Findings
- Both device lists include "OnePlus: OnePlus 13, OnePlus 13s, OnePlus 15, OnePlus 15R, OnePlus Pad 3". These are the custom generation/agent lists and the text-and-image-task lists. On the custom generation list, these devices run Gemini Nano 4. Availability varies by RAM, OS version and AICore update status — [ML Kit GenAI overview](https://developers.google.com/ml-kit/genai)
- APIs offered:
  - Prompt API ("direct model access", `GenerativeModel`), with multi-turn chat and tool declarations
  - Agentic `AgentRunner` (Preview)
  - Speech: recognition, translation, TTS (Alpha)
  - Image description, summarization, proofreading, rewriting (Beta); embeddings (Preview)
  - Source: [ML Kit GenAI overview](https://developers.google.com/ml-kit/genai)
- Restrictions, from the same [ML Kit GenAI overview](https://developers.google.com/ml-kit/genai):
  - "GenAI API inference is permitted only when the app is the top foreground application." Background use, including from a foreground service, returns `ErrorCode.BACKGROUND_USE_BLOCKED`.
  - A per-app quota returns `ErrorCode.BUSY` when exceeded.
  - A long-duration quota returns `PER_APP_BATTERY_USE_QUOTA_EXCEEDED`.
- Google's Aug 2025 blog covers the newer Gemini Nano with ML Kit GenAI — [Android Developers Blog](https://android-developers.googleblog.com/2025/08/the-latest-gemini-nano-with-on-device-ml-kit-genai-apis.html?hl=en)

### Inferences
- Gemini Nano fits a "quip when the user opens the app or taps the mascot" flow, when the app is foreground. It does not fit generation while the UI is hidden.
- An accessibility service or overlay probably does not make the app "top foreground application". Test this. If the island/overlay doesn't count, Gemini Nano is only usable inside the app's own activity.
- AICore and Gemini Nano are closed and Google-proprietary, which conflicts with the user's FOSS preference.

### Gaps
- Not documented: whether an overlay window or accessibility service counts as "top foreground", and the exact quota values.

## Runtimes: Android integration, backends, license, maturity, formats

### Takeaway
- **llama.cpp (MIT, GGUF):** the most FOSS and flexible option. It has an official Kotlin example (`AiChat`/`InferenceEngine`, Flow output), CPU kernels with SME2/KleidiAI, an Adreno OpenCL backend, and an *experimental* Hexagon NPU backend (v73–v81).
- **Google LiteRT-LM (`.litertlm`):** the most polished Kotlin path, with a stable Kotlin API and CPU/GPU/NPU backends. NPU needs per-SoC compiled models.
- **ExecuTorch (`.pte`):** has a production-ready QNN NPU backend and Java/Kotlin bindings.
- **Qualcomm QAIRT/Genie:** vendor NPU stack.

### Cited Findings
**llama.cpp**
- Official Android example (`examples/llama.android`):
  - Import into Android Studio.
  - Kotlin API: `GgufMetadataReader`, an `InferenceEngine` via the `AiChat` facade, and prompt → templated prefill + decode, streamed as a Kotlin `Flow`.
  - Built with the NDK/CMake for arm64-v8a, android-28.
  - The binding "supports SME2 on Arm" and auto-detects CPU features to load compatible kernels. Optional KleidiAI acceleration.
  - Termux is supported for on-device CLI testing.
  - Source: [llama.cpp docs/android.md](https://raw.githubusercontent.com/ggml-org/llama.cpp/HEAD/docs/android.md)
- Snapdragon backend, from [llama.cpp docs/backend/snapdragon](https://raw.githubusercontent.com/ggml-org/llama.cpp/HEAD/docs/backend/snapdragon/README.md):
  - Builds `libggml-htp-v73/v75/v79/v81.so` (Hexagon NPU) plus `libggml-opencl.so` (Adreno). Select the device with `--device`.
  - Labeled **experimental**. Unsupported ops fall back to CPU/GPU, and FP16 overflow can cost accuracy.
  - About 3.5 GB of virtual address space per NPU session.
  - `GGML_HEXAGON_POWER_MODE` must be set before init. The default "burst" mode can thermally throttle under sustained load.
- The same doc gives an example on an unnamed device: Llama-3.2-1B Q4_0 on the HTP reached **169.42 t/s prefill (pp128) and 51.54 t/s decode (tg64)** — [llama.cpp snapdragon README](https://raw.githubusercontent.com/ggml-org/llama.cpp/HEAD/docs/backend/snapdragon/README.md)
- A community Kotlin wrapper exists — [kotlinllamacpp](https://github.com/ljcamargo/kotlinllamacpp). A Kotlin llama AAR is also on Maven Central — [llama-kotlin-android](https://central.sonatype.com/artifact/org.codeshipping/llama-kotlin-android). I did not fetch either page, so their maturity is unverified.
- Qualcomm has an April 2026 developer blog on accelerating Llama models on CPU with "QMX" (Qualcomm Matrix Extensions). The content could not be retrieved — [Qualcomm blog](https://www.qualcomm.com/developer/blog/2026/04/llama-models-acceleration-on-cpu-qmx)

**LiteRT-LM / MediaPipe**
- LiteRT-LM is described as a "production-ready orchestration layer to run LLMs with LiteRT". Details from [LiteRT-LM overview](https://developers.google.com/edge/litert-lm/overview):
  - Platforms: Android, iOS, macOS, Windows, Linux, Web, IoT. The Kotlin API is "Stable".
  - Backends: CPU everywhere, GPU on Android, NPU on Android.
  - Models: Gemma 4 (E2B/E4B), Gemma 3n, Gemma 3 1B, FunctionGemma 270M, Phi-4-mini, Qwen2.5 0.5B/1.5B, Qwen3-0.6B, and EmbeddingGemma. Format is `.litertlm`.
  - The docs pages are CC BY 4.0 and the code samples Apache 2.0. The page does not state the runtime's license.
- LiteRT QNN Accelerator, from [Google Developers Blog, Nov 24, 2025](https://developers.googleblog.com/en/unlocking-peak-performance-on-qualcomm-npu-with-litert/):
  - Replaces the old TFLite QNN delegate and supports 90 ops.
  - Named SoCs: 8 Elite Gen 5 (SM8850) and 8 Elite. The example uses `qualcomm_runtime_v79`.
  - AOT compilation is recommended for large models, because on-device JIT means longer init and higher peak memory.
  - Delivery via Play for On-device AI (AI Packs, dynamic feature modules).
  - FastVLM-0.5B on the 8 Elite Gen 5 NPU: TTFT 0.12 s at 1024x1024, >11,000 tok/s prefill, >100 tok/s decode.
- The Gemma3-1B model card shows the MediaPipe LLM Inference path (via AI Edge Gallery) and the LiteRT-LM path side by side, so MediaPipe is still an option. The model license is "gemma" and needs acceptance on Hugging Face — [HF litert-community/Gemma3-1B-IT](https://huggingface.co/litert-community/Gemma3-1B-IT)

**ExecuTorch**
- From the [ExecuTorch paper, arXiv 2605.08195 (May 2026)](https://arxiv.org/pdf/2605.08195):
  - Native Android bindings let apps call ExecuTorch without C++.
  - The Qualcomm QNN backend is described as production-ready. It targets Hexagon with A8W8/A16W4 quantization and offline/online compilation. Dynamic shapes are limited; static shapes perform best.
- Docs for running LLMs on Android: [ExecuTorch 1.5 docs](https://docs.pytorch.org/executorch/1.5/llm/run-on-android.html)
- Qualcomm announced ExecuTorch 1.0 support in Oct 2025 — [Qualcomm blog](https://www.qualcomm.com/developer/blog/2025/10/bringing-edge-ai-performance-to-pytorch-developers-with-executorch-1-0)

**Others**
- MLC-LLM was benchmarked on the S24 Ultra (Adreno 750) GPU. Results are in the next section — [arXiv 2603.23640](https://arxiv.org/html/2603.23640v1)
- Cactus describes itself as a phone-focused inference engine — [HF blog](https://huggingface.co/blog/rshemet/cactus-on-device-inference). It also publishes its own vendor comparison — [cactuscompute.com](https://cactuscompute.com/compare/best-on-device-llm-framework). Neither was fetched. Treat it as a vendor claim.
- A community Hexagon v79 Llama-3.2-1B NPU bundle exists from RunAnywhere — [HF runanywhere](https://huggingface.co/runanywhere/llama3_2_1b_HNPU). Not evaluated.

### Inferences
- License and openness, in rough order from most to least open:

| Runtime | Openness (from general knowledge, verify before shipping) |
|---|---|
| llama.cpp | Fully open (MIT, per its repo) |
| ExecuTorch | Open (BSD-style, per its repo) |
| LiteRT-LM / MediaPipe | Open (Apache 2.0, per their repos) |
| NPU paths in llama.cpp, LiteRT and ExecuTorch | Depend on Qualcomm's closed QAIRT/Hexagon SDK runtime libraries |
| Gemini Nano | Fully closed |

- The license notes in that table come from general knowledge of the repos, not from pages fetched here.
- For a sub-1B model, GPU or NPU acceleration is unnecessary for "a short quip every few minutes". CPU decode of about 40–60 tok/s gives a 30-token quip in under 1 s.

### Gaps
- Not researched in depth: ONNX Runtime GenAI with the QNN EP, MLC-LLM's current Android packaging, Qualcomm Genie SDK licensing, PowerServe, mllm and Nexa SDK.
- No verified source confirms SM8845 support in the QNN/LiteRT NPU SoC tables.

## Measured numbers for ~0.5–1B models (CPU vs GPU vs NPU), memory, load time, power

### Takeaway
On Snapdragon 8 Elite-class chips, 0.6–1B models at 4-bit decode at about **45–60 tok/s on CPU or GPU** and **about 50–85 tok/s on NPU**. NPU and GPU mainly win on prefill, by 10–40x. Peak RAM is about 0.6–1.2 GB for a 1B int4 model.

NPU offload does not automatically save energy. A 2026 llama.cpp study on the 8 Gen 3 found that full NPU offload *increased* battery drain. Sustained mobile inference throttles quickly. For occasional short quips, though, this matters little.

### Cited Findings
- **Gemma3-1B, Samsung S24 Ultra (8 Gen 3)** — [HF Gemma3-1B-IT card](https://huggingface.co/litert-community/Gemma3-1B-IT)

| Runtime / backend | Quantization, context | Prefill tok/s | Decode tok/s | Size / memory |
|---|---|---|---|---|
| MediaPipe, CPU | int4 QAT, ctx 2048 | 322 | 47 | 529 MB file, 1,138 MB RSS, TTFT 3.1 s |
| MediaPipe, GPU | int4 QAT | 2,585 | 56 | 1,205 MB RSS |
| LiteRT-LM, CPU | int4 QAT | 379 | 55 | 1,009 MB RSS |
| LiteRT-LM, GPU | int4 QAT | 2,531 | 49 | 1,205 MB RSS |

- **Gemma3-1B, LiteRT-LM NPU, S25 Ultra (8 Elite)**, a16w4 QAT, ctx 1280: **5,836 prefill / 85 decode tok/s**, 689 MB file, 626 MB CPU RSS — [HF Gemma3-1B-IT card](https://huggingface.co/litert-community/Gemma3-1B-IT)
- **ExecuTorch QNN NPU, S25 Ultra (8 Elite)** — [ExecuTorch paper](https://arxiv.org/pdf/2605.08195)
  - Qwen3-0.6B: about 1,463–1,542 prefill / 61–62 decode tok/s, 681 MiB
  - Llama-3.2-1B: about 2,813–2,977 prefill / 46.5 decode tok/s, 1,434 MiB
  - Qualcomm QAIRT on Llama-3.2-1B: about 2,278–2,392 prefill / 52–53 decode tok/s
- **llama.cpp Hexagon backend**, Llama-3.2-1B Q4_0: 169 prefill / 51.5 decode tok/s. The device is not named in the doc — [llama.cpp snapdragon README](https://raw.githubusercontent.com/ggml-org/llama.cpp/HEAD/docs/backend/snapdragon/README.md)
- **llama.cpp on 8 Gen 3 (Hexagon v75), 3–8B models** — [arXiv 2605.27435 "When NPUs Are Not Always Faster"](https://arxiv.org/pdf/2605.27435.pdf)
  - The 6-thread CPU is up to 1.6x *faster* than the NPU on prefill.
  - The NPU gives only a 1.05–1.20x end-to-end decode gain.
  - Full NPU offload *increased* battery drain by 22%, 32% and 51% at about 321, 641 and 1,281 prompt tokens (Llama-3.2-3B).
- **LiteRT-LM 0.11, S25 Ultra, Gemma 4 E2B INT4 (2.6–3.0 GB)** — [DEV.to benchmark, run May 2026](https://dev.to/jdshah/what-i-learned-benchmarking-the-same-llm-on-my-phones-npu-gpu-and-cpu-4c80)
  - Decode: NPU about 42, GPU about 25, CPU about 4–6 tok/s
  - TTFT: NPU about 0.1 s vs GPU about 0.37 s
  - Peak RSS: NPU 1.7–1.9 GB, GPU 1.1–1.4 GB
  - End-to-end the NPU was not faster, because of more verbose output without constrained sampling. No power data.
- **LiteRT-LM official table, Gemma-4-E2B on S26 Ultra:** CPU 557/47 tok/s with 1,733 MB peak memory; GPU 3,808/52 tok/s with 676 MB — [LiteRT-LM overview](https://developers.google.com/edge/litert-lm/overview)
- **Thermals under sustained load** (Qwen2.5-1.5B, 258-token long generations, 20 iterations) — [arXiv 2603.23640](https://arxiv.org/html/2603.23640v1)
  - S24 Ultra, MLC-LLM on GPU: about 9.9 tok/s. The OS floored the GPU to 231 MHz at iteration 6 and the run ended.
  - iPhone 16 Pro lost about 44% of its throughput within two runs.
  - The authors suggest mobile devices handle about 5–10 queries/hour before thermal limits dominate.

### Inferences
- **The model size suits a CPU path.** A 0.6B model at about 400 MB on disk, with roughly 0.6–1.0 GB RSS, suits llama.cpp CPU or LiteRT-LM CPU. Decode is memory-bandwidth bound, and the 15R has the same LPDDR5X-9600 as the Elite Gen 5. Expect roughly 50–60 tok/s decode on CPU, which is enough for one-line quips.
- **Prefill is the main CPU cost.** It matters only for long prompts, such as screen context. Keep prompts to about 100–200 tokens: prefill then takes about 0.3–0.6 s even on CPU, judging by the 300–380 tok/s CPU prefill figures.
- **Thermals.** A quip every few minutes (about 1–2 s of compute) is far below the sustained-load scenarios that throttle. Thermals should not be an issue. The burst/race-to-idle pattern favours short bursts on the fastest available unit.
- **Energy.** Per-quip energy is likely dominated by the cost of waking up and (re)loading the model rather than by decode itself. That favours keeping the model mmap'd and resident if the process survives.

### Gaps
- Not found:
  - Benchmarks on the 15R or SM8845 itself
  - Measured power draw (watts or joules per token) for 0.5–1B models on 8 Elite-class phones
  - Cold-start and model load times for llama.cpp or LiteRT-LM on Android
  - Adreno OpenCL backend numbers for small models

## Background execution on Android 16/17 and OxygenOS/ColorOS

### Takeaway
Self-hosted runtimes (llama.cpp, LiteRT-LM CPU/GPU, ExecuTorch) are just native code in the app's process, with no API-level foreground restriction. Gemini Nano/AICore *does* block background use.

The practical risk is OnePlus's aggressive background killing. dontkillmyapp says there is "no known developer-side solution", and fixes are user settings that firmware updates can reset. Design for loading on demand plus a short-lived foreground service, or run from a component the user keeps alive (e.g. an accessibility service).

### Cited Findings
- AICore/Gemini Nano returns `BACKGROUND_USE_BLOCKED` when not the top foreground app, including from a foreground service — [ML Kit GenAI overview](https://developers.google.com/ml-kit/genai)
- OnePlus background restrictions, from [dontkillmyapp.com/oneplus](https://dontkillmyapp.com/oneplus):
  - Firmware updates may reset user settings, and OnePlus has been reverting battery optimization exemptions on random apps.
  - User workarounds: lock the app in Recents; set battery optimization to "Don't optimize"; disable App Auto-Launch blocking; turn off Deep optimization / Sleep standby optimization.
  - "No known developer-side solution."
- Android has a cached apps freezer that freezes cached (background) processes — [AOSP docs](https://source.android.com/docs/core/perf/cached-apps-freezer) (from the search result; not fetched)
- llama.cpp Hexagon "burst" power mode may thermally throttle under sustained load. The power mode must be set before backend init — [llama.cpp snapdragon README](https://raw.githubusercontent.com/ggml-org/llama.cpp/HEAD/docs/backend/snapdragon/README.md)

### Inferences
- **Recommended pattern.**
  - Schedule quips with WorkManager/AlarmManager, or trigger them from the existing LiveIsland Live Update/foreground service.
  - Run a short generation (about 1–2 s) and post the result to the island or notification.
  - Keep the model memory-mapped (GGUF mmap in llama.cpp) so pages are reclaimable rather than anonymous. That reduces the risk from the low-memory killer.
  - If the process dies, the reload cost from UFS 4.1 for a 400–700 MB file is likely sub-second to a few seconds. This is unverified and should be measured.
- An accessibility service keeps the process at elevated priority. On OnePlus it is generally less likely to be killed, but it attracts Play policy scrutiny. This matters less if distributing via Obtainium/GitHub, as the user does for LiveIsland.
- GPU (OpenCL) or NPU (QNN) access from a background process is not documented as blocked for self-hosted runtimes. It is still untested, and the CPU path avoids the question entirely.

### Gaps
- No primary source found on:
  - NPU/GPU access restrictions for background processes on OxygenOS 16/17
  - ColorOS 17-specific freezing behaviour
  - Android 17 changes to foreground-service types relevant to compute work
- Needs on-device testing.

## Recommendation for a FOSS-minded solo developer

### Takeaway
**Weekend path:**
- Runtime: llama.cpp, CPU only, via its official Kotlin `AiChat`/`InferenceEngine` example.
- Model: a small instruct GGUF (Qwen3-0.6B or Gemma 3 270M/1B at Q4).
- Mechanics: memory-mapped, loaded on demand, triggered from the app's existing foreground/Live Update service. It is MIT-licensed, has no Google Play dependency, and needs no per-SoC binaries.

**Later efficiency path:**
- LiteRT-LM (stable Kotlin API, `.litertlm`, GPU/NPU), or the llama.cpp Hexagon/OpenCL backends once SM8845 support is confirmed.
- Use Gemini Nano only for foreground in-app chat, because of its background block.

### Cited Findings
- llama.cpp's official Android example exposes a Kotlin API with Flow streaming and auto-detected CPU kernels (SME2/KleidiAI) — [llama.cpp android.md](https://raw.githubusercontent.com/ggml-org/llama.cpp/HEAD/docs/android.md)
- LiteRT-LM has a Stable Kotlin API and lists Qwen3-0.6B, Qwen2.5-0.5B, Gemma 3 1B, FunctionGemma 270M and Gemma 4 E2B (multimodal) as supported — [LiteRT-LM overview](https://developers.google.com/edge/litert-lm/overview)
- On the CPU path, Gemma3-1B int4 reaches about 47–55 tok/s decode with about 1.0–1.1 GB RSS on an 8 Gen 3 phone — [HF Gemma3-1B-IT](https://huggingface.co/litert-community/Gemma3-1B-IT)
- The NPU gives limited decode gains and can increase energy use in llama.cpp — [arXiv 2605.27435](https://arxiv.org/pdf/2605.27435.pdf)
- LiteRT NPU deployment needs per-SoC AOT compilation and Play AI Pack delivery, or JIT with a downloaded runtime. That adds complexity for sideloaded/Obtainium distribution — [Google Developers Blog](https://developers.googleblog.com/en/unlocking-peak-performance-on-qualcomm-npu-with-litert/)
- Gemini Nano 4 is supported on the 15R but is foreground-only — [ML Kit GenAI](https://developers.google.com/ml-kit/genai)

### Inferences
- **Optional VLM.** For a vision-capable mascot ("react to the screen"), FastVLM-0.5B on LiteRT NPU shows that sub-second VLM is achievable on Qualcomm NPUs — [Google Developers Blog](https://developers.googleblog.com/en/unlocking-peak-performance-on-qualcomm-npu-with-litert/). Gemma 4 E2B is the multimodal option on LiteRT-LM at about 2.6 GB. That is heavier than the sub-1B target.
- **Measure on the device.** Run llama.cpp's `llama-bench` in Termux with the target GGUF, comparing CPU threads 2/4/6 and OpenCL. Do this before committing to an accelerator.

### Gaps
- Not covered:
  - Head-to-head energy per quip for CPU vs GPU vs NPU on SM8845
  - Real-world reports from OnePlus 15R owners running llama.cpp, LiteRT-LM or ExecuTorch
