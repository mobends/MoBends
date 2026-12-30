---
title: Definitions & statements
description: Scopes, constant / state / live definitions, statement lists, functions, and the order of a frame.
section: kumo-reference
order: 12
devOnly: true
---

Every **scope** (the entity, the animator, a layer, a machine, a node) can declare
**definitions** in its `@define`, read by scoped name, and run **statements** in its `@on` lists.
Expressions never change anything; statements and [drivers](drivers.md) are the
only things that do.

```json
"@define": {
  "startYaw": {"constant": "entityBodyYaw"},
  "combo":    {"state": 0},
  "stride":   {"live": {"mul": ["entityLimbSwing", 2]}}
},
"@on": {
  "enter":  [{"set": ["layer.combo", 0]}],
  "update": [{"@when": {"gt": ["entityTicksAfterAttack", 20]}, "set": ["layer.combo", 0]}]
}
```

## Definitions

A definition is an object with one key, its **kind**, whose value is an expression. The
expression's type (number, double or boolean) is the definition's type: `{"state": 0}` is a
number, `{"state": {"toDouble": [0]}}` a double, `{"state": false}` a boolean.

| Kind       | Its value                                                                                            | Changed by                                  |
| ---------- | ---------------------------------------------------------------------------------------------------- | ------------------------------------------- |
| `constant` | Computed once, when its scope is created (a node constant can note the body yaw a turn started from) | nothing                                     |
| `state`    | Its initial value, computed when its scope is created                                                | `set` statements, and drivers that write it |
| `live`     | Computed once per frame, when it is first read                                                       | nothing: it follows what it reads           |

A live definition that remembers something (`{"decreased": [...]}`) is computed every frame its
scope exists, read or not, so it never misses one; its memory is one, however many places read it.

- Definitions can read each other in any order. One that depends on itself is an error.
- Every definition is checked when the animator loads, used or not.
- A definition's own name has no dot.

## Scopes and names

**Names carry their scope.** There is no lookup through enclosing scopes and no shadowing: the
prefix says where the value lives, and a name that scope doesn't declare is an error.

| Prefix      | Scope                                                      | Declared in                                                 | Readable                                                                |
| ----------- | ---------------------------------------------------------- | ----------------------------------------------------------- | ----------------------------------------------------------------------- |
| `entity.`   | the entity                                                 | its [model definition](model-definitions.md) only           | by its animator and every extension                                     |
| `animator.` | the animator                                               | the animator's top-level `@define`                          | by every layer of the animator (and of its `extends` children)          |
| `layer.`    | the layer the name is written in                           | the layer's `@define`                                       | inside that layer                                                       |
| `machine.`  | the innermost machine around the place the name is written | the machine's `@define`                                     | inside that machine. A layer's own nodes and selector are in no machine |
| `node.`     | the node the name is written in                            | the node's `@define`                                        | inside that node                                                        |
| `option.`   | a value the user sets in the Mo' Bends menu                | a model definition, type file or extension file's `options` | read only, by the animators of that file (see [Options](options.md))    |

- A name can only be read where its scope exists.
- What two scopes share is declared on the smallest scope around both: the layer for its machines,
  the animator for its layers.
- An entity whose model has no definition has no `entity.` names.
- An animator that `extends` another shares its `animator.` scope: the child reads the parent's
  names directly, and declaring one the parent declares is an error.
- An extension's animator is a scope of its own: it never sees the names of the animator it extends.

## Scope lifetime

Scopes are **created when entered** and **disposed when left**:

| Scope            | Created                                                                                                       | Disposed                                                                                                      |
| ---------------- | ------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------- |
| entity, animator | on the first frame                                                                                            | with the entity's data                                                                                        |
| layer            | when it starts, and again each time its [`@when`](layers-and-machines.md#layer-when) holds after it faded out | once it has faded out with its `@when`; otherwise with the entity's data                                      |
| machine          | on every entry into it, so its definitions start over each time                                               | once the last of its nodes has faded out                                                                      |
| node             | on every entry                                                                                                | when its crossfade out ends; at once if left without a crossfade, or if a transition cuts its crossfade short |

A scope created again keeps nothing of its previous entry: none of its definitions, nor what one
remembers (an edge trigger starting from what it watches), reads a value from before, whatever
order they're declared in. A node entered again reads `nodeTicksElapsed` as 0 in its constants and
its `enter` list.

## Statement lists

A scope's `@on` has up to three lists:

| List     | Runs                                                                     |
| -------- | ------------------------------------------------------------------------ |
| `enter`  | when the scope is created, right after its definitions take their values |
| `update` | every frame the scope exists, a node fading out included                 |
| `exit`   | when the scope is disposed                                               |

A layer, a machine or a node runs its `enter` list, then its `update` list, on the frame it is
created. The entity and the animator run only `enter` on their first frame, and `update` from the
second on.

Lists run **once per frame**, not per game tick: a statement that counts or integrates scales by
`ticksPerFrame`. An entity that isn't drawn isn't animated, so its lists don't run while it is off
screen.

A selector branch and a connection have a list of their own, **`do`**, run when they move the layer
(see [Choosing the node](choosing-the-node.md#every-frame)).

### `set`

```json
{"@when": {"gt": ["entityTicksAfterAttack", 20]}, "set": ["machine.combo", 0]}
{"set": ["node.timer", {"add": ["node.timer", "ticksPerFrame"]}]}
```

`{"set": ["<state>", <value>]}` sets a state to the value, an expression of the state's type. With
`@when`, only while the condition holds. Only `state` definitions can be set.

### Who may set what

- A statement sets a state of its own scope or of a scope around it: a node can set its layer's,
  its machine's or its animator's, never another node's.
- A file from a player's resource pack may only set (or have its drivers write) a state that a
  file from a resource pack declares. It can't steer the trusted layers, whose output the
  [resource-pack limits](resource-pack-limits.md) are measured from. A model
  definition from a resource pack is untrusted too: an untrusted animator may set its state, never
  a trusted one's.

## Order of a frame

1. The entity's `update` list (on the first frame, its `enter` list instead).
2. The animator's `update` list, then the extensions' animators', in their order (on the first
   frame, their `enter` lists instead).
3. Then, layer by layer, after the layer has chosen its node and before it is posed:
   1. the layer's `update` list;
   2. its machines', from the outermost in;
   3. the nodes fading out, oldest first;
   4. the current node.

When several statements write one state in a frame, the last write wins: later layers see it this
frame, earlier ones the next. For `animator.` lists, an `extends` parent's lists run before the
child's.

## Functions

A scope (the animator, a layer, a machine) can declare **functions** in its `@functions`: an
expression repeated with different inputs, written once.

```json
"@functions": {
  "wobble": {"params": {"t": "number", "amount": "constant"},
             "body": {"mul": [{"sin": [{"mul": ["arg.t", 6.28]}]}, "arg.amount"]}}
}
```

```json
{
  "core:rotate": {
    "bone": "head",
    "axis": "z",
    "angle": { "animator.wobble": [{ "div": ["nodeTicksElapsed", 20] }, 5] }
  }
}
```

| Key      | Meaning                                                       |
| -------- | ------------------------------------------------------------- |
| `params` | Parameters by name, in call order, each with its kind (below) |
| `body`   | An expression. It sets nothing                                |

Parameter kinds:

| Kind                          | At the call site                                                                                        |
| ----------------------------- | ------------------------------------------------------------------------------------------------------- |
| `number`, `double`, `boolean` | Any expression of that type, which reads the call site's names. A constant passed for a `double` is one |
| `constant`                    | A number written out                                                                                    |
| `string`                      | A string written out                                                                                    |
| `{"choice": ["a", "b"]}`      | One of those strings                                                                                    |

- **A call is its body written out** at the call site, with the arguments in place. Every place a
  body reads an argument is the argument written out, so every call, and every read, keeps its own
  memory for edge triggers.
- **Called by scoped name**, as the operation's key: `animator.x`, `layer.x`, or `machine.x` for the
  innermost machine around the call. Arguments are positional.
- **Parameters are read as `arg.<name>`.** Written-out ones (`constant`, `string`, `choice`) are put
  in the body as they are, so they can stand where an operation takes a string or a constant.
- **A body reads** its parameters, the built-ins, and the names of the scope declaring it: an
  animator's function can't read a layer's names, wherever it is called. It is checked once, where
  it is declared, used or not.
- **A `string` or `choice` argument is checked at each call.** A body passing `arg.v` on to
  `core:minecraft_version` (or to another function) loads, and a call giving it something that isn't
  a version is the error. A `string` or `choice` parameter can't name a `field`, whose type depends
  on that name.
- A function that calls itself, through any number of others, is an error.
- A function and a definition of one scope can't share a name, nor can two functions, across
  `extends` too (which is how files share functions).

## The entity scope

A model definition's `@define` and `@on` are the entity's scope: what the mob exposes to its
animators and extensions (`entity.wingAngle`) and remembers across frames. They are the only place
[`field` and `exists`](registered-operations.md#reading-the-entity-field) may be
written. Extensions declare no `entity.` names (what an extension needs is in its own animator's
`@define`), so two extensions never collide on one.
