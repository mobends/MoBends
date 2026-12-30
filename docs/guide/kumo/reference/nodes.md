---
title: Nodes
description: The four node types, their fields, and the clocks and phases every node has.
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

| Key                                                                     | Meaning                                                                                                                            |
| ----------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| `core:pose` / `core:fallthrough` / `core:vanilla` / `core:vanilla_pose` | Its type, exactly one (below)                                                                                                      |
| `@define`                                                               | The node's definitions, read as `node.<name>` inside it ([Definitions](definitions-and-statements.md))                             |
| `@on`                                                                   | What runs when the node is entered (`enter`), every frame it is posed (`update`, fading out included) and when it is left (`exit`) |
| `@connections`                                                          | The node's own [ways out](choosing-the-node.md#connections)                                                                        |
| `@comment`                                                              | A note                                                                                                                             |

The node's name is its key in the `nodes` map.

## `core:pose`

Poses the bones with a stack of items.

| Field         | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| ------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `pose`        | The [pose stack](pose-items.md): clips and drivers, later items composing over earlier ones                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| `enterPose`   | Items evaluated once, as the node is entered, at its first tick: after its `enter` list, and before its `update` list and its `pose`, so those read what its drivers write on that frame. The bones start from there and smooth towards the node's own targets (a jump that starts crouched). It's posed on top of the layers below, as `pose` is: what it writes relatively (`pre`, `post`), an axis an `override` in it leaves out and a weighted clip build on them, and on its items before. A scale in it holds for the frame the node is entered, unless `pose` scales the part too |
| `snapOnEnter` | Bones that jump straight to the node's target on the frame it is entered                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| `smoothing`   | Smoothing per bone for what the node writes, a [smoothing map](pose-items.md#smoothing). What it leaves out gets the layer's `smoothing`                                                                                                                                                                                                                                                                                                                                                                                                                                                  |

A `core:pose` node with no items is [finished](#nodeisfinished) at once.

## `core:fallthrough`

```json
"through": {"core:fallthrough": {}}
```

Poses nothing, so the layers below show through. It takes `{}`, and has connections, definitions
and statement lists like any node. Giving it `smoothing`, `snapOnEnter` or `enterPose` is an error.

A transition into or out of a fallthrough node fades between the layer's pose and the one below.
What one side poses and the other doesn't is blended against the layers below: a full rotation,
offset, position or scale as they have it (or rest); a `pre` / `post` one as nothing.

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

The mod's repository has this one as an example pack, `misc/examples/vanilla-swim-extension`.

## `core:vanilla_pose`

```json
"theirs": {"core:vanilla_pose": {"pose": [
  {"core:rotate": {"bone": "rightForeArm", "axis": "x", "angle": -25}}
]}}
```

A `core:pose` node whose stack starts with the pose the entity's own vanilla model has this frame:
what vanilla's animation gives its parts, with whatever other mods add to it. Player Animation
Library, which Better Combat and emote mods animate the player with, poses the vanilla model, so
this is how to follow it.

Unlike with `core:vanilla`, the entity is still drawn bent. The node's own items and the layers above
build on that pose (elbows, knees, the body's twist), and transitions and a layer's `@fade` blend
into and out of it like any pose.

It takes every field of [`core:pose`](#corepose), and:

| Field   | Default                                                                      | Meaning                                                                |
| ------- | ---------------------------------------------------------------------------- | ---------------------------------------------------------------------- |
| `bones` | every bone the animator names, in any layer, its extensions' layers included | The bones it takes from the vanilla pose, `root` and `center` included |

For the shipped animators, the default is every bone that moves. List bones to follow only a part of
the pose: the built-in `mobends_pal:player` extension (26.x) has one layer per part Player Animation
Library animates, so the legs keep walking during a wave. This is its right arm's layer:

```json
{
  "@when": {"mobends:compat_pal_bone_active": ["right_arm"], "@fallback": false},
  "@fade": 2,
  "nodes": {
    "follow": {"core:vanilla_pose": {"bones": ["rightArm", "rightForeArm"]}}
  }
}
```

The example pack `misc/examples/vanilla-pose-extension` in the mod's repository follows the whole pose
instead, and bends the elbows and knees on top of it.

### What each bone gets

| Bone                                                                                                                                                                                          | What the node writes                                                                                     |
| --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------- |
| one that takes over a vanilla part (its definition's [`vanilla`](model-definitions.md#bones))                                                                                                 | Its rotation, offset and scale, as `override`: it's drawn where, and as large as, vanilla draws the part |
| one vanilla draws as a piece of an ancestor's part: a split bone's further segments (forearms, shins), a bone with boxes of its own and no part under one that has (the wolf's nose and ears) | Rest: it stays straight with that part                                                                   |
| a `core:orientation` [component](bones.md#components) (`rightHeldItem`, `leftHeldItem`)                                                                                                       | Rest, as vanilla holds the item                                                                          |
| any other bone that stands for no vanilla part (the cape, the wolf's tongue)                                                                                                                  | Nothing: the layers below decide it                                                                      |
| `root`, `center`                                                                                                                                                                              | The entity's frame as vanilla draws it ([below](#root-and-center-in-a-vanilla-pose))                     |

- **Parents are accounted for.** A body that bends at the hips, a head that doesn't turn with it and
  arms that hang from the body all end up where vanilla's (unparented) parts are.
- **At rest**, a bone keeps its own pivot, and the quarter turns its boxes are modelled by (the wolf's
  body lies along Z, vanilla's stands up and is turned down). Any other angle between the bone and its
  part at rest shows as vanilla's: vanilla's wolf tail tilts back, the definition's hangs straight.
- **A part's scale** counts from its scale at rest, and applies to the boxes and the pivot. Scale
  inherited from the parent is taken out, so stretching the arm stretches the forearm only once. Under
  a parent that is scaled unevenly and turned by anything but quarter turns, the scale is approximate.
- **With no vanilla pose to read** (in the animation lab, say), the node writes nothing and the layers
  below show through.
- **What a mod moves after the renderer turns the entity**, such as Player Animation Library's `body`
  transform, isn't part of the pose.

### `root` and `center` in a vanilla pose

The node replaces what the layers below move the entity by. The wolf's sitting lowers `root`, for
example, which would move the pose twice.

- `center` is written at rest.
- `root` turns and moves the entity as vanilla does wherever Mo' Bends draws it otherwise: a player's
  swimming tilt and shift, an iron golem's walking rock (with `undoVanillaRock`). What
  Mo' Bends does in their place is left out: the drop of a swimming player, and the definition's
  `sneakOffset` (see [`renderer`](model-definitions.md#renderer)). Dying, sleeping and
  gliding are vanilla's under any node.
- `root` blends like any bone. While a layer's `@fade` or a transition goes into or out of the node, a
  swimming player turns from the animator's pose to vanilla's tilt about one pivot, by the same weight as
  its arms.
- It's smoothed as `root` is: by its base smoothing, unless the node's `smoothing` says otherwise.
  `{"root": 0}` follows vanilla's frame as it is.
- Mo' Bends' sword trail fades out while the node has the entity's frame.
- Leave `root` and `center` out of `bones`, and the animator keeps the entity's frame. With
  `"bones": ["root"]` the node takes just the whole-body turn and shift, and leaves the limbs to the
  layers below.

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
- An animator's statement lists (and a model definition's) are outside any node: there the clocks
  read 0, `nodeFadeProgress` reads 1, and the phases and `nodeIsFinished` don't hold.
- A layer's or a machine's statement lists, selectors and connections read them of the layer's
  current node.
- The node and layer clocks advance by the ticks the frame lasted, **after** the frame is posed. A
  layer faded out with its `@when` has none: it starts over when it comes back.
- A node fading out still runs its `update` list, so a statement there can opt out with
  `"@when": {"not": ["nodeIsFadingOut"]}`.

### `nodeIsFinished`

Holds from the frame every clip of the node that has a `duration` has run it
(`nodeTicksElapsed >= duration`), on every frame after, until the node is left.

- It is not an edge. The frame it becomes true is `{"rose": ["nodeIsFinished"]}`.
- A node with no items is finished at once, and so is a `core:fallthrough` or `core:vanilla` one. A
  node whose items are all untimed never is. The pose a `core:vanilla_pose` node starts from counts as
  an untimed item.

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
entered: see [Edge triggers and entering](choosing-the-node.md#edge-triggers-and-entering).
