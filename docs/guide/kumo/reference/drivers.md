---
title: Drivers
description: Every driver, its fields, their defaults, and its outputs.
section: kumo-reference
order: 8
devOnly: true
---

A driver is a pose item computed in code: `{"<driver>": {fields}}` plus the
[modifiers](pose-items.md#modifiers) every item takes. Some write bones, some
write state, some query the world.

| Driver                                                                                                         | Writes                | Summary                                          |
| -------------------------------------------------------------------------------------------------------------- | --------------------- | ------------------------------------------------ |
| [`core:rotate`](#corerotate)                                                                                   | a bone's rotation     | Rotate a bone about one axis                     |
| [`core:translate`](#coretranslate)                                                                             | a bone's offset       | Move a bone, or the whole model                  |
| [`core:scale`](#corescale)                                                                                     | a bone's scale        | Grow, shrink or flatten a part                   |
| [`core:accumulate`](#coreaccumulate)                                                                           | a state               | Integrate a rate, clamped                        |
| [`core:spring`](#corespring)                                                                                   | a state               | Follow a target like a mass on a spring          |
| [`core:anchor`](#coreanchor)                                                                                   | the whole model       | Hold the entity's origin at a point in the world |
| [`core:two_bone_ik`, `core:three_bone_ik`](#coretwo_bone_ik-corethree_bone_ik)                                 | a chain of bones      | Put the end of a limb on a point in the world    |
| [`core:step_turn`](#corestep_turn)                                                                             | legs, the whole model | Turn and walk on feet planted in the world       |
| [`core:raycast`](#coreraycast)                                                                                 | states                | Cast a ray through the blocks                    |
| [`core:raycast_array`](#coreraycast_array)                                                                     | states                | Cast a cone of rays, keep the best hit           |
| [`core:block_below`](#coreblock_below)                                                                         | states                | Find the block under the feet                    |
| [`core:block_gradient`](#coreblock_gradient)                                                                   | states                | Which way the ground rises round a block         |
| [`core:step_up`](#corestep_up)                                                                                 | states                | Find a step to climb ahead                       |
| [`mobends:cape`](#mobendscape)                                                                                 | the cape              | The player's cape physics                        |
| [`mobends:sword_trail`](#mobendssword_trail)                                                                   | the sword trail       | Feed the sword trail                             |
| [`mobends:spider_idle_legs`, `mobends:spider_moving_legs`](#mobendsspider_idle_legs-mobendsspider_moving_legs) | the spider's legs     | The spider's IK gaits                            |

## Driver state: `inout` and `out`

A driver writes the animator's state only where its fields say:

- **`inout`** names the state it steps (`core:accumulate`, `core:spring`).
- **`out`** maps its outputs to the states they go to: `{"groundLevel": "node.groundLevel"}`. An
  output left out isn't written.

Each is a state declared like any other (see [Definitions](definitions-and-statements.md)),
of the type the driver writes there: a **number**, unless the driver's documentation says a
**double** (a position in the world, declared `{"state": {"toDouble": [0]}}`). A state of the
other type is a load error.

The driver steps it once per frame, in pose-stack order, so the items after it read this frame's
value. The value lives where its state is declared, and the driver writes it only while its node
is posed.

```json
"@define": {"onFeet": {"state": 0}, "turnSpeed": {"state": 0}, "armLag": {"state": 0}},
"core:pose": {"pose": [
  {"core:accumulate": {"inout": "node.onFeet", "rate": {"if": ["layer.jumping", -0.15, 0.15]}, "min": 0, "max": 1}},
  {"core:step_turn": {"weight": "node.onFeet", "legs": [], "out": {"turnSpeed": "node.turnSpeed"}}},
  {"core:spring": {"inout": "node.armLag", "target": "node.turnSpeed", "stiffness": 0.12, "friction": 0.3}}
]}
```

A resource pack's file may only write state declared by a resource pack's file
(see [Who may set what](definitions-and-statements.md#who-may-set-what)).

On `core:rotate`, `core:translate` and `mobends:cape`, the item's `@smoothing`, `@snap` and
`@vectorModes` go to what the driver writes: the bone's rotation, or its position. Naming another
bone there, or the `position` of one it only rotates (`{"head": {"position": 3}}` on a `core:rotate`
of the head), is a load error. `core:scale` refuses the three, and on every other driver they do
nothing.

Points and directions are written `{"x": ..., "y": ..., "z": ...}`, each axis an expression.

## Bones and values

### `core:rotate`

```json
{
  "core:rotate": { "bone": "head", "axis": "y", "angle": "entityHeadYaw" },
  "@space": "pre"
}
```

| Field   | Type              | Meaning            |
| ------- | ----------------- | ------------------ |
| `bone`  | bone name         | The bone to rotate |
| `axis`  | `x` / `y` / `z`   | The axis           |
| `angle` | number expression | Degrees            |

Default `@space`: `pre`.

### `core:translate`

```json
{ "core:translate": { "bone": "body", "y": { "mul": ["node.bob", -1] } } }
```

```json
{
  "core:translate": {
    "bone": "root",
    "y": { "mul": ["animator.bounce", 2.5] }
  },
  "@space": "override",
  "@snap": true
}
```

| Field         | Type               | Meaning                              |
| ------------- | ------------------ | ------------------------------------ |
| `bone`        | bone name          | The bone: a part, `root` or `center` |
| `x`, `y`, `z` | number expressions | How far to move it, in model units   |

On `root` or `center` it writes that bone's position, which moves the whole model; on any other
bone it writes the part's position offset.

Default `@space`: `pre`, like every driver's. With `pre` / `post`, the offset is added, and an
axis left out moves by nothing. With `override` it replaces the bone's offset, and an axis you leave
out keeps what the bone has so far this frame (from the items before and the layers below; rest
where nothing wrote it).

On a part, the item's `@smoothing`, `@vectorModes` and `@snap` go to the offset, not the rotation.
With a `@smoothing` the offset is smoothed like a vector; without one it's applied as is, unless
the node's or the layer's `smoothing` (the bone's entry, its `position`, or `@default`) smooths it. See
[vector modes](pose-items.md#vector-modes) for how vectors smooth.

### `core:scale`

```json
{ "core:scale": { "bone": "head", "all": 1.5 } }
```

```json
{
  "core:scale": {
    "bone": "body",
    "y": { "sub": [1, { "mul": ["node.squash", 0.3] }] },
    "all": 1
  }
}
```

| Field         | Type               | Meaning                                              |
| ------------- | ------------------ | ---------------------------------------------------- |
| `bone`        | bone name          | The part to scale                                    |
| `x`, `y`, `z` | number expressions | The scale on that axis of the part; 1 is as modelled |
| `all`         | number expression  | The scale on every axis not given its own            |

Scales a part on its own axes, and with it what it carries: its child parts, a held item, its
armour.

- Default `@space`: `pre`, like every driver's. With `pre` / `post` it multiplies the part's scale,
  and an axis left out multiplies by one. With `override` it replaces it, and an axis left out keeps
  what the part has so far this frame.
- A part nothing scales is at its modelled scale, so a node that stops scaling it lets it go back.
- Scales aren't smoothed (no `@smoothing`, `@vectorModes` or `@snap`), but a transition crossfades
  them. So a scale in a node's `enterPose` holds for the frame the node is entered, unless the
  node's `pose` scales the part too: then that one wins.
- A negative axis mirrors the part. `root` and `center` can't be scaled.
- On a server that limits resource packs, an untrusted layer's scales are held within
  `maxPartScale` of the trusted one ([Resource pack limits](resource-pack-limits.md)).

### `core:accumulate`

```json
{
  "core:accumulate": {
    "inout": "node.raise",
    "rate": { "if": ["entityIsSneaking", 0.1, -0.1] },
    "min": 0,
    "max": 1
  }
}
```

| Field   | Type              | Default  | Meaning                   |
| ------- | ----------------- | -------- | ------------------------- |
| `inout` | number state      | required | The state it steps        |
| `rate`  | number expression | required | Growth per tick, any sign |
| `min`   | number            | −∞       | Lower clamp               |
| `max`   | number            | +∞       | Upper clamp               |

Steps the state by `rate × ticks this frame`, clamped, starting from wherever the state is. With
`min` 0 and `max` 1 and a rate that changes sign with a condition, it ramps up and down. Without
clamps it is a phase whose speed can change.

### `core:spring`

```json
{
  "core:spring": {
    "inout": "node.armLag",
    "target": "node.turnSpeed",
    "stiffness": 0.12,
    "friction": 0.3
  }
}
```

| Field       | Type              | Default  | Meaning                                                                             |
| ----------- | ----------------- | -------- | ----------------------------------------------------------------------------------- |
| `inout`     | number state      | required | The state it steps                                                                  |
| `target`    | number expression | required | What the value is pulled towards                                                    |
| `stiffness` | number            | `0.2`    | Pull per unit of distance, per tick². Higher is faster                              |
| `friction`  | number            | `0.4`    | Loss of velocity per tick. `2·√stiffness` settles without overshooting; less swings |

Pulls the state towards `target` like a mass on a spring, so it lags, overshoots and settles:
follow-through of limbs that hang. Its velocity is its own, at rest when the node is entered; the
value starts where its state is. (`friction` is not `@smoothing`, which every item has for the bones
it writes.)

## Placing the model in the world

### `core:anchor`

```json
{
  "core:anchor": {
    "point": { "x": "node.startX", "z": "node.startZ" },
    "weight": "node.hold",
    "out": { "positionDifference": "node.drift" }
  }
}
```

| Field                    | Type                                   | Default            | Meaning                                                                                          |
| ------------------------ | -------------------------------------- | ------------------ | ------------------------------------------------------------------------------------------------ |
| `point`                  | `{x, y, z}` double expressions, blocks | required           | The point the entity's origin is drawn at, read every frame. An axis left out follows the entity |
| `weight`                 | number expression, 0..1                | `1`                | How much of the way to the point the entity is drawn                                             |
| `out.positionDifference` | number state                           |                    | How far the entity really is from the point, in blocks, whatever the weight                      |
| `bone`                   | bone                                   | `root`             | The bone whose position it moves, in the body's frame                                            |
| `x`, `y`, `z`            | double expressions                     | `entityWorldX/Y/Z` | Where the entity's origin is                                                                     |
| `yaw`                    | number expression                      | `entityBodyYaw`    | The body's yaw, as the renderer has it                                                           |
| `unitsPerBlock`          | number                                 | `16`               | Model units per block                                                                            |

Draws the entity's origin at a point in the world, whatever the entity does meanwhile: a staged
sequence (climbing onto a block) plays out where it should while the entity's own movement gets
ahead or lags behind. The point can move along a path. One taken when the node starts is a node
constant: `{"constant": {"floor": ["entityWorldX"]}}`, the block the feet are in.
`positionDifference` is what tells a staged sequence to give up. It moves the whole model past its
smoothing, turned by the body's yaw.

### `core:two_bone_ik`, `core:three_bone_ik`

```json
{
  "core:two_bone_ik": {
    "segments": [
      { "bone": "rightArm", "pivot": [-5, -10, 0] },
      {
        "bone": "rightForeArm",
        "pivot": [-1, 4, 2],
        "bend": -1,
        "bendDirection": { "x": 0, "y": 0, "z": -1 }
      }
    ],
    "end": [0, 6, -2],
    "parents": [{ "bone": "body", "pivot": [0, 12, 0] }],
    "target": { "x": "node.hitX", "y": "node.hitY", "z": "node.hitZ" },
    "weight": { "if": [{ "gt": ["node.hitUp", 0.5] }, 1, 0] },
    "modelScale": 0.9375,
    "out": { "stretch": "node.stretch" }
  }
}
```

| Field                      | Type                                   | Default            | Meaning                                                                                                                                                                                                                                                |
| -------------------------- | -------------------------------------- | ------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `segments`                 | list                                   | required           | The chain's bones (two or three), from the one nearest the body                                                                                                                                                                                        |
| `segments[].bone`          | bone name                              |                    | The bone                                                                                                                                                                                                                                               |
| `segments[].pivot`         | `[x, y, z]` model units                |                    | Where it turns at rest: the first's in the model (or in its last parent), the others' from the one before                                                                                                                                              |
| `segments[].bend`          | `1` / `-1`                             | `1`                | Not the first. The sign the joint bends by about X: `1` brings the end round to +Z (a knee), `-1` to −Z (an elbow). It never bends the other way past its rest pose                                                                                    |
| `segments[].bendDirection` | `{x, y, z}` number expressions, world  | as posed           | Not the first. Where the joint points, the side it sticks out to. Left out, or along the line to the target, it points the way it is posed so far                                                                                                      |
| `end`                      | `[x, y, z]` model units                | required           | The point that reaches, from the last segment's pivot, at rest                                                                                                                                                                                         |
| `target`                   | `{x, y, z}` double expressions, blocks | required           | The point in the world to reach                                                                                                                                                                                                                        |
| `weight`                   | number expression, 0..1                | `1`                | Blends in from what lies beneath. At 1 the bones snap to it, so the end doesn't slide; at 0 it writes nothing (and still reports `stretch`). In between, the bones blend on top of what lies beneath, so they smooth as the layers beneath smooth them |
| `parents`                  | list of `{bone, pivot}`                | none               | The bones the chain hangs from, outermost first (a player's arms hang from its body). Pivots: the first's in the model, the others' in the one before                                                                                                  |
| `out.stretch`              | number state                           |                    | How many blocks the end falls short of the target                                                                                                                                                                                                      |
| `x`, `y`, `z`              | double expressions                     | `entityWorldX/Y/Z` | The entity's position, as the renderer has it                                                                                                                                                                                                          |
| `yaw`                      | number expression                      | `entityBodyYaw`    | The body's yaw                                                                                                                                                                                                                                         |
| `rootBone`                 | bone                                   | `root`             | The bone the whole model hangs from, applied first in the body's frame                                                                                                                                                                                 |
| `centerBone`               | bone                                   | `center`           | The bone the model hangs from inside `rootBone`, turned about `centerPivot`                                                                                                                                                                            |
| `centerPivot`              | `{x, y, z}` number expressions, blocks | the entity's own   | Where `centerBone` turns, from the feet (`centerPivotX/Y/Z`)                                                                                                                                                                                           |
| `unitsPerBlock`            | number                                 | `16`               | Model units per block                                                                                                                                                                                                                                  |
| `modelScale`               | number                                 | `1`                | The renderer's scale of the model (vanilla draws the player at 0.9375)                                                                                                                                                                                 |

- A joint is a hinge about the X axis of the segment before it, as a split's joints are, so the
  segments stay joined. Pivots are at rest, +Y down, −Z forward; a split's joint sits on its cut,
  at the hinge.
- With three segments, the joints bend about as much as each other, each pointing its own way;
  where the two ways aren't in one plane the middle segment twists about its length.
- Out of reach, the chain points at the target, as straight as it gets.
- The chain is put where the renderer draws it: from the entity's position and yaw, through the
  bones as the items before it have posed them (`rootBone`, `centerBone` and the `parents`, moved,
  turned and scaled as they are posed). So the end stays on the
  target wherever the entity is drawn, leaning or held by `core:anchor`. Write it **after** what
  moves the model, and `@snap` what it reads: a smoothed bone is drawn behind its target, and the
  end would lag with it.
- It assumes the bones have no `restRotation`, and the chain's own bones no scale.
- The example is the player's right arm: the body turns at `[0, 12, 0]`, the shoulder is vanilla's
  `[-5, 2, 0]`, so `[-5, -10, 0]` from the body; the arm's split puts the elbow at the back of the
  cut, `[-1, 4, 2]` from the shoulder; the hand's tip is `[0, 6, -2]` from the elbow.

### `core:step_turn`

Takes over which way the body faces and plants the feet in the world, turning and walking on
them.

```json
{
  "core:step_turn": {
    "weight": "node.standing",
    "legs": [
      {
        "upper": "leftLeg",
        "lower": "leftForeLeg",
        "hip": [-4, 11, 0],
        "knee": [0, 5, -3],
        "foot": [-0.5, 8, 2.5]
      },
      {
        "upper": "rightLeg",
        "lower": "rightForeLeg",
        "hip": [5, 11, 0],
        "knee": [0, 5, -3],
        "foot": [-0.5, 8, 2.5]
      }
    ],
    "out": { "turnLag": "node.turnLag", "stride": "node.stride" }
  }
}
```

**Inputs and outputs**

| Field           | Type                    | Default                        | Meaning                                                                                                                                                                                                                   |
| --------------- | ----------------------- | ------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `weight`        | number expression, 0..1 | `1`                            | Blends the driver in. At 0 it writes nothing, and the feet are placed anew under the body when it goes up again. In between, the legs blend on top of what lies beneath, so they smooth as the layers beneath smooth them |
| `legs`          | list                    | required                       | The legs (below)                                                                                                                                                                                                          |
| `yaw`           | number expression       | `entityBodyYaw`                | The yaw the body is to face                                                                                                                                                                                               |
| `x`, `z`        | double expressions      | `entityWorldX`, `entityWorldZ` | The entity's position                                                                                                                                                                                                     |
| `rotationBone`  | bone                    | `root`                         | Turns the whole model; the counter-rotation is put before what lies beneath                                                                                                                                               |
| `offsetBone`    | bone                    | `center`                       | Its position moves the whole model in the shown body's frame: the hips' dip and weight shift                                                                                                                              |
| `unitsPerBlock` | number                  | `16`                           | Model units per block                                                                                                                                                                                                     |
| `placeFromPose` | boolean                 | `false`                        | Plant a foot where the legs are drawn with it when the weight goes up from 0, rather than at rest under the body (below)                                                                                                  |
| `out`           | map                     |                                | `turnLag`, `turnSpeed`, `stepLift`, `stepImpact`, `stride` (below)                                                                                                                                                        |

**A leg** (`legs[]`): two segments.

| Field            | Default | Meaning                                                                                                          |
| ---------------- | ------- | ---------------------------------------------------------------------------------------------------------------- |
| `upper`, `lower` |         | The two bones                                                                                                    |
| `hip`            |         | The upper bone's pivot in the model (model units, +Y down, −Z forward), at rest                                  |
| `knee`           |         | The lower bone's pivot relative to the hip, at rest                                                              |
| `foot`           |         | The sole relative to the knee, at rest: the point put on the ground                                              |
| `bend`           | `1`     | `1` for a joint that bends the foot back (a knee), `-1` forward. It never bends past its rest pose the other way |

**Turning**

| Field             | Default | Meaning                                                                                            |
| ----------------- | ------- | -------------------------------------------------------------------------------------------------- |
| `turnThreshold`   | `15`    | Degrees vanilla's body yaw may get ahead of a foot before that foot steps                          |
| `maxStepAngle`    | `45`    | The most a foot turns in one step, past the shown body                                             |
| `settleAngle`     | `3`     | The next foot lifts only once the body has settled to within this many degrees of its feet         |
| `bodyStiffness`   | `0.12`  | The body turns towards the mean of its feet like a spring: stiffness per tick²                     |
| `bodyDamping`     | `0.55`  | …and damping per tick                                                                              |
| `finishThreshold` | `4`     | Within the finish window, a foot steps once it is this many degrees off, so a turn ends squared up |
| `finishWindow`    | `20`    | Ticks after a landing the finish thresholds apply                                                  |

**Stepping and walking**

| Field               | Default | Meaning                                                                                           |
| ------------------- | ------- | ------------------------------------------------------------------------------------------------- |
| `stepDuration`      | `8`     | Ticks a step takes                                                                                |
| `minStepDuration`   | `4`     | The shortest a step gets as the entity speeds up                                                  |
| `stepHeight`        | `3`     | How high a foot lifts, model units                                                                |
| `stepPause`         | `2`     | Ticks after a foot lands before the next may lift                                                 |
| `strideLength`      | `14`    | Walking: the farthest a foot travels in one step, model units                                     |
| `velocitySmoothing` | `3`     | Ticks over which the entity's velocity is smoothed before steps lead by it                        |
| `driftThreshold`    | `4`     | Model units a foot may be off its place under the body before it steps                            |
| `finishDrift`       | `1.5`   | Within the finish window, a foot this far off steps too, so a walk ends with the feet together    |
| `resetDistance`     | `16`    | A foot further than this from its place makes every foot be placed anew (a knockback, a teleport) |

**Running**

| Field                | Default     | Meaning                                                                  |
| -------------------- | ----------- | ------------------------------------------------------------------------ |
| `runSpeed`           | `0` (never) | Blocks a tick from which it runs, easing in from 80% of it               |
| `runBodyStiffness`   | `0.5`       | The body's spring while running…                                         |
| `runBodyDamping`     | `1.3`       | …and its damping                                                         |
| `runStrideLength`    | `20`        | Running stride, model units                                              |
| `runStepHeight`      | `3`         | Running foot lift, model units                                           |
| `runFacingSmoothing` | `4`         | Ticks over which the way it goes is smoothed before the body turns to it |

**The hips**

| Field         | Default | Meaning                                                                                                                              |
| ------------- | ------- | ------------------------------------------------------------------------------------------------------------------------------------ |
| `crouch`      | `0.5`   | Model units the hips are lowered by while standing, so the legs have bend to work with                                               |
| `walkCrouch`  | `1`     | Further lowering while walking, for reach, or as far as feet planted apart need                                                      |
| `crouchDrop`  | `1`     | Ticks over which the hips ease down into the walking crouch (they ease back up over 6)                                               |
| `impactDepth` | `1.5`   | How far the hips dip when a foot lands, model units                                                                                  |
| `impactTime`  | `2.5`   | Ticks after landing at which the dip is deepest                                                                                      |
| `weightShift` | `1`     | Model units the hips shift over the planted feet while one is up                                                                     |
| `weightRoll`  | `0`     | Degrees the whole model rolls over the planted feet while one is up, about the entity's origin on the ground, through `rotationBone` |

**The stance**

| Field              | Type              | Default | Meaning                                                                                                           |
| ------------------ | ----------------- | ------- | ----------------------------------------------------------------------------------------------------------------- |
| `spread`           | number expression | `0`     | Model units each foot stands out from under its hip at rest, read every frame                                     |
| `stagger`          | number expression | `0`     | Model units the +X feet stand ahead (towards −Z) and the −X feet behind, read every frame; negative the other way |
| `followRoot`       | boolean           | `false` | The legs reach as far down as `rootBone` lowers the whole model, so the feet stay on the ground (below)           |
| `rootBone`         | bone              | `root`  | The bone `followRoot` reads: `root` or `center`                                                                   |
| `rootTicks`        | number            | `0`     | Ticks over which that lowering is eased in, to match the root's own smoothing; 0 is at once                       |
| `beneathTurnTicks` | number            | `0`     | Ticks over which a turn of the whole model beneath the driver is eased in (below); 0 takes it as it is            |

**Outputs** (all scaled by the weight):

| Output       | Meaning                                                                                               |
| ------------ | ----------------------------------------------------------------------------------------------------- |
| `turnLag`    | Degrees vanilla's body yaw is ahead of the shown one: what a head posed by `entityHeadYaw` has to add |
| `turnSpeed`  | Degrees per tick the shown body turns                                                                 |
| `stepLift`   | 0..1 as the stepping foot rises, negative for a foot on the −X side                                   |
| `stepImpact` | Peaks at 1, `impactTime` ticks after a landing. Quick landings add up smoothly                        |
| `stride`     | Model units the +X feet are ahead of the −X feet, halved: what an arm swing follows                   |

**How it behaves**

- **Turning.** Vanilla turns a standing mob's body smoothly towards its head. The driver instead
  keeps the yaw the body is _shown_ at, turns the model back from vanilla's yaw to it through
  `rotationBone`, and plants the feet. When vanilla's yaw gets `turnThreshold` ahead of a foot,
  that foot steps (at most `maxStepAngle` past the shown body, re-aimed while it rises), the leg on
  the side of the turn first. The body follows like a spring once the foot is down; the next foot
  lifts once the body has settled to within `settleAngle`.
- **Walking.** The foot left behind by the moving body steps to where it will be under the body
  once it has landed and stood half its time, judged by the smoothed velocity, so it lands as far
  ahead as it lifts behind. Walking, feet don't wait for the body to settle. The faster it goes,
  the shorter the steps and pauses, so a foot travels at most `strideLength` a step; a step in the
  air hurries when a planted foot is about to leave its leg's reach.
- **Running** (at `runSpeed` or faster). The body turns the way it goes instead of waiting for its
  feet, on the stiffer `run*` spring; steps lengthen to `runStrideLength` with no pause and lift
  `runStepHeight`. Only one foot is up at a time, so there is no moment with both off the ground.
  The speed is smoothed apart from the direction, so a mob swinging round keeps running. A hurried
  step never takes less than 60% of `minStepDuration`: faster than that, the planted foot drags
  rather than the feet flickering.
- **The IK** turns the leg to where its foot points, then swings it onto the foot; the bones snap
  to it at full weight. It assumes the legs have no `restRotation`.
- **The hips** are lowered by `crouch`, dip by `impactDepth` after a landing, and shift
  `weightShift` over the planted feet, through `offsetBone`; the legs keep the feet on the ground.
  The offset is written turned back by whatever lies beneath in the rotation bone, so a
  counter-rotation there doesn't carry the hips off.
- **A stance.** As `spread` and `stagger` change, the feet step to their new places once they are
  far enough off: the player's sword stance stands wider. With `followRoot`, a lowered stance or a
  landing's dip keeps the feet on the ground. It reads the root as the layers before the driver put
  it, so an extension after it doesn't steer the legs. A stance that turns the whole model side-on
  beneath the driver, in `rotationBone`, is followed too: the feet stay planted as it turns, and
  `beneathTurnTicks` eases the turn in from where the model is drawn when the driver comes in.
- **`placeFromPose`.** A foot is planted where the legs are drawn with it when the weight goes up
  from 0, and the feet step back under the body as after a landing: a mob that walks by a clip and
  stands on its feet (the villager) settles from wherever the walk left its legs. It reads the legs
  as they are drawn (smoothed, as of the last frame), so whatever poses them as the mob stops, a
  stand node say, doesn't matter. It takes them to hang from hips `crouch` lower, as they do from
  then on, so a walk that lowers the whole mob by as much (the leaning zombie's) is taken over
  without a jump.
- **Usage.** Run it in its own layer with an accumulator that goes up while the mob is on the
  ground, so a jump shows beneath it and the body turns back to vanilla's yaw while it plays. The
  items after it can read its outputs to make the upper body react: `iron_golem.json` does it with
  springs.

## Querying the world

These run every frame their node is posed, in pose-stack order, so the items after them read this
frame's result. World positions are doubles; declare their states with
`{"state": {"toDouble": [0]}}`.

### `core:raycast`

```json
{
  "core:raycast": {
    "from": {
      "x": "node.handX",
      "y": { "add": ["node.blockY", 1.75] },
      "z": "node.handZ"
    },
    "direction": { "y": -1 },
    "distance": 1.5,
    "out": {
      "hitX": "node.hitX",
      "hitY": "node.hitY",
      "hitZ": "node.hitZ",
      "normalY": "node.hitUp"
    }
  }
}
```

| Field       | Type                                   | Default  | Meaning                                                                     |
| ----------- | -------------------------------------- | -------- | --------------------------------------------------------------------------- |
| `from`      | `{x, y, z}` double expressions, blocks | required | Where the ray starts                                                        |
| `direction` | `{x, y, z}` number expressions         | required | Which way it goes, any length                                               |
| `distance`  | number expression                      | required | How far, in blocks                                                          |
| `liquids`   | boolean                                | `false`  | Stop at water and lava                                                      |
| `debug`     | boolean                                | `false`  | Draw the ray over the world                                                 |
| `out`       | map                                    |          | `hitX`, `hitY`, `hitZ` (doubles); `normalX`, `normalY`, `normalZ` (numbers) |

Cast as vanilla casts one for the crosshair: through the blocks' own shapes, past those that don't
collide (grass, flowers), and through liquids unless `liquids`. The hit is where it hit; the
normal is which way the face it hit looks, a unit vector along an axis. **A miss** gives the end of
the ray as the hit and a zero normal, so `{"gt": ["node.hitUp", 0.5]}` reads "it found a top to
stand on".

### `core:raycast_array`

`core:raycast`'s fields, plus:

| Field     | Type                           | Default | Meaning                                                                         |
| --------- | ------------------------------ | ------- | ------------------------------------------------------------------------------- |
| `count`   | integer, 1–64                  | `16`    | How many rays                                                                   |
| `spread`  | number, degrees                | `15`    | From `direction` to the edge of the cone                                        |
| `surface` | `{x, y, z}` number expressions | none    | Only hits on surfaces facing this way (within 60°) count. `{"y": 1}` keeps tops |

Casts a spread of rays in the same pattern every frame: the first along `direction`, each next one
a little further out, turning round it by the golden angle, the last at the cone's edge. Of the
rays that hit (on a matching surface), it keeps the one closest to `direction`, with
`core:raycast`'s outputs. Where none count, the outputs are a miss along `direction`.

### `core:block_below`

| Field      | Type              | Default  | Meaning                                                                      |
| ---------- | ----------------- | -------- | ---------------------------------------------------------------------------- |
| `distance` | number expression | required | How far below the feet the block's top may be, blocks                        |
| `solid`    | boolean           | `false`  | Only blocks something collides with count (not water, tall grass or a torch) |
| `out`      | map               |          | `blockX`, `blockY`, `blockZ` (doubles); `found` (1 or 0)                     |

Looks down the column the entity is in, from the block its feet are in (on a block's top, the one
under it), for the first block whose top is no more than `distance` below the feet. Where it finds
none, the block is the one the feet are in and `found` is 0. Without `solid`, any block but air
counts.

### `core:block_gradient`

| Field   | Type                           | Default  | Meaning                                                                          |
| ------- | ------------------------------ | -------- | -------------------------------------------------------------------------------- |
| `at`    | `{x, y, z}` double expressions | required | The block in the middle (from `core:block_below`); any point in it will do       |
| `solid` | boolean                        | `false`  | As `core:block_below`'s                                                          |
| `out`   | map                            |          | `gradientX`, `gradientY`, `gradientZ`, `normalX`, `normalY`, `normalZ` (numbers) |

Looks at the 3×3×3 blocks round `at`; the blocks that count lean the surface away from them, as a
plane fitted through them would. The **normal** is which way the ground faces (straight up on flat
ground). The **gradient** is the way up it, the direction of quickest ascent: zero on flat ground,
pointing at a step beside one; its length is the sine of the slope. Where nothing round the block
counts (or it is buried), every output is zero. It sees a step only next to the middle block.

### `core:step_up`

| Field       | Type                        | Default  | Meaning                                                                                                  |
| ----------- | --------------------------- | -------- | -------------------------------------------------------------------------------------------------------- |
| `direction` | `{x, z}` number expressions | required | Which way to look, across the ground. `{"x": "entityMotionX", "z": "entityMotionZ"}` is the way it walks |
| `distance`  | number expression           | required | How far to look, blocks                                                                                  |
| `height`    | number expression           | required | How tall the entity is: the room it needs on the step                                                    |
| `solid`     | boolean                     | `false`  | As `core:block_below`'s                                                                                  |
| `debug`     | boolean                     | `false`  | Draw the search                                                                                          |
| `out`       | map                         |          | `found` (1 or 0); `stepX`, `stepY`, `stepZ` (doubles); `faceX`, `faceZ` (numbers)                        |

Goes along `direction` column by column, up to `distance`. The first column with a block at the
height of the feet is the step; one whose ground is gone first (a drop) ends the search. The step
counts if it is one block up, with `height` blocks of room on it and room above the entity's head
to rise. `faceX` / `faceZ` is the way into the step's near face (one is ±1, the other 0), the face
the search went through, so walking into a ledge at an angle it is still the ledge's face. **Where
it finds none it writes only `found`**, so the others keep the last step found. The iron golem
looks ahead with it as it walks, and climbs when it jumps close to the last step it found.

### Debug drawing

With `"debug": true`, `core:raycast` and `core:raycast_array` draw their rays over the world,
through blocks and the model:

| Colour | Meaning                                                                                |
| ------ | -------------------------------------------------------------------------------------- |
| green  | the hit that is the output, with a cross where it hit and a cyan tick along the normal |
| yellow | `core:raycast_array`'s other hits                                                      |
| red    | hits on a surface facing the wrong way                                                 |
| grey   | misses, their whole length                                                             |

`core:step_up` draws its search half a block above the feet: green up to a step, red up to a block
it can't climb, grey where it found nothing. A paused game keeps the last frame's drawing.

## Mo' Bends content drivers

### `mobends:cape`

```json
{ "mobends:cape": {} }
```

| Field  | Default | Meaning         |
| ------ | ------- | --------------- |
| `bone` | `cape`  | The cape's bone |

Vanilla's chasing-position cape physics, written as the cape's rotation, for any player. Its ripple
is the entity's `capeWave` component. The cape follows over 2 ticks, unless the item's
`@smoothing` or `@snap` say otherwise.

### `mobends:sword_trail`

```json
{ "@when": "entityIsSwinging", "mobends:sword_trail": { "resetOnEnter": true } }
```

| Field            | Default | Meaning                                                                     |
| ---------------- | ------- | --------------------------------------------------------------------------- |
| `add`            | `true`  | Feed the trail with the current arm pose                                    |
| `resetOnEnter`   | `false` | Clear the trail when the node is entered                                    |
| `resetEachFrame` | `false` | Clear the trail on every frame the item is evaluated (gate it with `@when`) |
| `velocity`       | none    | `[x, y, z]`: a velocity offset fed with each point                          |

Writes no bones. Feeds the entity's `swordTrail` component, if it has one; trails are drawn only
while the client's `showSwordTrail` option is on.

### `mobends:spider_idle_legs`, `mobends:spider_moving_legs`

The spider's inverse-kinematics gaits, sharing the feet planted in the entity's `legs` component.

`mobends:spider_idle_legs`: the feet stay planted, step back to a neutral spot when stretched too
far, and the front pair feels the ground now and then.

| Field                                          | Default           | Meaning                                                                                               |
| ---------------------------------------------- | ----------------- | ----------------------------------------------------------------------------------------------------- |
| `groundLevel`                                  |                   | Vertical bob of the body (positive pushes the body up), model units                                   |
| `bodyX`, `bodyZ`                               |                   | Horizontal sway of the body the legs compensate for                                                   |
| `kneelDuration`, `kneelAmplitude`, `kneelLead` | `10`, `4`, `0`    | Landing bounce over that many ticks after touchdown                                                   |
| `liftHeight`                                   | `4`               | How high a foot lifts while it steps                                                                  |
| `feelInterval`, `feelDuration`                 | `100`, `10`       | Every `feelInterval` ticks of the entity's life, for `feelDuration` ticks, the feeling legs reach out |
| `feelLimbs`                                    | `[6, 7]`          | Which legs feel                                                                                       |
| `feelX`, `feelZ`, `feelSpeed`                  | `0`, `1.5`, `0.2` | Where and how fast they reach                                                                         |
| `reset`                                        |                   | A state that, non-zero when the node starts, re-plants every foot under the body, and is cleared      |
| `out.groundLevel`                              |                   | The computed ground level                                                                             |

`mobends:spider_moving_legs`: each leg swings between two yaw angles and two stretch distances on
a shared clock, put on the ground by the leg IK.

| Field                         | Default    | Meaning                                                                                                                 |
| ----------------------------- | ---------- | ----------------------------------------------------------------------------------------------------------------------- |
| `swing`                       |            | The gait clock in radians (limb swing scaled, or the crawl progress)                                                    |
| `groundLevel`                 |            | Vertical bob of the body                                                                                                |
| `kneelDuration`               | none       | Optional landing bounce length                                                                                          |
| `kneelAmplitude`, `kneelLead` | `3`, `0.2` | The bounce's size and lead                                                                                              |
| `liftHeight`                  | `4`        | How high a foot lifts at the top of its step                                                                            |
| `startSpeed`                  | `0.1`      | The first time the gait plays, its legs ease in: a ramp from 0 to 1 at this rate per tick, the legs' smoothing 1 / ramp |
| `limbs`                       |            | Eight entries, one per leg: `phase` (radians, `0`), `minDist` (`10`), `maxDist` (`20`), `minRot` (`0`), `maxRot` (`0`)  |
| `reset`                       |            | As above                                                                                                                |
| `out.groundLevel`             |            | The computed ground level                                                                                               |

See `mobends:bends/animators/spider.json` for both in use.
