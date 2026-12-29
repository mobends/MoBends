---
title: Clips
description: The core:clip pose item, and the keyframe clip file format.
section: kumo-reference
order: 7
devOnly: true
---

A clip is keyframed animation, stored in its own file and played by a `core:clip` item.

## `core:clip`

```json
{
  "core:clip": {
    "animationKey": "mobends:bends/animations/biped/walk_base.json",
    "frame": { "mod": [{ "mul": ["entityLimbSwing", 0.6662] }, "clipLength"] },
    "weight": "entityLimbSwingAmount",
    "bones": ["leftLeg", "rightLeg"]
  }
}
```

| Field          | Type               | Default   | Meaning                                                                                                                                                           |
| -------------- | ------------------ | --------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `animationKey` | resource location  | required  | The clip file                                                                                                                                                     |
| `frame`        | number expression  | see below | Where in the clip it is, in the clip's own units, 0 to `clipLength`                                                                                               |
| `duration`     | number (ticks)     | none      | How long the item runs. The clip is [finished](nodes.md#nodeisfinished) once `nodeTicksElapsed` reaches it. Without one it never finishes                         |
| `weight`       | number expression  | `1`       | How much of the clip is applied (below)                                                                                                                           |
| `bones`        | list of bone names | all       | Restricts the clip to these bones. `"head.rotation"` or `"root.position"` applies only that of the bone, so what another item gives the rest of it stays as it is |

Clips take every [modifier](pose-items.md#modifiers). A clip's default `@space`
is `override`.

`@snap`, `@smoothing` and `@vectorModes` go to what the clip writes: the tracks it has, as far as
its `bones` let them through. Naming a bone it doesn't write in `@smoothing` or `@vectorModes` is a
load error: one it has no track or no keyframes for, or one its `bones` leaves out.

### `frame`

- A frame before 0 or past `clipLength` holds the first or last keyframe. A clip loops by
  wrapping its frame with `mod`.
- Inside `frame`, two extra built-ins exist:
  - `clipLength`: the clip file's `duration`, or its keyframe count − 1 if it has none.
  - `clipDuration`: the item's `duration`, when it has one.
- The default `frame`:
  - with a `duration`: `{"mul": [{"div": ["nodeTicksElapsed", "clipDuration"]}, "clipLength"]}`,
    so the clip is fitted to the duration;
  - without one: `"nodeTicksElapsed"`, one clip unit per tick.

```json
{
  "core:clip": {
    "animationKey": "mobends:bends/animations/player/sleeping.json",
    "frame": { "mod": ["nodeTicksElapsed", "clipLength"] },
    "duration": 30
  }
}
```

loops for 30 ticks, then finishes.

Common frames:

| Frame                                                           | Effect                                                                                                       |
| --------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------ |
| `{"mod": [{"mul": ["ticks", 0.1]}, "clipLength"]}`              | Loops on the global clock (every entity breathes in sync, even in a new node)                                |
| `{"mod": [{"mul": ["entityLimbSwing", 0.6662]}, "clipLength"]}` | Follows the legs: driven by distance walked, so feet never slide. `0.6662` is the rate vanilla legs swing at |
| `"entitySwingProgress"`                                         | Follows the arm swing                                                                                        |
| `"entityTicksAfterTouchdown"`                                   | A one-shot after an event (gate it with a `@when` like `{"lt": ["entityTicksAfterTouchdown", 6.67]}`)        |

### `weight`

- For a bone the clip writes **relatively** (`pre` / `post`), weight scales the rotation angle and
  the offset.
- For a bone it **replaces** (`override`), it blends from what the bone has so far this frame (from
  the layers below and the items before) to the clip, or from the rest pose where nothing has
  written the bone yet. Short of 1, that blend is written on top of what is beneath, so the bone
  smooths as it does there, unless the item gives a smoothing of its own.

Weight scales angles, which is exact for rotations about one axis. A swing mixing several axes
bends slightly at partial weights.

## Clip files

Clip files live in `assets/<namespace>/bends/animations/` and are JSON:

```json
{
  "formatVersion": 2,
  "duration": 10,
  "interpolation": "step",
  "times": [0, 2.5, 5, 10],
  "bones": {
    "rightArm": {
      "keyframes": [
        { "rotation": [0, 0, 0, 1] },
        { "rotation": [-0.2474, 0, 0, 0.9689] },
        { "position": [0, 1, 0], "rotation": [-0.3826, 0, 0, 0.9238] },
        { "rotation": [0, 0, 0, 1] }
      ]
    },
    "root": {
      "keyframes": [
        { "position": [0, 0, 0] },
        { "position": [0, -2, 0] },
        { "position": [0, -1, 0] },
        { "position": [0, 0, 0] }
      ]
    }
  }
}
```

| Key             | Required | Meaning                                                                                                                                                                                   |
| --------------- | -------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `formatVersion` | yes      | `2` (see [conventions](conventions.md#formatversion))                                                                                                                   |
| `bones`         | yes      | A map from bone name to its track, `{"keyframes": [...]}`                                                                                                                                 |
| `duration`      | no       | The clip's length in its own units: `clipLength`. Default: the keyframe count − 1                                                                                                         |
| `times`         | no       | Explicit keyframe times, ascending, in the clip's units, one per keyframe. Default: evenly spaced over the duration. For a clip meant to loop, the last keyframe coincides with the first |
| `interpolation` | no       | `"linear"` (default): blend between keyframes. `"step"`: hold each keyframe until the next                                                                                                |

A keyframe:

| Key        | Meaning                                                                                                                                                         |
| ---------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `position` | `[x, y, z]`, the bone's offset in model units. A part's is negated, so `[0, 1, 0]` lifts it; `root`'s and `center`'s are taken as they are. Left out: no offset |
| `rotation` | A quaternion `[x, y, z, w]`. Left out: no rotation                                                                                                              |

- A bone with no keyframes (an empty list, or none given) writes nothing.
- Rotations interpolate along the short way: keyframes straddling the ±180° wrap don't spin the
  long way round.
- Bone names are the subject's named parts (see [Bones](bones.md)), plus the
  entity's own `root` and `center`. Their keyframe positions are taken as they are, not negated like
  a part's, and a track of one writes only what its keyframes give: a `root` track of positions
  alone (root motion) leaves the root's rotation to the rest of the animator.
- A motion that snaps (a stumble resetting) needs two keyframes around the snap at almost the
  same time, via `times`, rather than many keyframes approximating it.
- On a server limiting resource packs, a layer playing any clip from a player's resource pack is
  untrusted.
