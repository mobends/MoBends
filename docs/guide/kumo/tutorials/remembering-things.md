---
title: Remembering things
description: Name values with definitions, keep state across frames, change it with statements, and add follow-through with accumulators and springs.
section: kumo-tutorials
order: 6
devOnly: true
---

## Expressions never change anything

An expression computes a value from what it reads, every frame, and forgets it. That keeps
animators predictable, but sometimes you need memory: a combo counter, a ramp that eases in, the
yaw a turn started from. In KUMO, memory lives in **definitions**, and only **statements** and
some **drivers** change it.

## Definitions

Every scope (the animator, a layer, a machine, a node) can declare definitions in its `@define`:

```json
"@define": {
  "startYaw": {"constant": "entityBodyYaw"},
  "combo":    {"state": 0},
  "stride":   {"live": {"mul": ["entityLimbSwing", 2]}}
}
```

There are three kinds:

| Kind       | Computed                                     | Changes                         |
| ---------- | -------------------------------------------- | ------------------------------- |
| `constant` | once, when its scope is created              | never                           |
| `state`    | its initial value, when its scope is created | by `set` statements and drivers |
| `live`     | once per frame, when first read              | follows what it reads           |

A definition's type is its value's: `{"state": 0}` is a number state, `{"state": false}` a
boolean, `{"state": {"toDouble": [0]}}` a double.

## Names carry their scope

You read a definition by its **scoped name**:

| Prefix      | Where it lives                                                                                          |
| ----------- | ------------------------------------------------------------------------------------------------------- |
| `node.`     | the node it's written in                                                                                |
| `machine.`  | the innermost machine around where it's written                                                         |
| `layer.`    | the layer it's written in                                                                               |
| `animator.` | the whole animator, shared by every layer                                                               |
| `entity.`   | the mob's model definition (read-only for most uses, see [Animating a new mob](animating-a-new-mob.md)) |

There's no looking up through enclosing scopes: `layer.combo` is the layer's, period. If the layer
doesn't declare `combo`, it's an error. What two scopes share goes on the smallest scope around both:
the layer for its nodes, the animator for its layers.

## When scopes start over

A node's scope is created **every time the node is entered**, and disposed when it is left. So
`node.startYaw` above notes the body yaw at the moment the node starts, and a node state starts
from its initial value on each entry. A machine's starts over on every entry into it. A layer's lasts
as long as the layer: if it has an `@when`, the scope is disposed once the layer has faded out, and
starts over when it comes back. What has to survive that goes on the animator.

## Statements: `@on`

A scope's `@on` holds lists of statements to run at certain moments:

```json
"@on": {
  "enter":  [{"set": ["layer.combo", 0]}],
  "update": [{"@when": {"gt": ["entityTicksAfterAttack", 20]}, "set": ["layer.combo", 0]}],
  "exit":   []
}
```

- `enter` runs when the scope is created, right after its definitions take their values.
- `update` runs every frame the scope exists, including while a node fades out.
- `exit` runs when the scope is disposed.

A statement is `{"set": ["<state>", <value>]}`, with an optional `@when`. A statement may set a
state of its own scope or of a scope around it: a node can set its layer's states, but not the
other way round.

`update` runs once per **frame**, not per game tick. If you count or integrate, scale by
`ticksPerFrame` (the ticks the frame lasted, 0 while paused):

```json
"update": [{"set": ["layer.timer", {"add": ["layer.timer", "ticksPerFrame"]}]}]
```

## Ramps: `core:accumulate`

Often you want a value that goes up while something holds and back down when it doesn't. That's
`core:accumulate`, a driver that steps a state by a rate per tick, clamped:

```json
"@define": {"raise": {"state": 0}},
"core:pose": {
  "pose": [
    {"core:accumulate": {"inout": "node.raise", "rate": {"if": ["entityIsSneaking", 0.1, -0.1]}, "min": 0, "max": 1}},
    {"core:rotate": {"bone": "rightArm", "axis": "x", "angle": {"mul": ["node.raise", -90]}}}
  ]
}
```

While sneaking, `node.raise` climbs 0.1 per tick to 1 (ten ticks), and back down when you stop.
The arm follows. `inout` names the state the driver steps. Drivers run in pose-stack order, so the
items after it read this frame's value.

Back to the wave from [Expressions](expressions.md): accumulate the phase
instead of multiplying the clock, and the speed can change smoothly:

```json
"@define": {"phase": {"state": 0}},
"core:pose": {
  "pose": [
    {"core:accumulate": {"inout": "node.phase", "rate": {"lerp": [0.5, 1, {"linstep": ["nodeTicksElapsed", 0, 60]}]}}},
    {"core:rotate": {"bone": "rightArm", "axis": "z", "angle": {"mul": [{"sin": ["node.phase"]}, 25]}}, "@space": "post"}
  ]
}
```

## Follow-through: `core:spring`

`core:spring` pulls a state toward a target like a mass on a spring. It lags behind, overshoots
and settles, which is what makes limbs feel like they have weight:

```json
"@define": {"headLag": {"state": 0}},
"core:pose": {
  "pose": [
    {"core:spring": {"inout": "node.headLag", "target": "entityMotionY", "stiffness": 0.2, "friction": 0.3}},
    {"core:rotate": {"bone": "head", "axis": "x", "angle": {"mul": ["node.headLag", 60]}}, "@space": "post"}
  ]
}
```

When the mob lands, its head nods and wobbles back. `stiffness` is how hard the spring pulls (per
tick²). `friction` is how fast it loses speed (per tick). 2 × √stiffness settles without
overshooting. Less than that swings.

## Functions

When you write the same expression with different inputs, declare a **function** in a scope's
`@functions` (the animator, a layer or a machine):

```json
"@functions": {
  "wobble": {"params": {"t": "number", "amount": "constant"},
             "body": {"mul": [{"sin": [{"mul": ["arg.t", 6.28]}]}, "arg.amount"]}}
}
```

Call it by its scoped name, like an operation:

```json
{
  "core:rotate": {
    "bone": "head",
    "axis": "z",
    "angle": { "animator.wobble": [{ "div": ["nodeTicksElapsed", 20] }, 5] }
  }
}
```

Parameters are read as `arg.<name>`. Their kinds are `number`, `double`, `boolean`, `constant` (a
number written out), `string` and `{"choice": [...]}`. A function body can read its parameters, the
built-ins and the names of the scope declaring it.

## Following another layer

Say your arms layer should do something different while the legs layer is walking. A layer never
reads another layer's node. Instead, both read a **definition**:

```json
{
  "formatVersion": 2,
  "@define": {
    "walking": {
      "live": {
        "and": ["entityIsOnGround", { "not": ["entityIsStandingStill"] }]
      }
    }
  },
  "layers": [
    {
      "select": [
        { "when": "animator.walking", "then": "walk" },
        { "then": "stand" }
      ],
      "nodes": {
        "stand": { "core:fallthrough": {} },
        "walk": { "core:fallthrough": {} }
      }
    },
    {
      "select": [
        { "when": "animator.walking", "then": "swing_arms" },
        { "then": "rest_arms" }
      ],
      "nodes": {
        "rest_arms": { "core:fallthrough": {} },
        "swing_arms": { "core:fallthrough": {} }
      }
    }
  ]
}
```

If the choice has memory (a dead band, a timer), publish it as an `animator.` state instead, set in
the `enter` lists of the choosing layer's nodes:

```json
"jump": {
  "core:pose": {"pose": []},
  "@on": {"enter": [{"set": ["animator.inJump", true]}]}
},
"walk": {
  "core:pose": {"pose": []},
  "@on": {"enter": [{"set": ["animator.inJump", false]}]}
}
```

(with `"inJump": {"state": false}` in the animator's `@define`). Within a frame, the last write
wins: later layers see it this frame, earlier ones the next.

**Next:** [Playing clips](playing-clips.md)
