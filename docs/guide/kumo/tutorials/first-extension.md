---
title: Your first extension
description: Make players wave while they stand still, by adding a layer on top of the player's animation.
section: kumo-tutorials
order: 2
devOnly: true
---

## The goal

When a player stands still, they raise their right arm and wave. When they move, their usual
animation is untouched. You'll write two files and learn about extensions, layers, nodes,
selectors and transitions along the way.

## Step 1: the extension file

An **extension** adds layers on top of the animator of an entity type, instead of replacing it.
Create `assets/mypack/bends/extensions/wave.json`:

```json
{
  "formatVersion": 2,
  "id": "mypack:wave",
  "type": "mobends:player",
  "animator": "mypack:bends/animators/wave.json"
}
```

- `id` names your extension. Use your namespace, then any name.
- `type` is the entity type you are extending, by its exact id. Every mob Mo' Bends animates has a
  type of its own: `mobends:player`, `mobends:zombie`, `mobends:husk`, `mobends:creeper`, ... (see
  [all of them](../reference/types-and-extensions.md#mo-bends-own-types)). An extension of the zombie
  doesn't reach the husk; to cover both, write a second extension file, with its own `id`, for the
  same animator.
- `animator` points at the file whose layers will be added. Its form is
  `<namespace>:<path inside assets/<namespace>/>`.

## Step 2: an animator that does nothing yet

Create `assets/mypack/bends/animators/wave.json`:

```json
{
  "formatVersion": 2,
  "layers": [
    {
      "nodes": {
        "through": { "core:fallthrough": {} }
      }
    }
  ]
}
```

An animator is a list of **layers**. Each layer is in exactly one **node** at a time, and that
node decides what the layer poses. This layer has one node, `through`, of type
`core:fallthrough`, which poses nothing. The player's own animation shows through it unchanged.

Reload with the menu's **Refresh Animations** button. Nothing changes, which is what you want: the
file loads, and the extension is in place.

## Step 3: a node that poses the arm

Add a second node, `wave`, of type `core:pose`. A `core:pose` node holds a **pose stack**, a list
of items that each write something:

```json
"wave": {
  "core:pose": {
    "pose": [
      {"core:rotate": {"bone": "rightArm", "axis": "x", "angle": -165}, "@space": "override"},
      {"core:rotate": {"bone": "rightForeArm", "axis": "x", "angle": -20}, "@space": "override"}
    ]
  }
}
```

Each item is a `core:rotate` driver: it turns one bone about one axis by an angle in degrees.
`-165` about X lifts the arm up over the head. `"@space": "override"` means "this is the bone's
rotation", replacing whatever the player's animation gave it.

Notice the shape: an item is an object with **exactly one key that doesn't start with `@`**
(`core:rotate`), whose value holds its fields. Everything else on the item starts with `@`
and modifies it (`@space`). Nodes are written the same way: `core:pose` is the node's type.

## Step 4: choosing between the nodes

The layer needs to know when to be in `wave` and when in `through`. That is the job of its
**selector**, `select`, a list of branches tried in order:

```json
"select": [
  {"when": "entityIsStandingStill", "then": "wave"},
  {"then": "through"}
]
```

The first branch whose `when` holds is taken. `entityIsStandingStill` is a built-in value Mo'
Bends measures for every entity. The last branch has no `when`, so it always holds: it is the "otherwise".

## Step 5: make it wave

A raised arm isn't a wave yet. Add a third item that sways the arm sideways, in its own space
(`"@space": "post"`), by an angle that changes over time:

```json
{
  "core:rotate": { "bone": "rightArm", "axis": "z", "angle": "node.sway" },
  "@space": "post"
}
```

`node.sway` is a **definition** of the node. Declare it next to `core:pose`:

```json
"@define": {
  "sway": {"live": {"mul": [{"sin": [{"mul": ["nodeTicksElapsed", 0.5]}]}, 25]}}
}
```

Read the expression from the inside out: `nodeTicksElapsed` counts ticks since the node was
entered, times 0.5, its sine (a wave between -1 and 1), times 25. So the arm sways ±25°. A `live`
definition is recomputed every frame. You'll learn more about expressions in
[Expressions](expressions.md).

## Step 6: smooth transitions

Switching nodes is instant by default. The bones still smooth towards their new targets, but you
can ask for a proper crossfade with `transitionDuration`, in ticks (20 ticks = 1 second):

```json
"select": [
  {"when": "entityIsStandingStill", "then": "wave", "transitionDuration": 8},
  {"then": "through", "transitionDuration": 8}
]
```

Fading into or out of a `core:fallthrough` node blends against the animation below, so the arm
glides from the player's own pose up into the wave and back down.

## The whole file

```json
{
  "formatVersion": 2,
  "@comment": "Lets the player's own pose through while they move, and waves the right arm while they stand still.",
  "layers": [
    {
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
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "rightArm",
                  "axis": "z",
                  "angle": "node.sway"
                },
                "@space": "post"
              },
              {
                "core:rotate": {
                  "bone": "rightForeArm",
                  "axis": "x",
                  "angle": -20
                },
                "@space": "override"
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
  ]
}
```

Refresh and stand still. After a moment your player raises the right arm and waves. Walk, and
the arm drops back into the walk.

## What you learned

- An **extension** adds an animator's layers on top of a type's animator.
- A **layer** is in one **node** at a time. A `core:pose` node poses a stack of items.
  `core:fallthrough` poses nothing.
- A **selector** picks the node, first matching branch wins.
- `transitionDuration` crossfades between nodes.

**Next:** [Poses and drivers](poses-and-drivers.md)
