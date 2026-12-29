---
title: Playing clips
description: Play keyframed animation files, loop them, drive them by distance or events, and chain them with nodeIsFinished.
section: kumo-tutorials
order: 7
devOnly: true
---

## When to use a clip

Drivers are great for procedural motion: a sway, a look, a bob. For hand-crafted motion with many
bones moving together (a jump, a sword slash, a sit-down) you want **clips**: keyframed
animations stored as files in `bends/animations/`.

## The clip file

A clip lists bones, each with keyframes:

```json
{
  "formatVersion": 2,
  "duration": 10,
  "bones": {
    "rightArm": {
      "keyframes": [
        { "rotation": [0, 0, 0, 1] },
        { "rotation": [-0.7071068, 0, 0, 0.7071068] },
        { "rotation": [0, 0, 0, 1] }
      ]
    },
    "body": {
      "keyframes": [
        { "position": [0, 0, 0] },
        { "position": [0, 1, 0] },
        { "position": [0, 0, 0] }
      ]
    }
  }
}
```

- `rotation` is a quaternion `[x, y, z, w]`. `[0, 0, 0, 1]` is no rotation, and
  `[-0.7071068, 0, 0, 0.7071068]` is -90° about X.
- `position` is an offset in model units.
- Either may be left out of a keyframe: no offset, no rotation.
- `formatVersion` is required and is `2`, like in every other KUMO file.
- `duration` (optional) is the clip's length in its own units. Without it, the length is the
  keyframe count − 1, one unit per keyframe.
- `times` (optional) gives every keyframe an explicit time, in the clip's units, instead of spacing
  them evenly. Use it for a sudden snap: two keyframes at almost the same time.
- `interpolation` is `"linear"` (the default, blending between keyframes) or `"step"`, which holds
  each keyframe until the next.

Keyframes that cross the ±180° wrap interpolate the short way. Bone names are the model's bones,
plus `root` and `center`, the bones the whole model hangs from. A `root` track of positions alone
moves the whole model (root motion) and leaves its rotation to the rest of the animator.

You'll usually export clips from an animation tool rather than writing quaternions by hand, but
it's good to know what's inside.

## Playing a clip: `core:clip`

```json
{ "core:clip": { "animationKey": "mypack:bends/animations/raise_arm.json" } }
```

With no other fields, the clip plays at one unit per tick from the moment the node is entered,
then holds its last keyframe. Clips default to `"@space": "override"`, so they replace what the
bones had.

A clip's fields:

| Field          | Meaning                                                                             |
| -------------- | ----------------------------------------------------------------------------------- |
| `animationKey` | the clip file                                                                       |
| `frame`        | where in the clip it is, an expression in the clip's units, 0 to `clipLength`       |
| `duration`     | how long the item runs, in ticks. The clip is fitted to it, and the node can finish |
| `weight`       | how much of the clip is applied, 0..1                                               |
| `bones`        | only these bones are written                                                        |

## Looping

Inside `frame` you can read `clipLength`. To loop, wrap the frame with `mod`:

```json
{
  "core:clip": {
    "animationKey": "mobends:bends/animations/biped/stand.json",
    "frame": { "mod": [{ "mul": ["ticks", 0.1] }, "clipLength"] }
  }
}
```

This plays the stand clip at 0.1 units per tick, forever. Using `ticks` means every entity breathes
in sync. Use `nodeTicksElapsed` to start from the beginning each time the node is entered.

## A walk that follows the feet

Drive the walk by **distance walked**, not by time, and the feet never slide. `entityLimbSwing`
is how far the legs have swung; `0.6662` is the rate vanilla's legs swing at:

```json
{"core:clip": {"animationKey": "mobends:bends/animations/biped/walk_base.json",
               "frame": {"mod": [{"mul": ["entityLimbSwing", 0.6662]}, "clipLength"]}}},
{"core:clip": {"animationKey": "mobends:bends/animations/biped/walk_swing.json",
               "frame": {"mod": [{"mul": ["entityLimbSwing", 0.6662]}, "clipLength"]},
               "weight": "entityLimbSwingAmount"}, "@space": "post"}
```

The walk is split into the part that's always there (`walk_base`) and the swing, weighted by how
fast the entity walks, so a slow walk swings less.

### How weight works

For a bone the clip writes **relatively** (`pre` / `post`), weight scales the angle and offset.
For a bone it **overrides**, weight blends from what the bone has so far this frame to the clip. A
weight of 0.5 is halfway between the animation below and the clip.

## Timed clips and `nodeIsFinished`

Give a clip a `duration` in ticks and the clip is stretched to fit it:

```json
{
  "core:clip": {
    "animationKey": "mypack:bends/animations/sitting_down.json",
    "duration": 8
  }
}
```

Once every timed clip of a node has run its duration, the node is **finished**: the built-in
`nodeIsFinished` holds. Chain nodes with it in a **connection**, a way out of a node:

```json
"sit_down": {
  "core:pose": {"pose": [{"core:clip": {"animationKey": "mypack:bends/animations/sitting_down.json", "duration": 8}}]},
  "@connections": [{"when": "nodeIsFinished", "then": "sit", "transitionDuration": 1}]
}
```

A clip's `frame` and `duration` combine. `{"mod": ["nodeTicksElapsed", "clipLength"]}` with
`"duration": 30` loops for 30 ticks, then the node finishes. Inside such a `frame` you can also read
`clipDuration`.

A clip without a `duration` never finishes. A node with no items at all is finished at once.

## One-shots on an event

For something that follows an event Mo' Bends counts (a landing, an attack), use the counter as the
frame, while it's small:

```json
{
  "@when": { "lt": ["entityTicksAfterTouchdown", 6.67] },
  "core:clip": {
    "animationKey": "mobends:bends/animations/biped/kneel.json",
    "frame": "entityTicksAfterTouchdown"
  }
}
```

For the first 6.67 ticks after landing, the kneel plays, then the item switches off. A frame past
the clip's end holds the last keyframe, so the `@when` decides when to let go.

## Starting a node in a pose

`enterPose` is a second stack, evaluated **once** when the node is entered. Its bones snap there,
and the node's own pose then smooths away from it. A jump that starts crouched, then extends:

```json
"jump": {
  "core:pose": {
    "enterPose": [{"core:clip": {"animationKey": "mobends:bends/animations/biped/jump_enter.json"}}],
    "pose": [{"core:clip": {"animationKey": "mobends:bends/animations/biped/jump.json"}}]
  }
}
```

`"snapOnEnter": ["body"]` instead snaps the listed bones straight to the node's own pose on entry.

## Try it

Reuse Mo' Bends' own kneel clip to make a zombie bob when it lands after a fall. In an extension
for `mobends:zombie`:

```json
{
  "formatVersion": 2,
  "layers": [
    {
      "select": [
        {
          "when": { "lt": ["entityTicksAfterTouchdown", 6.67] },
          "then": "land"
        },
        { "then": "through", "transitionDuration": 4 }
      ],
      "nodes": {
        "through": { "core:fallthrough": {} },
        "land": {
          "core:pose": {
            "pose": [
              {
                "core:clip": {
                  "animationKey": "mobends:bends/animations/biped/kneel.json",
                  "frame": "entityTicksAfterTouchdown",
                  "bones": [
                    "body",
                    "leftLeg",
                    "rightLeg",
                    "leftForeLeg",
                    "rightForeLeg"
                  ]
                }
              }
            ]
          }
        }
      }
    }
  ]
}
```

**Next:** [Sequences and combos](sequences-and-combos.md)
