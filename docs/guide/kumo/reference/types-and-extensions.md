---
title: Types & extensions
description: Type files, selectors and precedence, and extension files.
section: kumo-reference
order: 14
devOnly: true
---

A **type** says which model and animator an entity gets while a condition holds. An **extension**
adds layers on top of one type's animator. Both are found in every mod and resource pack, so a pack
animates a mob with JSON only; a Java addon is only needed for new operations or drivers.

## Type files

Types live in `assets/<namespace>/bends/types/**.json`.

```json
{
  "formatVersion": 2,
  "id": "yourpack:dinnerbone_zombie_arms",
  "selector": {
    "and": [
      { "core:entity_type": ["minecraft:player"] },
      { "core:player_name": ["Dinnerbone"] }
    ]
  },
  "animator": "yourpack:bends/animators/zombie_arms.json"
}
```

| Field           | Required | Meaning                                                                                                                                                                                                                                       |
| --------------- | -------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `formatVersion` | yes      | `2`                                                                                                                                                                                                                                           |
| `id`            | yes      | Identifies the type; the user's ranks are stored by it. Two types with one id: a warning, and the one from the higher-priority pack is used (the server's resource pack, then the enabled resource packs from the top of the list, then mods) |
| `selector`      | no       | A condition on the entity (below). Absent: the type applies to every entity                                                                                                                                                                   |
| `model`         | no       | A bender key (`mobends:player`, `mobends:zombie`), a model definition (`yourmod:bends/models/beast.json`), or `vanilla` (the entity stays vanilla). Absent: the model the entity has by default                                               |
| `animator`      | no       | The animator asset. Absent: the model's own animator                                                                                                                                                                                          |
| `options`       | no       | [Options](options.md) the user sets in the Mo' Bends menu, which the type's animator reads as `option.<name>`, besides its model definition's                                                                               |

- A type applies to an entity only if its model fits the entity's class. A type without a `model`
  applies only to entities that have a default model.
- Types are not deduplicated: two types with different ids are two entries, even if they do the
  same thing.

### Built-in types

Every bender registered in code gets a built-in type. Its id is the bender key: the registering
mod and the name it gave, or else the entity's id (`mobends:player`, `mobends:zombie`; an entity of
another mod keeps its namespace in the path, `mobends:othermod/beast`). Its one condition is "this is
the entity's default model": the bender for the entity's exact class, or else the first registered
for a superclass. It counts as one condition for precedence.

A bender made from a model definition by a type file has the same kind of key (`mobends:cow`), and
Mo' Bends gives its own types the same id, so extensions name either the same way.

## Selectors

A selector is a boolean [expression](expressions.md), run against the entity
before any entity data exists. So it reads **no names** (no built-ins, no definitions) and only
**selector-safe** operations, which read the entity alone. Anything else is a load error, and so is
an edge trigger (`decreased`, `rose`, `fell`), which would have nothing to remember. `and`, `or`,
`not` and `if` combine them.

| Operation              | Arguments                                                       | Holds for                                                                     |
| ---------------------- | --------------------------------------------------------------- | ----------------------------------------------------------------------------- |
| `core:entity_type`     | one or more registry ids; `minecraft:player` stands for players | an entity of one of these types                                               |
| `core:player_name`     | one or more names                                               | a player whose profile name (not display name) is one of these, ignoring case |
| `core:player_uuid`     | one or more UUIDs                                               | a player with one of these UUIDs                                              |
| `mobends:skin_variant` | `default` or `slim`                                             | a player whose skin has these arms                                            |

```json
"selector": {"and": [{"core:entity_type": ["minecraft:player"]},
                     {"or": [{"core:player_name": ["Dinnerbone", "jeb_"]}, {"mobends:skin_variant": ["slim"]}]}]}
```

Mods can register their own selector-safe operations.

- **Stability.** An operation says whether its answer can change during an entity's life: a
  player's name can't; a skin variant can, as it reads `default` until the skin downloads. Which
  types' selectors hold is cached per entity; types whose selector holds an operation that can
  change are asked again every frame, so an entity can change type mid-life. Its data is then made
  anew by the new type.
- **Settings.** The entity types a selector requires (its `core:entity_type` ids, not under a
  `not`) list the type under those entities in the Mo' Bends menu.

## Precedence

When the selectors of several types hold for an entity, exactly one type applies. Candidates are
sorted by these keys, most significant first:

1. **Rank**, higher first. Every type starts at rank 0; only the user sets ranks (_Order_ in the
   Mo' Bends menu, stored in the [client config](../../configuration/client.md#order)).
2. **Number of conditions** in the selector, higher first: more conditions are assumed to make a
   more specific type.
3. **Id**, plain lexical order, earlier first: the final tie breaker, so the result never depends
   on load order.

Counting conditions:

| Selector part                                     | Counts                                                                                 |
| ------------------------------------------------- | -------------------------------------------------------------------------------------- |
| any operation other than `and`, `or`, `not`, `if` | 1, whatever it means                                                                   |
| `and`                                             | the sum of its conditions                                                              |
| `or`                                              | the fewest of any of its conditions (it holds only as narrowly as its broadest branch) |
| `not`                                             | 1                                                                                      |
| `if`                                              | its condition plus the fewer of its two branches'                                      |
| a constant, or no selector                        | 0                                                                                      |
| a built-in type                                   | 1                                                                                      |

So `{"and": [{"core:entity_type": ["minecraft:player"]}, {"core:player_name": ["Dinnerbone"]}]}` counts 2
and beats the built-in player type (1) without any ranking.

## User control

- **Order.** The Mo' Bends menu shows an _Order_ button next to every entity with more than one
  type. Moving a type ranks the whole list (top = highest) and stores the ranks by type id;
  _Reset_ puts them back to 0.
- **Extensions.** An _Extensions_ button appears next to every entity whose types have more than
  one extension; it ranks them the same way, by extension id.
- **Options.** An _Options_ button appears next to every entity whose model definition, types or
  extensions declare [options](options.md). Changes apply at once and are stored
  in the client config; _Reset_ puts every option back to its default.
- **On/off.** The per-entity _Animated_ switch decides whether the chosen type animates at all.
  When the winning type's bender is off, the entity is drawn vanilla.

## Extensions

An extension adds layers on top of the animator of one type, instead of replacing it: a pack can
change part of how an entity moves (the arms while it stands still, a tail) and combine with its
own animation and with other packs' extensions. Extensions live in
`assets/<namespace>/bends/extensions/**.json`.

```json
{
  "formatVersion": 2,
  "id": "mobends_wave:wave",
  "type": "mobends:player",
  "animator": "mobends_wave:bends/animators/wave.json"
}
```

| Field           | Required | Meaning                                                                                                                |
| --------------- | -------- | ---------------------------------------------------------------------------------------------------------------------- |
| `formatVersion` | yes      | `2`                                                                                                                    |
| `id`            | yes      | Identifies the extension; ranks are stored by it. Two with one id: the higher-priority pack's wins, with a warning     |
| `type`          | yes      | The id of the type it extends: a type file's `id`, or a built-in type's (`mobends:player`, `mobends:zombie`, ...)      |
| `animator`      | yes      | An animator whose layers go on top of the type's animator (or, for a type without one, its model's)                    |
| `options`       | no       | [Options](options.md) the user sets in the Mo' Bends menu, which only the extension's animator reads |

- **Order.** The extension's layers come after every layer of the animator it extends (including
  that animator's parents), so they pose over it; their [`core:fallthrough`](nodes.md#corefallthrough)
  nodes let it show through. Extensions of one type are ordered by rank (higher first), then by id;
  the first goes on top, so its layers are added last.
- **Scope.** An extension's animator is an animator of its own: it can `extends` another, and it has
  its own `animator.` scope, so extensions never see or pollute each other's names or the extended
  animator's. What it follows of the mob is the built-ins, and the `entity.` names its model
  definition declares: a contract between a mob's files and the extensions written for it.
- **Failure.** An extension that fails to load (it reads an `entity.` name the model doesn't
  declare, or its file is broken) is left out, with an error shown once; the type's animator and
  the other extensions still animate. A name has no fallback: an extension is written for a mob's
  files.
- **It targets a type, not an entity.** It applies wherever that type is chosen, and not when
  another type wins. A type with another model or animator needs its own extensions.
- An extension of a model that has no animator asset (an addon's own Java animation) is ignored,
  with a warning.
- To extend two mobs with one animator, write two extension files pointing at it, using only bones
  both mobs have.
