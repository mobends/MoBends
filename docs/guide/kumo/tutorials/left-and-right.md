---
title: Left and right
description: Author an animation for the right hand once and let KUMO mirror it for left-handed entities.
section: kumo-tutorials
order: 9
devOnly: true
---

## The problem

Players can be left-handed (an option in vanilla's skin settings), and so can mobs. A sword slash
written for the right arm looks wrong when the sword is in the left hand. You don't want to write
everything twice.

## The mirror rule

Give the layer a `mirror` rule. It says **when** to mirror, and which bones **pair up**:

```json
"mirror": {
  "@when": "entityIsLeftHanded",
  "pairs": [["leftArm", "rightArm"], ["leftForeArm", "rightForeArm"],
            ["leftLeg", "rightLeg"], ["leftForeLeg", "rightForeLeg"]]
}
```

Then mark the items that depend on the hand. The rule alone changes nothing: only marked items
mirror.

## `@mirror`: the item's mirror image

```json
{
  "core:clip": {
    "animationKey": "mobends:bends/animations/player/slash_up.json",
    "frame": "entityTicksAfterAttack"
  },
  "@mirror": true
}
```

While the rule's `@when` holds, this item plays as its left-right mirror image: paired bones swap,
and Y and Z rotations and X offsets are negated. The right arm's slash becomes the left arm's slash,
swinging the other way.

Use `@mirror` for motion that **belongs to a side**: swings, clips, a head turned toward the weapon
(head Y `-30` becomes `+30`).

## `@swapSides`: same motion, other side

```json
{
  "core:rotate": {
    "bone": "rightArm",
    "axis": "y",
    "angle": "entityHeadYaw"
  },
  "@swapSides": true
}
```

Only the paired bones swap; rotations and offsets are kept as they are. The right arm turned by the
head's yaw becomes the left arm turned by the **same** angle, so it still points where the entity
looks.

Use `@swapSides` for an item on a **paired** bone that follows a **world direction**.

## Neither: things that follow the world

```json
{
  "core:rotate": { "bone": "head", "axis": "y", "angle": "entityHeadYaw" },
  "@space": "pre"
}
```

The head must look where the entity looks, left-handed or not. Leave it unmarked.

## Choosing, at a glance

| The item...                                                                             | Mark it                 |
| --------------------------------------------------------------------------------------- | ----------------------- |
| is a motion that belongs to a side (a slash, a clip, a lean toward the weapon)          | `@mirror`               |
| is on a paired bone, following a world direction (an arm aiming where the entity looks) | `@swapSides`            |
| is on an unpaired bone, following a world direction (the head's look)                   | nothing                 |
| mixes the two                                                                           | split it into two items |

## Values are never negated

Mirroring changes the **bones and the result**, never your expressions. `entityHeadYaw` reads the
same in a mirrored item as anywhere else. The mirror is applied around the item: KUMO reflects the
pose built so far, runs the item, and reflects the result back. Reflecting twice gives back the
original, so how the item composes (`override`, `pre`, `post`) doesn't change.

An item marked `@mirror` or `@swapSides` in a layer without a `mirror` rule is an error when the
animator loads.

## Try it

Extend the wave from [Your first extension](first-extension.md) so left-handed
players wave with their left arm. Add a rule to the layer and mark the three items:

```json
{
  "mirror": {
    "@when": "entityIsLeftHanded",
    "pairs": [
      ["leftArm", "rightArm"],
      ["leftForeArm", "rightForeArm"]
    ]
  },
  "select": [
    {
      "when": "entityIsStandingStill",
      "then": "wave",
      "transitionDuration": 8
    },
    { "then": "through", "transitionDuration": 8 }
  ],
  "nodes": {
    "through": { "core:fallthrough": {} },
    "wave": {
      "core:pose": {
        "pose": [
          {
            "core:rotate": {
              "bone": "rightArm",
              "axis": "x",
              "angle": -165
            },
            "@space": "override",
            "@mirror": true
          },
          {
            "core:rotate": {
              "bone": "rightArm",
              "axis": "z",
              "angle": "node.sway"
            },
            "@space": "post",
            "@mirror": true
          },
          {
            "core:rotate": {
              "bone": "rightForeArm",
              "axis": "x",
              "angle": -20
            },
            "@space": "override",
            "@mirror": true
          }
        ]
      },
      "@define": {
        "sway": {
          "live": {
            "mul": [{ "sin": [{ "mul": ["nodeTicksElapsed", 0.5] }] }, 25]
          }
        }
      }
    }
  }
}
```

Switch **Main Hand** to Left in Options → Skin Customization: the wave moves to the left arm.

**Next:** [Smoothing and snapping](smoothing.md)
