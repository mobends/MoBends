---
title: Client configuration
description: Every option a player can change in their own game, where it lives and what it does.
section: configuration
order: 1
---

Mo' Bends keeps its client settings in one file:

| Minecraft        | File                             | Format                  |
| ---------------- | -------------------------------- | ----------------------- |
| 1.20.1 and later | `.minecraft/config/mobends.json` | JSON                    |
| 1.12.2           | `.minecraft/config/mobends.cfg`  | Forge's INI-like format |

It holds the same settings on every version, and you rarely need to open it: everything in it can
be changed in game, in the Mo' Bends menu (press `G`, or use the mod list's **Config** button).

- **Settings**: the [per-entity settings](#per-entity-settings), one row for each kind of mob,
  including its [options](#options).
- **More Settings**, in the bottom right of Settings: the [mod options](#mod-options) below. On
  1.20.1 and later it's a window of Mo' Bends' own, and each list is written on one line, its
  entries separated by commas; a changed list reloads the animation as you leave the window. On
  1.12.2 it opens Forge's config screen.

Every change made in the menu is saved at once.

On 1.20.1 and later, `mobends.json` is written with the defaults the first time the game starts.
If it can't be read (a typo after editing it by hand), it's left alone, the problem is written to
the log, and the defaults are used. What you change in the menu isn't saved then: fix the file and
restart the game. A whole file looks like this:

```json
{
  "showSwordTrail": true,
  "showArrowTrails": true,
  "itemUseClassifications": ["mymod:slingshot=BOW"],
  "itemAttackClassifications": ["mymod:*_hammer=SWORD"],
  "keepArmorAsVanilla": ["mymod:*"],
  "keepEntityAsVanilla": ["minecraft:husk"],
  "animated": { "mobends:zombie": false },
  "typeRanks": {},
  "extensionRanks": {},
  "options": { "mobends:bends/models/player.json#spinAttack": 0.0 }
}
```

The sections below show both files.

## Mod options

These are top-level keys of `mobends.json` (under the `general` category of `mobends.cfg` on
1.12.2), and in the **More Settings** window. Changing one in game refreshes Mo' Bends right away.

| Option                      | In game                     | Default   | What it does                                                                       |
| --------------------------- | --------------------------- | --------- | ---------------------------------------------------------------------------------- |
| `showArrowTrails`           | Show Arrow Trails           | `true`    | Arrows in flight leave a trail                                                     |
| `showSwordTrail`            | Show Sword Trails           | `true`    | Swinging a sword leaves a trail                                                    |
| `itemUseClassifications`    | Item use classifications    | _(empty)_ | How _using_ an item is animated, for items Mo' Bends doesn't recognise (see below) |
| `itemAttackClassifications` | Item attack classifications | _(empty)_ | How _attacking_ with an item is animated (see below)                               |
| `keepArmorAsVanilla`        | Keep armor as vanilla       | _(empty)_ | Armour items drawn with their vanilla model, unbent (see below)                    |
| `keepEntityAsVanilla`       | Keep entity as vanilla      | _(empty)_ | Entity types that are never animated (see below)                                   |

```json
{
  "showArrowTrails": true,
  "showSwordTrail": true,
  "itemUseClassifications": ["mymod:magic_staff=bow"],
  "itemAttackClassifications": ["mymod:*_hammer=tool", "mymod:katana=sword"],
  "keepArmorAsVanilla": ["othermod:*"],
  "keepEntityAsVanilla": ["minecraft:pig"]
}
```

On 1.12.2:

```ini
general {
    B:showArrowTrails=true
    B:showSwordTrail=true

    S:itemUseClassifications <
        mymod:magic_staff=bow
     >

    S:itemAttackClassifications <
        mymod:*_hammer=tool
        mymod:katana=sword
     >

    S:keepArmorAsVanilla <
        othermod:*
     >

    S:keepEntityAsVanilla <
        minecraft:pig
     >
}
```

### Item patterns

The four list options match items or entities by their registry id, `namespace:path`, and both
halves can use a `*` wildcard at either end:

| Pattern                   | Matches                               |
| ------------------------- | ------------------------------------- |
| `minecraft:diamond_sword` | exactly that item                     |
| `mymod:*`                 | everything from `mymod`               |
| `mymod:*_sword`           | ids in `mymod` ending with `_sword`   |
| `mymod:steel_*`           | ids in `mymod` starting with `steel_` |
| `mymod:*crystal*`         | ids in `mymod` containing `crystal`   |
| `*:*_hammer`              | any mod's ids ending with `_hammer`   |

### Item classifications

Mo' Bends decides how an item is used and swung from what it is. A modded item it doesn't
recognise can be animated as one it does with an `item=classification` entry. The
classification is case-insensitive.

| Option                      | Classifications                                                                      | Animated as                                                                       |
| --------------------------- | ------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------- |
| `itemUseClassifications`    | `food`, `bow`, `shield`, `trident`, `spyglass`, `horn`, `brush`, `crossbow`, `spear` | eating or drinking, drawing a bow, raising a shield, and using each of the others |
| `itemAttackClassifications` | `fists`, `sword`, `tool`, `axe`, `stab`                                              | punching, the sword combo, a tool swing, the axe combo, a stab                    |

1.12.2 has only `food`, `bow` and `shield`, and `fists`, `sword` and `tool`.

When several entries match an item, **the last one in the list wins**, so put broad patterns
first and exceptions after them:

```json
"itemAttackClassifications": ["mymod:*=tool", "mymod:katana=sword"]
```

An entry without `=`, or with an unknown classification, is reported in chat as an invalid
configuration and skipped.

`performSpinAttack` was one of these before 2.0. It is now the player's
[Perform Spin Attack option](#options). If you had turned it off on 1.12.2, it stays off.

### Keeping things vanilla

- **`keepArmorAsVanilla`** lists armour items (patterns as above) that are drawn with their
  vanilla model. Use it for modded armour with a custom model that breaks when bent. Armour made
  with GeckoLib bends with the animation too; listing it keeps it as GeckoLib draws it.
- **`keepEntityAsVanilla`** lists entity types (`minecraft:zombie`, `othermod:*`) that are never
  animated. Use the ids of the version you play: the zombie pigman is
  `minecraft:zombified_piglin` on 1.20.1 and later. On 1.12.2 players have no entity id, so this
  can't turn players off there; use the [Animated](#animated) switch for that.

## Per-entity settings

Press `G` to open the Mo' Bends menu and pick **Settings**, beside its title. It lists every
**type** Mo' Bends loaded: its own, one for each mob it animates, and those of your resource packs and
mods. Each row shows its mob moving the way that type animates it. Search by the mob's name or the
type's id.

These settings are stored in the same file: under their own keys of `mobends.json`, or their own
categories of `mobends.cfg` on 1.12.2.

### Animated

Every type (the player's, the zombie's, the husk's, ...) has an on/off switch. Turned off, the type is
skipped: if a pack has another type for that mob, that one takes over, and if none matches, the mob is
drawn with the vanilla model and animation.

```json
"animated": { "mobends:zombie": false }
```

```ini
Animated {
    B:"mobends:player"=true
    B:"mobends:zombie"=true
    B:"mobends:spider"=false
}
```

Keys are type ids (`mobends:player`), and a type that isn't listed is on. On 1.20.1 and later, only the
ones you turned off are written.

Turning off `mobends:zombie` leaves the husk (`mobends:husk`) and the drowned (`mobends:drowned`)
animated, and so it is with the cave spider (`mobends:cave_spider`) beside the spider and the glow
squid (`mobends:glow_squid`) beside the squid. If you turned zombies off before these had switches of
their own, only `mobends:zombie` stays off; the others start on. To keep a mob vanilla whatever your
packs add, list it in [`keepEntityAsVanilla`](#keeping-things-vanilla) instead.

On 1.12.2 the husk still shares the zombie's switch, and the cave spider the spider's. Settings saved
there by Mo' Bends before 2.0, under the old keys, are carried over the first time they're read.

### Order

Resource packs and mods can give one entity several **types**: a different animation for a
player named `Dinnerbone`, say. When more than one applies, Mo' Bends picks the most specific one that
isn't switched off, and the menu shows an **Order** button on each of their rows so you can choose
yourself. Move types up and down like resource packs; the top one wins. **Reset** goes back to the
automatic order.

```json
"typeRanks": { "mobends:player": 0, "yourpack:dinnerbone_zombie_arms": 1 }
```

```ini
TypeRanks {
    I:"mobends:player"=0
    I:"yourpack:dinnerbone_zombie_arms"=1
}
```

A higher rank wins. A type that isn't listed has rank 0.

### Extensions

An **extension** adds animation on top of an entity's own (a wave, a dance) instead of replacing
it, and several can apply at once. Each one is for a single type: one for the zombie does nothing to
the husk. When a type has more than one, the menu shows an **Extensions** button on its row: the
extension at the top of the list is drawn on top of the others.

```json
"extensionRanks": { "mobends_wave:wave": 1, "mobends_dance:cow": 0 }
```

```ini
ExtensionRanks {
    I:"mobends_wave:wave"=1
    I:"mobends_dance:cow"=0
}
```

### Options

Some mobs have **options**: settings their animation offers. The player has **Perform Spin
Attack**, which ends the sword combo with a spin attack (a whirl slash), never while riding.
Resource packs and mods can add options of their own.

In the menu's settings, a mob with options shows an **Options** button. It lists each option,
where it comes from (the model, a type or an extension) and its default. A change applies at once;
**Reset** puts every option back to its default. Types that share a model, like the zombie's and the
husk's, share that model's options.

```json
"options": { "mobends:bends/models/player.json#spinAttack": 0.0 }
```

```ini
Options {
    D:"mobends:bends/models/player.json#spinAttack"=0.0
}
```

Only options you changed are stored, keyed by `<owner>#<name>`. An option you never changed
follows its default, even if a new version changes it.

## Resource packs

Animation content (types, extensions, animators, clips and model definitions) comes from mods
and resource packs, not from the config. Enable a resource pack with Mo' Bends animation as any
other, and press **Refresh Animations** in the Mo' Bends menu after editing one.

On a multiplayer server, the server decides what resource packs may do to animation. With the
default policy, a pack's animation is kept close to the regular one and its custom models are
ignored. See [Server configuration](server.md).

## Other files

Mo' Bends also keeps a few files in `.minecraft/config/mobends/`:

| File                  | What it is                                                                            |
| --------------------- | ------------------------------------------------------------------------------------- |
| `assets/`             | Cosmetic textures and models downloaded from mobends.com                              |
| `asset_manifest.json` | The versions of the downloaded assets, so they're only fetched again when they change |
| `account.json`        | The Mo' Bends account you linked, readable by you only                                |
| `env.json`            | Optional, for development: points the mod at another backend                          |

`env.json` is only read if it exists, and replaces the defaults key by key:

```json
{ "apiUrl": "http://localhost:3000" }
```

`apiUrl` (default `https://mobends.com`) is where cosmetics, player settings and assets come
from. Leave the file out to use the official site. Offline play is unaffected when the site
can't be reached.
