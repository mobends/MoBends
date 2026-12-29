---
title: Choosing states
description: Use selectors to pick a layer's node by priority, crossfade between nodes, and control what each layer may write.
section: kumo-tutorials
order: 5
devOnly: true
---

## A selector is a priority list

Most of a layer's job is picking one node out of many by the entity's state: asleep beats
riding, riding beats swimming, swimming beats jumping, jumping beats walking. A selector says
exactly that, in order:

```json
"select": [
  {"when": "entityIsSleeping", "then": "sleeping"},
  {"when": "entityIsRiding", "then": "riding"},
  {"when": {"not": ["entityIsOnGround"]}, "then": "jump"},
  {"when": "entityIsStandingStill", "then": "stand"},
  {"then": "walk"}
]
```

The first branch whose `when` holds wins. Because the branches are tried in order, each one only
needs its own condition. The `stand` branch doesn't have to say "and not jumping": if the entity
were jumping, an earlier branch would already have won.

The layer only moves when the selector leads **somewhere else**. As long as it keeps choosing the
current node, the layer stays there and the node keeps its clock running.

## Nested branches

A branch's `then` can be a list of branches of its own:

```json
"@define": {
  "jumping": {"live": {"or": [{"not": ["entityIsOnGround"]}, {"lt": ["entityTicksAfterTouchdown", 1]}]}}
},
"select": [
  {"when": "entityIsSleeping", "then": "sleeping"},
  {"when": "layer.jumping", "then": [
    {"when": {"core:is_flying": []}, "then": "flying"},
    {"then": "jump"}
  ]},
  {"when": "entityIsStandingStill", "then": "stand"},
  {"then": "walk"}
]
```

Once a branch is taken, the choice is made **inside it**. If nothing in its list holds, the
selector chooses nothing rather than going on to the branches after it.

`layer.jumping` is a live definition of the layer, declared in its `@define` so the condition has a
name. More on that in [Remembering things](remembering-things.md).

## Transitions

Any branch can carry a transition:

```json
{
  "when": "entityIsStandingStill",
  "then": "stand",
  "transitionDuration": 4,
  "transitionEasing": "ease_out_quad"
}
```

- `transitionDuration` is the crossfade length, in ticks.
- `transitionEasing` shapes it: `linear`, `ease_in_quad`, `ease_out_quad`, `ease_in_out_quad` (the
  default), or the steeper `ease_in_cubic`, `ease_out_cubic` and `ease_in_out_cubic`.

If a new transition starts in the middle of a crossfade, the old one keeps going: the nodes fading
out keep running (a head looking around keeps looking) until they have faded, so nothing ever pops
or freezes.

In a nested list, inner branches take the transition of the branch around them unless they set
their own.

## Holding on: the dead band

What if a mob should start walking above 0.02 blocks per tick, but only stop below 0.01? In
between, it should keep doing whatever it was doing. Leave out the last `then`:

```json
"select": [
  {"when": {"gt": ["entityXZSpeed", 0.02]}, "then": "walk"},
  {"when": {"lt": ["entityXZSpeed", 0.01]}, "then": "stand"}
]
```

Between the two speeds no branch holds, the selector chooses nothing, and the layer stays where it
is. No flickering between `walk` and `stand` at the threshold.

## Nodes that pose nothing

Two node types pose nothing at all:

- **`core:fallthrough`** lets the layers below show. You used it in your first extension. A
  transition into or out of it fades against the layers below.
- **`core:vanilla`** hands the entity back to Minecraft: while a layer is in it, the entity is drawn
  with its vanilla model and animation. The switch is immediate (the two models can't be
  blended), and the animator keeps running underneath, so leaving the node brings the animated
  model back where it would have been.

Here is a whole extension that makes players swim the vanilla way:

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

## Turning a layer off: `@when`

A layer's `@when` is a condition. While it doesn't hold, the layer writes nothing. Above, the layer
exists only while the player is in water.

When the condition stops holding, the layer is left, and when it holds again it starts over from
scratch. By default that happens at once. Give the layer a `@fade` (ticks) to fade it in and out
instead:

```json
{ "@when": "entityIsSneaking", "@fade": 3 }
```

The layer has no selector, so where does it start? A layer that has nothing to choose goes to its
`defaultOnEntry` node, which is its first node when left out. Writing it out makes the intent
clear.

## Writing only some bones: `mask`

A layer can be restricted to some bones:

```json
"mask": {"mode": "include_only", "includedParts": ["head"]}
```

Nothing this layer's items write to other bones gets through. The opposite is
`{"mode": "exclude_only", "excludedParts": ["head"]}`. Masks let you reuse a full-body clip for
just its arms, say.

## Adding instead of replacing

A layer's items compose with what the layers beneath produced, each by its own `@space`. A clip
defaults to `override` and replaces what's beneath; give it `pre` or `post` and it adds its pose
on top instead. Drivers like `core:rotate` already default to `pre`, so a layer of them adds:

```json
{
  "nodes": {
    "breathe": {
      "core:pose": {
        "pose": [
          {
            "core:rotate": {
              "bone": "body",
              "axis": "x",
              "angle": { "mul": [{ "sin": [{ "mul": ["ticks", 0.15] }] }, 2] }
            }
          }
        ]
      }
    }
  }
}
```

A clip writes many bones, so its `@space` can be a map by bone, with `@default` for every bone not
listed:

```json
{
  "core:clip": { "animationKey": "mobends:bends/animations/zombie/lean.json" },
  "@space": { "@default": "pre", "body": "post", "root": "override" }
}
```

Layers like these are handy for variations that should apply whatever the base animation is doing.

## Try it

Make chickens look up at the sky while they are in the air (falling off a ledge), and look
normal otherwise:

```json
{
  "formatVersion": 2,
  "layers": [
    {
      "select": [
        {
          "when": { "not": ["entityIsOnGround"] },
          "then": "look_up",
          "transitionDuration": 3
        },
        {
          "then": "through",
          "transitionDuration": 6,
          "transitionEasing": "ease_out_quad"
        }
      ],
      "nodes": {
        "through": { "core:fallthrough": {} },
        "look_up": {
          "core:pose": {
            "pose": [
              {
                "core:rotate": {
                  "bone": "head",
                  "axis": "x",
                  "angle": -50
                },
                "@space": "override"
              }
            ]
          }
        }
      }
    }
  ]
}
```

Point an extension at it with `"type": "mobends:chicken"` and push a chicken off a cliff.

**Next:** [Remembering things](remembering-things.md)
