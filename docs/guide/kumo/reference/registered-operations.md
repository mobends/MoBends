---
title: Registered operations
description: Operations registered in Java, and reading the entity's fields from a model definition.
section: kumo-reference
order: 11
devOnly: true
---

**Registered operations** have a namespaced name (`core:holds_item`) and take arguments of their own
kinds: often strings written out, such as a hand or an item id. Each applies to entities of a class
and its subclasses: written in an animator for an entity of another class, it takes its
`@fallback`, or the animator fails to load.

```json
{"core:holds_item": ["main_hand", "minecraft:bow"]}
{"core:is_flying": [], "@fallback": false}
```

## Operations

| Operation                              | Arguments                                                                                                                                                                             | Value                                                                                                                                                                                                                                                                                            | Applies to      |
| -------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | --------------- |
| `core:holds_item`                      | `[hand, item]`: `main_hand` or `off_hand`, an item id                                                                                                                                 | boolean: the hand holds that item                                                                                                                                                                                                                                                                | living entities |
| `core:holds_any_item`                  | `[hand]`                                                                                                                                                                              | boolean: the hand holds anything                                                                                                                                                                                                                                                                 | living entities |
| `core:active_hand_side`                | `[side]`: `left` or `right`                                                                                                                                                           | boolean: the hand on that side is using an item                                                                                                                                                                                                                                                  | living entities |
| `core:charged_crossbow_side`           | `[side]`: `left` or `right`                                                                                                                                                           | boolean: the hand on that side holds a loaded crossbow                                                                                                                                                                                                                                           | living entities |
| `core:crossbow_charge_time`            | none                                                                                                                                                                                  | number: the ticks the crossbow in use takes to load                                                                                                                                                                                                                                              | living entities |
| `core:equipment_name`                  | `[slot, pattern]`: `mainhand`, `offhand`, `head`, `chest`, `legs`, `feet` (`body`, an animal's armour, on 1.21+), and a Java regular expression (start it with `(?i)` to ignore case) | boolean: the display name of what is in the slot matches the pattern as a whole                                                                                                                                                                                                                  | living entities |
| `core:is_flying`                       | none                                                                                                                                                                                  | boolean: the player flies (creative or spectator flight, not an elytra). For other players it is told from how they move                                                                                                                                                                         | players         |
| `core:ledge_ahead`                     | none                                                                                                                                                                                  | boolean: a block in front of the feet, at most 1.5 blocks high, with room for the entity on top: what it climbs onto as it jumps (front is the way its body faces). Read as it lifts off, it tells a climb from a jump                                                                           | living entities |
| `mobends:use_action`                   | `[action]`: `food`, `bow`, `shield`, `trident`, `spyglass`, `horn`, `brush`, `crossbow` or `spear`                                                                                    | boolean: the item in use is used as that, whatever the other hand holds (Mo' Bends' classification, which the [client config](../../configuration/client.md#item-classifications) can change). Minecraft has spears from 26.x on: before, `spear` only holds for an item the user's config names | living entities |
| `mobends:attack_action`                | `[action]`: `fists`, `sword`, `tool`, `axe` or `stab`                                                                                                                                 | boolean: the held item attacks as that (the config can change it too). `tool` also holds for an `axe` and a `stab` item, so an animator without moves for them swings them as tools: one that has them asks for those first                                                                      | living entities |
| `mobends:compat_pal_animation_playing` | none                                                                                                                                                                                  | boolean: Player Animation Library plays an animation on the player (any of its layers is active: Better Combat's attacks and weapon poses, emotes). Read on 26.x; without the library, or before 26.1, it never holds                                                                            | players         |
| `mobends:compat_pal_bone_active`       | `[bone]`, one PAL bone name: `head`, `torso`, `right_arm`, `left_arm`, `right_leg` or `left_leg`                                                                                      | boolean: active Player Animation Library layers control this part of the player. Never holds without the library, or before 26.1                                                                                                                                                                 | players         |
| `mobends:is_sitting`                   | none                                                                                                                                                                                  | boolean: the wolf sits                                                                                                                                                                                                                                                                           | wolves          |
| `mobends:wolf_interested_angle`        | none                                                                                                                                                                                  | number: the head's tilt while begging, degrees                                                                                                                                                                                                                                                   | wolves          |
| `mobends:wolf_shake_angle`             | `[offset]`, a number written out: how far behind the head the part shakes (vanilla's: head 0, mane −0.08, tail −0.2)                                                                  | number: the part's roll while shaking off water, degrees                                                                                                                                                                                                                                         | wolves          |
| `mobends:wolf_tail_rotation`           | none                                                                                                                                                                                  | number: the tail's raise, as vanilla's model has it, degrees                                                                                                                                                                                                                                     | wolves          |
| `mobends:is_beside_climbable`          | none                                                                                                                                                                                  | boolean: the spider is against a wall it climbs                                                                                                                                                                                                                                                  | spiders         |
| `mobends:spider_wall_rotation`         | none                                                                                                                                                                                  | number: the horizontal angle of the wall the spider climbs, degrees; 0 when it climbs none                                                                                                                                                                                                       | spiders         |
| `mobends:rowing`                       | `[vessel]`: `any`, `boat` or `raft`                                                                                                                                                   | boolean: the entity steers a boat of that kind (a raft is the bamboo one)                                                                                                                                                                                                                        | living entities |
| `mobends:oar_reach`                    | none                                                                                                                                                                                  | number: how far forward the oar handles are, from 0 (pulled back) to 1 (reached forward)                                                                                                                                                                                                         | living entities |
| `mobends:oar_grip`                     | `[side, axis]`: `left` or `right`, then `x`, `y` or `z`                                                                                                                               | **double**: where that oar's handle is in the world. Reading it moves the boat's oars forward, out of a passenger's way                                                                                                                                                                          | living entities |

`core:minecraft_version`, `core:mod_loaded` and `core:mod_version` are registered operations too. They
read no entity, so they apply to every one: see
[Expressions](expressions.md#telling-minecraft-versions-apart).

## Selector-safe operations

[Type selectors](types-and-extensions.md#selectors) run before an entity has any
data, so they may only use **selector-safe** operations, which read the entity alone. They work in
animators too. The Minecraft version and installed mod operations are selector-safe as well.

| Operation              | Arguments                                                                        | Holds for                                                                           |
| ---------------------- | -------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------- |
| `core:entity_type`     | one or more registry ids; `minecraft:player` stands for players, which have none | an entity of one of these types                                                     |
| `core:player_name`     | one or more names                                                                | a player whose profile name (never the display name) is one of these, ignoring case |
| `core:player_uuid`     | one or more UUIDs                                                                | a player with one of these UUIDs, which stay the same when it renames               |
| `mobends:skin_variant` | `default` or `slim`                                                              | a player whose skin has these arms                                                  |

## `@fallback`

`@fallback` takes any expression of the operation's type: another operation, a name, a constant.

- If the operation doesn't apply to the entity's class, the fallback is compiled instead.
- `@fallback` on an operation that takes none (one that can always be computed) is an error.
- An operation that isn't registered (its mod isn't installed) is an error, `@fallback` or not. See
  [Telling installed mods apart](expressions.md#telling-installed-mods-apart).

## Reading the entity: `field`

```json
{ "field": ["ridingEntity", "motionX"] }
```

reads the entity's `ridingEntity.motionX`: the arguments are a **path**, one field per step, starting
at the entity.

**`field` is written only in a model definition's `@define` and `@on`**; anywhere else it is a load
error. Animators read the `entity.` names a model definition declares, and stay portable: how a mob
provides a value stays in its own files.

- **Resolved when the file loads.** Each step is looked up on the declared type of the step before
  it, starting at the entity's class and walking up superclasses.
- **The last field must be a number or a boolean.** A Java `double` or `long` field is a double, any
  other number a number, and that is the expression's type.
- **Minecraft's fields are named as 1.12 named them** (their development, or MCP, names), on every
  Minecraft version; a mod's fields by their own names (see
  [Field names](model-definitions.md#field-names)). A name Mo' Bends can't find on
  the running version takes the `@fallback`.
- **`@fallback`** takes any expression of the same type. If the path can't be resolved on the
  entity's class, the fallback is compiled instead. If a step is `null` while animating (not riding
  anything), the fallback is evaluated for that frame; without one, the value is 0, or false.
  Without a fallback, a path that can't be resolved is a load error.

```json
{"field": ["destPos"], "@fallback": {"field": ["flapTarget"]}}
{"field": ["ridingEntity", "renderYawOffset"], "@fallback": 0}
{"field": ["isCharging"], "@fallback": false}
```

### `exists`

`{"exists": ["ridingEntity"]}` holds while every step of the path is there (none of them `null`). A
path the entity's class doesn't have never holds. Model definitions only, like `field`.

### Interpolation

Interpolating between ticks is written out:

```json
{
  "lerp": [
    { "field": ["oFlap"] },
    { "field": ["wingRotation"] },
    "partialTicks"
  ]
}
```

## Adding operations

Mods register their own operations, drivers and selector-safe operations from Java through the
addon API (`IAddon.registerContent(AddonAnimationRegistry)`); their names carry the mod's id.
Registering after the first animator has loaded is refused.
