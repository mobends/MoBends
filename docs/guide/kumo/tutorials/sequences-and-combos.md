---
title: Sequences and combos
description: Use connections, machines and edge triggers to build sequences that depend on where the layer is coming from.
section: kumo-tutorials
order: 8
devOnly: true
---

## What a selector can't say

A selector decides from the entity's state **right now**. Some things depend on where the layer is
coming from:

- a sword combo's next slash depends on which slash just played,
- a "stand up" clip only plays after "sit",
- a jump should start over when the entity bounces.

For these, nodes have **connections**: their own ways out.

## Connections

A node's `@connections` is a list written like selector branches:

```json
"sit_down": {
  "core:pose": {"pose": [{"core:clip": {"animationKey": "mypack:bends/animations/sitting_down.json", "duration": 8}}]},
  "@connections": [{"when": "nodeIsFinished", "then": "sit", "transitionDuration": 1}]
}
```

Each connection has a `when`, a `then` (any node or machine of the layer), and optionally
`transitionDuration`, `transitionEasing` and `do` (statements run when it fires). A connection to
the node the layer is already in restarts it, which is how a jump bounces into another jump.

## A sit-down sequence

Let's make a player sit down when they sneak and stay still for two seconds, sit while they keep
sneaking, and stand up when they let go:

```json
{
  "select": [
    {
      "when": { "not": ["entityIsSneaking"] },
      "then": "through",
      "transitionDuration": 4
    }
  ],
  "nodes": {
    "through": {
      "core:fallthrough": {},
      "@connections": [
        {
          "when": {
            "and": ["entityIsStandingStill", { "ge": ["nodeTicksElapsed", 40] }]
          },
          "then": "sit_down",
          "transitionDuration": 4
        }
      ]
    },
    "sit_down": {
      "core:pose": {
        "pose": [
          {
            "core:clip": {
              "animationKey": "mypack:bends/animations/sitting_down.json",
              "duration": 8
            }
          }
        ]
      },
      "@connections": [
        { "when": "nodeIsFinished", "then": "sit", "transitionDuration": 1 }
      ]
    },
    "sit": {
      "core:pose": {
        "pose": [
          {
            "core:clip": {
              "animationKey": "mobends:bends/animations/player/sitting.json"
            }
          }
        ]
      }
    }
  }
}
```

Walk through what happens:

1. Not sneaking: the selector picks `through`.
2. Sneaking: the selector chooses nothing (its only branch doesn't hold), so the layer stays where
   it is. `through`'s connection waits for 40 ticks of standing still and fires.
3. `sit_down` plays its 8-tick clip; when it's finished, its connection moves to `sit`.
4. Releasing sneak: the selector leads somewhere else (`through`), and that wins.

One catch: `through`'s `nodeTicksElapsed` counts from when the layer entered `through`, not from
when you started sneaking. That's good enough to try. The combo below shows how to react to the
exact moment something happens.

## The order each frame

Every frame, before posing, the layer decides:

1. **Selectors first**, from the layer inwards. The first one that leads somewhere else wins.
2. **Otherwise, connections**: the current node's, then those of the machines around it, from the
   innermost out. The first one that holds fires.

So a selector always overrides a connection. Use the selector for "this matters whatever is
happening" and connections for "next step in the sequence".

## Machines

Nodes that belong together can be grouped in a **machine**. A machine has its own `nodes`,
`select`, `@connections`, `defaultOnEntry`, `@define` and `@on`, so a sequence keeps its logic
and its state to itself. A machine's connections lead out of **any** node inside it.

The layer's selector picks the machine by name, just like a node:

```json
"select": [{"when": {"mobends:attack_action": ["sword"]}, "then": "sword"}, {"then": "through"}],
"machines": {
  "sword": {"nodes": {"sword_idle": {"core:fallthrough": {}}}}
}
```

(The full `sword` machine follows below.)

When the layer enters a machine, the machine's selector chooses where to go inside it. If it
chooses nothing, the machine's `defaultOnEntry` node is used (its first node when left out).

## Reacting to the moment: edge triggers

To start a slash on each new attack, you need "an attack started **this frame**". Three
operations remember their argument from the previous frame:

| Operation                | Holds on the frame...              |
| ------------------------ | ---------------------------------- |
| `{"rose": [cond]}`       | the condition turns true           |
| `{"fell": [cond]}`       | the condition turns false          |
| `{"decreased": [value]}` | the value is lower than last frame |

`entityTicksAfterAttack` drops to 0 on every counted swing, so
`{"decreased": ["entityTicksAfterAttack"]}` is the edge of an attack. (It also catches swings
that keep going while you hold the button, which `rose` on `entityIsSwinging` would miss.)

Each place you write an edge trigger keeps its own memory, and that memory starts over when its
scope starts. To share one memory between several conditions, put it in a `live` definition: it
is computed once per frame and every reader sees the same value.

## A sword combo

```json
"machines": {
  "sword": {
    "defaultOnEntry": "sword_idle",
    "@define": {
      "attacked": {"live": {"decreased": ["entityTicksAfterAttack"]}},
      "combo": {"state": 0}
    },
    "@on": {
      "update": [{"@when": {"gt": ["entityTicksAfterAttack", 20]}, "set": ["machine.combo", 0]}]
    },
    "select": [{"when": {"ge": ["entityTicksAfterAttack", 10]}, "then": "sword_idle"}],
    "@connections": [
      {"when": {"and": ["machine.attacked", {"eq": ["machine.combo", 0]}]}, "then": "slash_up", "do": [{"set": ["machine.combo", 1]}]},
      {"when": {"and": ["machine.attacked", {"eq": ["machine.combo", 1]}]}, "then": "slash_down", "do": [{"set": ["machine.combo", 2]}]},
      {"when": {"and": ["machine.attacked", {"eq": ["machine.combo", 2]}]}, "then": "slash_up", "do": [{"set": ["machine.combo", 1]}]}
    ],
    "nodes": {
      "sword_idle": {"core:fallthrough": {}},
      "slash_up": {
        "core:pose": {"pose": [{"core:clip": {"animationKey": "mobends:bends/animations/player/slash_up.json", "frame": "entityTicksAfterAttack"}}]}
      },
      "slash_down": {
        "core:pose": {"pose": [{"core:clip": {"animationKey": "mobends:bends/animations/player/slash_down.json", "frame": "entityTicksAfterAttack"}}]}
      }
    }
  }
}
```

How it plays:

- The machine's selector only names `sword_idle`, after 10 ticks without attacking. While a slash
  plays (the first ten ticks), it chooses nothing, so the slash holds.
- Each new attack fires the connection matching the current `machine.combo` and moves the counter
  along with its `do` list.
- The `update` statement resets the counter once 20 ticks pass without attacking.
- `machine.combo` starts over at 0 whenever the layer enters the machine, because a machine's scope
  is created on every entry.

## What runs, in order

When a transition happens: the transition's own `do`, then each machine entered (its definitions and
`enter` list, then its selector), and last the node entered (its definitions and `enter` list). The
new node poses on the same frame, so a change shows immediately.

The `exit` lists of what it leaves run before all of that if it has no crossfade. With a
`transitionDuration`, they run when the crossfade ends, as the old node keeps running until then. So
don't use an `exit` list to tell other layers that something is over: set it in the next node's
`enter` list. The full order is in
[Choosing the node](../reference/choosing-the-node.md).

**Next:** [Left and right](left-and-right.md)
