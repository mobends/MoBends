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
  "model": "mobends:player",
  "animator": "yourpack:bends/animators/zombie_arms.json"
}
```

| Field           | Required | Meaning                                                                                                                                                                                                                                       |
| --------------- | -------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `formatVersion` | yes      | `2`                                                                                                                                                                                                                                           |
| `id`            | yes      | Identifies the type; the user's ranks are stored by it. Two types with one id: a warning, and the one from the higher-priority pack is used (the server's resource pack, then the enabled resource packs from the top of the list, then mods) |
| `selector`      | no       | A condition on the entity (below). Absent: the type applies to every entity                                                                                                                                                                   |
| `model`         | yes      | A model's key (`mobends:player`, `mobends:zombie`, see [Model keys](#model-keys)), a model definition (`yourmod:bends/models/beast.json`), or `vanilla` (the entity stays vanilla)                                                            |
| `animator`      | no       | The animator asset. Absent: the model's own animator                                                                                                                                                                                          |
| `options`       | no       | [Options](options.md) the user sets in the Mo' Bends menu, which the type's animator reads as `option.<name>`, besides its model definition's                                                                                                 |
| `@when`         | no       | A condition known when the file loads (below). While it doesn't hold, the type is left out as if its file weren't there, and its model isn't read                                                                                             |

- Which entities get a model is the selector's alone to say: a model definition doesn't name the
  entities it's for. The `mobends:husk` type names `"model": "mobends:zombie"` and selects
  `{"core:entity_type": ["minecraft:husk"]}`. Another mod's subclass of a vanilla mob (a mod's zombie)
  bends only if a type names it.
- Give a type a selector its model fits. An entity whose renderer draws another model than the
  definition's [`model`](model-definitions.md#top-level-fields) stays vanilla, even if another type
  also holds for it. One without the fields the definition's `@define` reads isn't animated, and an
  error says so.
- To give a mob another model, a pack replaces its type (the same id) or adds one that takes
  precedence.
- Types are not deduplicated: two types with different ids are two entries, even if they do the
  same thing.
- Within one pack, files are read in order of namespace and path. If two of them have one id, the
  later one is used.

### `@when`: types for some versions only

An `@when` has to be known when the file loads, like a model definition's
[`@variants`](model-definitions.md#variants): constants and constant operations only, such as
[`core:minecraft_version`](expressions.md#telling-minecraft-versions-apart) or
[`core:mod_loaded`](expressions.md#telling-installed-mods-apart). Anything else is a load error.

Use it for a mob that only some Minecraft versions have, so the others don't list it in the Mo' Bends
menu. The polar bear came in 1.10:

```json
{
  "formatVersion": 2,
  "id": "mobends:polar_bear",
  "@when": { "core:minecraft_version": [">=", "1.10"] },
  "selector": { "core:entity_type": ["minecraft:polar_bear"] },
  "model": "mobends:bends/models/polar_bear.json"
}
```

### Mo' Bends' own types

Every mob Mo' Bends animates, the player included, gets its type from a type file in
`mobends:bends/types/`, as a pack's mob would. Nothing is registered in code. The player's is:

```json
{
  "formatVersion": 2,
  "id": "mobends:player",
  "selector": { "core:entity_type": ["minecraft:player"] },
  "model": "mobends:bends/models/player.json"
}
```

| Type id                                                                                                                                        | Model                                                              |
| ---------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------ |
| `mobends:player`, `mobends:wither_skeleton`, `mobends:zombie_villager`, `mobends:creeper`, `mobends:villager`, `mobends:witch`, `mobends:wolf` | its own                                                            |
| `mobends:zombie_pigman`                                                                                                                        | `mobends:pig_zombie` (the zombie pigman, today's zombified piglin) |
| `mobends:villager_golem`                                                                                                                       | `mobends:iron_golem`                                               |
| `mobends:zombie`, `mobends:husk`, `mobends:drowned`                                                                                            | `mobends:zombie`                                                   |
| `mobends:skeleton`, `mobends:stray`, `mobends:bogged` (1.21 and later), `mobends:parched` (1.21.11 and later)                                  | `mobends:skeleton`                                                 |
| `mobends:spider`, `mobends:cave_spider`                                                                                                        | `mobends:spider`                                                   |
| `mobends:squid`, `mobends:glow_squid`                                                                                                          | `mobends:squid`                                                    |

### Model keys

A model a type file names by path gets a **key**: the definition's namespace, and its `key` or else
the path of its file in `bends/models/`. `mobends:bends/models/zombie.json` is `mobends:zombie`, and
`yourmod:bends/models/sea/crab.json` is `yourmod:sea/crab`. Any other type can name the model by that
key, whichever pack's type file named it by path, and in whatever order the packs were read: every
type file is read, and every model one names by path is made, before any key is looked up.

The key is the model's, not the type's id: the iron golem's type is `mobends:villager_golem` and its
model `mobends:iron_golem`, the zombified piglin's `mobends:zombie_pigman` and `mobends:pig_zombie`.

Types that use one model share that model's [options](options.md). A type's own options, its
extensions, its rank and its switch follow the type's id.

## Selectors

A selector is a boolean [expression](expressions.md), run against the entity
before any entity data exists. So it reads **no names** (no built-ins, no definitions) and only
**selector-safe** operations, which read the entity alone. Anything else is a load error, and so is
an edge trigger (`decreased`, `rose`, `fell`), which would have nothing to remember. `and`, `or`,
`not` and `if` combine them.

| Operation                                                       | Arguments                                                          | Holds for                                                                     |
| --------------------------------------------------------------- | ------------------------------------------------------------------ | ----------------------------------------------------------------------------- |
| `core:entity_type`                                              | one or more registry ids; `minecraft:player` stands for players    | an entity of one of these types                                               |
| `core:player_name`                                              | one or more names                                                  | a player whose profile name (not display name) is one of these, ignoring case |
| `core:player_uuid`                                              | one or more UUIDs                                                  | a player with one of these UUIDs, which stay the same when they rename        |
| `mobends:skin_variant`                                          | `default` or `slim`                                                | a player whose skin has these arms                                            |
| `core:minecraft_version`, `core:mod_loaded`, `core:mod_version` | see [Expressions](expressions.md#telling-minecraft-versions-apart) | the same for every entity                                                     |

```json
"selector": {"and": [{"core:entity_type": ["minecraft:player"]},
                     {"or": [{"core:player_name": ["Dinnerbone", "jeb_"]}, {"mobends:skin_variant": ["slim"]}]}]}
```

Mods can register their own selector-safe operations, which animators can use too.

- **Stability.** An operation says whether its answer can change during an entity's life: a
  player's name can't; a skin variant can, as it reads `default` until the skin downloads. Which
  types' selectors hold is cached per entity; types whose selector holds an operation that can
  change are asked again every frame, so an entity can change type mid-life. Its data is then made
  anew by the new type.

## Precedence

Types the user switched off are skipped. When the selectors of several of the others hold for an
entity, exactly one type applies; when none does, the entity stays vanilla. Candidates are sorted by
these keys, most significant first:

1. **Rank**, higher first. Every type starts at rank 0; only the user sets ranks (_Order_ in the
   Mo' Bends menu, stored in the [client config](../../configuration/client.md#order)).
2. **Number of conditions** in the selector, higher first: more conditions are assumed to make a
   more specific type. That's a broad assumption, and it can be wrong.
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

So `{"and": [{"core:entity_type": ["minecraft:player"]}, {"core:player_name": ["Dinnerbone"]}]}` counts 2
and beats Mo' Bends' player type (`{"core:entity_type": ["minecraft:player"]}`, 1) without any ranking.

## User control

The menu's **Settings** list every loaded type, including those that keep a mob vanilla: one row per
type, even if its selector matches several mobs. The preview shows the first mob its selector names
(outside a `not`) that this version has, or, if it names none, one another type of the same model
selects. It shows that row's animator, even if another type would win.

- **On/off.** Each type has a switch of its own, stored by type id. A type that's switched off is
  skipped, so the next one that matches takes over, and the mob stays vanilla if there's none.
- **Order.** An _Order_ button appears on a type that shares its mobs with others. It lists them in
  precedence order, the winner on top. Moving a type sets the ranks that keep the list in that order,
  stored by type id; _Reset_ puts them back to 0.
- **Extensions.** An _Extensions_ button appears on a type with more than one extension; it ranks
  them the same way, by extension id.
- **Options.** An _Options_ button appears on a type when its model definition, its own file or its
  extensions declare [options](options.md). Changes apply at once and are stored
  in the client config; _Reset_ puts every option back to its default.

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

| Field           | Required | Meaning                                                                                                                                         |
| --------------- | -------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| `formatVersion` | yes      | `2`                                                                                                                                             |
| `id`            | yes      | Identifies the extension; ranks are stored by it. Two with one id: the higher-priority pack's wins, with a warning                              |
| `type`          | yes      | The exact `id` of the type it extends, and no other: see [Mo' Bends' own types](#mo-bends-own-types)                                            |
| `animator`      | yes      | An animator whose layers go on top of the type's animator (or, for a type without one, its model's)                                             |
| `options`       | no       | [Options](options.md) the user sets in the Mo' Bends menu, which only the extension's animator reads                                            |
| `@when`         | no       | A condition known when the file loads, as [a type file's](#when-types-for-some-versions-only): while it doesn't hold, the extension is left out |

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
  files. An extension of a type that doesn't exist is left out too, with a warning in the log.
- **It targets a type, not an entity.** It applies wherever that type is chosen, and not when
  another type wins. A type with another model or animator needs its own extensions.
- An extension of a type that keeps its mobs vanilla (`"model": "vanilla"`) does nothing.
- To extend two types with one animator, write two extension files pointing at it, each with an id of
  its own, using only bones both mobs have. An extension of `mobends:zombie` leaves the husk and the
  drowned alone: to cover them, add one for `mobends:husk` and one for `mobends:drowned`.

## Example packs

The mod's repository has small resource packs to start from, in
[`misc/examples`](https://github.com/mobends/MoBends/tree/main/misc/examples):

| Pack                     | Shows                                                                                                                                                                                                            |
| ------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `wave-extension`         | An extension: players wave while they stand still                                                                                                                                                                |
| `dance-extension`        | One animator shared by two extensions, moving the whole body (`root`): cows and chickens dance to a beat. Mo' Bends ships no types for those mobs, so it needs the types in the repository's `misc/dev-pack` too |
| `player-name-type`       | A type for one player name, with an animator that extends the player's                                                                                                                                           |
| `vanilla-swim-extension` | [`core:vanilla`](nodes.md#corevanilla): players swim as in vanilla                                                                                                                                               |
| `vanilla-pose-extension` | [`core:vanilla_pose`](nodes.md#corevanilla_pose): another mod's animation of the vanilla model, with bends on top                                                                                                |
| `longsword-extension`    | An extension that swaps one item's attack: a diamond sword is swung with both hands, and other swords keep their combo                                                                                           |
