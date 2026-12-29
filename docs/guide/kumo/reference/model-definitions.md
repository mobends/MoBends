---
title: Model definitions
description: Every field of a model definition, which turns a vanilla model into a bendable one.
section: kumo-reference
order: 13
devOnly: true
---

A mob that never had a Mo' Bends treatment is described in
`assets/<namespace>/bends/models/<mob>.json`, and a [type file](types-and-extensions.md)
gives it to the mob. From the definition Mo' Bends builds the entity's data, the mutator that
replaces the vanilla model's parts with bendable ones, and the renderer; the animator does the rest.

```json
{
  "formatVersion": 2,
  "entity": "net.minecraft.entity.passive.EntityCow",
  "model": "net.minecraft.client.model.ModelQuadruped",
  "animator": "mobends:bends/animators/quadruped.json",
  "childScale": 0.5,
  "bones": [
    { "name": "head", "vanilla": { "field": "head", "index": 6 } },
    {
      "name": "body",
      "vanilla": { "field": "body", "index": 7 },
      "restRotation": [90, 0, 0]
    },
    {
      "name": "leg1",
      "vanilla": { "field": "leg1", "index": 2 },
      "split": { "axis": "y", "at": [0.5], "names": ["foreLeg1"] }
    }
  ]
}
```

The chicken's definition also declares the values its animator reads, from the entity's fields:

```json
"@define": {
  "flapWave":  {"live": {"add": [{"mcsin": [{"lerp": [{"field": ["oFlap"]}, {"field": ["wingRotation"]}, "partialTicks"]}]}, 1]}},
  "flapSpeed": {"live": {"lerp": [{"field": ["oFlapSpeed"]}, {"field": ["destPos"]}, "partialTicks"]}},
  "wingAngle": {"live": {"mul": ["entity.flapWave", "entity.flapSpeed", 57.29578]}}
}
```

## Top-level fields

| Field                    | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| ------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `formatVersion`          | `2`                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| `extends`                | Another model definition this one builds on (below)                                                                                                                                                                                                                                                                                                                                                                                                |
| `entity`                 | The entity class, fully qualified                                                                                                                                                                                                                                                                                                                                                                                                                  |
| `model`                  | Optional: restricts mutation to that model class and its subclasses                                                                                                                                                                                                                                                                                                                                                                                |
| `animator`               | The animator asset                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| `key`, `unlocalizedName` | Optional: override the registry's key and display name                                                                                                                                                                                                                                                                                                                                                                                             |
| `childScale`             | The scale a baby is drawn at. Default `0.5`                                                                                                                                                                                                                                                                                                                                                                                                        |
| `bones`                  | The bones (below)                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| `childBones`             | How bones change on a baby, by name, besides `childScale`: `offsetScale` (the scale of their offsets from their parents, default 1) and `globalOffset` (`[x, y, z]` before their parents' transforms). The wolf pup's head                                                                                                                                                                                                                         |
| `components`             | What the entity's data carries besides its bones (below)                                                                                                                                                                                                                                                                                                                                                                                           |
| `layers`                 | The renderer layers the model draws with (below)                                                                                                                                                                                                                                                                                                                                                                                                   |
| `attackComboTicks`       | A swing within this many ticks of the last counted one, while the main hand holds an item, isn't counted, so it continues a sword combo (see `entityTicksAfterAttack`). Default 0: every swing counts                                                                                                                                                                                                                                              |
| `smoothing`              | A bone's base smoothing, in ticks: what it gets in a frame where nothing in the animator smooths it (otherwise 0, at once), by name: a bone, a component, `root` or `center`. A number smooths both the rotation and the position; `{"rotation": 0.5, "position": [3, 1.7, 3]}` gives them apart (the position one number or one per axis). A part's position has none by default, applied as is. The player's animator is tuned for `root` at 0.5 |
| `center`                 | Where the renderer turns the `center` bone: `{"pivot": [x, y, z]}`, in model units from the entity's feet (+Y up), scaled with the model on a baby. Default: half the entity's height                                                                                                                                                                                                                                                              |
| `renderer`               | How the model is drawn (below)                                                                                                                                                                                                                                                                                                                                                                                                                     |
| `options`                | [Options](options.md) the user sets in the Mo' Bends menu, which the entity's animator reads as `option.<name>`. Extensions don't see them                                                                                                                                                                                                                                                                                       |
| `@define`, `@on`         | The [entity scope](definitions-and-statements.md#the-entity-scope): `entity.` names and their statement lists. The only place `field` and `exists` are written                                                                                                                                                                                                                                                                   |
| `@comment`               | A note                                                                                                                                                                                                                                                                                                                                                                                                                                             |

### `extends`

```json
{
  "formatVersion": 2,
  "extends": "mobends:bends/models/zombie.json",
  "entity": "...",
  "animator": "..."
}
```

The definition is the other one with its own on top:

- a bone of the same name replaces the other's where it stands; new bones come after;
- `@define` adds names (declaring one the other declares is an error);
- each `@on` list runs the other's statements first;
- `components`, `layers`, `childBones`, `smoothing`, `renderer` and `options` merge key by key;
- anything else is its own if it has it.

The zombie villager and the zombie pigman extend the zombie. A chain with a resource pack's file in
it is untrusted.

## Bones

| Field             | Meaning                                                                                                                                                                                                                                                                                                                                    |
| ----------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `name`            | The bone's name, as animators write it. It can't be `root` or `center`, the entity's own bones                                                                                                                                                                                                                                             |
| `vanilla`         | The vanilla part the bone takes over: `field`, the model's field by its development (MCP) name; `element`, its index for array fields; `index`, an optional fallback position in the model's box list (creation order). Every field or array slot that holds the part is replaced, found by identity                                       |
| `parent`          | Renders the bone inside another one; `position` is then relative to the parent. A stand-in takes the vanilla slot: it draws nothing, but what vanilla does through the field reaches the bone (its visibility, such as a player's skin-part toggles, and `postRender`, where vanilla attaches held items and hats)                         |
| `inheritRotation` | `false`: the bone sits where its parent puts it but doesn't turn with it, so its rotation is relative to the whole model, not to the parent. Bipeds' heads use it, to look where the entity looks however the body bends; a `pre` rotation of such a bone turns it about the model's axes. Only for a bone with a `parent`. Default `true` |
| `drawnAlone`      | A bone with a `parent` drawn where vanilla draws its part, through its parents' transforms, instead of inside its parent (a wolf pup's head, which vanilla draws outside the half-size body)                                                                                                                                               |
| `position`        | Where the bone sits (relative to its parent if it has one); moves its boxes with it. Default: its `pivot`, or else the vanilla rotation point, relative to the parent's                                                                                                                                                                    |
| `pivot`           | Where the bone turns, in model units, when not where the vanilla part does. The boxes stay where they are (a body that bends at the hips). What vanilla attaches to the part stays where vanilla puts it                                                                                                                                   |
| `restRotation`    | Constant `[x, y, z]` degrees the vanilla model held the part at (`setRotationAngles` constants), applied before the animated rotation                                                                                                                                                                                                      |
| `split`           | Cuts the part into segments (below)                                                                                                                                                                                                                                                                                                        |
| `overlay`         | Another bone this one lies over (a sleeve over an arm): it turns with that bone, at its pivot, and its boxes are split as that bone's, each piece riding its segment (open at the joints). It has no `parent`, `position`, `pivot` or `split` of its own                                                                                   |
| `inflate`         | Extra inflation of the boxes on top of the vanilla one, `[x, y, z]` per segment, the bone's own first: a hair, so faces that meet don't flicker                                                                                                                                                                                            |
| `boxes`           | The bone's own boxes, drawn instead of its vanilla part's (below)                                                                                                                                                                                                                                                                          |

### `split`

```json
"split": {"axis": "y", "at": [0.5], "names": ["foreLeg1"], "hinge": "front", "caps": true}
```

| Field   | Meaning                                                                                                                                                                                                                                                             |
| ------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `axis`  | `x`, `y` or `z`: the axis the part is cut along. Default `y`                                                                                                                                                                                                        |
| `at`    | Fractions along the axis where the part is cut                                                                                                                                                                                                                      |
| `names` | One name per cut: each cut adds a bone, a child of the previous segment pivoting at the cut, with the matching strip of the texture                                                                                                                                 |
| `hinge` | Puts the joints on an edge of the cut instead of its middle: `front` / `back` (−Z / +Z) or `top` / `bottom` (−Y / +Y). A joint hinges on the side opposite to where it bends (a knee at the front, an elbow at the back), so the segments stay joined when it bends |
| `caps`  | `true` draws the faces at the cuts, closing each segment, so a bent knee shows no gap                                                                                                                                                                               |

Knees, elbows, tails and tentacle joints are splits. What vanilla attaches to the bone
(`postRender`) follows every segment: a held item follows the forearm.

### `boxes`

The bone's own geometry, drawn instead of its vanilla part's (which still gives the texture size):
the spider's longer legs, or a bone with no vanilla part of its own (a spider's foreleg). A bone with
`boxes` can't be split or an overlay.

```json
"boxes": [{"uv": [18, 0], "from": [-1, -1, -1], "size": [16, 2, 2],
           "drawnSize": [20, 2, 2], "inflate": [0, 0, 0], "hide": ["left"],
           "faces": {"top": {"uvOffset": [0, 2], "rotate": "half_turn"}}}]
```

| Field       | Meaning                                                                                                          |
| ----------- | ---------------------------------------------------------------------------------------------------------------- |
| `uv`        | `[u, v]` texture offset, as vanilla's `addBox` takes it                                                          |
| `from`      | `[x, y, z]` corner, in the bone's frame                                                                          |
| `size`      | `[x, y, z]` size, which lays out the texture                                                                     |
| `drawnSize` | Optional: the size it is drawn at, its texture stretched over it                                                 |
| `offset`    | Optional: `[x, y, z]`                                                                                            |
| `inflate`   | Optional: `[x, y, z]`                                                                                            |
| `mirror`    | Optional: mirror the texture                                                                                     |
| `hide`      | Optional: faces not drawn: `left`, `right`, `top`, `bottom`, `front`, `back`                                     |
| `faces`     | Optional, per face: `uvOffset` `[u, v]` and `rotate` (`identity`, `clockwise`, `counter_clockwise`, `half_turn`) |

## `components`

What the entity's data carries besides its bones, name to kind. Layers and drivers find them by
these names; a component can't have a bone's name.

| Kind                  | Usual name                      | What it is                                                     |
| --------------------- | ------------------------------- | -------------------------------------------------------------- |
| `core:orientation`    | `rightHeldItem`, `leftHeldItem` | A smoothed rotation animators pose like a bone                 |
| `mobends:sword_trail` | `swordTrail`                    | The sword trail `mobends:sword_trail` feeds                    |
| `mobends:cape_wave`   | `capeWave`                      | The cape's ripple                                              |
| `mobends:spider_legs` | `legs`                          | Where the spider's feet are planted, shared by its leg drivers |

## `layers`

The renderer layers the model draws with, id to options. A vanilla layer no entry replaces is kept.

| Layer                    | Does                                                                                                                                                      |
| ------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `mobends:armor`          | Replaces vanilla's armour layer; armour follows the bones named as a biped's (`body`, `head`, `leftArm`, `leftForeArm`, ...)                              |
| `mobends:held_item`      | Replaces the held item layer; items follow `rightHeldItem` / `leftHeldItem`                                                                               |
| `mobends:custom_head`    | Replaces the worn-head layer: `{"bone": "head"}`                                                                                                          |
| `mobends:cape`           | Replaces the cape layer; follows `body` and `cape`                                                                                                        |
| `mobends:elytra`         | Replaces the elytra layer                                                                                                                                 |
| `mobends:creeper_charge` | Replaces the charged creeper's armour, which draws its own copy of the model: the copy is mutated by the same definition and posed from the entity's data |
| `mobends:sheep_wool`     | The same for the sheep's wool                                                                                                                             |
| `mobends:accessories`    | Adds Mo' Bends cosmetics                                                                                                                                  |
| `mobends:wolf_misc`      | Adds the wolf's mouth and tongue, hung from its `head`, `nose`, `mouth` and `tongue` bones                                                                |

The replacing layers exist because vanilla's draw their own unanimated copies of the model.

## `renderer`

| Field               | Meaning                                                                                                                                                                                                                                           |
| ------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `sneakOffset`       | Model units the model is raised while the entity sneaks: vanilla lowers a sneaking player, and the bent sneak pose needs it higher                                                                                                                |
| `flyingSneakOffset` | The same while a player flies. Default: `sneakOffset`                                                                                                                                                                                             |
| `firstPersonRest`   | Bones whose animated rotation is dropped while the first-person hand is drawn: the arm's chain from the body. Vanilla draws the first-person hand through the arm's field alone, so its stand-in draws the arm then, with its parents' transforms |
| `undoVanillaRock`   | `true`: the renderer turns the model back from the rock vanilla gives a walking iron golem, so the animator has the whole model to itself                                                                                                         |

## The entity scope

The entity scope is the model definition's alone. It is the one file every type, animator and
extension of the model shares: several types can choose one model (a pack's type for one player
name, and the default type), and if types declared entity values, which `entity.` names exist
would depend on which type won.

## Field names

Fields (`vanilla.field`, and `field` in expressions) are always named as in the development
environment (MCP names), for vanilla and modded classes alike. For each class from the entity (or
model) class up:

- **Vanilla classes** are looked up in generated tables of every `ModelRenderer` field of every
  vanilla model, and every numeric field of `Entity`, `EntityLivingBase` and the living entities.
  They read the fields directly, so they work in the obfuscated game. No SRG name ever appears in a
  definition.
- **Anything else** (a mod's own entity or model) is found by reflection under the same name, since
  mods are not obfuscated.

A vanilla field the tables lack falls back to reflection, which works in development only. The
tables hold numeric fields only, so a vanilla **boolean** field, or a step through a vanilla
**object** field (`ridingEntity`), is found in development only: in the game it takes its
`@fallback`.

## Trust

Model definitions are geometry, so on a server limiting resource packs they only come from trusted
sources (see [Resource pack limits](resource-pack-limits.md)).

## Shipped definitions

Mo' Bends' own definitions are in `mobends:bends/models/`. `player`, `zombie`, `skeleton`,
`zombie_villager`, `pig_zombie`, `squid`, `spider` and `wolf` are the default models of their entity
classes (an addon registers them with `registerDefinedEntity`); the others (`cow`, `mooshroom`,
`polar_bear`, `pig`, `sheep`, `creeper`, `chicken`, `villager`, `witch`, `iron_golem`) are given to
their mobs by type files. Their bones are listed in [Bones](bones.md).
