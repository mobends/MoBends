---
title: File format & conventions
description: Where KUMO files live, and the rules every one of them follows.
section: kumo-reference
order: 1
devOnly: true
---

KUMO is Mo' Bends' animation engine, and the name of its JSON file formats. This page covers the
rules shared by every file. Everything here is checked when the file loads: a file that breaks a
rule is refused with a message saying why.

## Files and folders

Every file is an asset under `assets/<namespace>/bends/` of a mod or a resource pack, and is named
by a resource location, `namespace:path` (`mobends:bends/animators/player.json`).

| Kind             | Folder                | What it is                                                                             | Reference                                                       |
| ---------------- | --------------------- | -------------------------------------------------------------------------------------- | --------------------------------------------------------------- |
| Animator         | `bends/animators/`    | How an entity's bones get their targets every frame: layers of state machines of poses | [Animator](animator.md)                       |
| Clip             | `bends/animations/`   | Keyframed bone tracks an animator plays                                                | [Clips](clips.md)                             |
| Entity type      | `bends/types/**`      | Which model and animator an entity gets while a condition holds                        | [Types & extensions](types-and-extensions.md) |
| Extension        | `bends/extensions/**` | Layers added on top of a type's animator                                               | [Types & extensions](types-and-extensions.md) |
| Model definition | `bends/models/`       | How a vanilla model becomes a bendable one: bones, splits, the entity's values         | [Model definitions](model-definitions.md)     |

Types and extensions are discovered: every `.json` under those folders, in every pack, is read.
Animators, clips and models are loaded when something names them.

Packs are searched in this order: mods first, then resource packs from the bottom of the list up,
then folders on the classpath no pack covered (a development environment). Within one pack, files
are read in path order.

## `formatVersion`

Every file, clips included, has a required `formatVersion`. Each format is numbered on its own;
all of them are at **2**.

```json
{ "formatVersion": 2, ... }
```

A file written for another version of its format is refused with a message saying so (there is no
older version to upgrade a file from yet). An animator's `extends` parent, and a model
definition's, are checked too.

## One key names what it is

Pose items, nodes, definitions and operations are written the same way: an object with
**exactly one key that doesn't start with `@`**. That key says what the object is
(`core:clip`, `core:rotate`, `core:pose`, `state`, `add`), and its value is what that takes.

```json
{
  "@when": "entityIsSwinging",
  "core:rotate": { "bone": "head", "axis": "y", "angle": -30 },
  "@space": "pre"
}
```

Every other key starts with `@`. These are a closed set, owned by the engine:

| Key                                                                      | Where                                                     | Meaning                                                                                |
| ------------------------------------------------------------------------ | --------------------------------------------------------- | -------------------------------------------------------------------------------------- |
| `@comment`                                                               | any object                                                | A string the engine ignores                                                            |
| `@when`                                                                  | layers, pose items, statements, the mirror rule, a definition's `@variants`, type and extension files | A condition                                                                            |
| `@fade`                                                                  | layers                                                                                                | [Fading with `@when`](layers-and-machines.md#layer-when)                               |
| `@space`, `@smoothing`, `@vectorModes`, `@snap`, `@mirror`, `@swapSides` | pose items                                                | [Item modifiers](pose-items.md#modifiers)                            |
| `@define`                                                                | entity (model definition), animator, layer, machine, node | [Definitions](definitions-and-statements.md)                         |
| `@on`                                                                    | the same scopes                                           | [Statement lists](definitions-and-statements.md#statement-lists)     |
| `@functions`                                                             | animator, layer, machine                                  | [Functions](definitions-and-statements.md#functions)                 |
| `@connections`                                                           | layer, machine, node                                      | [Connections](choosing-the-node.md#connections)                      |
| `@variants`                                                              | model definition                                          | [Values by version or installed mod](model-definitions.md#variants)  |
| `@fallback`                                                              | `field` and the registered operations that take one       | [Fallback values](registered-operations.md#reading-the-entity-field) |

Because the `@` keys are a closed set, an addon's driver or node type can have any field of its
own without colliding with them.

**Structured objects** (layers, machines, selector branches, connections, the mirror rule, files)
have fixed keys instead. Their own conditions are `@when` on layers and the mirror rule, and
`when` on branches and connections, which are written `{"when": ..., "then": ...}`.

## Unknown keys

A key an object doesn't take never passes silently, so a misspelt one is easy to find. What happens
depends on the file:

- **In an animator** it is an error when the file loads, in every object of the file.
- **In a type file, an extension file, a model definition or a clip** it is ignored, with a warning
  in the log that names the file and the key (`bones[0].vanilla.prat`). The rest of the file loads, so a
  file can use a key that an older version of Mo' Bends doesn't know.
- **Some objects in those files are as strict as an animator's**: `options`, `@define`, `@on` and a model
  definition's `smoothing`. An unknown key there is an error.

The one key every object takes is `@comment`.

By convention, put `@when` first when there is one, so a reader knows something applies
conditionally before reading what. JSON objects are unordered, so the loader doesn't check this.

## Words are lower case

Every fixed set of values is written in `lower_snake_case`: `@space` `pre`, an `axis` `x`, a
`transitionEasing` `ease_in_out_quad`, a hinge `front`. `"PRE"` is an error.

A map from bones to values (`@smoothing`, a clip's `@space`) names the value for every other bone
`@default`, so any bone name can be a key.

## Names

| Spelling                   | What it is                                            | Example                                              |
| -------------------------- | ----------------------------------------------------- | ---------------------------------------------------- |
| bare `camelCase` operation | the expression language's own operations, a fixed set | `add`, `wrapDegrees`, `easeInOut`                    |
| bare `camelCase` value     | a built-in value                                      | `nodeTicksElapsed`, `entityIsOnGround`               |
| `prefix.name`              | a definition or function, by scope                    | `layer.combo`, `entity.wingAngle`, `animator.wobble` |
| `namespace:snake_case`     | something registered in Java                          | `core:clip`, `core:holds_item`, `mobends:cape`       |

The namespace says who registered it: `core:` is what Mo' Bends registers directly (node types,
drivers, operations on vanilla classes), `mobends:` is Mo' Bends' own content registered through
the addon API, and an addon's names carry its mod id. Operations and drivers share one namespace:
`core:spring` names one thing.

## The three kinds of construct

|            | Operation                                  | Statement                                  | Driver                                           |
| ---------- | ------------------------------------------ | ------------------------------------------ | ------------------------------------------------ |
| Produces   | a value                                    | a change to state                          | a contribution to the pose (and side effects)    |
| Written    | `{"name": [args]}`, positional             | `{"set": ["layer.x", <value>]}`            | `{"name": {named fields}}`                       |
| Appears in | any expression                             | a scope's `@on` lists, a transition's `do` | a node's `pose` (and `enterPose`)                |
| Order      | doesn't matter: expressions change nothing | list order                                 | pose-stack order                                 |
| State      | an edge trigger's memory, per place        | the state it names                         | its own, and the states its `inout` / `out` name |

## Units and axes

- **Angles** are degrees everywhere but `sin` / `cos`, which take radians.
- **Time** is in ticks (20 per second). Clocks advance by fractions of a tick every frame.
- **Model units** are 1/16 of a block, the units of a vanilla model's boxes. In the model, +Y is
  **down** and −Z is **forward**.
- **World positions** are in blocks, as doubles (see [Expressions](expressions.md#doubles)).
