# Make It Move Like It Means It: Procedural Motion, Shape and Personality

The creature already has good bones: a fixed-step simulation, springs for the face, DFTL hair, IK arms and a
battery-aware frame machine (see [rig.md](../rig.md)). What it lacks is **a shared language for timing**. Today each part
uses its own ad-hoc maths. The face uses critically damped springs with one speed per mood. The jiggle and hands use
under-damped springs. Blinks use a smoothstep. Gestures are hand-written sine waves. That works, but it can't be tuned
by an animator, and it makes every transition start and stop at once, which reads as mechanical. The single most
useful next step is to put **every moving channel on one second-order dynamics model with three numbers: frequency
*f*, damping ζ and response *r*** ([t3ssel8r](https://www.youtube.com/watch?v=KPoeNZZ6H4s)). Those three map directly
onto the words animators already use: speed, overshoot and anticipation. Give each channel group its own values, start
the groups at slightly different times so motion overlaps, and the 12 principles of animation become parameters instead
of code. The pill morph around the system island is a smaller problem than it looks. A circle is just a **stadium
(pill) with zero straight length**, so one spring-driven number morphs the hole, and arc-length roots keep the hair
attached. Personality is mostly **timing**, plus **variety without repetition** and **attention that never stares**:
seed the dynamics per creature, blend moods on a valence/arousal plane instead of switching them, and add a cheap idle
layer of noise and scheduled fidgets within a battery budget. For a professional animator the right split is
"**the animator owns poses, timing and ranges, while code owns physics, blending and behaviour**". The desktop tuner
should become their workbench: presets, f/ζ/r step-response graphs, a pose editor, and deterministic record-and-replay
for side-by-side comparison. Rive and Lottie are only an optional layer for rare hero emotes.

Labels used below: **[SRC]** cited source, **[INF]** our inference or design proposal, **[BK]** background knowledge
not re-checked for this report.

---

## 1. The maths of smooth motion

### 1.1 Springs: the workhorse

A spring pulls a value *x* toward a target with stiffness *k* and damping *c*: `x'' = k(target − x) − c·x'`. Written
with the natural frequency ω = √k and the damping ratio ζ = c / (2ω), the behaviour depends only on ζ
([Holden, *Spring-It-On*](https://theorangeduck.com/page/spring-roll-call);
[Juckett, *Damped springs*](https://www.ryanjuckett.com/damped-springs/)):

| ζ | Name | Looks like | Use it for |
|---|---|---|---|
| 0 | undamped | wobbles forever | nothing (never settles) |
| 0.2–0.4 | strongly under-damped | jelly, several visible bounces | happy hops, flails, the hair ball's jiggle |
| 0.5–0.7 | mildly under-damped | one clear overshoot, then settles | most "cartoony" moves: hands, ears, the body after a boop |
| 1 | critically damped | fastest approach with **no** overshoot | eyes, lids, the camera of a game; calm, precise moves |
| > 1 | over-damped | slow, heavy, sluggish | sleepy or sad drags |

Two practical formulas let you talk to animators in their units [BK; standard control theory]:

- **Overshoot** of a step (with *r* = 0): `OS = exp(−π ζ / √(1 − ζ²))`. ζ = 0.3 → 37%, ζ = 0.5 → 16%, ζ = 0.7 → 4.6%.
- **Settle time** (within 2%): about `4 / (ζ ω)`. For a critically damped spring the 90% point is ≈ `3.9 / ω`.

How you integrate matters. Our `CriticalSprings` uses the **exact closed-form solution**, which is stable for any time
step. Allen Chou shows how to keep explicit control of frequency and damping when integrating numerically
([Chou, *Precise control over numeric springing*](https://allenchou.net/2015/04/game-math-precise-control-over-numeric-springing)).
Our `BodyJiggle` and `Arms` use semi-implicit Euler at a fixed 1/60 s step, which is fine at their stiffness (ω ≈ 16)
but would need sub-steps above roughly ω·dt ≈ 1 [INF].

### 1.2 Second-order dynamics with f, ζ, r ("Giving Personality to Procedural Animations")

t3ssel8r's 2022 video turns the spring into a **filter that follows a moving input** *x(t)* and adds a third
parameter ([video](https://www.youtube.com/watch?v=KPoeNZZ6H4s);
[Hackaday summary](https://hackaday.com/2022/06/30/a-math-based-personality-for-games);
[companion write-up](https://www.patreon.com/posts/procedural-video-82487305)):

```
y + k1·y' + k2·y'' = x + k3·x'
k1 = ζ / (π f)      k2 = 1 / (2π f)²      k3 = r ζ / (2π f)
```

- **f** (Hz): how fast it responds and the frequency it wobbles at.
- **ζ**: damping, as above.
- **r**: initial response. **r = 0** eases in slowly, **r = 1** reacts at once, **r > 1** overshoots *at the start*
  (snappy), and **r < 0** first moves the wrong way: **anticipation**, for free.

The write-up explains that *r* scales the zero of the transfer function, so the same three numbers also cover
first-order smoothing ([companion write-up](https://www.patreon.com/posts/procedural-video-82487305)). The video
integrates with semi-implicit Euler and clamps *k2* for stability when the step is large. A viewer pointed out that
implicit Euler is unconditionally stable, which the author accepted ([summary of the video and comments](https://hackaday.com/2022/06/30/a-math-based-personality-for-games)).
For us, the fixed 60 Hz step plus the stability clamp is enough [INF].

**Why this matters for LiveIsland.** One small class, `Dynamics2(f, ζ, r)`, could replace `CriticalSpring`,
`CriticalSprings`, the jiggle spring and the hand spring, with no allocation, a flat-array version for the 13 mood
channels, and a simple per-channel-group parameter table. Each mood transition could then carry its own feel ("surprise
= f 3, ζ 0.4, r −0.6": a quick dip, then a pop) instead of one ω. And the temperament in the genome becomes
multipliers on *f*, ζ and *r* [INF].

| Feel | f (Hz) | ζ | r | Example in our rig |
|---|---|---|---|---|
| Calm settle | 1.5–2.5 | 1.0 | 0–0.5 | content → curious face |
| Snappy, alert | 3–5 | 0.6–0.8 | 1.5–2.5 | eyes widening on a notification |
| Bouncy, happy | 2–3 | 0.3–0.45 | 1 | body after a boop, hand wave |
| Heavy, sleepy | 0.4–0.8 | 1.0–1.3 | 0 | lids closing, droop |
| Anticipation | 2–4 | 0.5 | −0.3 … −1 | squash before surprise, crouch before a hop |
| Jitter-free eyes | 6–8 | 1.0 | 0.5 | saccades (today ω 45 ≈ f 7) |

### 1.3 Easing curves: for authored, fixed-length moves

Springs are great when a target can change at any time. For moves with a known length (a blink, a capsule expanding,
a short gesture), **easing curves** are clearer to author. Robert Penner's easing equations are the shared vocabulary
(quad, cubic, back, elastic…) ([Penner](http://robertpenner.com/easing/)). Android and CSS use **cubic Bézier timing
curves** with two control points (`PathInterpolator(x1, y1, x2, y2)`)
([Android PathInterpolator](https://developer.android.com/reference/android/view/animation/PathInterpolator)). This
matters directly: a third-party ColorOS module reports that the Fluid Cloud capsule expands with
`PathInterpolator(0.3, 0, 0.1, 1)` over 300 ms (see [research/04](04-island-shape-detection.md#5-the-capsules-geometry-on-coloros-1617)),
so our pill morph can match the system's own curve.

Rule of thumb [INF]: **springs for reactive things** (anything a finger, a sensor or the brain can interrupt),
**curves for authored things** (blink shapes, emote clips, the morph's base timing), and a spring on top of a curve
when an authored move must still react.

### 1.4 Noise: life between events

A perfectly still creature looks dead, and a pure sine wave (today's breathing) looks mechanical after a few cycles
[INF]. Smooth noise adds organic variation:

| Noise | What it is | Use here |
|---|---|---|
| Value noise | random values on a grid, smoothly interpolated | already in the shader (`wrapNoise`); cheap, a bit blobby |
| Perlin (gradient) noise | random gradients on a grid; smoother, less grid-like ([Perlin 2002](https://mrl.cs.nyu.edu/~perlin/paper445.pdf)) | 1D noise on breath depth and speed, tiny tilt sway, gaze drift |
| Simplex noise | Perlin's faster successor, fewer artefacts in higher dimensions ([Gustavson](https://weber.itn.liu.se/~stegu/simplexnoise/simplexnoise.pdf)) | the same, if we need 3D/4D noise |
| fBm | several octaves of noise added at doubling frequency and halving amplitude [BK] | "breath with irregularities", fur shimmer |
| Curl noise | the curl of a noise field: a divergence-free flow with no sinks or sources ([Bridson et al. 2007](https://www.cs.ubc.ca/~rbridson/docs/bridson-siggraph2007-curlnoise.pdf)) | a gentle "wind" over the hair that never piles strands up in one place |

Ken Perlin built his career on this idea for characters too. The **Improv** system (Perlin & Goldberg, SIGGRAPH 1996)
layered noise on authored motions so actors never repeat exactly [BK]. Cheap recipe for us: `breath = sin(φ) + 0.15 ·
noise1D(t · 0.3)`, period × (1 + 0.1 · noise1D(t · 0.05)), plus a tilt of ±0.01 rad of 0.2 Hz noise [INF]. All of this
runs in IDLE at 30 fps, so it costs almost nothing.

### 1.5 Secondary motion: Verlet, PBD, XPBD, DFTL

| Method | Idea | Pros | Cons | In our rig |
|---|---|---|---|---|
| Verlet + constraints | positions only; velocity is implicit; satisfy constraints by moving points (Jakobsen's *Advanced Character Physics*, 2001) [BK] | tiny code, stable | needs iterations for stiff chains | — |
| PBD | predict, then project constraints, then derive velocities ([Müller et al. 2007](https://matthias-research.github.io/pages/publications/posBasedDyn.pdf)) | very stable, easy to add collisions | stiffness depends on iterations and time step | could replace the arm spring |
| XPBD | PBD with compliance, so stiffness no longer depends on iterations or step size ([Macklin et al. 2016](https://matthias-research.github.io/pages/publications/XPBD.pdf)) | physically meaningful stiffness | slightly more maths | for soft-body hair clumps or a jelly "body" if we ever want one |
| DFTL | one root-to-tip pass, exact length, plus a velocity correction ([Müller et al. 2012](https://matthias-research.github.io/pages/publications/FTLHairFur.pdf)) | zero stretch in **one** pass, cheapest | strands only; no bending stiffness of its own | **the hair today** |
| Spring chain | each joint a damped spring to its parent's rest angle | the classic "follow-through" tail | can stretch or oscillate | a cheap option for fur tufts or ear-like locks |

DFTL stays the right choice for strands-only hair. For **follow-through** between parts (body → hair → arms) the
current approach of feeding the body's acceleration into the hair as −a is correct and cheap. The next step is
**per-group lag** (§ 2) [INF].

### 1.6 Squash and stretch with volume preservation

Squash and stretch should keep the volume constant, or the character seems to grow and shrink
([Lasseter 1987](https://doi.org/10.1145/37402.37407)). In 2D there are two choices:

- **Area preserving** (flat drawing): `sx = 1 / sy`.
- **Volume preserving for a 3D ball seen from the front** (x and depth both scale): `sx = 1 / √sy`.

The rig uses the second (`Creature.compose`). It reads as a softer squash because the visible area changes by √sy
(−3% at sy = 0.94). That is a valid artistic choice for a "ball of hair". Expose it as a parameter
(`sx = sy^(−p)`, p = 0.5…1) so the animator can choose [INF]. Stretch should also go **along the motion direction**
(a moving blob stretches along its velocity, not always vertically) [BK; standard practice]. The jiggle spring already
has a velocity vector, so a rotated squash axis is a small change.

### 1.7 The 12 principles as maths

The 12 principles come from Disney's *The Illusion of Life* (Thomas & Johnston 1981) [BK]. Lasseter translated them for
computer animation ([Lasseter 1987](https://doi.org/10.1145/37402.37407)).

| Principle | Concrete maths / parameter | Today | Proposal |
|---|---|---|---|
| Squash & stretch | `sy`, `sx = sy^(−p)`; axis = velocity direction | vertical only, p = 0.5 | velocity-aligned axis, p exposed |
| Anticipation | second-order *r* < 0, or a short opposite impulse before the main one | squash impulse before SURPRISED only | *r* < 0 per mood transition; crouch before hops |
| Staging | one clear action at a time: suppress saccades and fidgets during an emote; limit active channels | partly (PETTED holds eyes) | an "attention budget": one big action at a time |
| Straight-ahead vs pose-to-pose | simulation (straight ahead) vs blended key poses (pose to pose) | sims + pose formulas | pose library + blend (§ 5) |
| Follow-through & overlapping action | per-group delays and lower *f* down the chain: eyes → body → hair → arms | hair feels body accel | explicit lag: eyes lead by 0–60 ms, body follows, hair last |
| Slow in / slow out | ease curves, or *r* ≈ 0 with ζ ≈ 1 | critical springs (slow out only) | *r* per channel; curves for clips |
| Arcs | move along curved paths: rotate around a pivot, or Bézier paths for hands and gaze | hands go straight to targets | arc targets: lerp the angle and radius from the shoulder, not x/y |
| Secondary action | small independent motions: breathing, fur shimmer, blinks during a gesture | breathing, blinks | noise layer, ear-like locks, hand fidgets |
| Timing | f, ζ, durations; per-creature multipliers | ω per mood, temperament | f/ζ/r tables + temperament multipliers |
| Exaggeration | gain on deltas from neutral: `pose = neutral + g · (target − neutral)` | fixed targets | one "exaggeration" slider (0.6–1.4) per creature or mood |
| Solid drawing | consistent volume and perspective: area-correct squash, lit sheen that follows tilt | partly | keep lights fixed in screen space |
| Appeal | baby-schema proportions, clamped seeds, soft round silhouettes ([Glocker et al. 2009](https://pmc.ncbi.nlm.nih.gov/articles/PMC3260535)) | clamped genome | keep the gallery review loop |

---

## 2. Overlapping action: the cheapest upgrade

Today a mood change moves all 13 face channels on one spring, so everything starts and ends together. Real motion
**cascades**. The eyes lead, then the lids, then the body, then the hair and arms catch up. A delay of a few frames per
group is what makes animation read as "driven from inside" [BK; standard animation practice]. Proposal [INF]:

| Group | Channels | Delay after a mood change | f / ζ / r (default) |
|---|---|---|---|
| Eyes | gaze, eyeScale | 0 ms | 4 / 0.8 / 1.5 |
| Lids | open, squint, lidAngle, lowerLid | 30–50 ms | 3 / 0.9 / 1 |
| Body | tilt, bodySquash, bodyScale | 60–100 ms | 2 / 0.5 / 0.5 |
| Fur | furLift, furAgitation | 100–150 ms | 1.5 / 0.6 / 0 |
| Arms | pose target | 80–200 ms | hand spring as today |

Implementation: give each group its own target buffer that is copied from the mood target after the group's delay. It
is cheap, allocation-free and fits the existing `compose()` [INF].

---

## 3. Shape: morphing the ball around a circle or a pill

When the system island shows, the camera hole effectively becomes a **pill** (a stadium: a rectangle with two
semicircle ends). The decision is that the creature wraps whatever the hole looks like and morphs smoothly between the
two ([decisions.md](../decisions.md)). How to detect it is in [research/04](04-island-shape-detection.md). This section
covers the geometry.

### 3.1 One number morphs the hole: the stadium SDF

A signed distance function (SDF) gives, for any point, the distance to a shape's edge (negative inside). The 2D SDF of
a horizontal stadium with half straight length *a* and radius *R* is the distance to a line segment, minus *R*
([Quilez, 2D distance functions](https://iquilezles.org/articles/distfunctions2d/)):

```
// hole as a stadium from x = −aL … +aR (around the lens), radius R, centre y = 0
float sdHole(vec2 p) {
    vec2 q = vec2(p.x - clamp(p.x, -aL, aR), p.y);
    return length(q) - R;
}
```

With **aL = aR = 0 and R = 1 this is exactly today's circle.** So the morph is not a blend between two different shapes.
It is a spring on two or three numbers: aL, aR (left and right straight lengths, because the capsule is not always
centred on the lens, see research/04) and R (the capsule may be taller than the hole). There's no popping, no
correspondence problem, and the SDF stays exact at every frame [INF].

### 3.2 The hair ball around the pill

Today the ball is an ellipse that contains the hole. For a pill there are three options:

| Option | How | Pros | Cons |
|---|---|---|---|
| **A. Offset stadium + ellipse, smooth-min** | `ball = smin(ellipse(p), sdHole(p) − thickness, k)` | the ball keeps its round "hanging" shape around the lens and grows "wings" along the pill; one k controls the waist ([Quilez, smin](https://iquilezles.org/articles/smin/)) | two shapes to tune |
| B. Superellipse | `|x/a|^n + |y/b|^n = 1`, n from 2 (ellipse) to 4+ (rounded box) | one formula | never exactly matches a stadium; eye placement drifts |
| C. Metaballs | sum of 1/r² fields from points along the pill, then threshold ([Blinn 1982](https://doi.org/10.1145/357306.357310)) | blobby, organic merges | costly per pixel; hard to control thickness |
| D. Arbitrary contour morph | polygon/spline with arc-length correspondence | any shape | over-engineered for two shapes |

**Recommendation: A.** Smooth-min also returns a blend factor, which can shade the "wings" slightly differently from
the main ball ([Quilez, smin](https://iquilezles.org/articles/smin/)). With strands-only hair, the "ball" mainly decides
**where roots go and how long strands are**, so it can live on the CPU (`Anatomy.edgeDistance` becomes an SDF
ray-march, or a closed form for the stadium) [INF].

### 3.3 Keeping the hair attached: arc-length roots

Today roots are placed by **angle** around the hole. On a pill that fails, because a long straight edge covers a small
angle and the hair would thin out there. Instead, place roots by **arc length** along the hole outline [INF]:

```
perimeter P = 2πR + 2(aL + aR)
root u ∈ [0, 1) → walk u·P along: right cap → bottom edge → left cap → top edge
position = point on the outline (+ ring depth along the normal); normal = cap radial or ±y on the edges
```

- Every root keeps its **u** for life, so as the pill grows, roots slide smoothly along the outline and their normals
  rotate smoothly (straight on the edges, radial on the caps).
- Spacing widens with the perimeter. A 9 dp hole becoming a 60 dp-wide capsule is several times the perimeter, so keep
  a **reserve** of strands. They sit on the outline with length 0 while the hole is a circle and grow to full length
  (on a spring) as the pill widens. They fade back out when it shrinks. The strand count stays fixed, so nothing is
  allocated.
- DFTL doesn't care that roots move: roots are pinned per step, and the chain follows. Moving roots even give free
  follow-through (the hair trails behind the growing edge) [INF].
- Hole collision (`HOLE_R`) becomes "stay outside `sdHole + margin`": push the particle along the SDF gradient.

### 3.4 Keeping eyes and arms attached

| Part | Anchor | Behaviour while the pill grows |
|---|---|---|
| Eyes | below the **lens** (not the pill centre), offset from the hole's bottom edge | the face stays under the camera, so identity is kept. If R grows, the eyes drop by ΔR. Optional: spread them by 10–20% of (aL + aR) so the face "stretches" with the pill |
| Arms | shoulders at fixed arc-length **u** on the ball outline, near its lower corners | they ride outward with the wings. Since arms are hidden in idle, they only matter during emotes |
| Body pose pivot | the ball centre (moves with the shape) | jiggle and squash keep working |
| The hole disc | drawn as a black stadium, **inset 1–2 px** under the system capsule | the system capsule (drawn by SystemUI above our window) always covers the seam |

### 3.5 Timing the morph like a character, not a tween

The capsule's own show animation (per research/04) is a short dot phase (50 ms) and a 300 ms horizontal growth from a
circle the height of the capsule, with `PathInterpolator(0.3, 0, 0.1, 1)`, then a 500 ms settle from 1.1× scale. A
150 ms + 50 ms linear hide follows when it goes away. A character-like response on top [INF]:

1. **Anticipation, 80–120 ms**: the ball pulls in a little (squash 3–5%, hair lift −0.2), as if taking a breath.
2. **Expand**: the target aL/aR jumps to the capsule's extents. A second-order system with f ≈ 2.5 Hz, ζ ≈ 0.55 and
   r ≈ 1.2 follows it, so it lags the capsule slightly and overshoots ~10% (the hair "catches up" with the edge).
3. **Settle**: the overshoot dies within ~0.5 s, matching the system's own 500 ms settle.
4. **Shrink**: when the capsule hides, follow faster (f ≈ 4, ζ ≈ 0.8). The system hides in about 200 ms, and the hair
   should not be left floating around an empty space.
5. **Faces react**: a quick glance toward the growing side, a blink at the end (an "oh, a guest" beat). Rate-limit it
   like any other reaction.

Because the capsule draws **on top** of our window (SystemUI is above an app overlay, see research/04), lagging
*slightly behind* the capsule on growth hides any mismatch. Lagging on shrink would show a hairless gap, so shrink must
be quick [INF].

---

## 4. Personality: behaviour, emotion, variety, attention

### 4.1 Temperament is timing

research/02 already put temperament in timing. Extend that into **multipliers on the dynamics** per creature [INF]:

| Temperament trait | Multiplies | Reads as |
|---|---|---|
| Energy (0.7–1.3) | f of every group, saccade rate, breath rate | lively vs mellow |
| Bounciness (0.7–1.3) | 1/ζ of body and arms | jelly vs firm |
| Snappiness (−0.5…+0.5) | adds to r | hesitant/anticipating vs eager |
| Expressiveness (0.8–1.3) | the exaggeration gain on mood targets | subtle vs theatrical |
| Shyness (0–1) | eye-contact hold limit, glance length, chance of hiding behind the arms | shy vs bold |
| Curiosity (0–1, exists) | how often it glances at events; CURIOUS likelihood | already in the genome, not wired yet |

Seed them with the same clamp-to-cute logic as the look. A gallery of motion (not just looks) per seed is the review
tool (§ 5.4).

### 4.2 Behaviour selection

| Approach | How it works | Good at | Weak at | Fit here |
|---|---|---|---|---|
| Finite state machine | explicit states and transitions | simple, debuggable | explodes with many states; feels scripted | today: `Rules` + transient moods, `FrameStateMachine` |
| Behaviour tree | a tree of selectors and sequences, re-evaluated each tick; popularised by Halo 2 ([Isla 2005](https://www.gamedeveloper.com/programming/gdc-2005-proceeding-handling-complexity-in-the-i-halo-2-i-ai)) | multi-step emotes (yawn → stretch → settle) | not great at "which of 10 things is best now" | for authored emote sequences |
| Utility AI | score every candidate action with curves over needs and context, then pick the best (or weighted-random among the top) ([Mark, GDC 2010](https://www.gdcvault.com/play/1012410/Improving-AI-Decision-Modeling-Through)) | variety, smooth priorities, easy to tune with curves | needs good curves | **idle fidgets and reactions** |
| Needs simulation | slow variables (energy, boredom, affection) that drift and get refilled (the Tamagotchi / The Sims model) [BK] | long-term arcs over hours and days | can nag (Clippy-like) if surfaced too often | the brain's slow layer |

**Recommendation [INF]: keep the rules for the brain's base mood, and add a small utility layer for idle behaviour**:
candidates like *look around, peek at the clock, shake fur, stretch, yawn, scratch, hum, hide a little*, each scored
by needs (boredom ↑ with idle time, energy ↓ at night, affection ↑ after petting) × a cooldown curve × a random factor.
Use behaviour trees only for multi-step emotes. Keep the existing `ReactionLimiter` as the global brake.

### 4.3 Emotion model: blend moods, don't switch them

Discrete moods are easy to read but switch abruptly and can't mix. Psychology offers continuous spaces:

- **Circumplex** (Russell 1980): emotions placed on two axes, valence (pleasant ↔ unpleasant) and arousal
  (calm ↔ excited) ([Russell 1980](https://doi.org/10.1037/h0077714)).
- **PAD** (Mehrabian 1996): pleasure, arousal and dominance ([Mehrabian 1996](https://doi.org/10.1007/BF02686918)).

Proposal [INF]: give each mood a point on the plane (or in PAD), and keep a current emotional state that drifts toward
the brain's mood point on a slow spring and gets kicked by events. Then:

- **Target face = weighted blend of the nearest mood targets** (inverse-distance weights), so "a bit sleepy and a bit
  happy" exists.
- **Arousal → dynamics**: f, saccade rate, breath rate and blink rate rise with arousal.
- **Valence → shape**: furLift, lower lid (smile), bounce (lower ζ) rise with valence; worry lids and droop fall.
- **Dominance → posture**: bodyScale, gaze held longer vs averted, arms open vs covering.

| Mood | Valence | Arousal | Dominance |
|---|---|---|---|
| HAPPY | +0.8 | +0.5 | +0.3 |
| PETTED | +0.9 | −0.3 | 0 |
| CONTENT | +0.4 | −0.2 | 0 |
| SLEEPY | 0 | −0.8 | −0.2 |
| CURIOUS | +0.3 | +0.4 | +0.2 |
| SURPRISED | 0 | +0.9 | −0.2 |
| DIZZY | −0.3 | +0.5 | −0.5 |
| ANNOYED | −0.5 | +0.4 | +0.4 |
| WORRIED | −0.6 | +0.2 | −0.6 |
| HUNGRY | −0.4 | −0.4 | −0.3 |

These positions are a starting point for the animator to move around, not data.

### 4.4 Idle variety without repetition

The enemy is the visible loop. Layer it [INF; the techniques are standard game practice]:

1. **Continuous**: noise on breathing, tilt and gaze drift (§ 1.4). It never repeats.
2. **Stochastic events**: blinks and saccades already use exponential (Poisson-process) intervals with min/max clamps.
   Extend that to fidgets with a **refractory period** (no repeat of the same fidget within N minutes).
3. **Shuffle bag**: draw fidgets from a bag without replacement and refill it when empty, so everything appears and
   nothing repeats back to back.
4. **Parametric variants**: every fidget takes random amplitude, speed and side (±20%), so even a repeat looks
   different.
5. **Rare specials**: 1–2% of events are unusual (a sneeze, a little dance). Players and pet owners remember those.

**Battery constraint.** IDLE → SLEEP after 20 s means idle variety has to be **scheduled**. Wake from SLEEP every
45–120 s (randomised) for a 1–3 s fidget at 30 fps, then sleep again. At 2 s per minute that is about 3% of the time
awake at 30 fps. Check it against the M6 battery measurements [INF].

### 4.5 Attention and gaze

Gaze is what makes the creature feel aware. It is also what makes it creepy if it's done wrong.

- **Targets with salience** [INF]: the finger (highest), a new notification's icon area, the battery or clock icons
  (HUNGRY already looks there), the user (the screen centre = eye contact), and random wander points. Pick by salience ×
  novelty, with **inhibition of return** (a just-viewed target is less interesting for a while).
- **Eye contact is a spice, not a state.** Social robots that **avert their gaze** at natural moments are rated as more
  thoughtful and humanlike ([Andrist et al. 2014](https://doi.org/10.1145/2559636.2559666)). Our `MAX_CENTRE_HOLD_SEC =
  0.8 s` already encodes "no leering" (research/02).
- **Eyes lead, body follows.** For large gaze shifts the eyes move first and the head turns after (classic animation
  practice; Disney's eye-motion research models saccade statistics in detail
  [paper](https://media.disneyanimation.com/uploads/production/publication_asset/66/asset/realisticEyeMotion.pdf), found
  but not re-read). For us: a gaze target outside ±0.5 adds body tilt toward it on a slower spring.
- **Saccade pacing carries meaning**: quick successive darts read as intense thought, slow shifts as pondering (Vector's
  animators, cited in research/02).

### 4.6 What makes characters feel alive (and what makes them creepy)

| Source | Lesson | For us |
|---|---|---|
| Heider & Simmel 1944: people tell stories about moving triangles ([doi](https://doi.org/10.2307/1416950)) | motion alone creates intention and character | timing beats detail at 40 px |
| Tremoulet & Feldman 2000: a single dot looks alive when it changes speed and direction ([doi](https://doi.org/10.1068/p3018)) | self-propelled changes in velocity read as animate | fidgets with sudden starts and gentle stops |
| Terzioğlu, Mutlu & Şahin 2020: adding breathing to a robot improved most perception measures; gaze improved likeability ([HRI 2020](https://peopleandrobots.wisc.edu/publications/Designing-Social-Cues-for-Collaborative-Robots-the-Role-of-Gaze-and-Breathing-in-Human-Robot-collaboration/)) | breathing and gaze are worth their cost | keep breathing in IDLE; vary it |
| "Kawaii-ness in motion" studies on a Roomba (Sugano, Miyaji, Tomiyama): physical motion features correlated with cuteness, and **jerk** mattered "but not always" ([J-STAGE](https://www.jstage.jst.go.jp/article/jjske/14/2/14_315/_article); [Springer](https://doi.org/10.1007/978-981-13-7964-2_4)) | cuteness lives in motion, not only in shape | expose jerk (f, r) and test cuteness by A/B in the tuner |
| Glocker et al. 2009 ([PMC](https://pmc.ncbi.nlm.nih.gov/articles/PMC3260535)); Kringelbach et al. 2016, cuteness covers behaviour and sound as well as faces ([doi](https://doi.org/10.1016/j.tics.2016.05.003)) | baby schema, plus clumsy, small, soft motion | short limbs, slight wobble, never too precise |
| Anki Vector/Cozmo: Pixar and DreamWorks animators, custom Maya tools, an "emotion engine" that feeds behaviour ([IEEE Spectrum](https://spectrum.ieee.org/anki-cozmo-robotic-toy); [Vector design guide](https://randym32.github.io/Anki.Vector.Documentation/guides/Vector%20character%20design%20guide.html)) | animators author the face; code picks and blends | the split in § 5 |
| Rain World: bodies are physics chunks, limbs are procedural and drawn on top; no frame-by-frame animation ([Game Developer](https://gamedeveloper.com/art/video-animating-i-rain-world-i-and-its-many-squishy-stretchy-creatures); [Unity blog](https://unity.com/blog/exploring-procedural-design-rain-world)) | physics + intent = believable, never-repeating motion | exactly our architecture |
| Spore: animators keyed motion on a generic rig, which was retargeted in real time to any user-made body ([Hecker et al. 2008](https://doi.org/10.1145/1360612.1360626)) | author once, apply to all seeds | author poses in **normalised** body space (hole radii, relative to anatomy points) |
| Tamagotchi / Pixel Pals / NonoGotchi: needs over hours, growth, care rituals ([Wikipedia](https://en.wikipedia.org/wiki/Tamagotchi); research/02) | long arcs keep people coming back | the needs layer, slowly |
| Uncanny valley (Mori 1970, [IEEE Spectrum translation](https://spectrum.ieee.org/the-uncanny-valley)); Clippy's "leering" ([The New Stack](https://thenewstack.io/humanity-vs-clippy-lessons-from-microsofts-failed-virtual-assistant/)) | near-human realism and constant attention are creepy | stay stylised; no persistent stare; no unprompted chatter |
| "Juice it or lose it" (Jonasson & Purho, 2012 talk, [video](https://www.youtube.com/watch?v=Fy0aCDmgnxg)) | small reactive feedback makes interaction feel good | every touch gets an immediate visible response |

---

## 5. Working with a professional animator

### 5.1 Split the work by layer

| Layer | Owner | Authored as | Played back by |
|---|---|---|---|
| Proportions and ranges (look) | animator + Elay | genome ranges, picked in the tuner gallery | `Genome` / `Anatomy` |
| **Key poses** (face + body + arm targets per mood) | **animator** | a pose library: named sets of channel values and hand targets in normalised body space | blended procedurally (§ 4.3) |
| **Timing** (f/ζ/r per group per mood, delays, durations) | **animator** | tables, tuned against step-response graphs | `Dynamics2` |
| **Emote clips** (wave, yawn, stretch, huff) | **animator** | short key-framed curves (cubic Bézier keys) per channel | sampled, then blended in and out by springs |
| Blink and saccade shapes | animator | curves + timing ranges | `Blinker`, `Saccades` |
| Secondary motion (hair, jiggle, breathing, noise) | code, gains tuned by animator | gains and noise amplitudes | sims |
| Behaviour (when to do what) | code + animator review | utility curves, cooldowns | brain + utility layer |
| Reactions to input (boop, pet, shake) | code, timing by animator | kick sizes, durations | `Creature` |

This mirrors Anki's approach (animators own expressive content, code owns selection and blending) and Spore's
(author once on a normalised rig, apply to every body) [INF from the sources in § 4.6].

### 5.2 Speak the animator's language

Expose physics in animation terms, and convert under the hood [INF; the formulas are from § 1]:

| Animator says | Parameter | Conversion |
|---|---|---|
| "It should take 8 frames to get there" | f, ζ | 90% time ≈ 3.9 / (2πf) for ζ = 1. 8 frames at 60 fps = 0.133 s → f ≈ 4.7 Hz |
| "One small overshoot, ~10%" | ζ | OS = exp(−πζ/√(1−ζ²)) → ζ ≈ 0.6 |
| "A little anticipation" | r | r = −0.3 … −0.8 |
| "Snappier start" | r | r = 1.5 … 2.5 |
| "Holds for 12 frames" | hold duration | 0.2 s |
| Timing chart (spacing ticks between keys) | a curve | draw the ticks from the step response in the tuner (§ 5.4) |
| "Ease in, ease out" | curve | cubic Bézier keys `(x1, y1, x2, y2)`, like After Effects / CSS / `PathInterpolator` |

### 5.3 File formats they could author in

| Option | Licence | What it gives | Fit |
|---|---|---|---|
| **Our own JSON presets** (poses, timing tables, clip curves as Bézier keys) | ours | exactly our channels; diffable in git; the tuner reads and writes it; no runtime dependency | **recommended main path** |
| Rive | Android runtime **MIT** ([rive-android](https://github.com/rive-app/rive-android)); the editor is a hosted, proprietary product [BK] | state machines with blend states (1D and additive) driven by inputs or data binding ([Rive docs](https://rive.app/docs/editor/state-machine/states)) | optional, for hero emotes (a heart pop, confetti). It can't drive our seeded hair or rig |
| Lottie | Android runtime **Apache-2.0** ([lottie-android](https://github.com/airbnb/lottie-android)); usually authored in After Effects (proprietary) | JSON vector animation | optional, for overlays like "Zzz" or "!" bubbles |
| dotLottie state machines | **MIT** per the LottieFiles FAQ (not checked in the repo) ([docs](https://developers.lottiefiles.com/docs/dotlottie-player/dotlottie-android/usage/interactivity)) | interactive state machines inside a `.lottie` file | the same role as Rive; check the licence before use |
| Keyframes from a DCC tool (Blender, Maya) | Blender GPL (the tool, not our output) [BK] | familiar tools | needs an exporter for our channels; overkill |

Both Rive and Lottie play **authored assets**. Neither generates a creature from a seed, so they can only ever be a
layer on top (research/02 reached the same conclusion). Both add a native library to the APK, and neither needs
`INTERNET`.

### 5.4 The tuner as the animator's workbench

The tuner already runs the exact phone code (`:core` + `:paint`), has every genome slider, mood buttons, phone pacing,
real-size and phone-context views ([tuner.md](../tuner.md)). Proposed additions, in order [INF]:

| # | Feature | What it does | Effort |
|---|---|---|---|
| 1 | **Presets** | save/load a JSON file of genome overrides + motion tables + poses; a list of named presets; "diff vs seed" | 1–2 days |
| 2 | **Motion panel** | f/ζ/r sliders per channel group and per mood, each with a live **step-response graph** showing overshoot %, settle time and frame ticks (a timing chart) | 2–3 days |
| 3 | **Channel scope** | a strip chart of any channels over the last 5 s (like a graph editor in read-only mode); pause and scrub | 2 days |
| 4 | **Record & replay** | record inputs (touches, shakes, tilts, mood calls, time) to a file; replay **deterministically** (seeded RNG + fixed 60 Hz step make this possible); export a PNG sequence → MP4/GIF with local ffmpeg | 3–4 days |
| 5 | **Side by side** | 2–4 panes with different presets or seeds fed the **same** recorded input; slow motion (0.1×); onion skin / ghost trails of the last N frames | 3 days |
| 6 | **Pose editor** | drag hand targets and lid handles directly on the creature; save as a named pose in normalised body space | 3–5 days |
| 7 | **Curve editor** | cubic-Bézier key editing for blink shapes and emote clips, with live playback | 4–6 days |
| 8 | **Transition matrix** | a 10 × 10 grid that loops every mood → mood transition as a small animation, so one screen reviews all of them | 2 days |
| 9 | **Push to phone** | `adb push` a preset to the debug app's private folder and hot-load it, to check on the real panel at real size | 2–3 days |

Items 1–5 (about two weeks) are enough for a first animator session. Items 6–7 matter once poses and clips move from
code to data.

---

## 6. Ranked plan: what to build next

Effort is for one developer working with Claude Code, including tests. "Value" is how much it improves smoothness,
cuteness and animator-readiness.

| Rank | Build | Why first | Effort |
|---|---|---|---|
| 1 | **`Dynamics2` (f, ζ, r)** replacing the four spring types; per-group timing tables; temperament as multipliers | one timing language for everything; anticipation for free; unblocks the animator | 2–3 days |
| 2 | **Overlapping action** (per-group delays, eyes → lids → body → fur → arms) | the cheapest big visual upgrade | 1 day |
| 3 | **Pill morph rig**: stadium SDF hole, arc-length roots with a strand reserve, anchored eyes/arms, spring-driven aL/aR/R with anticipation; a "fake capsule" slider in the tuner | a decided feature; geometry independent of detection | 4–6 days |
| 4 | **Idle life layer**: noise on breath/tilt/gaze, shuffle-bag fidgets with refractory periods, scheduled wake-ups within a battery budget | removes the "mechanical loop" feel | 3–4 days |
| 5 | **Tuner workbench v1**: presets, motion panel, channel scope, record & replay, side by side | lets Elay and an animator iterate | 8–12 days |
| 6 | **Valence/arousal mood blending** (+ dominance) | mixed emotions, smooth brain-driven drift | 3–4 days |
| 7 | **Attention model**: salience targets, inhibition of return, eyes-lead-body | awareness without staring | 2–3 days |
| 8 | **Poses and clips as data** (JSON), arms emerge from the hair for emotes, pose editor + curve editor in the tuner | moves expressive content to the animator | 7–10 days |
| 9 | **Utility-AI idle behaviours** with slow needs | variety and personality over hours | 4–6 days |
| 10 | Optional **Rive/Lottie hero emotes** | only if the animator wants hand-drawn flourishes | 3–5 days |

### Open questions

- Do 30 fps idle fidgets plus scheduled wake-ups fit the battery budget on the 15R? This is measured in M6.
- Does the animator prefer to work in our tuner, or in a familiar tool with an exporter? Ask in the first session; the
  JSON format works for both.
- Should seeds vary motion temperament as widely as they vary looks? A/B a motion gallery before deciding.
