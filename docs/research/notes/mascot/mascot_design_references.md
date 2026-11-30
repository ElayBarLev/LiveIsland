# Visual design references and principles for a tiny procedural phone mascot (punch-hole overlay, fluffy creature with big eyes)

Scope note: about 21 tool calls. Primary sources were Anki/Vector docs, a PMC baby-schema study, Rive/Duolingo blogs, GitHub repos (rive-android, lottie-android), iquilezles.org, GDC Vault, TechCrunch, Nothing Community and The New Stack. Several reference products named in the brief were NOT researched in this pass; they are listed under Gaps rather than described from memory. All "Inferences" are design recommendations drawn from the cited findings, not sourced facts.

## 1. Character design principles for tiny, readable, cute creatures (~40–120 px)

### Takeaway
The baby-schema findings are the most reliable basis for cuteness. They support a large head-body that reads as one round mass, big eyes (relative to face width), a high forehead, a wide face, and a small or absent nose and mouth. Cuteness measurably increases when these ratios are pushed toward "high schema", but only within a bounded range. At 40–120 px the eyes carry nearly all the expression, which is how Anki's Vector works (it has only a pair of screen eyes).

### Cited Findings
- Lorenz's Kindchenschema (baby schema) features: "large head, high and protruding forehead, large eyes, chubby cheeks, small nose and mouth, short and thick extremities, and a plump body shape." — [Glocker et al. 2009, PMC3260535](https://pmc.ncbi.nlm.nih.gov/articles/PMC3260535)
- Glocker et al. parametrized faces with ratios: face width; forehead height (forehead length / face length); eye size (eye width / face width); nose size (nose length / head length, nose width / face width); mouth size (mouth width / face width). High schema = wider face, higher forehead, larger eyes, smaller nose, smaller mouth. — [PMC3260535](https://pmc.ncbi.nlm.nih.gov/articles/PMC3260535)
- Manipulations were capped at ±2 SD "to preserve normal facial proportions." High-schema faces were rated cuter than both unmanipulated and low-schema faces (p < 0.001), and they increased caretaking motivation. — [PMC3260535](https://pmc.ncbi.nlm.nih.gov/articles/PMC3260535)
- The same study did not manipulate cheek chubbiness, forehead curvature or body features. Their effect is therefore untested in that paper. — [PMC3260535](https://pmc.ncbi.nlm.nih.gov/articles/PMC3260535)
- Further reading on cuteness neuroscience: a Kringelbach et al. 2016 review, "On cuteness" (PMC4956347), is at [PMC4956347](https://pmc.ncbi.nlm.nih.gov/articles/PMC4956347). It was not fetched in this pass; it also covers non-visual cuteness cues such as sounds and smells.
- Anki made personality the top design priority: "The top priority, above all else, is highlighting the personality of the character." — [Vector character design guide (community-archived Anki docs)](https://randym32.github.io/Anki.Vector.Documentation/guides/Vector%20character%20design%20guide.html)
- Anki designed Vector to feel alive "the way a pet does", but not to look like one: "no fur or whiskers". The "pet" quality came from behavior. — [Vector character design guide](https://randym32.github.io/Anki.Vector.Documentation/guides/Vector%20character%20design%20guide.html)
- Clippy lesson on readability and gaze: in focus tests, "Most of the women thought the characters were too male and that they were leering at them." The feedback was ignored. — [The New Stack](https://thenewstack.io/humanity-vs-clippy-lessons-from-microsofts-failed-virtual-assistant/)

### Inferences
- **Proportions for the fluffy blob.** Treat the whole creature as one head-body ("all head"), roughly 1.0 wide × 0.85–1.0 tall. Each eye can be about 0.18–0.28 of body width, with the pair spanning about 45–65% of the width. Set the eye line below center (about 50–60% down from the top) to create the "high forehead" cue. Stubby feet or no limbs fit "short, thick extremities". Omit the nose. Any mouth should be tiny, or shown only for emotes. These numbers are design guesses that extrapolate the cited ratios; they were not measured.
- **Bound the parameter space**, as the study's ±2 SD cap suggests. Push the cute ratios up, but clamp them so the creature never becomes uncanny. For example, eyes too far apart look "alien", and eyes too large swallow the body.
- **Silhouette at 40 px.** Fur reads as a noisy, spiky outline, so keep the fur displacement amplitude small (about 4–10% of the radius). That keeps the round mass readable and prevents a "spiky" look, which signals hostility. Eyes must contrast strongly with the body. With a black body, use white or light eyes with a dark pupil, or the reverse.
- **Avoid "leering".** Narrowed, half-lidded eyes that track the user persistently were part of Clippy's problem. Keep gaze-tracking gentle and occasional, with rounded lids.
- **Palette for OLED and the punch-hole.** A black fluffy body next to a black punch-hole on a black status bar can merge into the camera cutout. That could be a charming "lives in the camera hole" effect, but the creature would vanish on dark wallpapers. Options: (a) a subtle rim light or lighter fur tips (dark grey #1a1a1a–#2a2a2a body with #555–#777 fur-tip highlights), (b) a faint outer glow, or (c) bright eyes as the main readable element. On light wallpapers a dark body reads well. Pure-black (#000) pixels are "off" on OLED, so a black creature costs almost no power; this is general OLED behavior, not sourced here.

### Gaps
- No primary source was found on minimum pixel sizes for facial-expression legibility at 40–120 px. Kawaii proportion "rules" (e.g. specific chibi head:body ratios) were not sourced.
- The ColorOS 17 one-handed-mode tutorial creature (fluffy black, two big eyes) was not found or verified in this pass. No image reference is available.

## 2. Reference creatures and products: what makes each feel alive

### Takeaway
The most transferable reference is Anki's Cozmo/Vector. Its expressive, procedurally driven eyes on a tiny screen, animated by former Pixar and DreamWorks staff, follow principles like saccades, owl-like touch reactions and "optimize for strengths". Dynamic Island pets (Pixel Pals) and Glyph pets (NonoGotchi) show that tiny-pixel pets succeed through progression, care loops, reactions to phone and world state, and haptics.

### Cited Findings
- **Anki Vector, touch reaction.** Animators rejected dog and cat references because they "didn't feel like Vector". They modeled the petting reaction on a video of a wild owl being gently stroked. — [Vector character design guide](https://randym32.github.io/Anki.Vector.Documentation/guides/Vector%20character%20design%20guide.html)
- **Anki Vector, eyes.** The eye design drew on Jason Osipa's eye/face-rigging book and on Keith Lango's writing on saccades ("using well timed shifting of the eyes"). Eye shifts convey thought during quiet moments. — [Vector character design guide](https://randym32.github.io/Anki.Vector.Documentation/guides/Vector%20character%20design%20guide.html)
- **Anki Vector, eye pacing.** Pacing carries meaning: "quick, successive darts" read as a flurry of thought or intense emotion, while slower shifts read as methodical pondering. — [Vector character design guide](https://randym32.github.io/Anki.Vector.Documentation/guides/Vector%20character%20design%20guide.html)
- **Anki Vector, strategy.** "Our goal is to optimize for his strengths, and avoid his constraints." — [Vector character design guide](https://randym32.github.io/Anki.Vector.Documentation/guides/Vector%20character%20design%20guide.html)
- Cozmo was created with input from Pixar and DreamWorks animators, including Toy Story animator Carlos Baena. — [designboom](https://designboom.com/?p=349066); [Fortune 2016](https://fortune.com/2016/06/27/anki-pixar-dreamworks-robot-games/); [TechCrunch 2016](https://techcrunch.com/2016/06/27/cozmo/). Only the titles were seen; these articles were not fetched.
- Additional Anki reading (not fetched): [Medium/Kickstarter: cartoonists animating Vector](https://medium.com/kickstarter/animating-the-future-meet-the-cartoonists-giving-life-to-ankis-adorable-robot-vector-1def073de502); [Design News: From Cozmo to Vector](https://www.designnews.com/testing-measurement/from-cozmo-to-vector-how-anki-designs-robots-with-emotional-intelligence); [Core77: one design element that makes a robot lovable](https://www.core77.com/posts/54328/Whats-the-One-Design-Element-That-Can-Make-a-Robot-Lovable); [Cozmo design guide](https://randym32.github.io/Anki.Vector.Documentation/guides/Cozmo%20design%20guide.html); GDC 2017 session on using animation to bring a toy robot to life ([Game Developer](https://gamedeveloper.com/programming/at-gdc-2017-get-engineering-insights-from-folks-who-used-animation-to-bring-a-toy-robot-to-life)).
- **Pixel Pals (iOS)**, by Christian Selig, a spin-off from his Apollo Reddit client. Small pixel pets run around the Dynamic Island. Features: feeding and play, renaming, affection-driven "Morph" transformations, visiting friends' Home Screens and battling, Lock Screen Live Activities, StandBy widgets and minigame widgets. Free, with Premium at $1.99/month or $14.99/year. — [TechCrunch, Sept 2023](https://techcrunch.com/2023/09/22/pixepixel-pals-delivers-a-cute-and-clever-update-that-takes-advantage-of-new-ios-features); also [Digital Trends](https://digitaltrends.com/mobile/pixel-pals-app-iphone-14-pro-dynamic-island-pet-cute)
- The App Store has many Dynamic Island pet clones ("Pixel Pets", "Island Pet: Slime Pixel Pals", "SpritePals"), which shows strong demand for the format. — [App Store: Pixel Pets](https://apps.apple.com/us/app/pixel-pets-dynamic-island/id6444085825); [Island Pet: Slime](https://apps.apple.com/us/app/-/id6471473661); [SpritePals](https://apps.apple.com/us/app/id6754703807)
- **NonoGotchi (Nothing Phone 3 Glyph Matrix)**, a community beta by "Jkn". Life stages: Egg → Baby → Child → Teen → Adult. Needs: feeding, cleaning, play, petting, sleep. Shaking the phone or pressing the back button wakes it. Haptics make it "tap and purr". Live weather (rain, snow or sun) shows on the Glyph. It has a hidden easter egg. The author says it also runs on Android phones without a Glyph. The Phone (4a) Pro matrix is 13×13. Community rules required open-source code and VirusTotal scans. — [Nothing Community thread](https://nothing.community/d/53855-nonogotchi-beta-a-tamagotchi-for-your-glyph-display)
- Glyph Matrix background: [9to5Google](https://9to5google.com/2025/07/01/heres-what-you-can-do-with-nothing-phone-3-new-glyph-matrix/); [Android Authority, "Glyph Matrix gimmick?"](https://www.androidauthority.com/nothing-glyph-matrix-gimmick-3602057) (not fetched)
- **Duolingo (Duo and the World Characters)**. Duolingo first used Rive for reward animations (a shaking chest, jumping gems), then for characters' phonetic lip-sync (visemes). "Creative technologists" build the state-machine logic and write input specs for engineers. Assets are templatized across courses. — [Rive blog: Duolingo creative technologists](https://rive.app/blog/creative-technologists-duolingo-s-solution-to-the-designer-to-developer-handoff); [Duolingo blog: World character visemes](https://blog.duolingo.com/world-character-visemes); [Rive blog: Lily video call](https://rive.app/blog/duolingo-s-ai-powered-video-call-brings-lily-to-life)
- **Clippy, what not to do.** Clifford Nass: Clippy "repeated the same unhelpful information, over and over again" and was "utterly clueless and oblivious to the appropriate ways to treat people." Illustrator Kevan Atteberry blamed "the functionality; what the programmers had him do," not the art. Alan Cooper called it a "tragic misinterpretation" of the computers-as-social-actors research. — [The New Stack](https://thenewstack.io/humanity-vs-clippy-lessons-from-microsofts-failed-virtual-assistant/); see also [The Register: Clippy designer "so embarrassed"](https://www.theregister.com/2023/06/12/clippy_designer_embarrassed); [Medium/TwentyBN: 5 lessons from Clippy](https://medium.com/twentybn/5-lessons-from-clippys-failure-efc69297eac1)

### Inferences
- **What makes them feel alive** (a synthesis): (1) eyes that move with intent (Vector); (2) reactions to real-world input such as touch, shake, weather and phone state (Vector, NonoGotchi); (3) growth and progression (Pixel Pals Morphs, NonoGotchi stages); (4) haptics paired with animation (NonoGotchi "purr"); (5) reaction references drawn from unexpected animals (Vector's owl). Non-obvious motion reference keeps the character from feeling generic.
- A punch-hole mascot is the Android analog of Pixel Pals. The proven loop is "lives around the camera cutout, roams briefly, reacts, retreats".

### Gaps
The following were not researched in this pass. Each needs its own verification before being cited: Tamagotchi / Tamagotchi Uni; Pou; Android Neko (the Android 11 Easter egg and the classic oneko); Shimeji; Desktop Goose (Samuel Games); Finch app; Apple Memoji/Animoji; the Microsoft Copilot "Appearance"/Mico character (2025); Humane Ai Pin / Rabbit R1 character elements; Eilik and Emo desk robots (LivingAI / Energize Lab); BMO; Spore and No Man's Sky creature generators. I found no source on the ColorOS 17 one-handed-mode creature.

## 3. Procedural animation techniques for "aliveness"

### Takeaway
Anki's eyes are driven by a small set of interpolated face parameters: gaze x/y, openness and squint (per eye), lids and brows, eye spacing as squash/stretch, and tilt. Blinks run on their own timer. Saccade timing encodes thought. Indie talks (David Rosen GDC 2014; Rain World GDC 2016) show that very few keyframes plus procedural interpolation can produce fluid, responsive motion.

### Cited Findings
- **Vector face parameter categories:** brow; gaze direction (left/right, up/down); cheeks; eye openness (closed, squint, possibly per eye, sleepiness); head tilt; and squash/stretch, meaning "how close together or far apart the eyes are." The animation system moves its working copy of each parameter between frames over each frame's time period. — [Anki Vector docs: Eye animation](https://randym32.github.io/Anki.Vector.Documentation/tools/Eye%20animation.html)
- A probable authoring model, which the source itself labels unconfirmed: four slider axes (worry↔curiosity, mad↔happy, blink rate slow↔fast, gaze left↔right). Each slider end stores a set of eye parameters, and moving the slider interpolates between them. Blinking appears to be timer-driven with intermediate steps rather than simple interpolation. — [Anki Vector docs: Eye animation](https://randym32.github.io/Anki.Vector.Documentation/tools/Eye%20animation.html)
- Open-source projects that imitate this: [ggldnl/procedural-expression-library](https://awesome.ecosyste.ms/projects/github.com%2Fggldnl%2Fprocedural-expression-library) and [ggldnl/GUI](https://github.com/ggldnl/GUI) (not inspected).
- **David Rosen, "Animation Bootcamp: An Indie Approach to Procedural Animation"**, GDC 2014 (Wolfire Games). It covers "using very few key frames" plus simple procedural techniques for fluid, interactive animation, with examples from Overgrowth, Receiver and Black Shades. — [GDC Vault](https://gdcvault.com/play/1020049/Animation-Bootcamp-An-Indie-Approach); [Game Developer video post](https://gamedeveloper.com/design/video-an-indie-approach-to-procedural-animation)
- **Rain World** procedural creature animation talk by Joar Jakobsson and James Therrien, GDC 2016 Animation Bootcamp. The game is cited as "a standout example of procedural animation done well". — [Game Developer](https://gamedeveloper.com/art/video-animating-i-rain-world-i-and-its-many-squishy-stretchy-creatures); also [Unity blog: Exploring procedural design in Rain World: The Watcher](https://unity.com/blog/exploring-procedural-design-rain-world) (not fetched)
- Disney Research paper on realistic eye motion (saccade statistics): [realisticEyeMotion.pdf](https://media.disneyanimation.com/uploads/production/publication_asset/66/asset/realisticEyeMotion.pdf) (found, not fetched).

### Inferences: an implementable parameter set (modeled on the Vector categories)
- **Per eye:** `cx, cy` (offset from rest), `w, h` (scale), `cornerRadius` (0 = sharp rectangle, 1 = full circle/capsule), `upperLid` and `lowerLid` (0–1 coverage), `lidAngle` (tilted upper lid reads angry; inverted reads sad or worried), `pupilX, pupilY` (if pupils are used), `highlightSize`.
- **Global:** `gazeX, gazeY`; `eyeSpacing` (squash/stretch, per Anki); `tilt` (head/body rotation); `bodySquash` (scaleY vs scaleX, area-preserving: sx = 1/√sy); `breathPhase`; `furAgitation`.
- Draw each eye as a rounded rectangle or superellipse and clip lids with a rotated rectangle or ellipse. This is the standard Cozmo/Vector-style look and is cheap on Canvas/Compose.
- **Mood → parameters** (design proposal):
  - Happy: lower lids rise (eyes become "^ ^" crescents), slight bounce, quicker breathing.
  - Sleepy: upper lids at 0.5–0.8, slow blinks, slow breathing, body droops (squash).
  - Curious: eyes slightly larger, head tilt, frequent small saccades toward the content of interest.
  - Worried/sad: inner lid corners raised (inverted lid angle), smaller eyes, body shrinks.
  - Annoyed: flat upper lids, slower blinks, small "huff" squash.
  - Surprised: eyes jump to 1.2× with a short anticipation squash, then stretch.
- **Blinks.** Use randomized intervals (Poisson-like, mean about 3–5 s, sometimes double-blinks). Close in about 60–80 ms, then open in about 100–150 ms. Apply the blink as an override layer on top of the mood lids, following Anki's timer-plus-intermediate-steps approach. The timings are common animation practice and were not sourced here.
- **Saccades.** Gaze jumps quickly (about 30–60 ms) to a new target, then holds 0.3–2 s. Use rapid darting when the creature is "excited" or "thinking" and slow drifts when it is "pondering" (per the Vector pacing finding). Make it look at the touch point when the user touches the screen. Also have it glance at new notifications or content, but only briefly.
- **Secondary motion.** Use critically damped or under-damped springs for body position, scale and fur tips, so moves overshoot slightly and settle. Add anticipation before a hop (squash down 10–15%), stretch during the hop, and squash on landing.
- **Personality through timing.** One spring stiffness/damping pair and one blink-rate parameter can be seeded per creature: slow and heavy, or twitchy and quick. This gives each generated creature its own temperament without extra art.

### Gaps
- The exact field names and value ranges of Anki's `ProceduralFace` were not found. The community docs say to check the source code (vector-cloud / victor repos), which was not inspected.
- GDC talk contents beyond the session descriptions were not verified; they are members-only or video.

## 4. Procedural creature generation from a seed, keeping every outcome cute

### Takeaway
2D SDFs blended with a smooth-minimum (Inigo Quilez) are the standard way to build soft, organic, blobby characters from code. With a constrained seed → parameter mapping (bounded ratios, curated palettes), each outcome remains cute.

### Cited Findings
- A plain `min()` union leaves sharp creases. Smooth minimum (`smin`) blends two SDFs only where they are close and behaves like `min` elsewhere. Parameter `k` sets the blend-band size. The polynomial form, credited to Dave Smith and used in Media Molecule's *Dreams*, is Quilez's go-to. A cubic variant gives C2 continuity. Another variant returns a blend factor for mixing colors or materials. Core quadratic code: `float h = max(k-abs(a-b),0.0)/k; return min(a,b) - h*h*k*(1.0/4.0);` — [Inigo Quilez: smooth minimum](https://iquilezles.org/articles/smin/)
- SDF primitive catalogs (3D, with a 2D companion at /articles/distfunctions2d): [iquilezles.org distfunctions](https://iquilezles.org/articles/distfunctions); raymarching overview: [iquilezles.org raymarchingdf](https://iquilezles.org/articles/raymarchingdf)

### Inferences
- **Construction.** Smooth-union a body ellipse with two foot ellipses and optional ear or antenna capsules. Add fur by perturbing the SDF boundary with angular noise, `r(θ) += a·noise(θ·freq + t)`, or by drawing short strokes along the normal. Animate the noise phase slowly so the fur "breathes". In an AGSL `RuntimeShader` (Android 13+) the whole creature can be one fragment shader. On older devices, use Canvas paths.
- **Seed → bounded parameter space** (a proposal):
  - bodyAspect ∈ [0.85, 1.1]; eyeSize ∈ [0.18, 0.28] × width; eyeSpacing ∈ [0.45, 0.65]; eyeHeight ∈ [0.5, 0.6] from top.
  - furLength ∈ [0.04, 0.10] × radius; furFreq ∈ {12–24 tufts}.
  - Appendage set ∈ {none, round ears, pointy-soft ears, single antenna with ball, tiny horns}.
  - Feet ∈ {none, 2 nubs}.
  - Palette drawn from a curated list rather than random RGB: soot-black, charcoal, cream, pastel mint/peach/lilac, each with a precomputed eye contrast color.
  - Temperament: spring stiffness, blink-rate mean, curiosity bias.
- **Keep it cute.** Constrain only within the high-schema region (the ±2 SD idea from Glocker), forbid combinations that break the silhouette, and render a seed gallery to curate or reject ranges. Spore and No Man's Sky are references for seed-based variety, but they were not researched here.

### Gaps
- No primary source was found on Quilez's specific cute-character Shadertoys (e.g. "Selfie Girl", "Happy Jumping"). I also found no papers on constraining procedural creature spaces for cuteness, and no Spore or No Man's Sky technical write-ups.

## 5. Rive vs Lottie vs code-drawn

### Takeaway
For a procedurally generated, seed-varied creature, code-drawn rendering (Compose Canvas / AGSL shader) fits best and is fully FOSS. Rive's Android runtime is MIT-licensed and has interactive state machines, but it targets designer-authored assets, and its editor is a separate (non-FOSS, unverified here) product. Lottie (Apache-2.0) plays After Effects timelines and has no native state machine, which makes it a poor fit for reactive procedural behavior.

### Cited Findings
- `rive-app/rive-android` is MIT-licensed, minSdk 21, targetSdk 35. Rive markets "Open-source runtimes, no royalties or runtime fees." The repo README does not address the editor's license. — [GitHub rive-android](https://github.com/rive-app/rive-android); Maven: [app.rive:rive-android](https://central.sonatype.com/artifact/app.rive/rive-android/11.12.1)
- At Duolingo, Rive state machines and named inputs are the interface between animators and engineers. — [Rive blog](https://rive.app/blog/creative-technologists-duolingo-s-solution-to-the-designer-to-developer-handoff)
- `airbnb/lottie-android` is Apache-2.0 and has Lottie-Compose. It "parses Adobe After Effects animations exported as json with Bodymovin and renders them natively"; the README does not mention interactivity or state machines. — [GitHub lottie-android](https://github.com/airbnb/lottie-android)

### Inferences
- Code-drawn wins for this project: generation from a seed, continuous parameter blending (mood sliders à la Vector), zero asset pipeline, tiny APK, a fully FOSS stack, and easy reaction to live signals such as touch point and content.
- Rive would suit a hand-designed hero character with many authored emotes. Its state-machine inputs (numbers, booleans, triggers) can be driven from code, so a hybrid is possible.

### Gaps
- Rive's editor license and pricing as of late 2026, and the license of the underlying C++ `rive-runtime` and its renderer, were not verified. It is likely also MIT, but unconfirmed. dotLottie and Lottie's newer interactivity/state-machine features (from LottieFiles) were not checked.

## 6. Anti-annoyance UX

### Takeaway
Clippy failed on behavior, not art. It interrupted, repeated itself, didn't learn, and gave no way to dismiss it gracefully. The mascot should be ambient by default, react only to meaningful events, learn from dismissals, and get out of the way during fullscreen media, games and focus modes.

### Cited Findings
- Clippy's failures included repetition without adaptation, social cluelessness, and poor functionality (per its illustrator). A prank clone with "even less appropriate interruptions" was even worse. Nass found that letting frustrated users "vent" about Clippy made it more likable, but Microsoft didn't pursue this. — [The New Stack](https://thenewstack.io/humanity-vs-clippy-lessons-from-microsofts-failed-virtual-assistant/)
- Cooper: it was a misreading of social-actor research, which never required human faces. — [The New Stack](https://thenewstack.io/humanity-vs-clippy-lessons-from-microsofts-failed-virtual-assistant/)
- A related 2025–2026 discussion on Copilot repeating Clippy-style intrusiveness: [WindowsForum thread](https://windowsforum.com/threads/clippy-lessons-for-microsoft-copilot-when-assistants-become-intrusive.411922/) (not fetched; forum-quality source).

### Inferences: rules for the punch-hole friend
1. **Ambient by default.** Idle near the camera with small breathing and blinking. Never block touch targets. Make the overlay non-touchable except on its own hit area.
2. **Auto-hide.** Retreat "into" the punch-hole (shrink with a peek animation) during fullscreen video, games, camera, screen recording, calls, and Do Not Disturb or Focus modes. Also respect battery saver and reduce motion.
3. **Rate-limit reactions.** No more than one unprompted reaction per N minutes. Apply exponential back-off when the user swipes it away, and offer a "snooze 1 h / today" gesture. Use dismissals as the "learning" signal Clippy lacked.
4. **Never speak or instruct unprompted.** Express emotion only with eyes and body; no tips. Let the user initiate deeper interaction with a tap.
5. **Give it a venting outlet.** Users can poke, flick or "boop" it and it reacts playfully. This is Nass's finding made into a feature.
6. **Avoid leering.** No persistent tracking stare; vary gaze targets.
7. **Privacy.** "Reacts to on-screen content" implies accessibility-service or screen-capture access. Keep all inference on-device and visible to the user (the user values FOSS and privacy).

### Gaps
- Apple HIG guidance on characters and animation, and Android rules for overlays (SYSTEM_ALERT_WINDOW, detecting fullscreen and immersive mode, Play policy on accessibility-service use), were not researched in this pass.
