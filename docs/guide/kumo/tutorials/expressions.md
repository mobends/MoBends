---
title: Expressions
description: Compute angles, weights and conditions from the entity's state with KUMO's JSON expression language.
section: kumo-tutorials
order: 4
devOnly: true
---

## Every value is an expression

Anywhere an animator needs a number (an angle, a weight, an offset) or a condition (a `when`), you
can write an **expression**. You have already used three kinds:

| You write            | It means                                                                           |
| -------------------- | ---------------------------------------------------------------------------------- |
| `45`                 | a constant number                                                                  |
| `true` / `false`     | a constant condition                                                               |
| `"entityHeadYaw"`    | a **name**: a built-in value, or a definition such as `"node.sway"`                |
| `{"sin": ["ticks"]}` | an **operation**: the key is the operation, the value is the list of its arguments |

An operation's arguments are always a list, even when there is only one. Operations nest:

```json
{ "mul": [{ "sin": [{ "mul": ["ticks", 0.1] }] }, 6] }
```

Read it from the inside out: `ticks × 0.1`, its sine, times 6. A gentle wave between -6 and 6.

Expressions are plain JSON trees on purpose: there is no text syntax to parse, and tools can read
and write them easily.

## Arithmetic

`add`, `sub`, `mul` and `div` take two or more arguments, folded left to right:
`{"sub": [10, 3, 2]}` is (10 − 3) − 2 = 5.

Other useful ones:

| Operation     | Example                   | Result                                 |
| ------------- | ------------------------- | -------------------------------------- |
| `neg`, `abs`  | `{"abs": [-3]}`           | 3                                      |
| `min`, `max`  | `{"max": [a, b, c]}`      | the largest                            |
| `clamp`       | `{"clamp": [x, -10, 10]}` | x, kept within -10..10                 |
| `mod`         | `{"mod": [-1, 20]}`       | 19 (floored, takes the divisor's sign) |
| `lerp`        | `{"lerp": [0, 90, 0.25]}` | 22.5                                   |
| `sin`, `cos`  | `{"sin": [x]}`            | radians in, -1..1 out                  |
| `wrapDegrees` | `{"wrapDegrees": [270]}`  | -90                                    |

The [Expressions reference](../reference/expressions.md) lists every operation.

## Clocks

Most motion is a function of time. KUMO gives you several clocks:

| Name                 | Counts                                                                                |
| -------------------- | ------------------------------------------------------------------------------------- |
| `ticks`              | the game's clock: the same for every entity, so everything driven by it moves in sync |
| `nodeTicksElapsed`   | ticks since the current node was entered: starts at 0 every time                      |
| `layerTicksElapsed`  | ticks since the layer started                                                         |
| `entityTicksExisted` | the entity's age                                                                      |

Use `nodeTicksElapsed` when a motion should start from the beginning each time a state begins,
and `ticks` when it should keep going no matter what (breathing, a beat everyone dances to).

To make different entities move out of step with each other, offset by `entityId`:

```json
{ "sin": [{ "add": [{ "mul": ["ticks", 0.1] }, "entityId"] }] }
```

## Following the entity

Mo' Bends measures a lot about every entity. A few favourites:

- `entityLimbSwing`, `entityLimbSwingAmount`: how far the legs have travelled, and how fast
- `entityHeadYaw`, `entityHeadPitch`: where it looks
- `entityIsOnGround`, `entityIsSneaking`, `entityIsSprinting`, `entityIsInWater`
- `entityTicksAfterTouchdown`, `entityTicksInAir`, `entityTicksAfterAttack`: counters since events
- `entitySpeed`, `entityMotionY`

See [Built-in values](../reference/built-ins.md) for the full list. A bare name is always a
built-in. A misspelt one is an error when the animator loads.

## Conditions

A condition is an expression that is true or false. Make one with comparisons and logic:

| Operation              | Example                                             |
| ---------------------- | --------------------------------------------------- |
| `lt`, `le`, `gt`, `ge` | `{"lt": ["entityTicksAfterTouchdown", 5]}`          |
| `eq`, `ne`             | `{"eq": ["entity.animationSet", 0]}`                |
| `and`, `or`            | `{"and": ["entityIsOnGround", "entityIsSneaking"]}` |
| `not`                  | `{"not": ["entityIsInWater"]}`                      |

```json
"@when": {"and": ["entityIsOnGround", {"not": ["entityIsSneaking"]}, {"lt": ["entityTicksAfterAttack", 10]}]}
```

"On the ground, not sneaking, and attacked less than 10 ticks ago."

## Choosing a value: `if`

`{"if": [condition, then, else]}` picks one of two values:

```json
{
  "core:rotate": {
    "bone": "head",
    "axis": "x",
    "angle": { "if": ["entityIsSneaking", 20, 0] }
  }
}
```

Both branches must be the same type.

## Shaping values

A 0..1 value is often the most useful thing to have: a weight, a progress, a blend.

- `{"linstep": [x, edge0, edge1]}` is 0 below `edge0`, 1 above `edge1`, and linear in between.
  `{"linstep": ["nodeTicksElapsed", 0, 10]}` rises from 0 to 1 over the first ten ticks of a node.
- `{"smoothstep": [x, edge0, edge1]}` is the same, but eased at both ends.
- `{"easeIn": [t, power]}`, `easeOut`, `easeInOut` shape a 0..1 value with a power curve.

A timer doesn't need any memory: "after 80 ticks in this node" is just
`{"ge": ["nodeTicksElapsed", 80]}`.

## Types are checked

Every expression is a **number**, a **boolean**, or a **double** (for world positions, see
[Reaching into the world](reaching-into-the-world.md)). KUMO checks this when the
animator loads:

```json
"@when": "entityLimbSwing"
```

is an error, because `entityLimbSwing` is a number, not a condition. Write
`{"gt": ["entityLimbSwing", 0]}` instead. Likewise `{"add": ["entityIsOnGround", 1]}` is refused.
Strings are never values, only arguments some operations spell out (an item id, a hand).

## Nothing short-circuits

`and`, `or` and `if` always evaluate **every** argument, both branches of an `if` included. That
sounds wasteful, but it matters for operations with memory (`rose`, `fell`, `decreased`, which you
will meet in [Sequences and combos](sequences-and-combos.md)): they must see every
frame, or they would miss the moment something changes.

## Try it

Make the waving arm from your first extension wave faster the longer the player stands still,
up to twice as fast after three seconds:

```json
"@define": {
  "speed": {"live": {"lerp": [0.5, 1, {"linstep": ["nodeTicksElapsed", 0, 60]}]}},
  "sway": {"live": {"mul": [{"sin": [{"mul": ["nodeTicksElapsed", "node.speed"]}]}, 25]}}
}
```

(Multiplying the clock by a changing speed makes the phase jump a little as the speed changes. In
[Remembering things](remembering-things.md) you'll fix that with
`core:accumulate`.)

**Next:** [Choosing states](choosing-states.md)
