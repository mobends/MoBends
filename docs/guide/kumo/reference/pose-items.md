---
title: Pose items
description: The pose stack, the modifiers every item takes, composition spaces, smoothing and mirroring.
section: kumo-reference
order: 6
devOnly: true
---

A `core:pose` (or `core:vanilla_pose`) node's `pose` is a **stack**: items evaluate in order, and
later items compose over earlier ones. An item is a [clip](clips.md) (`core:clip`) or a
[driver](drivers.md) (`core:rotate`, `core:spring`, ...). Its one key
without `@` names it and holds its own fields; the `@` keys are modifiers, the same for every item.

```json
{
  "@when": "entityIsSwinging",
  "core:clip": {
    "animationKey": "mobends:bends/animations/player/tool_arm.json",
    "frame": "entitySwingProgress"
  },
  "@snap": true,
  "@swapSides": true
}
```

## Modifiers

| Modifier       | Default                                 | Meaning                                                                                               |
| -------------- | --------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| `@when`        | always                                  | A condition. The item is skipped while it doesn't hold                                                |
| `@space`       | `override` for clips; `pre` for drivers | How the item composes with the bone's value so far (below). A clip's can be a map by bone             |
| `@smoothing`   | none                                    | Ticks each bone the item writes takes to reach its target (below)                                     |
| `@vectorModes` | `retarget`                              | How the positions the item writes move, by bone: `slide`, `retarget` or `snap` (below)                |
| `@snap`        | `false`                                 | The bones the item writes jump to their target this frame, skipping smoothing                         |
| `@mirror`      | `false`                                 | Evaluate as the left-right mirror image while the layer's mirror rule holds ([Mirroring](#mirroring)) |
| `@swapSides`   | `false`                                 | Like `@mirror`, but only the paired bones swap; rotations and offsets are kept                        |
| `@comment`     |                                         | A note                                                                                                |

`@smoothing`, `@vectorModes` and `@snap` go only to what the item writes of a bone: a `core:rotate`'s
to the rotation, a `core:translate`'s to the position, a clip's to what its tracks and its `bones`
give. A bone's **position** is its offset on a part, and its position vector on `root` and `center`.

`@smoothing` and `@vectorModes` can't name what the item doesn't write. These are load errors:

- a bone the item doesn't write: smooth a bone on the item that writes it;
- in `@smoothing`, a rotation or a position the item doesn't write (`{"head": {"position": 3}}` on a
  `core:rotate` of the head);
- in `@vectorModes`, a bone whose position the item doesn't write.

## Spaces

| `@space`   | Rotation                                                               | Idiom                                                                     |
| ---------- | ---------------------------------------------------------------------- | ------------------------------------------------------------------------- |
| `override` | Replaces the bone's rotation so far                                    | set the bone outright                                                     |
| `pre`      | Rotates in the **parent's** space, applied before the rotation so far  | turning a whole limb about the body's axes (a yaw on the head)            |
| `post`     | Rotates in the bone's **own** space, applied after the rotation so far | bending a limb about its own axes, on top of a clip (a pitch on the head) |

The player's look, after any clip that poses the head:

```json
{"core:rotate": {"bone": "head", "axis": "y", "angle": "entityHeadYaw"},   "@space": "pre"},
{"core:rotate": {"bone": "head", "axis": "x", "angle": "entityHeadPitch"}, "@space": "post"}
```

For offsets, `override` replaces and `pre` / `post` add.

A clip writes many bones, so its `@space` can also be a map by bone, with `@default` for the bones
not listed:

```json
{
  "core:clip": { "animationKey": "mobends:bends/animations/zombie/lean.json" },
  "@space": { "@default": "pre", "body": "post", "root": "override" }
}
```

A driver's `@space` is always one space; a map on one is an error. A clip without `@space` is
`override`.

Poses are declarative: beneath the first layer is the rest pose, never what an earlier frame left.
A bone written **only** relatively (`pre` / `post`) with nothing beneath it builds on rest, and a
bone nothing writes goes back to rest (see
[Compositing](layers-and-machines.md#compositing)).

## Smoothing

The animator only sets targets. Each bone moves from where it is towards its target over its
**smoothing**, in ticks: `0` arrives at once, `1` within a tick, `10` in ten. Smoothing can't be
negative.

Smoothing holds for the frames the item or node that sets it applies. In a frame where nothing
smooths a bone, the bone gets its **base smoothing**: its model definition's `smoothing`, or `0`
(at once). A bone never keeps the smoothing an earlier state gave it, so a state that should ease the
bones it takes over says so itself (or fades in, with a `transitionDuration`).

A smoothing map, in `@smoothing`, a node's `smoothing` or a layer's `smoothing`:

```json
{
  "@default": 3.33,
  "body": 2,
  "rightArm": 1.25,
  "root": [null, 1.67, null],
  "head": "node.headSmoothing"
}
```

A single number instead of a map is the smoothing for every bone written.

| Value                                  | Meaning                                                                                                                                         |
| -------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| a number                               | The smoothing for that bone, in ticks. For a position in `slide` mode, the tween's length                                                       |
| `[x, y, z]`                            | Per-axis smoothing for a position (`root`'s, `center`'s, a part's offset); `null` leaves that axis at its base smoothing                        |
| `{"rotation": …, "position": …}`       | A bone's rotation and position apart (numbers; the position one number or `[x, y, z]`): `{"root": {"rotation": 1.67, "position": [3, 1.7, 3]}}` |
| an expression (a name or an operation) | Evaluated every frame: a smoothing that changes (the player's, which eases while it falls)                                                      |
| key `@default`                         | The smoothing for every bone the item writes that isn't listed                                                                                  |

Precedence, most specific first: the item's `@smoothing`, the node's `smoothing`, the layer's
`smoothing`. A bone none of them smooths gets its base smoothing, where the layer writes it
[outright](#a-layers-smoothing-stays-in-that-layer).

- **A bone's own entry wins over `@default`**, in each of them: `{"@default": 10, "head": {"rotation": 0}}`
  snaps the head's rotation and eases its position, and every other bone, over 10 ticks.
  A layer's entry for a bone also wins over a node's `@default`.
- **A bone's rotation and position are looked up apart.** An item that smooths only the rotation
  leaves the position to the node's or the layer's smoothing.
- **Expressions are for items only.** A node's or a layer's `smoothing` is written the same way, but
  in numbers of ticks only: an expression there is a load error. An expression in an item's
  `@default` smooths every bone the item writes.

### A layer's smoothing stays in that layer

- **What a layer writes outright** (an `override` rotation, offset or position) gets the smoothing
  that layer gives it (its item's, its node's or its own), or else the bone's base smoothing. It never
  gets what the layers below smoothed the bone by, and a snap below doesn't reach a rotation written
  outright either.
- **What it writes relatively** (`pre`, `post`), and an axis an `override` leaves out, builds on what
  is beneath, its smoothing too, unless the layer gives its own.
- **A node's or a layer's `smoothing` only reaches what the node writes**, whether by a bone's entry,
  a single number or `@default`. The turn of a `root` the node only moves keeps the smoothing of the
  layer that turns it, and the other way round.
- **While a layer fades out** with its [`@when`](layers-and-machines.md#layer-when), what it writes
  smooths as the layers below do. While it fades in, it smooths as it does itself from the first
  frame, so a bone the layer doesn't smooth follows the fade at once, rather than easing after it.

## Vector modes

The positions of `root` and `center`, and the offsets of parts, can smooth in
three ways, chosen per bone by `@vectorModes`:

```json
"@vectorModes": {"root": "snap", "center": "retarget"}
```

| Mode       | Behaviour                                      | Use it for                                                                               |
| ---------- | ---------------------------------------------- | ---------------------------------------------------------------------------------------- |
| `slide`    | A tween, restarted whenever the target changes | moving to a new resting place                                                            |
| `retarget` | An exponential approach re-aimed every frame   | a target that changes every frame (a bob), or a vector re-aimed on top of another writer |
| `snap`     | No smoothing                                   | values that must be exact                                                                |

A position written by two layers in one frame keeps only the last write. Where the write below snaps
(`@snap`, a `snap` mode, `snapOnEnter`, `enterPose`), the smoothing above starts from the snapped
value. A position written below without any smoothing isn't a snap: a smoothed write above keeps
gliding from where the bone is.

## Mirroring

Author an animation for the right hand, and let the layer play it mirrored for left-handed
entities. A layer's `mirror` rule says when its mirrored items mirror, and which bones pair up:

```json
"mirror": {
  "@when": "entityIsLeftHanded",
  "pairs": [["leftArm", "rightArm"], ["leftForeArm", "rightForeArm"],
            ["leftLeg", "rightLeg"], ["leftForeLeg", "rightForeLeg"]]
}
```

| Mirror rule key | Meaning                                                           |
| --------------- | ----------------------------------------------------------------- |
| `@when`         | While it holds, the layer's `@mirror` / `@swapSides` items mirror |
| `pairs`         | Pairs of bone names that swap sides                               |

While the rule's `@when` holds, an item with `@mirror` or `@swapSides` runs on a reflection of the
pose built so far, and its result is reflected back. Reflecting twice gives back the original, so
the item's composition rules don't change. What it reads of the layers below is reflected with it,
so a weighted clip blends from the mirror image of the layers below, as it would blend from them
unmirrored.

|              | Paired bones swap | Y and Z rotations, X offsets negated         |
| ------------ | ----------------- | -------------------------------------------- |
| `@mirror`    | yes               | yes: the item's left-right mirror image      |
| `@swapSides` | yes               | no: the same motion, moved to the other side |

**Values are never negated**: every variable and expression reads the same, mirrored or not. What
an item does mirrored follows from how it is marked:

- **`@mirror`** for motion that belongs to a side: swings, clips, a head turned toward the weapon
  (`head`, Y, `-30` becomes `+30`).
- **Neither** for an item on an unpaired bone that follows a world direction. The head turned by
  `entityHeadYaw` must look where the entity looks, so it isn't mirrored.
- **`@swapSides`** for an item on a paired bone that follows a world direction: the right arm
  turned by `entityHeadYaw` becomes the left arm turned by the same angle, still pointing where
  the entity looks.
- An item that mixes the two is split into two items.

An item that sets `@mirror` or `@swapSides` in a layer without a mirror rule is a load error. A
rule with the old `negate` list is a load error too.

## Evaluation

- Items run in stack order every frame the node is posed; a driver's state outputs are written
  then, so the items after it read this frame's value.
- An item's `@when` and fields are expressions of the node's scope. Their edge triggers start
  over when the node is entered.
- A node's `enterPose` stack is evaluated once, on entry, with the same item syntax. It comes before
  the node's `update` list and its `pose`, so they read what its drivers write on that frame.
