---
title: Animator
description: The top level of an animator file, and how animators inherit from each other.
section: kumo-reference
order: 2
devOnly: true
---

An animator (`assets/<namespace>/bends/animators/<name>.json`) says how an entity's bones get their
targets every frame. The entity's data (the model's bones, each with its own smoothing) is the
**subject**. The animator only ever writes targets; the subject smooths towards them.

```json
{
  "formatVersion": 2,
  "extends": "mobends:bends/animators/biped.json",
  "@define": {},
  "@functions": {},
  "@on": {},
  "layers": []
}
```

## Keys

| Key             | Required | Meaning                                                                                                                                   |
| --------------- | -------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| `formatVersion` | yes      | `2`                                                                                                                                       |
| `extends`       | no       | A parent animator, by resource location. Its layers go first                                                                              |
| `@define`       | no       | The animator's definitions, read as `animator.<name>` by every layer ([Definitions](definitions-and-statements.md))     |
| `@functions`    | no       | The animator's functions, called as `{"animator.<name>": [...]}` ([Functions](definitions-and-statements.md#functions)) |
| `@on`           | no       | The animator's `enter`, `update` and `exit` statement lists                                                                               |
| `layers`        | no       | The layers, in order ([Layers & machines](layers-and-machines.md))                                                      |
| `@comment`      | no       | A note                                                                                                                                    |

## Layers composite in order

Every frame, layers are evaluated in order into one pose. Each layer is a state machine of nodes;
its current node's pose stack produces the layer's pose, which composites onto the result so far:
each item composes by its own `@space`, so an `override` item replaces what it writes and a `pre` /
`post` one adds to it. Later layers win.

## `extends`

```json
{"formatVersion": 2, "extends": "mobends:bends/animators/player.json", "layers": [ ... ]}
```

- The parent's layers come first, then the child's. A child adds layers on top; it can't remove
  or change the parent's.
- Parent and child share one `animator.` scope: the child reads the parent's names directly, and
  declaring a name the parent declares is an error. The same goes for functions, which is how
  files share them.
- The parent's `@on` lists run before the child's.
- The parent's `formatVersion` is checked too.
- On a server limiting resource packs, a layer is judged by the file that declares it: a parent's
  layers by the parent's file (see [Resource pack limits](resource-pack-limits.md)).

The shipped zombie, skeleton and pig zombie animators extend `biped.json`; `zombie_villager.json`
extends `zombie.json`, and `cow.json` extends `quadruped.json`. The player's stands alone.

## Extensions are separate animators

An [extension](types-and-extensions.md#extensions) names an animator whose layers
go on top of another type's animator. That animator is an animator of its own: it can `extends`
another, and it has its own `animator.` scope, so it never sees the names of the animator it
extends (and vice versa). What it shares with the mob is the built-ins and the `entity.` names of
the mob's model definition.

## When something goes wrong

A broken animator, or one that fails while animating, is reported once, in chat and in the log, and
the entity simply doesn't animate. A broken extension is reported the same way and left out; the
type's animator and the other extensions still animate.

## Shipped animators

| Animator                                                                                 | Used by                                                                                                                                 |
| ---------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| `biped.json`                                                                             | Parent of the humanoid mobs' animators                                                                                                  |
| `player.json`, `zombie.json`, `skeleton.json`, `pig_zombie.json`, `zombie_villager.json` | Players and humanoid mobs                                                                                                               |
| `villager.json`                                                                          | Villagers and witches                                                                                                                   |
| `creeper.json`, `iron_golem.json`, `spider.json`, `squid.json`, `wolf.json`              | Their mobs                                                                                                                              |
| `quadruped.json`, `cow.json`, `chicken.json`                                             | No mob yet: the pig, sheep, polar bear, cow, mooshroom and chicken ship [without a type file](model-definitions.md#shipped-definitions) |

All are under `mobends:bends/animators/`, and make good reading for what large animators look
like. `mobends_pal:bends/animators/player.json`, a built-in extension's, is a small one: it follows
[the vanilla model's pose](nodes.md#corevanilla_pose) while Player Animation Library moves a player.
