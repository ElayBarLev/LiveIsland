# Tiny LLMs and non-LLM alternatives for an on-device phone mascot (quips + screen/mood classification), as of Nov 2026

Research date: 2026-11-29. "Measured" = a number the vendor or a third party reports from a named device run. "Claimed" = a benchmark or marketing number with no device run behind it. Older (pre-2026) info is marked [2025].

## Q0. Target hardware: what is actually inside a OnePlus 15R?

### Takeaway
The OnePlus 15R uses the **Snapdragon 8 Gen 5 (SM8845)** with 12 GB RAM, not the 8 Elite Gen 5 (SM8850). Measurements on the Galaxy S26 (SM8850) and S25 Ultra (8 Elite) are therefore upper-bound proxies. Expect somewhat lower numbers on the 15R.

### Cited Findings
- OnePlus 15R specs: Qualcomm SM8845 Snapdragon 8 Gen 5 (3 nm); 2x 3.8 GHz Oryon V3 + 6x 3.32 GHz Oryon V3 cores; Adreno 829 GPU; **12 GB RAM only** (256/512 GB storage); announced Dec 17, 2025; Android 16 / OxygenOS 16. — [GSMArena](https://m.gsmarena.com/oneplus_15r_5g-14358.php)
- The Galaxy S26 used in the LiteRT benchmarks below is the **Qualcomm SM8850** (8 Elite Gen 5). — [litert-community/Qwen3.5-0.8B](https://huggingface.co/litert-community/Qwen3.5-0.8B)
- Liquid AI's speed tables label the S25 Ultra's chip "Snapdragon Gen4", meaning the 8 Elite generation. — [Liquid AI LFM2.5 blog](https://www.liquid.ai/en/blog/introducing-lfm2-5-the-next-generation-of-on-device-ai)
- Liquid AI says its LFM3 architecture search ran on real devices, including the **OnePlus 15** and Galaxy S26 Ultra. — [Liquid AI LFM3 blog](https://www.liquid.ai/blog/lfm3.md)

### Inferences
- With 12 GB shared RAM, and Android killing background apps under memory pressure, an always-resident mascot model should stay well under about 1 GB RSS. Sub-500M models, or a load-on-demand design, are preferable for a persistent overlay/island app.

### Gaps
- I found no published LLM tokens/sec measured on the OnePlus 15R or any SM8845 device specifically.

---

## Q1. Candidate sub-2B models in 2026: specs, licenses, measured speed, persona/IF quality, Hebrew

### Takeaway
New in 2026:
- **Gemma 4** (Apr 2026) moved to **Apache 2.0**. Its E2B is multimodal, but its 2.6 GB file is heavy for an always-on mascot.
- **Qwen3.5-0.8B/2B** (Feb–Mar 2026): Apache 2.0, native vision, 201 languages.
- **Liquid AI LFM2.5** (Jan 2026), **LFM2.5-230M** (Jun 2026) and **LFM3-1.7B** (Oct 27, 2026) are the speed and instruction-following leaders at this size, but use the non-OSI **LFM Open License** (free under $10M revenue).
- **Dicta-LM 3.0 1.7B** (Feb 2026) is the only dedicated Hebrew model at this size.

For a FOSS-minded developer, the cleanest picks are Qwen3.5-0.8B, Gemma 4 E2B, and Granite 4.0 350M/1B. LFM is the pragmatic speed pick.

### Cited Findings

**Gemma 4 (Google) — NEW 2026, Apache 2.0**
- Released April 2, 2026, in four sizes: E2B, E4B, 26B MoE and 31B Dense. Licensed Apache 2.0, "commercially permissive". Natively trained on 140+ languages. E2B/E4B are multimodal and run offline on phones. Built with the Pixel team, Qualcomm and MediaTek. Available through the AICore Developer Preview (forward-compatible with Gemini Nano 4) and the ML Kit GenAI Prompt API. — [Google blog](https://blog.google/innovation-and-ai/technology/developers-tools/gemma-4/); [Google Open Source Blog: "Gemma 4: Expanding the Gemmaverse with Apache 2.0"](https://opensource.googleblog.com/2026/03/gemma-4-expanding-the-gemmaverse-with-apache-20.html)
- E2B: 2.3B effective / 5.1B total parameters with embeddings (Per-Layer Embeddings); 128K context. Inputs: text, image, audio (≤30 s) and video as frames. Vision encoder about 150M, audio encoder about 300M. "Out-of-the-box support for 35+ languages, pre-trained on 140+". Hebrew is not named. There is **no Gemma 4 270M or 1B**. — [HF model card gemma-4-E2B-it](https://huggingface.co/google/gemma-4-E2B-it); [gemma-4-E2B](https://huggingface.co/google/gemma-4-E2B)
- Claimed benchmarks, E2B-it vs E4B-it: MMLU-Pro 60.0 / 69.4; MMMLU 67.4 / 76.6; MMMU-Pro 44.2 / 52.6; GPQA-D 43.4 / 58.6. — [HF model card](https://huggingface.co/google/gemma-4-E2B-it)
- **Measured with LiteRT-LM** (1024 prefill / 256 decode, 2048 context). The model file is **2,583 MB**, with mixed 2/4/8-bit weights.
  - Galaxy S26 Ultra CPU: 557 prefill / **46.9 decode tok/s**, TTFT 1.8 s, 1,733 MB.
  - S26 Ultra GPU: 3,808 prefill / **52.1 decode**, TTFT 0.3 s, 676 MB.
  - Qualcomm Dragonwing IQ8 NPU: 3,747 / 31.7 tok/s.
  - — [litert-community/gemma-4-E2B-it-litert-lm](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm)
- License conflict: a Sept 2026 comparison blog lists Gemma 4 under "Gemma Terms". The official Google blog and the HF card both say Apache 2.0, so the official sources win. — [aiidelist comparison](https://aiidelist.com/blog/on-device-vlm-comparison.md) vs [Google blog](https://blog.google/innovation-and-ai/technology/developers-tools/gemma-4/)

**Gemma 3 270M / Gemma 3n [2025, Gemma Terms]**
- Gemma 3 270M (Aug 14, 2025) has about 170M embedding + 100M transformer parameters and a 256k vocabulary. It is "designed from the ground up for task-specific fine-tuning" (classification, extraction). Google's internal test on a Pixel 9 Pro SoC: INT4 used **0.75% of the battery for 25 conversations** (claimed, internal). The blog does not state the license. — [Google Developers Blog](https://developers.googleblog.com/en/introducing-gemma-3-270m/)
- Gemma 3n E2B/E4B (2025) are phone-first with audio input, under the Gemma Terms license. — [aiidelist comparison](https://aiidelist.com/blog/on-device-vlm-comparison.md)

**Qwen3.5 small (Alibaba) — NEW 2026, Apache 2.0**
- Qwen3.5-0.8B (Feb–Mar 2026): Apache-2.0; about 0.8B LM (0.9B with vision). Hybrid architecture: 24 layers, repeating 3x Gated DeltaNet (linear attention) + 1x Gated Attention. 262K native context. Native vision encoder (image/video). Claims 201 languages and dialects; Hebrew not explicitly named. Non-thinking by default. In thinking mode it is "more prone to thinking loops". — [HF Qwen3.5-0.8B](https://huggingface.co/Qwen/Qwen3.5-0.8B)
- Claimed 0.8B scores: **IFEval 52.1** (non-thinking), MMLU-Pro 29.7, OCRBench 74.5 / 79.1. The other small size is Qwen3.5-2B. — [HF Qwen3.5-0.8B](https://huggingface.co/Qwen/Qwen3.5-0.8B)
- **Measured with LiteRT-LM**, Galaxy S26 (SM8850), int8 text file (965 MB):
  - CPU: 729 prefill / **44.5 decode tok/s**, TTFT 0.375 s, cold init 11.8 s, peak 2,043 MB.
  - GPU (OpenCL): 31 decode tok/s, peak 4.7 GB (fp32 activations), and **89.5 s cold engine init**.
  - The card notes the CPU clocks were capped.
  - VL file: 1.30 GB.
  - Pixel 8a CPU: only 8–13.6 decode tok/s.
  - — [litert-community/Qwen3.5-0.8B](https://huggingface.co/litert-community/Qwen3.5-0.8B)

**Liquid AI LFM2.5 / LFM3 — NEW 2026, LFM Open License (not Apache)**
- LFM2.5-1.2B (Jan 5, 2026): pretraining extended to 28T tokens. Variants: Base, Instruct, JP, plus LFM2.5-VL-1.6B and LFM2.5-Audio-1.5B. Claimed scores: **IFEval 86.23**, IFBench 47.33, Multi-IF 60.98, MMLU-Pro 44.35. — [Liquid AI blog](https://www.liquid.ai/en/blog/introducing-lfm2-5-the-next-generation-of-on-device-ai)
- **Measured (vendor)**, LFM2.5-1.2B-Instruct, 1K prefill / 100 decode:
  - Galaxy S25 Ultra CPU, llama.cpp Q4_0: 335 prefill / **70 decode tok/s**, **719 MB**.
  - ROG Phone 9 Pro NPU (NexaML): 4,391 / 82 tok/s, 0.9 GB.
  - — [Liquid AI blog](https://www.liquid.ai/en/blog/introducing-lfm2-5-the-next-generation-of-on-device-ai)
- LFM2.5-230M (June 25, 2026): IFEval 71.71, IFBench 38.40, BFCLv3 43.26. Liquid says it beats Gemma 3 1B-IT on most listed benchmarks. Its own stated limits: "not recommended for ... creative writing". **Measured (vendor)**, 4-bit, 2K input, S25 Ultra: 1,158 prefill / **213 decode tok/s, 375 MB**. Also compared against LFM2.5-350M (scores higher than 230M on most benchmarks), Granite 4.0-350M and Qwen3.5-0.8B. — [Liquid AI LFM2.5-230M blog](https://liquid.ai/blog/lfm2-5-230m)
- LFM3 (Oct 27, 2026): LFM3-1.7B text, LFM3-VL-2B, LFM3-Audio-2B, LFM3-Omni-2B.
  - Architecture: tri-hybrid (13 short-conv, 5 sliding-window attention, 6 global attention layers); 256K context.
  - Claimed **IFEval 96.66**, vs Gemma 4 E4B 90.02 and Qwen3.5-4B 92.52.
  - Claimed size: about 1 GB at 4-bit; 1.6 GB KV cache for a full 128K context.
  - Claimed llama.cpp Q4_0 decode is 1.8–2.8x faster than the next model, but the devices are not named in that table.
  - Text-model language coverage is not stated; Hebrew is not mentioned.
  - — [Liquid AI LFM3 blog](https://www.liquid.ai/blog/lfm3.md)
- LFM License terms: based on Apache 2.0, but **free commercial use only under $10M annual revenue**. Research and nonprofit use is unrestricted. Fine-tunes need not be open-sourced. Not stated as OSI-approved. — [LFM License](https://www.liquid.ai/lfm-license)

**IBM Granite 4.0 Nano [2025, Apache 2.0]**
- Released Oct 28, 2025 in four instruct models: H-1B (~1.5B, hybrid SSM), H-350M (hybrid), 1B and 350M (plain transformer, for runtimes like llama.cpp that may lack hybrid support). Apache 2.0, 15T+ training tokens. IBM says they beat similarly sized models on IFEval and BFCLv3, but the numbers are only in charts. — [HF blog](https://huggingface.co/blog/ibm-granite/granite-4-nano)

**Dicta-LM 3.0 (Hebrew) — NEW 2026**
- Comes in 24B, 12B and **1.7B**. The 1.7B is adapted from the Qwen3-1.7B base. 65k context; chat variants support tool calling. Ships with a Hebrew benchmark suite (translation, summarization, Winograd, Israeli trivia, nikud). The paper was submitted Feb 2, 2026. The weight license is not stated on the abstract page. — [arXiv 2602.02104](https://arxiv.org/abs/2602.02104)

**Other candidates (mostly poor fit)**
- SmolLM3 [2025]: 3B, so too large for this tier. Six European languages only (no Hebrew). 128k context, /think and /no_think modes. — [HF blog](https://huggingface.co/blog/smollm3)
- MobileLLM-R1-950M (Meta) [2025]: **FAIR Noncommercial Research License**. The card says it is "not general-purpose chat models"; it is a math/code/science reasoner (MATH500 74.0). Not suitable. — [HF card](https://huggingface.co/facebook/MobileLLM-R1-950M)
- BitNet b1.58 2B4T (Microsoft) [2025]: MIT license. 0.4 GB non-embedding memory, 29 ms per decode step on CPU, 0.028 J estimated energy. Speed and energy gains **require bitnet.cpp**; Transformers gives no speed benefit. 4,096 context, English only ("non-English support is limited"). — [HF card](https://huggingface.co/microsoft/bitnet-b1.58-2B-4T)

### Inferences
**Ranking for the mascot quip job** (short output, persona, low latency, low RAM, FOSS preference, Hebrew a plus):

1. **LFM2.5-350M / 230M, fine-tuned**: fastest measured (213 tok/s, 375 MB). A 20-token quip would take about 0.1 s. License is fine for a hobby or small startup but is not FOSS.
2. **Qwen3.5-0.8B**: Apache 2.0, 201 languages (best Hebrew odds among Apache models), and built-in vision. Its out-of-box IFEval of 52 is weak, so it needs a LoRA. About 44 tok/s CPU on the S26, around 1 GB int8, and lower RSS at Q4 in llama.cpp.
3. **Granite 4.0 350M/1B**: Apache 2.0, a clean fine-tuning base. No published phone numbers were found.
4. **Gemma 3 270M**: designed for fine-tuning and with good battery data, but Gemma Terms (not OSI).
5. **Gemma 4 E2B**: the best quality and the only Apache model with audio and vision. Its 2.6 GB file and ~0.7–1.7 GB RSS suit an on-demand "look at screen" feature, not an always-on quipper.
6. **LFM3-1.7B**: if instruction-following without fine-tuning matters most (IFEval 96.66 claimed). About 1 GB.
7. **Dicta-LM 3.0 1.7B**: if Hebrew quips are a priority. The license still needs checking.

Avoid MobileLLM-R1 (non-commercial, math-focused), BitNet (English-only, needs a custom runtime) and SmolLM3 (3B, no Hebrew).

- Decode speed is not the bottleneck for ≤N-character quips; every candidate exceeds 40 tok/s. RAM residency, cold-start time (Qwen3.5 GPU init took 89.5 s) and battery matter more. **Prefer CPU llama.cpp/LiteRT CPU for tiny models.**

### Gaps
- No verified Phi-4-mini, Llama 3.2 1B, TinyLlama or Apple Foundation Model numbers were collected this round. They are older (2024–25), and Phi-4-mini at 3.8B is out of the target tier.
- No independent (non-vendor) Android measurements of LFM2.5 or LFM3 were found. Liquid AI's numbers are vendor-measured.
- Hebrew quality of Gemma 4, Qwen3.5 and LFM is unverified. No benchmark naming Hebrew for these was found.
- License for Dicta-LM 3.0 weights was not confirmed.
- No Qwen3.5-0.8B or Gemma 4 IFEval for persona or creative quality. No small-model benchmark targets "in-character humor" specifically.

---

## Q2. Is an LLM even needed? Classifier + template/retrieval alternatives

### Takeaway
For "classify what the user is doing or the mood, then say something in character", a **tiny embedding model plus a hand-written quip bank** (retrieval and/or Tracery-style templates) is cheaper, deterministic, safer and more on-voice than a sub-1B LLM. Add a tiny LLM only as an optional "rewrite/vary" layer.

### Cited Findings
- EmbeddingGemma (Sept 4, 2025): 308M parameters (about 100M model + 200M embedding). 100+ languages. **<200 MB RAM** with quantization-aware training. **<15 ms for 256 tokens on EdgeTPU** (claimed). Matryoshka output at 768/512/256/128 dimensions; 2K context. Google calls it the top open multilingual embedding model under 500M on MTEB. License not stated on the blog (Gemma family). — [Google Developers Blog](https://developers.googleblog.com/en/introducing-embeddinggemma/)
- Gemma 3 270M is positioned for "high-volume, well-defined tasks such as classification and data extraction" after fine-tuning. — [Google Developers Blog](https://developers.googleblog.com/en/introducing-gemma-3-270m/)
- LFM2.5-230M is positioned for "data extraction" and lightweight on-device agentic tasks, and explicitly not for creative writing. — [Liquid AI](https://liquid.ai/blog/lfm2-5-230m)

### Inferences
**Recommended hybrid architecture** (inference, not benchmarked):
- (a) Cheap signals (foreground app package, time, notification category) handled by rules.
- (b) On-screen text embedded with EmbeddingGemma (or a MiniLM-class encoder) at 128–256 dimensions, then nearest-neighbour lookup against labelled mood/activity prototypes, or a small logistic-regression head.
- (c) Pick a quip from a hand-written bank keyed by mood/activity, optionally slotting variables into Tracery templates.
- (d) Optionally, a fine-tuned 230M–350M LLM rewrites the chosen quip for variety. Grammar-constrained, ≤N characters.

This keeps a resident footprint around 200 MB and gives millisecond latency.

**Trade-offs:**
- Templates and retrieval give zero hallucination, a guaranteed voice, Hebrew if you write it, and no runtime dependency. They repeat over time.
- A tiny LLM gives novelty but can drift off-persona, produce unsafe or awkward text, and costs 375 MB to 2 GB of RAM.
- Markov chains are cheap but incoherent. Not recommended beyond flavour text.

### Gaps
- No source found that benchmarks ModernBERT or MiniLM on-phone latency in 2026, or compares the template+retrieval approach against small LLMs for persona quality.
- EmbeddingGemma's license wasn't verified on its model card (likely Gemma Terms).

---

## Q3. Making tiny models good at a persona (LoRA, distillation, grammar-constrained decoding, prompt caching)

### Takeaway
Vendors explicitly design 230M–1B models as **fine-tuning bases** rather than zero-shot persona engines. Distilling a few thousand quips from a big model into a LoRA on Gemma 3 270M, LFM2.5-350M, Qwen3.5-0.8B or Granite 350M is the standard route. Length limits and format come from constrained decoding plus a hard truncation fallback.

### Cited Findings
- Gemma 3 270M is "designed from the ground up for task-specific fine-tuning", with instruction-following built in. — [Google Developers Blog](https://developers.googleblog.com/en/introducing-gemma-3-270m/)
- LFM2.5-230M is intended for "fine-tuning and deployment in agentic workflows"; Liquid says fine-tunes need not be open-sourced under its license. — [Liquid AI](https://liquid.ai/blog/lfm2-5-230m); [LFM License](https://www.liquid.ai/lfm-license)
- Out-of-box instruction following varies widely at this size:
  - LFM2.5-230M: IFEval 71.7
  - LFM2.5-1.2B: 86.2
  - LFM3-1.7B: 96.7
  - Qwen3.5-0.8B: 52.1
  - — [Liquid 230M](https://liquid.ai/blog/lfm2-5-230m); [Liquid LFM2.5](https://www.liquid.ai/en/blog/introducing-lfm2-5-the-next-generation-of-on-device-ai); [Liquid LFM3](https://www.liquid.ai/blog/lfm3.md); [Qwen3.5-0.8B](https://huggingface.co/Qwen/Qwen3.5-0.8B)
- Qwen3.5-0.8B's thinking mode is loop-prone. Keep it in default non-thinking mode for quips. — [HF Qwen3.5-0.8B](https://huggingface.co/Qwen/Qwen3.5-0.8B)
- A fixed system prompt costs prefill each time. Measured prefill on flagship phones ranges from about 335 tok/s (LFM2.5-1.2B CPU) to 3,808 tok/s (Gemma 4 E2B GPU). A 300-token persona prompt therefore costs roughly 0.1–1 s without caching. — [Liquid LFM2.5](https://www.liquid.ai/en/blog/introducing-lfm2-5-the-next-generation-of-on-device-ai); [LiteRT Gemma 4](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm)

### Inferences
- Fine-tuning the persona into the weights removes most of the system prompt, so prefill and caching matter less. This is a further argument for LoRA over prompting on sub-1B models.
- Use a short "mood=X; context=Y" input format learned during fine-tuning.
- llama.cpp GBNF grammars or JSON-schema constraints can enforce output shape (for example, one line, allowed characters). A hard character limit is easiest to enforce with max_tokens plus post-truncation at a sentence boundary. This is background knowledge, not sourced this round.

### Gaps
- No primary 2026 source collected on GBNF character-length enforcement, KV/prompt-cache persistence in llama.cpp or LiteRT-LM on Android, or LoRA recipes or dataset sizes for persona distillation at 270M–1B. The report writer should treat these as general practice, not cited findings.

---

## Q4. Tiny vision-language models for an optional "what's on screen" snapshot

### Takeaway
Qwen3.5-0.8B (Apache 2.0, native vision, 1.3 GB int8 VL file, about 44 tok/s CPU decode on the S26) and Gemma 4 E2B (Apache 2.0, image+audio, 2.6 GB) are the most practical 2026 options. SmolVLM2 256M/500M (Apache 2.0) is the smallest. LFM2.5-VL and LFM3-VL are strong but LFM-licensed. FastVLM uses Apple's restrictive AMLR license.

For screen understanding, OCR or accessibility-tree text fed into the text classifier is usually cheaper than a VLM. Running the vision encoder on the NPU is where hardware acceleration pays off most.

### Cited Findings
- On-device VLM landscape (article dated Sept 24, 2026):
  - FastVLM (Apple): 0.5B / 1.5B / 7B, **Apple AMLR license**.
  - SmolVLM2 (HF): 256M / 500M / 2.2B, Apache 2.0.
  - LFM2.5-VL (Liquid): 450M / 3B, LFM license, aimed at "screens, documents".
  - Qwen3-VL: 2B / 4B / 8B, Apache 2.0.
  - Moondream: 2B, plus Moondream 3 (9B MoE, 2B active), Apache 2.0 / BSL.
  - Gemma 3n: Gemma Terms.
  - The article has no phone latency measurements.
  - — [aiidelist](https://aiidelist.com/blog/on-device-vlm-comparison.md)
- LFM2.5-VL-1.6B claimed: MMStar 50.67, MMMU 40.56. — [Liquid AI](https://www.liquid.ai/en/blog/introducing-lfm2-5-the-next-generation-of-on-device-ai)
- LFM3-VL-2B (Oct 2026): ~1.9B, adds video and thinking. Its 164M vision encoder uses about 3x less compute than SigLIP2. — [Liquid AI LFM3](https://www.liquid.ai/blog/lfm3.md)
- Qwen3.5-0.8B-VL int8 LiteRT file is 1.30 GB (fp16 vision encoder). On the S26 CPU, VL text turns ran at 737 prefill / 43.9 decode tok/s with 1,666 MB peak. iPhone 17 Pro GPU image+question TTFT was about 1.4–1.5 s. — [litert-community/Qwen3.5-0.8B](https://huggingface.co/litert-community/Qwen3.5-0.8B)
- Gemma 4 E2B vision encoder is about 150M parameters; LiteRT measurements are in Q1. — [HF card](https://huggingface.co/google/gemma-4-E2B-it)
- **Measured on Snapdragon 8 Elite (SM8750)** with FastVLM-0.5B: the NPU sped up vision encoders **20–45x** over CPU, but only 1.64x for LLM prefill and 1.18x for decode. NPU offload ran 10.47 °C cooler with 2.52x lower energy. — [arXiv 2606.27906, "Phase Matters" (Jun 2026)](https://arxiv.org/abs/2606.27906)
- **Measured on Snapdragon 8 Gen 3**, llama.cpp NPU (Hexagon) offload: CPU wins prefill; NPU gives only 1.05–1.20x end-to-end decode. Full NPU offload *increased* battery drain by 22–51% for Llama-3.2-3B in that setup. — [arXiv 2605.27435](https://arxiv.org/html/2605.27435)

### Inferences
- Snapshotting the screen into a VLM costs about 1.3–2.6 GB of model plus seconds of latency. Use it only on explicit user request or rare triggers.
- For routine mood detection, prefer Android accessibility text or ML Kit OCR into EmbeddingGemma.
- NPU acceleration is worthwhile mainly for the vision encoder. For text decode of tiny models, CPU is competitive and simpler.

### Gaps
- No measured phone numbers found for SmolVLM2-256M/500M, Moondream 3 or LFM2.5-VL-450M on Android in 2026.
- Moondream's exact license split (Apache vs BSL per version) was not verified on primary pages.
