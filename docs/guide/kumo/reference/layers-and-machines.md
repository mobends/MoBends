---
title: Layers & machines
description: Every key of a layer and a machine, and how layers composite.
section: kumo-reference
order: 3
devOnly: true
---

A **layer** is a state machine of nodes. Each frame it picks its current node, poses it, and
composites the pose onto what the layers before it produced. A **machine** groups nodes that
belong together (the sword's moves) inside a layer, with a selector and connections of its own.
A layer is the outermost machine, with a few extra keys.

```json
{
  "@when": { "not": ["entityIsRiding"] },
  "@fade": 4,
  "smoothing": { "body": 2 },
  "mask": { "mode": "exclude_only", "excludedParts": ["head"] },
  "mirror": {
    "@when": "entityIsLeftHanded",
    "pairs": [["leftArm", "rightArm"]]
  },
  "@define": { "jumping": { "live": { "not": ["entityIsOnGround"] } } },
  "@functions": {},
  "@on": { "update": [] },
  "select": [{ "when": "layer.jumping", "then": "jump" }, { "then": "stand" }],
  "@connections": [],
  "defaultOnEntry": "stand",
  "nodes": {
    "stand": { "core:fallthrough": {} },
    "jump": { "core:pose": { "pose": [] } }
  },
  "machines": {}
}
```

## Layer keys

| Key                            | Default        | Meaning                                                                                                                                                       |
| ------------------------------ | -------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `@when`                        | always         | A condition. The layer is posed while it holds; when it stops, the layer fades out and is left, and when it holds again it starts over ([below](#layer-when)) |
| `@fade`                        | `0`            | Ticks the layer takes to fade in and out with its `@when`, eased in and out. 0: at once                                                                       |
| `smoothing`                    | none           | Default [smoothing](pose-items.md#smoothing) for the bones the layer writes. Nodes and items override it. Numbers only, no expressions      |
| `mask`                         | all bones      | Which bones the layer may write (below)                                                                                                                       |
| `mirror`                       | none           | The [mirror rule](pose-items.md#mirroring) its `@mirror` / `@swapSides` items follow                                                        |
| `@define`, `@on`, `@functions` |                | The layer's scope: `layer.` names, its statement lists and functions ([Definitions & statements](definitions-and-statements.md))            |
| `nodes`                        |                | The layer's nodes, a map by name ([Nodes](nodes.md))                                                                                        |
| `machines`                     |                | The layer's machines, a map by name                                                                                                                           |
| `select`                       |                | The [selector](choosing-the-node.md#selectors)                                                                                              |
| `@connections`                 |                | [Connections](choosing-the-node.md#connections) out of any of its nodes                                                                     |
| `defaultOnEntry`               | the first node | Where the layer goes when it is entered and its selector chooses nothing                                                                                      |

## Machine keys

A machine (an entry of `machines`) takes the same keys as a layer except the layer-only ones
(`@when`, `@fade`, `smoothing`, `mask`, `mirror`):

| Key                            | Meaning                                                                                              |
| ------------------------------ | ---------------------------------------------------------------------------------------------------- |
| `nodes`, `machines`            | Its members, maps by name. Machines nest                                                             |
| `select`                       | Its selector, choosing among its own members                                                         |
| `@connections`                 | Connections out of any node inside it                                                                |
| `defaultOnEntry`               | One of its own nodes or machines; by default its first node, or its first machine if it has no nodes |
| `@define`, `@on`, `@functions` | Its scope: `machine.` names                                                                          |

- **Names are unique per layer.** Every node and machine of a layer has a name of its own,
  whatever machine it is in.
- **A machine has no clock and no phases.** The layer crossfades between nodes, never between
  machines. A machine that needs a clock keeps one as `machine.` state advanced in its `update`
  list.
- **A machine's scope is created on every entry**, so its definitions start over each time, and
  is disposed once the last of its nodes has faded out.
- The layer is in one node at a time, and so in every machine around that node.

How layers and machines pick their node is covered in
[Choosing the node](choosing-the-node.md).

## Compositing

A layer has no compositing mode of its own: each item it poses composes with what the layers
before produced by its own [`@space`](pose-items.md#spaces). An `override` item
replaces the bone; a `pre` or `post` one adds to it. A clip, which writes many bones, can give
each bone its own space:

```json
{
  "core:clip": { "animationKey": "mobends:bends/animations/zombie/lean.json" },
  "@space": { "@default": "pre", "body": "post", "root": "override" }
}
```

A layer's smoothing stays in that layer: see
[Smoothing](pose-items.md#a-layers-smoothing-stays-in-that-layer).

`mode` and `additiveSpace` are no longer layer keys; writing either is an error.

Poses are declarative: what a frame shows depends only on what the layers write in that frame.
Beneath the first layer is the rest pose (no rotation, no offset, a scale of one), never what an
earlier frame left. A bone's rotation, position or scale that nothing writes goes back to rest, at
the bone's base smoothing, and a relative write with nothing beneath it builds on rest. A node that
wants a bone held writes it.

A value that isn't a finite number (a division by zero, say) puts the bone at rest too: its
rotation, or that axis of its offset, position or scale.

## `mask`

```json
"mask": {"mode": "include_only", "includedParts": ["mouth"]}
```

| Key             | Meaning                                                                                                        |
| --------------- | -------------------------------------------------------------------------------------------------------------- |
| `mode`          | Required. `include_only`: only the listed bones may be written. `exclude_only`: every bone but the listed ones |
| `includedParts` | With `include_only` (required): the bones the layer may write                                                  |
| `excludedParts` | With `exclude_only` (required): the bones the layer may not write                                              |

## Layer `@when`

```json
{ "@when": "entityIsSneaking", "@fade": 3 }
```

- **When it stops holding**, the layer fades out over `@fade` ticks and is left: its nodes,
  machines and the layer itself are disposed (their `exit` lists run), and it writes nothing. A
  `core:vanilla` node in it doesn't count.
- **When it holds again**, the layer starts over, as on the animator's first frame (its scope,
  its clocks, its choice of node), and fades in.
- **The fade** is against the layers below, as a transition fades a bone one side doesn't pose.
  While the layer fades out its nodes keep running, and smoothing and snapping follow what is
  fading in (the layers below).
- **While it fades in**, the layer smooths as it does itself from the first frame, so a bone it
  doesn't smooth follows the fade at once rather than easing after it.

## Trust

On a server that limits resource packs, a layer is **untrusted** when the file declaring it is
from a player's resource pack, or when any clip its nodes play is. Untrusted layers have their
offsets clamped; see [Resource pack limits](resource-pack-limits.md).
