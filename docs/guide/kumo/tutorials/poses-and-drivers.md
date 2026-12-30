---
title: Poses and drivers
description: Build poses out of drivers, and learn how override, pre and post spaces combine rotations.
section: kumo-tutorials
order: 3
devOnly: true
---

## The pose stack

A `core:pose` node's `pose` is a **stack**. Items are evaluated top to bottom, and each later item
composes over what the earlier ones (and the layers below) produced. The order matters, just like
layers in an image editor.

Items come in two kinds:

- **Clips** (`core:clip`) play keyframed animation files. They get their own tutorial,
  [Playing clips](playing-clips.md).
- **Drivers** compute something every frame: a rotation, an offset, a spring, a raycast...

This tutorial covers the drivers that pose bones directly.

## Bones

A driver names the bone it writes. The player's bones are `head`, `body`, `rightArm`,
`rightForeArm`, `leftArm`, `leftForeArm`, `rightLeg`, `rightForeLeg`, `leftLeg`, `leftForeLeg`,
`cape`, plus the overlay layers (`headwear`, `rightArmwear`, ...) which follow their bones by
themselves. Every mob has its own set, listed in the [Bones reference](../reference/bones.md).

Every entity also has two bones of its own, which the whole model hangs from:

| Bone     | What it does                                                                                    |
| -------- | ----------------------------------------------------------------------------------------------- |
| `root`   | Moves the whole model, then turns it about the entity's feet                                    |
| `center` | Inside `root`: moves the whole model, then turns it about its middle (half the entity's height) |

## Rotating: `core:rotate`

```json
{ "core:rotate": { "bone": "head", "axis": "y", "angle": 30 } }
```

Turns `head` by 30° about Y. `axis` is `x`, `y` or `z` (lower case, like every fixed value in
KUMO). The model uses Minecraft's model axes: +Y points **down** and -Z points **forward**, so a
negative X angle lifts an arm forward and up.

## Spaces: override, pre and post

How a rotation combines with what the bone already has is the item's `@space`:

| `@space`   | Meaning                                                         | Use it for                                |
| ---------- | --------------------------------------------------------------- | ----------------------------------------- |
| `override` | Replace the bone's rotation                                     | setting a pose outright                   |
| `pre`      | Rotate in the **parent's** space, before the existing rotation  | turning a whole limb, e.g. the head's yaw |
| `post`     | Rotate in the bone's **own** space, after the existing rotation | bending relative to the current pose      |

Drivers such as `core:rotate` and `core:translate` default to `pre`; clips default to `override`.

A quick experiment shows the difference. Put the arm out sideways, then add a 45° turn about X:

```json
"pose": [
  {"core:rotate": {"bone": "rightArm", "axis": "z", "angle": 90}, "@space": "override"},
  {"core:rotate": {"bone": "rightArm", "axis": "x", "angle": 45}, "@space": "pre"}
]
```

With `pre`, the whole outstretched arm swings forward and back about the shoulder, as the body
sees it. Change the second item to `"@space": "post"` and reload: now the arm twists about its own
length, because X is measured in the arm's own, already-turned frame.

## Recipe: looking where the entity looks

Yaw in the parent's space, pitch in the head's own space, put after anything else that poses the
head:

```json
{"core:rotate": {"bone": "head", "axis": "y", "angle": "entityHeadYaw"}, "@space": "pre"},
{"core:rotate": {"bone": "head", "axis": "x", "angle": "entityHeadPitch"}, "@space": "post"}
```

`entityHeadYaw` and `entityHeadPitch` are the head angles vanilla passes to every model. The
heads of players, zombies and skeletons don't turn with their bodies (their model definitions say
`"inheritRotation": false`), so the parent's space here is the whole model's: the head looks where
the entity looks however the body bends, and nothing has to turn it back. For a
little body twist toward the look, add a third driver on `body`:

```json
{
  "core:rotate": {
    "bone": "body",
    "axis": "y",
    "angle": { "clamp": [{ "mul": ["entityHeadYaw", -0.1] }, -10, 10] }
  }
}
```

## Moving a bone: `core:translate`

```json
{ "core:translate": { "bone": "head", "x": 0, "y": -2, "z": 0 } }
```

Moves a bone's position by an offset, in **model units** (1/16 of a block). `y: -2` lifts the head
two pixels. By default (`pre`) this adds to what the bone already has; with `"@space": "override"`
it sets the bone's offset outright.

An axis you leave out is left alone: with `pre` / `post` it moves by nothing, and with `override`
it keeps the bone's value so far.

## Moving the whole model

`root` and `center` are moved with the same `core:translate`:

```json
{
  "core:translate": {
    "bone": "root",
    "y": { "mul": [{ "abs": [{ "sin": ["ticks"] }] }, 2] }
  }
}
```

This bounces the whole model up to two units, on top of whatever the animation below does with it.
X and Z are left out, so they don't move.

## Tilting the whole model

`root` and `center` are turned with `core:rotate` like any bone:

```json
{
  "core:rotate": { "bone": "root", "axis": "z", "angle": 10 },
  "@space": "override"
}
```

The whole mob leans 10° to its side, pivoting at its feet. Turn `center` to spin about its
middle instead, as for a somersault.

## Scaling: `core:scale`

```json
{ "core:scale": { "bone": "head", "all": 1.5 } }
```

Makes the head half again as big, and what it carries with it (a helmet, say). `x`, `y` and `z`
scale one axis of the part each, and `all` every axis you don't give. By default (`pre`) it
multiplies the part's scale; with `override` it sets it. A negative axis mirrors the part.

Scales aren't smoothed, but transitions crossfade them, so a node that scales fades in and out
like any other.

## Poses are declarative

What a frame shows depends only on what the layers write in that frame. Under the first layer is
the rest pose, never what an earlier frame left: a bone's rotation, position or scale that nothing
writes goes back to rest (at its base smoothing), and a `pre` / `post` write with nothing beneath
builds on rest. So a node that stops scaling a head lets it shrink back, and a bounce on `root`
doesn't pile up.

The flip side: a node that wants a bone held has to write it. Mobs' own animators pose their bones
every frame, so on top of them `pre` and `post` add to the animation as you'd expect.

## Try it

Make a villager tilt its head when it stands still. Write an extension for `mobends:villager` with
this layer:

```json
{
  "select": [
    {
      "when": "entityIsStandingStill",
      "then": "curious",
      "transitionDuration": 6
    },
    { "then": "through", "transitionDuration": 6 }
  ],
  "nodes": {
    "through": { "core:fallthrough": {} },
    "curious": {
      "core:pose": {
        "pose": [
          {
            "core:rotate": { "bone": "head", "axis": "z", "angle": 20 },
            "@space": "post"
          }
        ]
      }
    }
  }
}
```

Stand next to a villager: when it stops, it cocks its head to one side.

**Next:** [Expressions](expressions.md)
