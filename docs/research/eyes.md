# Eyes: research and the style shoot-out

The creature is a ball of hair around the camera hole, 60–110 dp across, so each eye is about 8–10 dp (roughly
25–30 phone px). The eyes carry almost all of the personality (Anki built Vector's whole character on a pair of
screen eyes, see research/02). This note collects what makes tiny eyes read as cute rather than creepy, then
describes the styles prototyped in `paint/.../EyePainter.kt` and how they compare. Elay picks the winner
(decisions.md, 30 Nov 2026). Until then every seed gets `EyeStyle.DEFAULT` (= `CLASSIC`).

## What the sources say

**Big eyes are the most reliable cuteness cue.** Lorenz's baby schema lists "large eyes" alongside a large head,
high forehead and small nose and mouth. In Glocker et al.'s parametrised faces, the high-schema versions (bigger
eyes among other changes) were rated cuter, within a ±2 SD cap "to preserve normal facial proportions"
([Glocker et al. 2009](https://pmc.ncbi.nlm.nih.gov/articles/PMC3260535)). A 2021 study that varied only the eyes
found large-eyed faces cuter than both original and small-eyed ones across expressions and ages
([Frontiers in Psychology 2021](https://www.frontiersin.org/articles/10.3389/fpsyg.2021.674456/full)). The hair ball
already places the eyes low and wide under a big "forehead" (the hole), so the eye *size* is the main lever left.
The genome caps it (`eyeSize` 0.46–0.62 hole radii) rather than pushing it further.

**More exposed white reads as fear or surprise.** Wide eyes with a lot of sclera on show are the fear/surprise
signal; even 7-month-olds react differently to "fearful" sclera
([UVA News on Jessen & Grossmann 2014](https://news.virginia.edu/node/135943);
[Lee, Susskind & Anderson 2013, Psychological Science](https://www.psychologicalscience.org/journals/psychological-science/0956797612464500/)).
Two consequences: a resting eye should not show a ring of white around a small pupil (the "startled stare"), and
shrinking the pupil or widening the rim is a cheap, readable *surprised* cue. PIP, TALL and OWL use that cue for
surprise only.

**Pupil size: no free lunch.** It's folk wisdom that big pupils look more attractive, but the evidence is mixed. A
2024 series of six experiments (~3,000 people) found faces with *smaller* pupils (more visible iris, brighter-looking
eyes) more attractive, and notes decades of inconsistent results
([PsyPost on the 2024 Cognition paper](https://www.psypost.org/surprising-influence-of-pupil-size-on-attractiveness-unveiled-in-new-research);
[City, University of London open-access PDF](https://openaccess.city.ac.uk/33079/8/1-s2.0-S0010027724001288-main.pdf)).
For cartoon eyes the deciding factor is legibility at size, not attractiveness. A big dark pupil (CLASSIC, GLOSSY)
looks soft and "baby" but carries little gaze information at 10 px. A small pupil in a big white (PIP) reads its
gaze from far away but drifts toward the stare if it sits dead centre.

**A highlight (catchlight) is what makes a drawn eye look alive.** Pro pipelines often use only three colours in a
stylised eye (base, shadow, highlight). The highlight sits on its own layer and should move with the lids during
blinks ([80.lv on NPR eyes](https://80.lv/articles/a-neat-technique-for-setting-up-non-photorealistic-eyes);
[Live2D community on eye motion](https://community.live2d.com/discussion/27/improving-quality-of-eye-movement)). The
Blender Studio team kept even a minimal style to "one animated highlight"
([Sprite Fright: the illusion of simplicity](https://studio.blender.org/blog/sprite-fright-the-illusion-of-simplicity)).
Every style here with a sclera or iris has a glint that is clipped by the lids, except SCREEN and LINE, whose
idiom is flat light.

**Minimal eyes can carry everything if the shape changes do the acting.** Dick Bruna on Miffy: "With two dots and a
little cross I have to make her happy, or just a little bit happy, a little bit cross or a little bit sad"
([The Vampire's Wife, quoting Bruna](https://thevampireswife.com/blogs/stuff/miffy-thats-two-dots-little-cross);
[The Conversation](https://theconversation.com/unpacking-the-magic-of-miffy-a-simply-drawn-bunny-shaped-friend-149725)).
Bruna also said those eyes were the hardest thing to draw. LINE is our take on that: bars, dashes and chevrons,
plus floating brows, since there's no lid to angle.

**Robot/screen eyes work when they're stylised, not realistic.** Comparing 16 robot eye designs, Luria, Forlizzi
and Hodgins found that more lifelike eyes raised perceived personability and fit for the home
([CMU RI, RO-MAN 2018](https://www.ri.cmu.edu/publications/the-effects-of-eye-design-on-the-perception-of-social-robots)).
Designers of expressive robot heads still pick comic-like eyes to stay out of the uncanny valley, and emotion
recognition from the eye region alone improves with more face-like features
([arXiv 2410.14337](https://arxiv.org/abs/2410.14337)). Anki's Vector eyes are a small set of interpolated
parameters (gaze, per-eye openness, squint, lids, eye spacing), with blinks stepped on their own timer
([Vector eye animation notes](https://randym32.github.io/Anki.Vector.Documentation/tools/Eye%20animation.html);
[Vector character design guide](https://randym32.github.io/Anki.Vector.Documentation/guides/Vector%20character%20design%20guide.html)).
LivingAI's EMO (a commercial desk robot) shows the same family: glowing screen eyes that squint, widen and dart
([KEYi Tech overview](https://keyirobot.com/blogs/buying-guide/inside-emo-robots-expressive-design-and-how-it-connects-with-you);
the source sells a competing robot, so take its claims loosely). Our `MoodVector` already follows the Vector
parametrisation, so every style below is driven by the same numbers.

**Eye shape shifts the read.** A vertical oval reads more alert and younger, a horizontal stretch bored or sleepy
([Tuts+ on cartoon eyes](https://design.tutsplus.com/tutorials/how-to-draw-cartoon-eyes--cms-31861)). TALL leans
on this, and SCREEN's blink squashes toward a horizontal bar.

**Blink and gaze timing (already in `:core`).** People blink about 10–25 times a minute at rest (≈17 on average),
far less when reading. Blinks last ~100–400 ms depending on the source
([eNeuro 2024 citing Bentivoglio et al. 1997](https://www.eneuro.org/content/eneuro/early/2024/02/07/ENEURO.0296-23.2024.full.pdf);
[Wikipedia: Blink](https://en.wikipedia.org/wiki/Blink)). `Blinker`'s 3–5 s mean is the calm end of human (12–20/min),
and its 60–80 ms close and 100–150 ms open sit inside that range. The "no leering" rule (Clippy's focus groups felt
leered at, research/02) is enforced by `Saccades`: no gaze target held over 2 s, under 0.8 s when looking straight
out. Styles must not undo it. That rules out heavy, half-lidded resting looks and lets OWL's narrowed eyes count
against it (below).

**Gaps.** No primary source gives a minimum pixel size for expression legibility. The real-size sheets below stand
in for that. Pixel/LED-matrix eye design wasn't sourced beyond the generic robot-face references.

## The styles

All of them share `EyePainter`'s lid machinery: openness sets the eye's open height, the upper lid is a straight
clip line (lowered and tilted by `lidAngle`: + raises the inner corners for worried, − drops them for annoyed), the
lower lid is an oval rising from below, and past `lowerLid` 0.8 the eye becomes a ^ for happy. The lid angle was
strengthened for this shoot-out (drop 0.26 → 0.3, slope 0.55 → 0.7 per unit) because worried and annoyed were
illegible at real size. That also changes CLASSIC slightly. Colours come from the palette: dark coats get light
features and light coats dark ones, so every style works on both.

| Style | Idea | How the moods show |
|---|---|---|
| **CLASSIC** (default) | The original: white disc in a soft socket, big dark pupil with a lighter iris crescent, glints per `HighlightStyle` | Lids clip the disc; ∪ when shut; ^ arcs for happy; eyeScale for curious and surprised |
| **PIP** | Big round white eyes with a small dark pupil that roams almost to the rim; one tiny glint. The most "soot-sprite" read without copying one | Gaze is obvious even at real size; surprise shrinks the pupil (more white = startle); the lid cut gives strong worried and annoyed shapes; white ∪ and ^ marks |
| **SCREEN** | Glowing rounded-rect "screen" eyes with no pupil (Vector/EMO family). The whole eye slides with the gaze, and the eye on the gaze side grows 12% for depth | Blinks squash it to a flat bar; the lower lid cuts it into a ∩ dome for happy; the lid angle cuts trapezoids; surprised grows taller. Light coats get dark screens with a glint |
| **GLOSSY** | Tall kawaii eyes: white oval almost filled by a two-tone iris (blue on cool coats, amber-brown on warm), dark pupil, big highlight, dark outline with a lash line riding the upper lid | Rich when magnified: the lash line makes worried and annoyed very clear; ∪ and ^ marks. At real size it collapses to "a blue dot with white" |
| **TALL** | White jelly-bean eyes with a tall dark pupil that slides with the gaze | Vertical shape reads alert and young; half-blinks become ∪ cups; surprise narrows the pupil |
| **LINE** | Ink marks: one vertical capsule per eye in the coat's contrast colour | Low openness (sleepy, hungry, half-blink) becomes a dash − −; happy is a sharp ^; worried and annoyed add a small floating brow. The clearest emotes at real size, but no catchlight and no "depth" |
| **OWL** | No white at all: a big gold iris (moss green on warm coats, amber on light ones) with a darker limbal ring in a dark rim; the pupil does the acting | The pupil dilates toward curious and shrinks for surprise; shut and happy marks glow in the iris colour. Striking on soot, but narrowed yellow eyes (annoyed, sleepy) read as a predator's glare: a leering risk |

### Dropped

- **BEAD** (a solid dark glossy bead with a light rim on dark coats). On soot the bead is as dark as the hair, so
  only the rim reads: at real size it's a hollow ◎ ring, which looks ghostly rather than cute. On light coats it's
  the same as CLASSIC (light palettes already get dark bead eyes there). Nothing it does isn't done better elsewhere.
- **PIXEL** (an LED matrix of 5×6 rounded pixels lit inside the lidded eye shape). With a pupil hole it read as the
  digit 0. With a lit blob it read as a block or a tooth, and surprise turned it into a diamond. At real size a
  cell is ~6 px with a 1 px gap, too coarse to shape an eye and too fine to read as "pixel art". A pixel style would
  need a much bigger creature or a font-like glyph set; it isn't worth it at this size.

Both are visible in the v3 sheet (path in the shoot-out report).

## Ranking (my recommendation)

1. **PIP.** Best contrast at real size on soot, cocoa and fog, on dark and light wallpapers. It's the only style
   where gaze direction (saccades, glances at notifications) reads from arm's length, and the lid cuts give it the
   clearest worried and annoyed among the sclera styles. The pinprick surprise is cheap and readable. Risk: the
   pupil dead-centre is the stare research warns about, but `Saccades` never holds a centre target long.
2. **CLASSIC.** The glints and iris crescent make it the most "alive" when magnified, and it still reads at real
   size. It's softer and more baby-faced than PIP (bigger pupil) but carries less gaze information. Already tuned,
   and the highlight styles give seeds variety for free.
3. **LINE.** The best emote legibility at 10 px: ^ ^, − −, brows for worried and annoyed, all unmistakable on
   every coat and wallpaper. It's the Miffy-school answer to "the eyes carry everything". It trades away the
   glint, so the creature looks more like an emoji than a creature. It's a strong option for a "minimal" theme or
   for the smallest hole sizes.

Honourable mentions: **TALL** is nearly as legible as PIP and a little younger-looking. **OWL** is the most
distinctive but needs its narrowed moods softened before it's safe from leering. **GLOSSY** is the prettiest
magnified but too detailed for the overlay. **SCREEN** is clean and robotic, which fights the furry-creature read.

A hybrid worth considering after the pick: PIP's sclera and pupil with LINE's brows for worried and annoyed at small
sizes.

## How to look at them

```bash
./gradlew :tuner:run --args="--eyes-sheet /tmp/eyes.png"            # all styles, seed 7, its own coat
./gradlew :tuner:run --args="--eyes-sheet /tmp/eyes.png --seed 42 --palette oat --coat-styles pip,line"
./gradlew :tuner:run                                                 # window: Genome → eyes picker (kept across seeds)
adb shell am start -n dev.elay.liveisland.debug/dev.elay.liveisland.CreatureLabActivity --el seed 7 --es eyes pip
```

`--eyes-sheet out.png` writes four files: `out.png` (faces magnified), `out-dark.png` and `out-light.png`
(1:1 phone px in the phone-context strip) and `out-coats.png` (`--coat-styles` × `--coats`, default
soot, cocoa, fog). The faces are fixed `MoodVector`s (each mood's target, plus half-blink, shut and a look to the
side) written into the creature's face, so the sheets don't depend on when a blink happens to land.
