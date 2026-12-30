---
title: Smoothing and snapping
description: Control how quickly bones follow their targets with smoothing, vector modes and snapping.
section: kumo-tutorials
order: 10
devOnly: true
---

## Targets and bones

Remember the big idea from the [Introduction](introduction.md): the animator only
sets **targets**. Each bone then moves from where it is toward its target, taking its time. That
time is the bone's **smoothing**: how many ticks it takes to get there.

## What smoothing means

When a bone's target changes, it arrives after about **smoothing** ticks:

| Smoothing | Arrives in                     |
| --------- | ------------------------------ |
| `0`       | at once                        |
| `1`       | within a tick                  |
| `2`       | about 2 ticks                  |
| `10`      | about 10 ticks (half a second) |

High smoothing feels heavy and floaty; low smoothing feels snappy. Smoothing can't be negative.

## Setting smoothing on a node

`core:pose` takes a `smoothing` map for the bones its node writes:

```json
"sleeping": {
  "core:pose": {
    "pose": [{"core:clip": {"animationKey": "mobends:bends/animations/player/sleeping.json"}}],
    "smoothing": {"@default": 5, "head": 2}
  }
}
```

Every bone this node writes takes 5 ticks to follow, but the head 2. `@default` names the smoothing
for every bone you don't list.

## Setting smoothing on an item

Any item can carry `@smoothing` for the bones it writes. Naming a bone it doesn't write is an error:

```json
{
  "core:rotate": { "bone": "body", "axis": "x", "angle": 30 },
  "@smoothing": { "body": 2 }
}
```

Smoothings can be expressions, evaluated every frame:

```json
"@smoothing": {"rightArm": {"if": ["entityIsSprinting", 1.25, 3.33]}}
```

A layer can also set a default with its own `smoothing`. Nodes and items override it. A layer's
smoothing [stays in that layer](../reference/pose-items.md#a-layers-smoothing-stays-in-that-layer): a
bone that an upper layer writes outright doesn't take the smoothing the layers below gave it.

**Smoothing holds only while the item or node applies.** In a frame where nothing smooths a bone,
it follows its target at once, or at the base `smoothing` its
[model definition](../reference/model-definitions.md) gives it. A bone doesn't remember the
smoothing an earlier state gave it, so a state that should ease the bones it takes over says so
itself (or fades in with a `transitionDuration`).

## Per-axis smoothing for positions

For a position (`root`'s, `center`'s, or a part's offset), give one smoothing per axis. `null` leaves
that axis at its base smoothing:

```json
"@smoothing": {"root": [null, 1.67, null]}
```

Only the vertical motion of the whole model is smoothed over 1.67 ticks.

`root` and `center` have a rotation too. To smooth the two differently on an item that writes both (a
clip, say), give them apart:

```json
"@smoothing": {"root": {"rotation": 0.5, "position": [3, 1.7, 3]}}
```

## How vectors move: `@vectorModes`

The positions of `root` and `center`, and a part's offset, can move in three ways, chosen per item with
`@vectorModes`, for the bones whose position the item writes:

| Mode       | Behaviour                                     | Use it for                                                                               |
| ---------- | --------------------------------------------- | ---------------------------------------------------------------------------------------- |
| `slide`    | a tween, restarted when the target changes    | moving to a new resting place                                                            |
| `retarget` | an exponential approach, re-aimed every frame | a target that changes every frame (a bob), or a vector re-aimed on top of another writer |
| `snap`     | no smoothing at all                           | exact placement                                                                          |

```json
{
  "@when": { "lt": ["entityTicksAfterTouchdown", 6.67] },
  "core:clip": {
    "animationKey": "mobends:bends/animations/biped/kneel.json",
    "frame": "entityTicksAfterTouchdown"
  },
  "@vectorModes": { "root": "snap" }
}
```

The landing dip of the whole model is placed exactly, frame by frame, without lag.

A position written by two layers in the same frame keeps only the last write.

## Jumping straight there: `@snap`

`"@snap": true` makes the bones an item writes jump to their target this frame, past their
smoothing:

```json
{
  "core:translate": {
    "bone": "root",
    "x": 0,
    "y": { "mul": ["animator.bounce", 2.5] },
    "z": 0
  },
  "@space": "override",
  "@snap": true
}
```

(`animator.bounce` here is a live definition, `{"abs": [{"sin": [...]}]}`, as in the
[`dance-extension` example pack](../reference/types-and-extensions.md#example-packs).) Use it for motion
that is already smooth (driven by a sine, say), where smoothing would only add lag.

On a node, `enterPose` and `snapOnEnter` snap bones once, on entry (see
[Playing clips](playing-clips.md)).

## Bones nothing writes

Poses are declarative: a bone's rotation, position or scale that nothing writes in a frame goes
back to rest, at its base smoothing. A `pre` / `post` write with nothing beneath builds on rest,
never on last frame's result, so nothing drifts or spins away.

So when an extension that moves the whole body (`root`, which a mob's own animator usually leaves
alone) stops, the body eases back by itself. To put it back at once instead, give the extension a
"rest" node that writes it with `@snap`, as `dance-extension` does:

```json
"rest": {
  "core:pose": {
    "pose": [
      {"core:translate": {"bone": "root", "x": 0, "y": 0, "z": 0}, "@space": "override", "@snap": true},
      {"core:rotate": {"bone": "root", "axis": "z", "angle": 0}, "@space": "override", "@snap": true}
    ]
  }
}
```

## Try it

Make a villager's head feel heavy while it stands, and light while it walks. In an extension of
`mobends:villager`:

```json
{
  "select": [
    { "when": "entityIsStandingStill", "then": "heavy" },
    { "then": "light" }
  ],
  "nodes": {
    "heavy": {
      "core:pose": {
        "pose": [
          {
            "core:rotate": { "bone": "head", "axis": "x", "angle": 0 },
            "@space": "post"
          }
        ],
        "smoothing": { "head": 12.5 }
      }
    },
    "light": {
      "core:pose": {
        "pose": [
          {
            "core:rotate": { "bone": "head", "axis": "x", "angle": 0 },
            "@space": "post"
          }
        ],
        "smoothing": { "head": 1.43 }
      }
    }
  }
}
```

The nodes don't change the head's pose (a 0° `post` rotation), only how fast it follows. Watch a
standing villager look around: its head now drifts slowly after its gaze.

**Next:** [Replacing an animator](replacing-an-animator.md)
