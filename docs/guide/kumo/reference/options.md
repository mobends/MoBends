---
title: Options
description: Settings the user changes in the Mo' Bends menu, declared by your files and read by your animators.
section: kumo-reference
order: 15
devOnly: true
---

An **option** is a value the user sets in the Mo' Bends menu (Settings → _Options_, next to the
mob), which an animator reads as `option.<name>`. Use one for a choice that is a matter of taste:
whether the sword combo ends with a spin, how much a tail sways.

Animators don't declare options. Model definitions, type files and extension files do, in their
`options`. That way the menu knows them before any animator loads, and an animator shared by
several mobs or extensions never makes them share a setting.

```json
"options": {
  "spinAttack": {"default": true, "label": "mobends.option.spin_attack"},
  "sway":       {"default": 1, "min": 0, "max": 2, "step": 0.1, "label": "yourpack.option.sway"}
}
```

| Key          | Required     | Meaning                                                                                                                    |
| ------------ | ------------ | -------------------------------------------------------------------------------------------------------------------------- |
| `default`    | yes          | A boolean (the menu shows a switch) or a number (buttons that step it down and up). Its type is the option's               |
| `min`, `max` | for a number | The number's range. A boolean has none                                                                                     |
| `step`       | no           | What a number moves by, and the values it can take (counted from `min`). Absent: a twentieth of its range                  |
| `label`      | no           | A language key; packs can ship their own `.lang` files. Absent or not translated, the menu shows the key, or else the name |

An option's name has no dot in it. A `min`, `max` or `step` on a boolean is a load error, and so is any
key not listed here (except `@comment`).

## Who reads what

- **A type's animator** reads the options of its model definition and of its type file. Mo' Bends'
  own types declare none, so their animators read their model definitions'. The two can't declare
  the same name. Types that share a model share its options: the zombie, the husk and the drowned, say.
- **An extension's animator** reads only its extension file's options.
- **Reading an option nothing declares** is an error when the animator loads, as for an `entity.`
  name.

## Behaviour

- **Read only.** A `set` statement or a driver writing an option is an error, and an option is not
  a function: only the user changes it.
- **Read every frame.** A change in the menu shows at once, without reloading anything.
- **Stored by its owner.** The client config keeps only the values the user changed, under
  `Options`, by `<owner>#<name>`. The owner is the model definition's location
  (`mobends:bends/models/player.json`), the type's id or the extension's id. A value the user never
  changed isn't stored, so the option follows its file's default, even when a new version of the
  file changes it.
- **`extends`.** A model definition that extends another has its options too, key by key, its own
  winning, stored under its own location.

## Example: the spin attack

The player's model definition declares `spinAttack`, which ends the sword combo with the whirl. Its
animator reads it in a definition:

```json
"canSpinAttack": {"live": {"and": ["option.spinAttack", {"not": ["entityIsRiding"]}, {"not": ["animator.elytraFlying"]}]}}
```

This replaces the `mobends:spin_attack_enabled` operation and the `performSpinAttack` config
option of earlier versions.
