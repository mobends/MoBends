---
title: Nodes
description: The three node types, their fields, and the clocks and phases every node has.
section: kumo-reference
order: 4
devOnly: true
---

A node is one state of a layer. Its one key without `@` is its **type**; the other keys are the
scope every node has.

```json
"walk": {
  "core:pose": {
    "pose": [ ...items... ],
    "enterPose": [ ...items evaluated once on entry... ],
    "snapOnEnter": ["body"],
    "smoothing": {"body": 2}
  },
  "@define": {"stride": {"live": {"mul": ["entityLimbSwing", 2]}}},
  "@on": {"enter": [{"set": ["layer.combo", 0]}]},
  "@connections": [{"when": "layer.bounced", "then": "jump"}]
}
```

## Keys every node has

| Key                                               | Meaning                                                                                                                            |
| ------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| `core:pose` / `core:fallthrough` / `core:vanilla` | Its type, exactly one (below)                                                                                                      |
| `@define`                                         | The node's definitions, read as `node.<name>` inside it ([Definitions](definitions-and-statements.md))           |
| `@on`                                             | What runs when the node is entered (`enter`), every frame it is posed (`update`, fading out included) and when it is left (`exit`) |
| `@connections`                                    | The node's own [ways out](choosing-the-node.md#connections)                                                      |
| `@comment`                                        | A note                                                                                                                             |

The node's name is its key in the `nodes` map.

## `core:pose`

Poses the bones with a stack of items.

| Field         | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| ------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `pose`        | The [pose stack](pose-items.md): clips and drivers, later items composing over earlier ones                                                                                                                                                                                                                                                                                                                                                               |
| `enterPose`   | Items evaluated once, when the node is entered. The bones they write snap to that pose before this frame's regular target applies, so the node then smooths away from it (a jump that starts crouched). What it poses relatively (`pre`, `post`) builds on the layers below, as `pose` does, and an axis an `override` translate or scale leaves out starts from the layers below. A scale in it holds for the frame the node is entered, unless `pose` scales the part too |
| `snapOnEnter` | Bones that jump straight to the node's target on the frame it is entered                                                                                                                                                                                                                                                                                                                                                                                                    |
| `smoothing`   | Smoothing per bone while the node is active, a [smoothing map](pose-items.md#smoothing). Unlisted bones get their base smoothing                                                                                                                                                                                                                                                                                                                          |

A `core:pose` node with no items is [finished](#nodeisfinished) at once.

## `core:fallthrough`

```json
"through": {"core:fallthrough": {}}
```

Poses nothing, so the layers below show through. It takes `{}`, and has connections, definitions
and statement lists like any node. Giving it `smoothing`, `snapOnEnter` or `enterPose` is an error.

A transition into or out of a fallthrough node fades between the layer's pose and the one below.
What one side poses and the other doesn't is blended against the layers below: a full rotation,
offset or vector as they have it; a `pre` / `post` rotation or offset as nothing.

It is how an extension lets the animation it extends show until it has something to add, but any
layer can use it.

## `core:vanilla`

```json
"theirs": {"core:vanilla": {}}
```

Hands the entity back to Minecraft. While any layer is in a `core:vanilla` node (and that layer's
`@when` holds), the entity is drawn with its vanilla model and vanilla animation, and a player's
first-person hand is vanilla too. It takes `{}` and poses nothing (`smoothing`, `snapOnEnter` and
`enterPose` are errors).

- The animator keeps running underneath, so the layer still decides its node every frame, and
  leaving the node brings the animated model back in the pose it would have had.
- The switch is immediate: the two models can't be blended.
- It is meant for extensions that bring back animations made for the vanilla model (another mod's,
  say) while a condition holds:

```json
{
  "formatVersion": 2,
  "layers": [
    {
      "@when": "entityIsInWater",
      "defaultOnEntry": "vanilla",
      "nodes": { "vanilla": { "core:vanilla": {} } }
    }
  ]
}
```

## Clocks and phases

These built-ins describe the node being evaluated and its layer.

| Built-in            | Type    | Value                                                                                                                                                                                                                                                                                                          |
| ------------------- | ------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `nodeTicksElapsed`  | number  | Ticks since the node was entered. 0 on its first frame                                                                                                                                                                                                                                                         |
| `layerTicksElapsed` | number  | Ticks since the layer was entered. It starts over when a layer with a `@when` comes back                                                                                                                                                                                                                       |
| `nodeFadeProgress`  | number  | The linear progress of the crossfade the node is part of (for a node fading out, the one out of it; for the current node, the one into it), the same on both sides: 0 when the transition starts, 1 when it ends, 1 with no crossfade running. The transition's easing applies to the blend, not to this value |
| `nodeIsFadingIn`    | boolean | The node is the layer's current node, while the crossfade into it runs                                                                                                                                                                                                                                         |
| `nodeIsActive`      | boolean | The node is the layer's current node, fully in                                                                                                                                                                                                                                                                 |
| `nodeIsFadingOut`   | boolean | The node is one the layer left, still posed while the crossfade out of it runs                                                                                                                                                                                                                                 |
| `nodeIsFinished`    | boolean | The node's timed clips are done (below)                                                                                                                                                                                                                                                                        |

- Exactly one of the three phases holds for a node being evaluated. The current node is
  `nodeIsFadingIn` or `nodeIsActive`.
- How much of a node is shown is `nodeFadeProgress` fading in, and `1 − nodeFadeProgress` fading
  out.
- Outside any node (an animator's or layer's statement lists, selectors), the clocks read 0,
  `nodeFadeProgress` reads 1 and the phases don't hold.
- The node and layer clocks advance by the ticks the frame lasted, **after** the frame is posed. A
  layer faded out with its `@when` has none: it starts over when it comes back.
- A node fading out still runs its `update` list, so a statement there can opt out with
  `"@when": {"not": ["nodeIsFadingOut"]}`.

### `nodeIsFinished`

Holds from the frame every clip of the node that has a `duration` has run it
(`nodeTicksElapsed >= duration`), on every frame after, until the node is left.

- It is not an edge. The frame it becomes true is `{"rose": ["nodeIsFinished"]}`.
- A node with no items is finished at once. A node whose items are all untimed never is.

```json
"sit_down": {
  "core:pose": {"pose": [{"core:clip": {"animationKey": "mobends:bends/animations/wolf/sitting_down.json", "duration": 8}}]},
  "@connections": [{"when": "nodeIsFinished", "then": "sit", "transitionDuration": 1}]
}
```

### Timers are functions of a clock

A value that rises from 0 to 1 over the first ticks of a node is
`{"linstep": ["nodeTicksElapsed", 0, 10]}`; a wait is `{"ge": ["nodeTicksElapsed", 80]}`. Neither
needs state.

## Interrupted crossfades stay live

A transition during a crossfade doesn't stop it. The nodes fading out form a chain, each fading
into the next and the last into the current node, and every one keeps running (its clocks, its
`update` list, its pose) until the transition out of it ends. A player who starts walking while
turning to look keeps looking around as the old node fades.

Up to three nodes fade out at once. A transition past that freezes what is on screen into one pose
and fades from it, and the nodes in it are disposed at once (their `exit` lists run).

## A node never runs twice at once

- A transition to the current node starts it over, fading from the node as it was last posed (with
  a `transitionDuration`).
- A transition back into a node that is still fading out does the same, freezing that node where
  it was.
- Either way the old node is disposed (its `exit` list runs) just before the node starts again.

## Scope lifetime

A node's scope (its definitions) is created on every entry, right before its `enter` list runs. A
node fading out keeps its scope until its crossfade ends; a node a transition leaves without a
crossfade is disposed at once, and so is one frozen into a pose (past three nodes fading out, or
started over).

Operations with a memory (`decreased`, `rose`, `fell`) written in a node start over when it is
entered: in its connections, everything its items compute (their `@when`s and their own fields),
and the layer's mirror rule.
