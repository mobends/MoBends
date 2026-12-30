# Configuration

## On the modern versions (`main`)

The client's settings are in `config/mobends.json` (`core/configuration/ClientConfig`): the mod's
own file, read and written the same way on every loader. It's written with the defaults the first
time the game starts. A file that can't be read is left alone (said in the log): the defaults are
used, and nothing changed in the menu is saved until the file is fixed and the game restarted. It holds what `mobends.cfg` held on 1.12.2, `ModConfig`'s
options and the Mo' Bends menu's settings alike:

```json
{
  "showSwordTrail": true,
  "showArrowTrails": true,
  "itemUseClassifications": ["mymod:slingshot=BOW"],
  "itemAttackClassifications": ["mymod:*_hammer=SWORD"],
  "keepArmorAsVanilla": ["mymod:*"],
  "keepEntityAsVanilla": ["minecraft:husk"],
  "animated": {"mobends:zombie": false},
  "typeRanks": {},
  "extensionRanks": {},
  "options": {"mobends:bends/models/player.json#spinAttack": 0.0}
}
```

| Key | Default | Effect |
|-----|---------|--------|
| `showSwordTrail`, `showArrowTrails` | `true` | Swords (and arrows) leave a trail |
| `itemUseClassifications` | none | `<item pattern>=<FOOD, BOW, SHIELD, TRIDENT, SPYGLASS, HORN, BRUSH, CROSSBOW or SPEAR>`: how using a matching item is animated, in place of how its kind is; the last matching entry wins |
| `itemAttackClassifications` | none | `<item pattern>=<FISTS, SWORD, TOOL, AXE or STAB>`: the same for attacking |
| `keepArmorAsVanilla` | none | Item patterns: armour drawn as vanilla draws it, even on a bent entity |
| `keepEntityAsVanilla` | none | Entity type patterns (today's ids, `minecraft:zombified_piglin`): never animated |
| `animated` | every type on | By Mo' Bends type id (`mobends:player`). A `false` entry skips that type when picking an animation |
| `typeRanks`, `extensionRanks` | none | The order the user gave entity types and extensions, by id; absent means 0 |
| `options` | none | The values the user gave options, by `<owner>#<name>`; absent means the option's default |

The Mo' Bends menu edits it, and every change is saved at once: its Settings window sets `animated`,
the ranks (Order, Extensions) and `options`; its More Settings window the trails and the lists, each
list written as one line, its entries separated by commas (a changed list reloads the animation as
the window is left).

Settings lists one row per Mo' Bends type. Turning off `mobends:zombie` leaves `mobends:husk`
and `mobends:drowned` enabled. If a pack adds another type for zombies, that type can still win.
Use `keepEntityAsVanilla` with `minecraft:zombie` to keep zombies vanilla across all packs.
Older `animated` entries apply to the type with the same id. The new types start enabled.

A pattern is a `namespace:path` whose namespace and path may each start or end with `*`
(`minecraft:*_sword`, `*:*`); without a namespace it's `minecraft`'s.

A server's rules for its players' resource packs are in its `config/mobends-server.json` (see
[server-networking.md](server-networking.md)).

The mobends.com API's files are under `config/mobends/`, as on 1.12.2 (see *Files* below):
`env.json` (optional, `apiUrl` only), `account.json` (the signed-in Mo' Bends account, readable by
the player only), `assets/` and `asset_manifest.json` (the downloaded supporter accessories). See
[api-communication.md](api-communication.md).

The rest of this page describes the 1.12.2 mod.

## Files

| File | Format | Purpose |
|------|--------|---------|
| `~/.minecraft/config/mobends.cfg` | Forge INI | The mod's options (`ModConfig`, editable in Forge's config screen, category `general`, which the Mo' Bends menu's More Settings button opens), and the client settings made in the Mo' Bends menu (per-entity enable, type and extension order, options) |
| `config/mobends.cfg` (server) | Forge INI | The same file on a server: also what the server allows resource packs, sent to players (see [server-networking.md](server-networking.md)) |
| `~/.minecraft/config/mobends/env.json` | JSON | Optional: override `apiUrl` |
| `~/.minecraft/config/mobends/assets/` | binary | Downloaded remote assets |
| `~/.minecraft/config/mobends/asset_manifest.json` | JSON | Version hashes for downloaded assets |

Animation content (types, extensions, animators, clips, model definitions) comes from mods and
resource packs, not from config files; see [content.md](content.md).

Forge's `@Config` and the Mo' Bends menu share one `Configuration` object for `mobends.cfg`
(`CoreConfig` takes the one Forge keeps), each with categories of its own, so a save from either
writes both. Two `Configuration`s on the file would each overwrite the other's changes.

## Mod Options (`ModConfig`)

The Config button of Forge's Mods list opens the Mo' Bends menu (`MoBendsGuiFactory`); leaving the
menu returns to the Mods list. The menu's More Settings button opens Forge's config screen for
these options.

| Option | Default | Effect |
|--------|---------|--------|
| `showArrowTrails` | `true` | Arrows leave a trail |
| `showSwordTrail` | `true` | Swords leave a trail |
| `itemUseClassifications` | none | `item=classification` entries (wildcards allowed) deciding how using an item is animated |
| `itemAttackClassifications` | none | The same for attacking with an item |
| `keepArmorAsVanilla` | none | Armor items (patterns) drawn with their vanilla model |
| `keepEntityAsVanilla` | none | Entity types (patterns) that are never animated |

Changing them refreshes Mo' Bends (`CoreClient.refresh()`).

`performSpinAttack` was one of them before 2.0; it is the player's `spinAttack` option now (see
below). A config that turned it off turns the option off, once, and loses the old setting.

## Client Config (`CoreClientConfig`)

```ini
[Animated]
player = true
zombie = true
# ... one entry per registered entity bender

[TypeRanks]
# the order the user gave matching entity types (Settings → Order), by type id; absent means 0

[ExtensionRanks]
# the order the user gave an entity's extensions (Settings → Extensions), by extension id; absent means 0

[Options]
# the values the user gave options (Settings → Options), by <owner>#<name>; absent means the option's default
D:"mobends:bends/models/player.json#spinAttack"=0.0
```

Options are declared by model definitions, type files and extension files (see
[Options](guide/kumo/reference/options.md)); `KumoOptions` keeps their values, and tells `CoreClientConfig` of every change.

## Environment Override (`EnvironmentModule`)

```json
{ "apiUrl": "http://localhost:3000" }
```

Only loaded if the file exists. Used for development against a local backend.

## Network Configuration (server-sent, not persisted)

Received via `MessageConfigResponse` on each world join. See [server-networking.md](server-networking.md).
