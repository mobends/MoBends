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
| `entity`                 | The entities it is for: a registry id (`minecraft:fox`), the entities of that type alone; or a class, fully qualified, those of that class and its subclasses; or a list of them (`["minecraft:zombie", "minecraft:husk"]`). Names this Minecraft version doesn't know are skipped. Mo' Bends 1.12.2 reads only a single class name (see [Field names](#field-names))                                                                              |
| `model`                  | Optional: bends only models of that class and its subclasses, named as a class is (see [Field names](#field-names))                                                                                                                                                                                                                                                                                                                                |
| `animator`               | The animator asset                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| `key`, `unlocalizedName` | Optional: override the registry's key and display name (the name on 1.12.2 only). `key` is required when the first `entity` is another mod's class, which has no id to make a [key](types-and-extensions.md#model-keys) from                                                                                                                                                                                                                       |
| `childScale`             | The scale a baby is drawn at. Default `0.5`                                                                                                                                                                                                                                                                                                                                                                                                        |
| `bones`                  | The bones (below)                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| `childBones`             | How bones change on a baby, by name, besides `childScale`: `offsetScale` (the scale of their offsets from their parents, default 1) and `globalOffset` (`[x, y, z]` before their parents' transforms). The wolf pup's head                                                                                                                                                                                                                         |
| `components`             | What the entity's data carries besides its bones (below)                                                                                                                                                                                                                                                                                                                                                                                           |
| `layers`                 | The renderer layers the model draws with (below)                                                                                                                                                                                                                                                                                                                                                                                                   |
| `attackComboTicks`       | A swing within this many ticks of the last counted one, while the main hand holds an item, isn't counted, so it continues a sword combo (see `entityTicksAfterAttack`). Default 0: every swing counts                                                                                                                                                                                                                                              |
| `smoothing`              | A bone's base smoothing, in ticks: what it gets in a frame where nothing in the animator smooths it (otherwise 0, at once), by name: a bone, a component, `root` or `center`. A number smooths both the rotation and the position; `{"rotation": 0.5, "position": [3, 1.7, 3]}` gives them apart (the position one number or one per axis). A part's position has none by default, applied as is. The player's animator is tuned for `root` at 0.5 |
| `center`                 | Where the renderer turns the `center` bone: `{"pivot": [x, y, z]}`, in model units from the entity's feet (+Y up), scaled with the model on a baby. Default: half the entity's height                                                                                                                                                                                                                                                              |
| `renderer`               | How the model is drawn (below)                                                                                                                                                                                                                                                                                                                                                                                                                     |
| `options`                | [Options](options.md) the user sets in the Mo' Bends menu, which the entity's animator reads as `option.<name>`. Extensions don't see them                                                                                                                                                                                                                                                                                                         |
| `@define`, `@on`         | The [entity scope](definitions-and-statements.md#the-entity-scope): `entity.` names and their statement lists. The only place `field` and `exists` are written                                                                                                                                                                                                                                                                                     |
| `@variants`              | Values that depend on the Minecraft version (below)                                                                                                                                                                                                                                                                                                                                                                                                |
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

The zombie villager and the zombie pigman extend the zombie, and the wither skeleton the skeleton. A
chain with a resource pack's file in it is untrusted.

### `@variants`

One definition can serve every Minecraft version. `@variants` is a list of objects, each an `@when`
and the fields it merges into the definition when that holds, in order, the way a definition is
merged into the one it [`extends`](#extends). The zombie pigman is drawn with the piglin's model
after 1.12.2, so its variant names that model and adds the player's overlays it has:

```json
"@variants": [
  {"@when": {"core:minecraft_version": [">", "1.12.2"]},
   "model": "net.minecraft.client.model.ModelPlayer",
   "bones": [{"name": "bodywear", "vanilla": {"field": "bipedBodyWear"}, "overlay": "body"}]}
]
```

- An `@when` has to be known when the definition loads: constants and constant operations only,
  such as
  [`core:minecraft_version`](expressions.md#telling-minecraft-versions-apart) or
  [`core:mod_loaded`](expressions.md#telling-installed-mods-apart). Anything else is a load error.
- A variant can't set `extends`, `formatVersion` or `@variants`.
- Variants are merged after `extends`, and a parent's into the parent first, so a child's own fields
  and variants override them.

## Bones

| Field             | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| ----------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `name`            | The bone's name, as animators write it. It can't be `root` or `center`, the entity's own bones                                                                                                                                                                                                                                                                                                                                                              |
| `vanilla`         | The model's part the bone takes over: `part`, its path in the model's part tree (`body/left_arm`, on 1.20.1 and later only); or `field`, the model's field holding it (see [Field names](#field-names)), and `element`, its index for array fields. `index`, a fallback position in the model's box list (creation order), is read on 1.12.2 only. Every field or array slot that holds the part is replaced, found by identity                             |
| `parent`          | Renders the bone inside another one, declared before it; `position` is then relative to the parent. The parent can be a segment of a split bone (a hand hanging from `rightForeArm`), which turns where its cut puts it. A stand-in takes the vanilla slot: it draws nothing, but what vanilla does through the field reaches the bone (its visibility, such as a player's skin-part toggles, and `postRender`, where vanilla attaches held items and hats) |
| `inheritRotation` | `false`: the bone sits where its parent puts it but doesn't turn with it, so its rotation is relative to the whole model, not to the parent. Bipeds' heads use it, to look where the entity looks however the body bends; a `pre` rotation of such a bone turns it about the model's axes. Only for a bone with a `parent`. Default `true`                                                                                                                  |
| `drawnAlone`      | A bone with a `parent` drawn where vanilla draws its part, through its parents' transforms, instead of inside its parent (a wolf pup's head, which vanilla draws outside the half-size body)                                                                                                                                                                                                                                                                |
| `position`        | Where the bone sits (relative to its parent if it has one); moves its boxes with it. Default: its `pivot`, or else the vanilla rotation point, relative to the parent's                                                                                                                                                                                                                                                                                     |
| `pivot`           | Where the bone turns, in model units, when not where the vanilla part does. The boxes stay where they are (a body that bends at the hips). What vanilla attaches to the part stays where vanilla puts it                                                                                                                                                                                                                                                    |
| `restRotation`    | Constant `[x, y, z]` degrees the vanilla model held the part at (`setRotationAngles` constants), applied before the animated rotation                                                                                                                                                                                                                                                                                                                       |
| `split`           | Cuts the part into segments (below)                                                                                                                                                                                                                                                                                                                                                                                                                         |
| `overlay`         | Another bone, declared before it, that this one lies over (a sleeve over an arm): it turns with that bone, at its pivot, and its boxes are split as that bone's, each piece riding its segment (open at the joints). It has no `parent`, `position`, `pivot` or `split` of its own                                                                                                                                                                          |
| `inflate`         | Extra inflation of the boxes on top of the vanilla one, `[x, y, z]` per segment, the bone's own first: a hair, so faces that meet don't flicker                                                                                                                                                                                                                                                                                                             |
| `boxes`           | The bone's own boxes, drawn instead of its vanilla part's (below)                                                                                                                                                                                                                                                                                                                                                                                           |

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

| Field       | Meaning                                                                                                                                                                                                                                                                                                                                    |
| ----------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `uv`        | `[u, v]` texture offset, as vanilla's `addBox` takes it                                                                                                                                                                                                                                                                                    |
| `from`      | `[x, y, z]` corner, in the bone's frame                                                                                                                                                                                                                                                                                                    |
| `size`      | `[x, y, z]` size, which lays out the texture                                                                                                                                                                                                                                                                                               |
| `drawnSize` | Optional: the size it is drawn at, its texture stretched over it                                                                                                                                                                                                                                                                           |
| `offset`    | Optional: `[x, y, z]`                                                                                                                                                                                                                                                                                                                      |
| `inflate`   | Optional: `[x, y, z]`                                                                                                                                                                                                                                                                                                                      |
| `mirror`    | Optional: mirror the texture                                                                                                                                                                                                                                                                                                               |
| `hide`      | Optional: faces not drawn: `left`, `right`, `top`, `bottom`, `front`, `back`                                                                                                                                                                                                                                                               |
| `faces`     | Optional, per face: `uvOffset` `[u, v]`, `flip` (`true` mirrors its texture left to right, before it is turned) and `rotate` (`identity`, `clockwise`, `counter_clockwise`, `half_turn`). Vanilla draws a box's bottom face mirrored, so a box laid along another axis than vanilla's (the wolf's body) needs `flip` where that face lands |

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

| Layer                    | Does                                                                                                                                                                                                                                      |
| ------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `mobends:armor`          | Replaces vanilla's armour layer; armour follows the bones named as a biped's (`body`, `head`, `leftArm`, `leftForeArm`, ...), another mod's armour model too: what hangs off a limb (a gauntlet, a knee pad) rides the half it hangs from |
| `mobends:held_item`      | Replaces the held item layer; items follow `rightHeldItem` / `leftHeldItem`                                                                                                                                                               |
| `mobends:custom_head`    | Replaces the worn-head layer: `{"bone": "head"}`                                                                                                                                                                                          |
| `mobends:cape`           | Replaces the cape layer; follows `body` and `cape`                                                                                                                                                                                        |
| `mobends:elytra`         | Replaces the elytra layer                                                                                                                                                                                                                 |
| `mobends:creeper_charge` | Replaces the charged creeper's armour, which draws its own copy of the model: the copy is mutated by the same definition and posed from the entity's data                                                                                 |
| `mobends:sheep_wool`     | The same for the sheep's wool                                                                                                                                                                                                             |
| `mobends:accessories`    | Adds Mo' Bends cosmetics                                                                                                                                                                                                                  |
| `mobends:wolf_misc`      | Adds the wolf's mouth and tongue, hung from its `head`, `nose`, `mouth` and `tongue` bones                                                                                                                                                |

The replacing layers exist because vanilla's draw their own unanimated copies of the model.

## `renderer`

| Field               | Meaning                                                                                                                                   |
| ------------------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| `sneakOffset`       | Model units the model is raised while the entity sneaks: vanilla lowers a sneaking player, and the bent sneak pose needs it higher        |
| `flyingSneakOffset` | The same while a player flies. Default: `sneakOffset`                                                                                     |
| `undoVanillaRock`   | `true`: the renderer turns the model back from the rock vanilla gives a walking iron golem, so the animator has the whole model to itself |

The first-person hand is never bent: it's vanilla's arm and sleeve, posed as vanilla poses them.
`firstPersonRest`, which posed a bent first-person hand, is gone since 2.0.0-alpha.3.

## The entity scope

The entity scope is the model definition's alone. It is the one file every type, animator and
extension of the model shares: several types can choose one model (a pack's type for one player
name, and the default type), and if types declared entity values, which `entity.` names exist
would depend on which type won.

Extensions declare no entity values either. What an extension needs for itself goes in its own
animator's `@define`, so two extensions never collide on an `entity.` name. A definition that
[`extends`](#extends) another can add names, but not declare one the other declares.

## Field names

Definitions name Minecraft's classes and fields as 1.12 did (their development, or MCP, names), on
every Minecraft version: each version has names of its own, and on Fabric they're renamed outside
development, so a definition written against one version's names would work in one place and not
another. Mods' names are their own, and loaders don't rename them. So:

- **An entity** (`entity`) is named by its registry id (`minecraft:fox`, `mymod:my_mob`), which no
  version or loader changes. That's the way to name a mob added after 1.12, which has no 1.12 name.
  Or by its class: Minecraft's by its 1.12 name (`net.minecraft.entity.passive.EntityCow`), which
  covers its subclasses as 1.12's did (`EntityZombie` the husk and the drowned); another mod's by its
  full name. Mo' Bends 1.12.2 reads only a single class name.
- **A model** (`model`) is Minecraft's by its 1.12 name (`net.minecraft.client.model.ModelBiped`),
  another mod's by its full name (`com.example.mymod.client.MyMobModel`). Minecraft's current names
  aren't read.
- **A bone's part** (`vanilla`) is, on 1.20.1 and later, in any model, its `part` path: the names of
  the parts from the model's root, joined by `/` (`body/left_arm`). A vanilla model's `field` is its
  1.12 name, which Mo' Bends translates to that version's part; a mod's model's `field` is one of the
  model's own fields, found by reflection.
- **An entity's field** (`field` in expressions) of one of Minecraft's classes is its 1.12 name; of a
  mod's class, its own name, found by reflection. A name Mo' Bends doesn't know takes the
  expression's `@fallback`.

On 1.20.1 and later, Mo' Bends translates the 1.12 names its own definitions use: the entity and
model classes of the mobs in [Shipped definitions](#shipped-definitions), those models' fields, and
the entity fields they read, with the common ones (`rotationYaw`, `hurtTime`, `ticksExisted`, ...).
Name any other vanilla mob by its id, leave out `model`, and name its parts by path
([Animating a new mob](../tutorials/animating-a-new-mob.md) does).

On 1.20.1 and later, any model can be bent, a mod's too, as long as Mo' Bends finds the root of its
part tree, which models built from the game's layer definitions have. A model built from parts made
by hand is drawn as vanilla. A model that draws its parts its own way (the camel's, the llama's, the
rabbit's) is drawn bent in their place, but a layer that draws its own copy of such a model (the
llama's carpet) draws it unbent.

On 1.12.2, vanilla classes are looked up in generated tables of every `ModelRenderer` field of every
vanilla model, and every numeric field of `Entity`, `EntityLivingBase` and the living entities, so
they work in the obfuscated game. A vanilla field the tables lack falls back to reflection, which
works in development only: a vanilla **boolean** field, or a step through a vanilla **object** field
(`ridingEntity`), takes its `@fallback` in the game.

## Trust

Model definitions are geometry, so on a server limiting resource packs they only come from trusted
sources (see [Resource pack limits](resource-pack-limits.md)).

## Shipped definitions

Mo' Bends' own definitions are in `mobends:bends/models/`: `player`, `zombie`, `skeleton`,
`wither_skeleton`, `zombie_villager`, `pig_zombie`, `squid`, `spider`, `wolf`, `cow`, `mooshroom`,
`polar_bear`, `pig`, `sheep`, `creeper`, `chicken`, `villager`, `witch` and `iron_golem`. Their bones
are listed in [Bones](bones.md).

They are given to mobs by [type files](types-and-extensions.md#mo-bends-own-types), as a pack's would
be. The husk and the drowned have types of their own that share the zombie's model, the cave spider
one that shares the spider's, and the glow squid one that shares the squid's.

The `cow`, `mooshroom`, `polar_bear`, `pig`, `sheep` and `chicken` are still being refined: they ship
without a type file, so those mobs stay vanilla unless a pack adds one.
