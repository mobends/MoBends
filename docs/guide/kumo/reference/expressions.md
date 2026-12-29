---
title: Expressions
description: The expression language, its types, doubles, and every built-in operation.
section: kumo-reference
order: 9
devOnly: true
---

Every value an animator computes is an expression: every number an item computes (an angle, a
weight, a vector axis, a smoothing) and every condition (a layer's, an item's, a statement's or
a mirror rule's `@when`, a branch's or a connection's `when`). An expression is a JSON tree, so
tools can read and write it without a parser.

## Forms

| Form                   | Meaning                                                                    | Example                               |
| ---------------------- | -------------------------------------------------------------------------- | ------------------------------------- |
| a number               | A constant                                                                 | `45`                                  |
| `true`, `false`        | A constant condition                                                       | `true`                                |
| a string               | A name: a definition by its scoped name, or a bare built-in                | `"layer.combo"`, `"nodeTicksElapsed"` |
| an object with one key | An operation: the key is its name, the value the **list** of its arguments | `{"sin": ["ticks"]}`                  |

An operation object's other keys are modifiers: `@comment` on any operation, `@fallback` on one that
takes it (`field`, and the registered operations that declare one).

A bare name is only ever a [built-in](built-ins.md). One that isn't is an error,
so a built-in added later never collides with a file's names. Definitions are always prefixed
(`node.`, `layer.`, `machine.`, `animator.`, `entity.`), and so are [options](options.md)
(`option.`).

Operations nest freely:

```json
"angle": {"add": [
  {"mul": [{"sin": [{"mul": ["ticks", 0.1]}]}, 6]},
  {"mul": [{"sin": [{"mul": ["ticks", 0.37]}]}, 2]},
  -85
]},
"@when": {"and": ["entityIsOnGround", {"not": ["entityIsSneaking"]}, {"lt": ["entityTicksAfterAttack", 10]}]}
```

## Types

Every expression is a **number**, a **double** or a **boolean**, and which one is checked when the
animator loads:

- a number where a condition goes (`"@when": "entityLimbSwing"`) is an error;
- a boolean where a number goes (`{"add": ["entityIsOnGround", 1]}`) is an error.

A number is single precision (`float`). Strings are never values, only arguments some operations
take written out (an item id, a hand).

### Doubles

Doubles are for positions in the world: ten million blocks out, a float steps by a whole block.
`entityWorldX`, `entityWorldY` and `entityWorldZ` are doubles, and so is a `field` of a Java `double`
or `long` field, and the world outputs of drivers (`hitX`, `blockY`, `stepZ`, ...). Numbers and
doubles never mix:

- `toDouble` makes a number a double; `toFloat` makes a double a number (rounded). Do the
  subtraction in doubles, then make the difference a number:
  `{"toFloat": [{"sub": ["entityWorldX", "node.startX"]}]}`.
- `add`, `sub`, `mul`, `div`, `min`, `max`, `mod`, `neg`, `abs`, `floor`, `ceil`, `clamp`, `lerp`, the
  comparisons, `eq`, `ne`, `if` and `decreased` take numbers **or** doubles, the same for all their
  number arguments, and give doubles over doubles. Every other operation takes numbers only, and
  every pose item's value (an angle, a weight) is a number.
- **A constant takes the precision of what it is used with.** A number written out (or an operation
  of them, computed when the animator loads) among doubles, or where a double goes, is the double
  it was written as (`0.1`, not the float `0.1` widened). Anything else mixed is an error:
  `{"add": ["entityWorldX", "entityLimbSwing"]}` asks you to convert one.

## Operations

| Operation                             | Arguments                                                                                                    | Value         |
| ------------------------------------- | ------------------------------------------------------------------------------------------------------------ | ------------- |
| `add`, `sub`, `mul`, `div`            | two or more numbers, folded left to right: `{"sub": [a, b, c]}` is (a − b) − c                               | number        |
| `min`, `max`                          | two or more numbers                                                                                          | number        |
| `mod`                                 | two numbers. Floored, taking the divisor's sign: `{"mod": [-1, 20]}` is 19                                   | number        |
| `pow`                                 | `[base, exponent]`                                                                                           | number        |
| `atan2`                               | `[y, x]`, in radians                                                                                         | number        |
| `neg`, `abs`, `sqrt`, `floor`, `ceil` | one number                                                                                                   | number        |
| `sin`, `cos`                          | one number, in radians                                                                                       | number        |
| `mcsin`, `mccos`                      | one number, in radians, using Minecraft's sine table, like vanilla models                                    | number        |
| `clamp`                               | `[value, min, max]`                                                                                          | number        |
| `lerp`                                | `[from, to, t]`                                                                                              | number        |
| `easeIn`, `easeOut`, `easeInOut`      | `[t, power]`: shapes a 0..1 value                                                                            | number        |
| `linstep`                             | `[x, edge0, edge1]`: 0 below `edge0`, 1 above `edge1`, linear between (with the edges equal, a step at them) | number        |
| `smoothstep`                          | `[x, edge0, edge1]`: `linstep` eased (3t² − 2t³)                                                             | number        |
| `wrapDegrees`                         | `[a]`: the angle in −180..180                                                                                | number        |
| `lerpAngle`                           | `[from, to, t]` in degrees, the short way round (350 to 10 passes 360, not 180)                              | number        |
| `lt`, `le`, `gt`, `ge`                | two numbers: <, ≤, >, ≥                                                                                      | boolean       |
| `eq`, `ne`                            | two numbers or two booleans                                                                                  | boolean       |
| `and`, `or`                           | one or more booleans                                                                                         | boolean       |
| `not`                                 | one boolean                                                                                                  | boolean       |
| `if`                                  | `[condition, then, else]`, the two branches of one type                                                      | the branches' |
| `toDouble`                            | one number                                                                                                   | double        |
| `toFloat`                             | one double, rounded to a float                                                                               | number        |
| `decreased`                           | one number: holds on the frame it is lower than on the previous evaluation                                   | boolean       |
| `rose`                                | one boolean: holds on the frame it turns true                                                                | boolean       |
| `fell`                                | one boolean: holds on the frame it turns false                                                               | boolean       |
| `core:minecraft_version`              | `[comparison, version]`: `>`, `>=`, `<`, `<=`, `==` or `!=`, and a version written out (`"1.12.2"`)          | boolean       |
| `core:mod_loaded`                     | one or more mod ids: `["bettercombat"]`. Holds if a mod with one of these ids is installed                   | boolean       |
| `core:mod_version`                    | `[modId, comparison, version]`: a mod id, a comparison as above, and a version written out (`"3.0"`)         | boolean       |

Two more operations read the entity, and are only allowed in a model definition: `field` and
`exists` (see [Reading the entity](registered-operations.md#reading-the-entity-field)).
Operations with a `namespace:` are [registered operations](registered-operations.md).
Calls to a scope's [functions](definitions-and-statements.md#functions) are written
like operations, with the function's scoped name as the key: `{"animator.wobble": [...]}`.

## Telling Minecraft versions apart

`core:minecraft_version` holds when the running Minecraft version compares so with the one written,
so one asset, shared by every version, can say how it differs between them:

```json
{ "core:minecraft_version": [">", "1.12.2"] }
```

- Versions are dot-separated numbers, compared segment by segment as numbers, a missing segment
  counting as 0: `1.21` is `1.21.0`, and `1.21.1` < `1.21.10` < `26.1`.
- It's the same for every entity and every frame, so it's computed once, when the expression loads,
  and folds with the constants around it. It's [selector-safe](types-and-extensions.md#selectors)
  too, and a model definition's [`@variants`](model-definitions.md#variants) can test it.

## Telling installed mods apart

`core:mod_loaded` and `core:mod_version` let an asset turn on what it has for another mod only where
that mod is installed: a compat pack's layer, a type for a mod's mob, a variant.

```json
{"core:mod_loaded": ["bettercombat", "better_combat"]}
{"core:mod_version": ["bettercombat", ">=", "3.0"]}
```

- **`core:mod_loaded`** holds if any of the ids is installed. Give every id the mod has on the
  loaders and versions you target.
- **`core:mod_version`** compares the dot-separated numbers the mod's version starts with, as
  `core:minecraft_version` compares: `3.2.2+26.3-fabric` is `3.2.2`, and `1.12.2-14.23.5.2860` is
  `1.12.2`. It holds for nothing, `!=` included, if the mod isn't installed or its version doesn't
  start with a number.
- Both are computed once, when the expression loads, fold with the constants around them, and are
  [selector-safe](types-and-extensions.md#selectors), as `core:minecraft_version` is.
- **They don't hide another mod's operations.** An operation that isn't registered is a load error
  even under a condition that is always false, and a `@fallback` doesn't help. Put what names it in
  a file that is only read where the mod is: a type or an
  [extension](types-and-extensions.md#extensions) with an `@when`. An addon can instead register
  its operation everywhere, holding for nothing where the mod isn't, as Mo' Bends does
  `mobends:compat_pal_animation_playing`.

## Nothing short-circuits

`and`, `or` and `if` evaluate every argument, both branches of an `if` included, so an edge trigger
inside never misses a frame.

## Edge triggers

`decreased`, `rose` and `fell` remember their value from the previous evaluation.

- **Each place one is written keeps its own memory**: two uses keep two memories.
- **It starts over** when the scope holding the place starts, noting the value as it is then: a
  node for its items' and connections' expressions (and its layer's mirror rule), a machine for its
  selector and connections, a layer for its `@when`.
- A live definition is computed once a frame (one that remembers something, every frame its scope
  exists), so however many places read it, its memory is one.

`{"decreased": ["entityTicksAfterAttack"]}` holds on a new attack: the counter drops to 0 on every
counted swing.

## Constant folding

An operation of constants only (`{"mul": [2, 3.14159]}`) is computed once, when the animator loads.

## Load errors

Mistakes are reported when the animator loads, in the operation's own words: an unknown operation,
a wrong number or kind of arguments, an object with more than one non-`@` key, a number where a
boolean goes.

```
'core:holds_item' argument 1 (hand) must be one of main_hand, off_hand, got 'left_hand'
```
