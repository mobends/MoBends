---
title: Replacing an animator
description: Give some entities a different animator with entity types and selectors, and build on an existing animator with extends.
section: kumo-tutorials
order: 11
devOnly: true
---

## Extensions vs types

An **extension** adds layers on top of an animation. An **entity type** decides which model and
animator an entity gets in the first place. Use a type when you want to replace the animation
entirely, or only for some entities: one player, slim-armed skins, a modded mob.

## A type file

Types live in `assets/<namespace>/bends/types/`. This one gives the player named `BendyTester` a
different animator:

```json
{
  "formatVersion": 2,
  "id": "mypack:bendy_tester",
  "selector": {
    "and": [
      { "core:entity_type": ["minecraft:player"] },
      { "core:player_name": ["BendyTester"] }
    ]
  },
  "model": "mobends:player",
  "animator": "mypack:bends/animators/zombie_arms.json"
}
```

| Field      | Meaning                                                                                                                                            |
| ---------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| `id`       | names the type. The user's ordering is stored by it                                                                                                |
| `selector` | a condition on the entity: which entities this type is for. Left out, every entity                                                                 |
| `animator` | optional: the animator. Left out, the model's own                                                                                                  |
| `model`    | a model key (`mobends:player`), a model definition file, or `vanilla` (the entity stays vanilla). Every type names one                             |
| `@when`    | optional: a condition known when the file loads, such as `{"core:minecraft_version": [">=", "1.10"]}`. While it doesn't hold, the type is left out |

## Selectors

A type's selector is a condition, but it runs **before** the entity has any animation data, so it
can only use operations that read the entity itself:

| Operation                                                        | Holds for                                                |
| ---------------------------------------------------------------- | -------------------------------------------------------- |
| `{"core:entity_type": ["minecraft:cow", "minecraft:pig"]}`       | entities of these types (`minecraft:player` for players) |
| `{"core:player_name": ["Dinnerbone", "jeb_"]}`                   | players with one of these profile names, ignoring case   |
| `{"core:player_uuid": ["069a79f4-44e9-4726-a5be-fca90e38aaf5"]}` | players with one of these UUIDs (survives renames)       |
| `{"mobends:skin_variant": ["slim"]}`                             | players whose skin has `slim` (or `default`) arms        |

Combine them with `and`, `or`, `not` and `if`. No built-in values and no edge triggers are allowed
here.

```json
"selector": {"and": [{"core:entity_type": ["minecraft:player"]},
                     {"or": [{"core:player_name": ["Dinnerbone", "jeb_"]}, {"mobends:skin_variant": ["slim"]}]}]}
```

A skin variant can change while the game runs (it reads `default` until the skin downloads), and
an entity can change type mid-life. KUMO takes care of that for you.

## Building on an animator: `extends`

You rarely want to rewrite the player's whole animation. `extends` puts a parent animator's layers
first, and yours after them:

```json
{
  "formatVersion": 2,
  "extends": "mobends:bends/animators/player.json",
  "layers": [
    {
      "defaultOnEntry": "zombie_arms",
      "nodes": {
        "zombie_arms": {
          "core:pose": {
            "pose": [
              {
                "core:rotate": {
                  "bone": "rightArm",
                  "axis": "x",
                  "angle": {
                    "add": [
                      { "mul": [{ "sin": [{ "mul": ["ticks", 0.1] }] }, 6] },
                      -85
                    ]
                  }
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "leftArm",
                  "axis": "x",
                  "angle": {
                    "add": [
                      {
                        "mul": [
                          {
                            "sin": [
                              { "add": [{ "mul": ["ticks", 0.1] }, 3.14] }
                            ]
                          },
                          6
                        ]
                      },
                      -85
                    ]
                  }
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "rightForeArm",
                  "axis": "x",
                  "angle": 0
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "leftForeArm",
                  "axis": "x",
                  "angle": 0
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

Save it as `assets/mypack/bends/animators/zombie_arms.json`. `BendyTester` now walks, jumps and
swims like any player, with arms stretched out like a zombie, swaying gently out of step.

An animator that `extends` another shares its `animator.` scope: you can read the parent's
`animator.` names directly (but not declare one with the same name), and the parent's `@on` lists
run before yours.

## Which type wins?

More than one type can match an entity: Mo' Bends' own `mobends:player` type matches every player,
and so does yours for `BendyTester`. Exactly one of those that are switched on applies, chosen by:

1. **Rank**, higher first. Every type starts at 0, and only the user changes ranks.
2. **Number of conditions**, more first. Your selector has two (`core:entity_type` and
   `core:player_name`); `mobends:player`'s selector (`core:entity_type` alone) counts one. So yours
   wins without any ranking.
3. **Id**, alphabetically, as the final tie breaker.

How conditions are counted: every operation counts 1. `and` adds up its parts, `or` takes the
fewest of its branches (it only holds as narrowly as its broadest branch), `not` counts 1, and a
type without a selector counts 0.

## Letting the user choose

The **Settings** of the Mo' Bends menu (**G**) list every type, yours included, each with a switch of
its own. A type that's switched off is skipped, so the next one that matches takes over. Types that
share a mob get an **Order** button. It lists them in precedence order, and the user moves them up and
down like resource packs. That sets ranks, stored in the client config (see
[Client configuration](../../configuration/client.md)). **Reset** puts them back to 0.

## Extensions follow types

An extension names the type it extends. When your `mypack:bendy_tester` type wins, extensions
written for `mobends:player` **don't** apply to that player: they need their own extension files
naming `mypack:bendy_tester`.

## Try it

Make every player with a slim skin use your zombie-arms animator, unless the user reorders them:

```json
{
  "formatVersion": 2,
  "id": "mypack:slim_zombies",
  "selector": {
    "and": [
      { "core:entity_type": ["minecraft:player"] },
      { "mobends:skin_variant": ["slim"] }
    ]
  },
  "model": "mobends:player",
  "animator": "mypack:bends/animators/zombie_arms.json"
}
```

**Next:** [Animating a new mob](animating-a-new-mob.md)
