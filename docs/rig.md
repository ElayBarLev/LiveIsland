# The creature rig: how the body, hair, eyes and arms work

This is a guide to the creature as it is built **today** (commit `d9db96d`, 30 Nov 2026). It is written for Elay and
for a professional animator who doesn't read Kotlin. Every number here comes from the code. File names point to where
each piece lives, so a programmer can find it.

> **In progress: three things are changing right now** (see [decisions.md](decisions.md), 30 Nov 2026). Other branches
> are working on them, so parts of this guide will soon be out of date:
>
> - **Hair becomes strands only.** Today the hair is a shader "mass" plus a few hundred drawn strands on top
>   (§ 5.4). The shader mass and its hashed hair locks will go away, and every bit of hair will be a strand.
> - **The hole gets a pill morph.** Today the hole is always a circle of radius 1. When the system island (the ColorOS
>   Fluid Cloud capsule) is showing, the hole will grow into a pill, and the hair ball will wrap it smoothly. See
>   [research/03 § 3](research/03-procedural-animation.md#3-shape-morphing-the-ball-around-a-circle-or-a-pill) and
>   [research/04](research/04-island-shape-detection.md).
> - **Arms hide in idle.** Today the arms are always out and pose per mood (§ 7). They will stay hidden in the hair
>   while idle and come out only for some emotes and reactions.
> - **Eye styles** are being prototyped side by side; the eye drawing in § 6.1 is the current default style.

Related: [tuner.md](tuner.md) (the desktop tool that runs this rig), [research/02](research/02-mascot-fur-and-tiny-llms.md)
(where the design came from), [research/03](research/03-procedural-animation.md) (ways to make it smoother and cuter).

---

## 1. The creature in one picture

There is no visible body. **The camera hole is the body.** A ball of hair grows all around the hole. Two big eyes sit in
the hair below the hole, and two tiny arms poke out of the lower sides.

```
                 . ' ' ' ' ' .            ← hair ball (an ellipse that contains the hole)
             . '   \ | | | /   ' .           strands grow outward from the hole
           '    \  .-----.  /     '
          :  --   (  hole  )   --  :      ← the camera hole: radius 1, never moves
          :        '-----'         :
           '   .---.      .---.   '
       \__.   ( o  )    ( o  )   .__/     ← two eyes in the hair, below the hole
        ^   '  '---'      '---' '   ^     ← tiny arms: shoulder inside the hair, hand outside
       hand     ' . . . . . . '    hand
```

Everything is **procedural**: there are no drawn frames and no keyframed clips. A number (the *seed*) decides how this
creature looks and how it moves. Every frame, small simulations (springs, a hair solver, an arm solver) decide where
everything is, and a painter draws it.

---

## 2. Coordinate space ("body space")

All positions in the rig use one coordinate system:

- **Origin** = the centre of the camera hole.
- **+x** = right on screen, **+y** = down (screen convention, so "up" is negative y).
- **Unit = the hole's radius.** A distance of 2.0 means "two hole radii". On the OnePlus 15R the hole is about 9 dp in
  radius (still to be measured on the phone, M6), so 1 unit ≈ 9 dp ≈ 27 px at density 3.
- **Angles** in the genome are in degrees. Angles in the simulation (tilt, curl, lean) are in radians.

Because the unit is the hole radius, the whole creature scales with the hole. The painter only needs to know where the
hole is in pixels and how big it is (`CreaturePainter.layoutHole(x, y, radiusPx)`).

```
          y = −2.5 ─ ─ ─ ─ ─ ─ ─ top of the ball (crownHeight 1.9–2.5)
                         │
          y = −1 ─ ─ ─ ──┼── ─   top of the hole
                     ( ──o── )   o = origin (0, 0), hole radius = 1
          y = +1 ─ ─ ─ ──┼── ─
                    ·    │    ·
          y ≈ +1.6  👁   │   👁   eye centres: distance 1.8–2.25 from origin,
                         │        26–44° either side of straight down
          y ≈ +2.9 ─ ─ ─ ┴ ─ ─ ─ bottom of the ball (eye bottom + chinDepth)
```

**The hole never moves.** Every other part (hair, eyes, arms) is moved by a whole-body transform called the **body pose**
(§ 4), which pivots around the centre of the hair ball, not the hole. So when the creature squashes, bounces or tilts,
the ball wobbles *around* the fixed camera.

---

## 3. From a seed to a creature

```mermaid
flowchart LR
    S[seed: one 64-bit number] --> R[SplitMix64 random stream<br/>fixed draw order]
    R --> G[Genome<br/>20 numbers + palette + highlight style]
    G --> A[Anatomy<br/>positions in body space]
    G --> T[Temperament<br/>timing: springs, blinks, saccades]
    A --> H[HairGroom<br/>240 strand roots on 4 rings]
    A --> AR[Arms<br/>shoulders, bone lengths]
    A --> P[Painter + shader<br/>ball ellipse, eyes]
```

### 3.1 Genome (`core/.../seed/Genome.kt`)

The **genome** is the creature's DNA: every number that makes it look and move like itself. `Genome.from(seed)` draws
the numbers from a deterministic random stream (`SplitMix64`), so the same seed gives the same creature on every phone
and every release. The draw order is part of the file format: new parameters are only ever appended at the end, or
every existing user's creature would change.

Most numbers are drawn with a **centred** distribution (`r.centred`: middle values are more likely than extremes), a few
with a flat one. Every value is then **clamped** into a curated range (`GenomeRanges`). The ranges were tightened with
the tuner's gallery so that every combination of extremes still looks cute: the eyes never touch the hole or each other.
This follows the baby-schema research in research/02: push toward cute, but cap it before it gets uncanny.

The full list with ranges is in the tunables table (§ 10.1).

### 3.2 Anatomy (`core/.../body/Anatomy.kt`)

`Anatomy` turns the genome into positions, once, when the creature is built:

1. **Eyes.** Right eye centre = `eyeDistance · (sin eyeAngle, cos eyeAngle)`. The left eye mirrors it. Eye radius =
   `eyeSize`.
2. **Hair ball** (an ellipse). Top = `−crownHeight`. Bottom = eye centre y + eye radius + `chinDepth`. The centre is
   halfway between, and the vertical radius is half the height. So the ball **hangs below the hole**: the hole is in its
   upper part, and the eyes have room underneath.
3. **Ball width** = height radius × `ballWidth`, **widened if needed** so there are at least 0.4 units of hair beside
   each eye (`EYE_MARGIN`). Big, wide-set eyes on a small ball automatically get a wider ball.
4. **Hair start** = 1.12 (hair roots begin just outside the hole).
5. **Shoulders** sit 90% of the way to the ball's edge (`SHOULDER_DEPTH`), at `armAngle` from straight down, measured
   from the ball centre. They are inside the hair, so the arm seems to poke out of it.
6. **Arm bones**: upper arm = 52% of `armLength`, forearm = 48%.

`Anatomy.edgeDistance(direction)` gives the distance from the hole centre to the ball's edge in any direction. The hair
groom and the shader both use it.

---

## 4. Moods, springs and the body pose

### 4.1 The face is a vector of 13 numbers (`core/.../mood/MoodVector.kt`)

Everything expressive is one flat list of 13 numbers, the **mood vector**:

| Channel | Meaning | Neutral |
|---|---|---|
| `gazeX`, `gazeY` | Where the pupils look, −1..1 of their travel (+x right, +y down) | 0, 0 |
| `leftOpen`, `rightOpen` | Upper-lid openness per eye, 0 shut … 1 open | 1, 1 |
| `squint` | Narrows the eye from above, 0..1 | 0 |
| `lidAngle` | Upper-lid tilt: + inner corners up (worried), − inner corners down (annoyed) | 0 |
| `lowerLid` | Lower lid rising, 1 = `^ ^` happy crescents | 0 |
| `eyeScale` | Eye size multiplier | 1 |
| `tilt` | Whole-body tilt, radians (+ = clockwise) | 0 |
| `bodySquash` | Vertical squash/stretch; width compensates to keep area | 1 |
| `bodyScale` | Whole-body size | 1 |
| `furAgitation` | Short burst of hair jitter, 0..1 | 0 |
| `furLift` | Hair fluffed out (+1) or flat (−1) | 0 |

### 4.2 A mood is a target; springs move toward it (`MoodTargets.kt`, `Springs.kt`)

There are 10 moods: CONTENT, HAPPY, SLEEPY, CURIOUS, DIZZY, HUNGRY, WORRIED, ANNOYED, SURPRISED, PETTED. Each mood is a
**target mood vector** plus a **speed** ω ("omega", in radians per second). The current face never jumps. Every frame,
13 **critically damped springs** pull each channel toward the target.

A critically damped spring is the fastest smooth approach with **no overshoot**: it eases in and settles, and never
wobbles past the target. Higher ω means faster. As a rule of thumb, a critically damped spring covers about 90% of the
way in **4/ω seconds** (ω = 10 → 0.4 s; ω = 2.5 → 1.6 s). The code uses the exact closed-form solution, so a dropped
frame can never make it explode.

Because each channel is its own spring and all share one ω, a change of mood is a **straight-line blend in 13
dimensions**: every channel starts and settles together. Two moods never mix at the same time. The face is always on
its way from wherever it was toward exactly one target.

| Mood | ω (speed) | ≈ 90% in | Target (only the channels that differ from neutral) |
|---|---|---|---|
| CONTENT | 6 | 0.67 s | neutral |
| HAPPY | 10 | 0.4 s | gazeY −0.1, squint 0.3, lowerLid 1 (crescents), eyeScale 1.05, tilt 0.05, bodyScale 1.03, furAgitation 0.2, furLift 0.6 |
| SLEEPY | 2.5 | 1.6 s | gazeY 0.3, open 0.35, squint 0.1, lidAngle −0.1, lowerLid 0.1, eyeScale 0.95, tilt 0.08, bodySquash 0.94, furLift −0.3 |
| CURIOUS | 10 | 0.4 s | gaze (0.25, −0.15), lidAngle 0.1, eyeScale 1.1, tilt 0.18, bodySquash 1.03, furAgitation 0.1, furLift 0.3 |
| DIZZY | 7 | 0.57 s | open 0.85, squint 0.15, lidAngle 0.2, eyeScale 0.95, tilt −0.12, furAgitation 0.8, furLift 0.2 |
| HUNGRY | 4 | 1 s | gaze (0.4, −0.6) (toward the battery icon), open 0.55, lidAngle 0.05, eyeScale 0.95, bodySquash 0.97, bodyScale 0.94, furLift −0.6 |
| WORRIED | 4 | 1 s | gazeY 0.2, open 0.85, lidAngle 0.6, eyeScale 0.88, bodySquash 0.97, bodyScale 0.93, furAgitation 0.05, furLift −0.5 |
| ANNOYED | 14 | 0.29 s | open 0.6, squint 0.2, lidAngle −0.6, lowerLid 0.15, eyeScale 0.95, tilt −0.05, bodySquash 0.92, furAgitation 0.3, furLift 0.4 |
| SURPRISED | 18 | 0.22 s | lidAngle 0.15, eyeScale 1.2, bodySquash 1.06, furAgitation 0.6, furLift 0.8 |
| PETTED | 5 | 0.8 s | open 0.05 (eyes shut in bliss), squint 0.4, lowerLid 0.6, tilt 0.12, bodySquash 0.96, furLift 0.1 |

### 4.3 Where moods come from

```mermaid
flowchart TB
    B[Brain: Rules.evaluate<br/>battery, time, app category…] -->|setMood| BM[baseMood]
    T[Touch / shake inside Creature] -->|short-lived| TR[transient mood]
    BM --> M{mood showing now}
    TR -->|wins while it runs| M
    M --> ST[MoodTargets: target vector + ω]
    M --> AP[Arms.poseFor: arm pose]
    M --> BL[Blinker + Saccades: timing changes]
    M --> BR[breathing period]
```

- The **brain** (`core/.../brain/Rules.kt`) sets the *base* mood from phone signals (battery low → HUNGRY, 40 min of
  social apps → DIZZY, charging started → HAPPY for 2 min, and so on). It never sees screen text.
- **Touch and shakes** set a short-lived *transient* mood on top, which wins while it runs (§ 8). When it ends, the
  face springs back to the base mood.
- **On every mood change**, the body gets a one-off kick (§ 4.4) and the frame-rate machine wakes to 60 fps.

### 4.4 The body pose: squash, scale, jiggle, breathing (`Creature.compose`, `physics/BodyJiggle.kt`)

The **body pose** is one transform (offset, scaleX, scaleY, tilt) about the hair ball's centre. It is applied to the
ball, the eyes, the strands and the arms, **never to the hole**. Each frame it is built like this:

```
breath     = sin(breathPhase)                     one cycle every 2.6–5 s, depending on mood
sy         = bodySquash · (1 + jiggle.squash) · (1 + 0.02 · breath)
scaleY     = bodyScale · sy
scaleX     = bodyScale / √sy                      ← keeps the area about constant ("volume preservation")
offset     = jiggle.offset · 1.5
tilt       = mood tilt − 0.4 · jiggle.offsetX     ← a sideways wobble also tilts it a little
```

**Jiggle** is the only part of the body with **overshoot**. It is a spring with the creature's own stiffness and
damping ratio (its *temperament*). The damping ratio is 0.3–0.6, which is under-damped: it bounces a few times before
settling. Phone movement pushes it the other way (inertia). Mood changes give it a kick:

| Event | Kick | What you see |
|---|---|---|
| → SURPRISED | squash impulse −2.5 /s | squashes down first (anticipation), then the spring overshoots tall |
| → HAPPY | bounce −0.8 units/s up | a little hop |
| → ANNOYED | squash impulse −1 /s | a small "huff" |
| Boop (tap) | bounce −1.2, squash −2 | hop + squash, plus a blink |
| Three quick pokes | squash −1.5 | huff |

The squash spring is 1.5× stiffer than the position spring, so it reads as a wobble rather than a slow breath. Offsets
are clamped to ±0.35 units and squash to ±0.3.

Breathing period by mood: SLEEPY 5 s, PETTED 4.5 s, CONTENT/CURIOUS/HUNGRY/ANNOYED 3.5 s, HAPPY/SURPRISED 2.8 s,
DIZZY/WORRIED 2.6 s. The amplitude is a constant ±2% of height.

---

## 5. Hair

### 5.1 Guide strands and the groom (`physics/StrandField.kt`, `physics/HairGroom.kt`)

The hair simulation uses **240 strands** by default, each a chain of **5 particles** (4 segments). Particle 0 is the
root and is pinned. The data lives in flat arrays, so stepping allocates nothing.

`HairGroom` places the roots on **four rings** between the hole and the ball's edge, at 20%, 47%, 73% and 93% of the way
out. The outer rings get more strands (13%, 20%, 27%, 40%) because they are longer around and make the silhouette.
Within a ring the spacing is even plus up to ±45% jitter, so you never see spokes.

Per strand, from the seed:

- **Direction**: straight out from the hole, plus a random scatter that grows with `hairFrizz` (±0.08 … ±0.48 rad).
- **Length**: `hairLength · (0.35 + 0.65 · ringDepth) · jitter`. Inner strands are short (texture), outer ones long
  (silhouette). The jitter grows with frizz.
- **Curl**: each segment turns by `±hairCurl · (0.12 … 0.42)` radians more than the last, so a curly strand is an arc.
  The direction (left or right) is random per strand.

The **rest shape** (where each strand wants to be) is recomputed every step from the groom plus two live effects:

- **`furLift`** (from the mood): > 0 makes the hair stand straighter (less curl, a stiffer spring back); < 0 lays it flat,
  "downhill" on whichever side it is.
- **Lean** left by combing: a per-strand rotation that relaxes back to 0 over about 1.5 s.

### 5.2 The solver: Dynamic Follow-the-Leader (`physics/DftlSolver.kt`)

Each physics step (60 per second) runs **DFTL** (Müller, Kim & Chentanez 2012) once over every strand:

1. **Predict**: move every particle by its velocity and the forces.
2. **Follow the leader**: walk from root to tip. Push each particle out of the hole (radius 1.04), then pull it back to
   exactly its segment length from its parent. Strands therefore **never stretch**.
3. **Fix velocities**: velocity = movement / time, minus 0.9 × the next particle's correction. This keeps the chain
   from swinging as if each particle were much heavier than the next.

Forces on each particle (accelerations, in hole radii per second²):

| Force | Formula | Feels like |
|---|---|---|
| Gravity | phone gravity × 2.2 | the hair hangs toward the floor when you tilt the phone |
| Inertia | −phone linear acceleration × 0.9 − body jiggle acceleration × 1.2 | the hair sloshes when you move the phone or the body bounces |
| Groom spring | 70 × (rest − position), stronger when fluffed | the hair springs back to its style |
| Drag | velocity × e^(−3·dt) | air resistance, calms it down |
| Combing | under the finger (radius 1), velocity blends toward the finger's velocity | strokes move the hair |
| Agitation | sin/cos jitter at 7 Hz, amplitude 16 × agitation | DIZZY/SURPRISED fur buzz; out of phase per strand (golden angle) |

**Agitation is a burst, not a loop.** After a mood change the mood's `furAgitation` decays as e^(−t / 1.5 s).

The solver reports the fastest particle speed. Below 0.012 units/s (and with all combing leans relaxed) the hair counts
as **at rest**, which lets the frame-rate machine slow down or stop.

### 5.3 Render interpolation

Physics always runs at a fixed 60 Hz, whatever the screen does. The renderer draws between the previous and the current
physics step using `alpha` (0..1), so motion stays smooth at 30, 60 or 120 Hz.

### 5.4 How hair is drawn today (`paint/.../CreaturePainter.kt`, `creature.agsl`)

Today there are **two hair layers**. The first will be removed (see the note at the top).

1. **Shader mass** (`creature.agsl`, one GPU pass over the creature's bounding box):
   - a dense dark **mass** with radial streak texture and fake ambient occlusion (darker toward the hole);
   - **four layers of hashed hair locks** that make a soft, noise-feathered silhouette. Back layers are darker (depth),
     tips are lighter, and the upper left is lit;
   - a faint **rim glow** for dark coats, so they read on dark wallpapers;
   - the **black hole disc** on top, never posed.

   The simulation bends this silhouette through **24 rim buckets**: the painter averages how far the outer strands' tips
   have moved (radially and sideways) in each 15° slice and passes that to the shader.
2. **Strands** (Canvas lines, three batched calls): each simulated strand is smoothed with one Chaikin corner-cutting
   pass, then drawn as
   - inner-ring strands: a faint sheen over the mass;
   - outer-ring strands: dark near the root,
   - and a lighter, thinner tip section (the last third).

Draw order, back to front: **shader (mass + hole) → arms (unless the hands are over the eyes) → strands → eyes → arms
(when the hands are over the eyes)**.

---

## 6. Eyes

### 6.1 Geometry (`CreaturePainter.drawEyes`)

Each eye is an ellipse (0.94 × 1.04 of the eye radius, slightly tall), drawn inside the posed body:

- a soft dark **socket** so the eye sits in the hair;
- the **eye white**, with a lid shadow along its top;
- the **pupil** (`pupilSize` × eye radius) with a lighter iris crescent along its bottom;
- **highlights** by style: CLASSIC (one big glint upper-left, one small lower-right), SPARKLE (plus a tiny third dot),
  TWIN (two medium glints).

Expression comes from clipping the eye:

- **Upper lid**: a straight line that comes down with `open` and `squint`. `lidAngle` tilts it: + raises the inner
  corner (worried), − lowers it (annoyed).
- **Lower lid**: an oval rising from below with `lowerLid`. Above 0.8 the eye switches to a thick **`^` arc**
  (beaming).
- **Closed** (open < 16%): a soft curved line.
- **Gaze** moves the pupil up to 80% (x) / 70% (y) of its free travel and the whole eye 8% / 6% of its radius.

### 6.2 Blinks (`mood/Blinker.kt`)

Blinks are an **override layer** on top of the mood's lids (like Anki's Vector): openness × (1 − closure).

- Interval: random (exponential) around the temperament's mean (3–5 s), at least 1 s and at most 2.5 × the mean.
- Shape: close 60–80 ms (smoothstep ease), hold 20–40 ms, open 100–150 ms. SLEEPY blinks are 1.8× slower, and ANNOYED
  ones 2× slower (the flat-lidded slow blink).
- Double blinks: 12% chance normally, 20% when CURIOUS, 50% when SLEEPY, with a 120 ms gap.
- DIZZY: the right eye lags 60–120 ms behind the left (unsynced).
- PETTED and SURPRISED hold the eyes and don't blink. A boop forces one blink as an acknowledgement.

### 6.3 Saccades and glances (`mood/Saccades.kt`)

Small gaze darts are added on top of the mood's gaze:

- A new target is picked inside a disc (radius 0.35 normally, 0.18 CURIOUS, 0.2 SLEEPY, 0.1 PETTED, 0.25 SURPRISED),
  squashed vertically (eyes travel less up and down), and at least 0.12 away from the last target.
- The eye moves there on a very fast critically damped spring (ω = 45: ≈ 90% in 90 ms).
- It holds for a random (exponential) time around 1 / (`saccadeRate` × mood factor). CURIOUS ×2.5 (quick darts),
  SURPRISED ×1.5, SLEEPY ×0.4, PETTED ×0.3.
- **No leering**: a hold is 0.3–2 s, and a target near the centre (looking straight at you) is held at most 0.8 s.
- `glance(x, y)` looks at something (a new notification) for at most 1 s.
- DIZZY eyes wander in a slow Lissajous loop instead of darting.

### 6.4 Dozing

After 20 s of IDLE with no stimulus the creature becomes **drowsy**: a slow spring (ω = 2.5) closes the lids to 10% and
lowers the gaze by 0.25. Once that has settled, the frame machine goes to SLEEP (§ 9).

---

## 7. Arms (`core/.../body/Arms.kt`)

> In progress: arms will be **hidden in idle** and come out only for emotes. This describes today's always-out arms.

Each arm is a tiny two-bone limb:

```
   shoulder (pinned, inside the hair)
        ╲  upper arm (52% of armLength)
         ● elbow   ← solved by two-bone IK, always bends downward ("noodle" droop)
        ╱  forearm (48%)
      ◉ hand       ← the only thing that is animated: a spring toward a pose target
```

- **The hand** is a point on an **under-damped spring** (stiffness 260 /s², damping ratio 0.55) toward its pose target,
  so pose changes swing over with a little overshoot. Gravity makes it sag (3 × g), and phone or body acceleration
  makes it lag (0.8 ×).
- The hand can't go further than 97% of the arm's reach or closer than 35%.
- **The elbow** comes from the two-bone IK solution. Of the two answers it always picks the lower one.
- **Drawing**: one round-capped quadratic curve from the shoulder through the elbow to the hand. The shoulder half is
  drawn 1.3× thicker (taper), the hand is a round dot with a small glint, and dark coats get a light rim.

### 7.1 Poses

Each mood has one pose. A pose is a formula for the hand target, written for the right arm and mirrored for the left.
Some poses are short animations that wind down into a resting hold.

| Mood | Pose | What the hands do | Duration |
|---|---|---|---|
| CONTENT | REST | hang down and a little out, at 88% reach | held |
| HAPPY | WAVE | right hand waves (2.6 Hz wiggle) up and out; left lifts a little | 2.2 s, then 0.8 s back to rest |
| SLEEPY | RUB_EYES | right hand circles on the right eye (2.2 Hz); left hangs | 2.4 s, then droops |
| CURIOUS | REACH | the hand on the gaze side reaches toward where it looks | held |
| DIZZY | WOBBLE | both hands circle slowly (1.3 Hz), out of phase | 2.6 s, winding down |
| HUNGRY | DROOP | limp, straight down | held |
| WORRIED | COVER_EYES | hands over the lower half of the eyes (it still peeks) | held |
| ANNOYED | HUFF | hands on hips with two little bobs | 1.2 s |
| SURPRISED | FLAIL | both hands up, flailing at 5 Hz, decaying (e^(−t/0.9 s)) | ≈ 2.5 s |
| PETTED | CHEEKS | hands on its cheeks | held |
| (finger down nearby) | REACH_FINGER | the nearer hand reaches for the finger | while touching |

When the hands are near the eyes (COVER_EYES, CHEEKS, RUB_EYES), the arms are drawn **in front of** the eyes.

---

## 8. Inputs: touch, shake, tilt

All inputs reach the rig through `Creature` in body space. The platform layer converts screen pixels and sensor axes.

| Input | Rule | Result |
|---|---|---|
| **Tap (boop)** | finger down ≤ 0.3 s and moved ≤ 0.45 units | HAPPY for 1.5 s, hop + squash, a blink |
| **Three pokes** | 3 finger-downs within 1.6 s | ANNOYED for 1.2 s, huff squash, HUFF arms |
| **Slow stroke (petting)** | moved ≥ 1.8 units, held ≥ 0.35 s, speed ≤ 12 units/s | PETTED while touching, then 1.2 s more |
| **Fast drag** | faster than the petting limit | no mood; the hair combs along the finger and keeps a lean for ≈ 1.5 s |
| **Finger near a shoulder** | within 1.8 × arm reach | the nearer hand reaches for the finger |
| **Shake** | linear acceleration > 12 m/s² | SURPRISED for 1.5 s (anticipation squash, flail) |
| **Phone movement** | linear acceleration > 1.2 m/s² | wakes the sim (ACTIVE); the hair and body slosh |
| **Tilt** | gravity direction changes by > 1 m/s² | wakes the sim; the hair and hands hang toward the floor |
| **Glance** | `glance(x, y)` from the brain/platform | eyes look there ≤ 1 s |
| **Hidden** | fullscreen, call, DND, power save, hot, screen off | everything stops |

Units note: a fingertip is about three hole radii across, so the touch thresholds are small in body units.

---

## 9. Frame rate: what runs when (`core/.../frame/FrameStateMachine.kt`)

The battery strategy is to draw as few frames as possible. The best case is **zero**: in SLEEP the last frame stays on
screen.

```mermaid
stateDiagram-v2
    [*] --> IDLE
    IDLE --> ACTIVE: stimulus (shake, tilt, mood change)
    ACTIVE --> IDLE: at rest for 0.75 s
    IDLE --> SLEEP: 20 s without stimulus (drowsy), then at rest for 0.75 s
    SLEEP --> IDLE: wake (screen on, brain tick)
    SLEEP --> ACTIVE: stimulus
    IDLE --> TOUCH: finger down
    ACTIVE --> TOUCH: finger down
    SLEEP --> TOUCH: finger down
    TOUCH --> ACTIVE: finger up
    IDLE --> HIDDEN: hide reason
    ACTIVE --> HIDDEN: hide reason
    TOUCH --> HIDDEN: hide reason
    SLEEP --> HIDDEN: hide reason
    HIDDEN --> IDLE: no hide reason left
```

| State | Frames | Hair + arms sim | Face, blinks, breathing, jiggle |
|---|---|---|---|
| SLEEP | 0 fps (last frame stays) | frozen | frozen |
| IDLE | 30 fps | **frozen** | running |
| ACTIVE | 60 fps | running | running |
| TOUCH | system touch boost | running | running |
| HIDDEN | 0 fps | frozen | frozen |

**Important for animators:** in IDLE the hair and arms don't move at all. Only the face springs, blinks, saccades,
breathing and the body jiggle run. Anything that should feel alive while idle must come from those layers, or it must
wake the sim (which costs battery).

### 9.1 One frame, step by step (`Creature.step`)

```
step(dt):
  if SLEEP or HIDDEN: do nothing
  count down the transient mood (boop, petting…); when it ends, go back to the base mood
  face springs → target of the current mood            (critically damped, ω per mood)
  blinker, saccades, doze spring, breathing phase
  fixed 60 Hz loop (accumulator, max 8 steps per frame):
      body jiggle spring
      if the sim runs (ACTIVE/TOUCH): hair DFTL step, arms step
  alpha = leftover / step  (render interpolation)
  compose: face = springs + saccades + blinks + doze;  body pose = squash · jiggle · breath
  rest check → frame state machine

draw (CreaturePainter):
  rim buckets from the strand tips → shader (mass, locks, glow, hole)
  arms → strands (3 batched line calls) → eyes (inside the body pose)
```

Cost: the code estimates DFTL at about 1 µs per strand per step, so ≈ 0.25 ms per step for 240 strands. This is an
estimate, not a phone measurement. The tuner's readout shows the real per-frame CPU time on the PC.

---

## 10. Every tunable

"Seeded range" is what seeds can produce. The tuner's sliders go half a range further each way (orange = outside the
seeded range). Constants without a genome field are code constants: change them in the file named.

### 10.1 Genome: look (per creature, `seed/Genome.kt`)

| Name | Unit | Seeded range | Push it up → | Push it down → |
|---|---|---|---|---|
| `crownHeight` | hole radii | 1.9–2.5 | tall hair above the hole, hole looks low in the ball | flat top, hole near the top edge |
| `chinDepth` | hole radii | 0.55–0.95 | lots of hair under the eyes, a bottom-heavy "pear" | eyes near the bottom edge, top-heavy |
| `ballWidth` | width : height | 0.95–1.1 | wider, rounder, more "soot ball" | narrower, egg-like (auto-widened for the eyes) |
| `hairLength` | hole radii | 0.45–0.85 | long, shaggy fringe, bigger silhouette | short, tidy, neat round edge |
| `hairDensity` | 0..1 | 0.55–1 | solid, opaque fringe | wispy, see-through tips |
| `hairCurl` | 0..1 | 0–0.85 | wavy, curly locks, strands bend into arcs | dead straight, spiky |
| `hairFrizz` | 0..1 | 0.1–0.9 | messy: random lengths and directions | combed, even, can look like spokes |
| `eyeSize` | hole radii | 0.46–0.62 | big baby eyes (cuter, up to a limit) | small beady eyes, more "critter" |
| `eyeDistance` | hole radii | 1.8–2.25 | eyes lower, more hair between hole and eyes | eyes crowd the hole |
| `eyeAngle` | degrees | 26–44 | wide-set eyes (cute → alien if too wide) | close-set, "focused" or cross-eyed |
| `pupilSize` | × eye radius | 0.5–0.68 | big dark pupils, soft and young | small pupils, startled or alert |
| `highlight` | style | CLASSIC 50%, SPARKLE 30%, TWIN 20% | | |
| `armLength` | hole radii | 1.35–1.8 | long noodle arms, bigger gestures | stubby nubs |
| `armThickness` | hole radii | 0.12–0.16 | chunky, toy-like | thin, insect-like |
| `handSize` | hole radii | 0.18–0.23 | big round mitts | tiny dots |
| `armAngle` | degrees from down | 54–72 | arms come out of the sides | arms come out underneath |
| `palette` | curated list | soot, charcoal, ash, ember, cocoa, dusk, fog, … | | |

### 10.2 Genome: temperament (per creature, timing)

| Name | Unit | Seeded range | Push it up → | Push it down → |
|---|---|---|---|---|
| `stiffness` | 1/s² | 120–260 | faster, tighter wobble (√260 ≈ 16 rad/s ≈ 2.6 Hz) | slow, heavy, jelly-like wobble (√120 ≈ 1.7 Hz) |
| `damping` | ratio | 0.3–0.6 | settles fast, calm | bouncy, wobbles many times |
| `blinkMeanSec` | seconds | 3–5 | rare blinks: calm, or staring if too rare | frequent blinks: nervous or sleepy |
| `saccadeRate` | shifts/s | 0.25–0.7 | busy, darting eyes: alert or anxious | still eyes: calm, or "dead" if too low |
| `curiosity` | 0..1 | 0–1 | (not wired into motion yet) | |

### 10.3 Mood layer (`mood/MoodTargets.kt`, `Creature.kt`)

| Name | Unit | Value | Effect |
|---|---|---|---|
| Mood targets | per channel | table in § 4.2 | the pose of each emotion |
| Mood ω | rad/s | 2.5 (SLEEPY) … 18 (SURPRISED) | how fast the face blends into that mood; higher = snappier |
| `BREATH_AMPLITUDE` | fraction | 0.02 | breathing depth; > 0.04 looks like panting |
| breath period | s | 2.6–5 by mood | breathing speed |
| `JIGGLE_SCALE` | × | 1.5 | how far the jiggle moves the ball |
| `TILT_FROM_SWAY` | rad/unit | −0.4 | how much a sideways wobble tilts the body |
| `AGITATION_DECAY_SEC` | s | 1.5 | how long a fur buzz lasts after a mood change |
| `BOOP_SEC`, `SURPRISED_SEC`, `ANNOYED_SEC`, `PETTED_LINGER_SEC` | s | 1.5, 1.5, 1.2, 1.2 | how long reactions last |
| Kick sizes | /s | § 4.4 | strength of hop / squash on mood changes |
| `BodyJiggle.ACCEL_GAIN` | units/s² per m/s² | 1.2 | how much the phone's motion pushes the body |
| `MAX_OFFSET`, `MAX_SQUASH` | units, fraction | 0.35, 0.3 | limits so the body can't fly off |

### 10.4 Eyes (`Blinker.kt`, `Saccades.kt`, `CreaturePainter.kt`)

| Name | Unit | Value | Effect |
|---|---|---|---|
| close / hold / open | ms | 60–80 / 20–40 / 100–150 | blink snap; slower reads sleepy, faster reads twitchy |
| `MIN_INTERVAL_SEC` | s | 1 | no flutter |
| double-blink chance | % | 12 / 20 / 50 | more doubles = more "thinking" or drowsy |
| saccade spring ω | rad/s | 45 | eye dart speed; < 20 looks floaty and unreal |
| `MIN_HOLD_SEC` / `MAX_HOLD_SEC` | s | 0.3 / 2 | gaze hold limits |
| `MAX_CENTRE_HOLD_SEC` | s | 0.8 | eye contact limit (no leering) |
| `MIN_JUMP` | gaze units | 0.12 | the smallest visible dart |
| saccade amplitude by mood | gaze units | 0.1–0.35 | how far the eyes wander |
| `HAPPY_LOWER` | 0..1 | 0.8 | lower-lid value where the eye becomes a `^` arc |
| doze spring ω | rad/s | 2.5 | how slowly it falls asleep |

### 10.5 Hair (`DftlSolver.kt`, `HairGroom.kt`, `Creature.kt`)

| Name | Unit | Value | Push it up → |
|---|---|---|---|
| `DEFAULT_STRANDS` | count | 240 | denser, slower (≈ 1 µs per strand per step) |
| `DEFAULT_PARTICLES` | per strand | 5 | smoother bends, slower |
| `RINGS` / share | fraction | 0.2, 0.47, 0.73, 0.93 / 13–40% | where hair grows across the mass |
| `sDamp` | 0..1 | 0.9 | less swing; 0 = the old "heavy chain" FTL look |
| `groomStiffness` | 1/s² | 70 | hair snaps back to its style faster, looks stiffer |
| `drag` | 1/s | 3 | hair stops sooner, looks thicker or wet |
| `FUR_GRAVITY_GAIN` | units/s² per m/s² | 2.2 | hair hangs more when tilted |
| `FUR_ACCEL_GAIN` | same | 0.9 | more slosh when the phone moves |
| `FUR_BODY_GAIN` | same | 1.2 | more follow-through when the body bounces |
| `fingerRadius` | units | 1.0 | a wider comb |
| `COMB_GAIN` / `LEAN_GAIN` | — | 20 / 2 | how strongly a drag moves and styles the hair |
| `LEAN_RELAX_SEC` | s | 1.5 | how long a combed style stays |
| `MAX_FLATTEN` | rad | 1.1 | how flat the hair lies when the mood is low |
| `AGITATION_ACCEL` / `_HZ` | units/s², Hz | 16 / 7 | fur buzz strength and speed |
| `REST_SPEED` | units/s | 0.012 | higher = the sim sleeps sooner (saves battery, can freeze mid-motion) |
| `HOLE_R` | units | 1.04 | how close hair may get to the lens |
| `STRAND_WIDTH` | units | 0.045 | line thickness |
| `INNER_DEPTH` / `OUTER_DEPTH` | ring depth | 0.6 / 0.8 | which strands are sheen and which shape the silhouette |

### 10.6 Arms (`Arms.kt`)

| Name | Unit | Value | Push it up → |
|---|---|---|---|
| hand stiffness | 1/s² | 260 | snappier gestures |
| hand damping ratio | ratio | 0.55 | less overshoot; lower = floppy, rubbery |
| `SAG` | × g | 3 | heavier-looking hands |
| `LAG` | × | 0.8 | hands trail more behind movement |
| reach limits | × reach | 0.35–0.97 | how far the arm folds or stretches |
| `WAVE_SEC`, `RUB_SEC`, `WOBBLE_SEC` | s | 2.2, 2.4, 2.6 | how long each gesture plays |
| wave / rub / flail frequency | Hz | 2.6 / 2.2 / 5 | gesture speed |

### 10.7 Frame rate (`FrameStateMachine.kt`, `FrameState.kt`)

| Name | Unit | Value | Effect |
|---|---|---|---|
| `settleSec` | s | 0.75 | how long things must be still before dropping a state |
| `idleBeforeSleepSec` | s | 20 | how long it stays awake idle before dozing |
| IDLE / ACTIVE fps | fps | 30 / 60 | smoothness vs battery |
| `SHAKE_THRESHOLD` / `MOVE_STIMULUS` / `TILT_STIMULUS` | m/s² | 12 / 1.2 / 1 | sensitivity to the phone's movement |

---

## 11. What this rig can and can't do yet (notes for an animator)

- **Timing is mostly springs, not curves.** The face uses critically damped springs (no overshoot), the body jiggle and
  hands use under-damped springs (overshoot), and blinks use a smoothstep ease. There are no editable easing curves or
  keyframes yet. research/03 proposes a frequency / damping / response (f, ζ, r) model and a curve editor so you can
  shape timing directly.
- **One mood at a time.** Moods don't layer (you can't be "sleepy and a bit happy"), and every channel of a transition
  starts and ends together. research/03 § 4 proposes blending moods on a valence/arousal plane, with separate timing per
  channel group.
- **No anticipation in the face.** Only the body kicks (§ 4.4) provide anticipation and overshoot. Eye and lid changes
  ease straight in.
- **Poses are formulas in code.** Arm gestures are written as maths (sine waves, smoothsteps). There is no pose library
  yet that you could edit visually.
- **Idle is simple.** Idle life comes from breathing (a pure sine), blinks and saccades. There is no noise layer, no
  idle-variety system and no "fidgets". The hair and arms are frozen in IDLE to save battery.
- **The hole is a fixed circle.** The pill morph is in progress (see the top of this page).

All of these are the starting points for [research/03](research/03-procedural-animation.md).
