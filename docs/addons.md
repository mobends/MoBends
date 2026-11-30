# Addons

How another mod adds to Mo' Bends in code, on the modern versions (1.21.1, Fabric and NeoForge).

You don't need an addon for mobs, animations, entity types, extensions or model definitions: a mod
ships those in its resources (`assets/<modid>/bends/`), like a resource pack (see
[content.md](content.md), and *A mob of your own* below). An addon is for what needs Java:

| Register | So that | Method |
|---|---|---|
| A KUMO operation | animators can use `{"mymod:name": [...]}` in expressions | `registerOperation`, `registerFunction`, `registerEntityFloatReader` (and `Double`, `Boolean`) |
| A driver | animators can use a pose item computed in Java | `registerDriver` |
| A component | model definitions can give an entity's data a component (their `components`) | `registerComponent` |
| A layer | model definitions can name a render layer (their `layers`), which then follows the bones | `registerLayer`, `registerCopyLayer`, `registerImplicitLayer` |

Everything is named without a namespace and registered under your mod id: `registerOperation`
of `wetness` from `mymod` is `mymod:wetness`. Operations and drivers are described in
[animation.md](animation.md), *Operations in Java*.

## Writing one

Implement `goblinbob.mobends.core.addon.IAddon`, with a public constructor that takes nothing:

```java
@MoBendsAddon // for NeoForge
public class MyAddon implements IAddon {
    @Override
    public void registerContent(AddonAnimationRegistry registry) {
        registry.registerEntityFloatReader("wetness", MyMob.class, MyMob::getWetness);
    }

    @Override
    public String getDisplayName() {
        return "My Mod";
    }
}
```

Then tell Mo' Bends about it:

- **Fabric**: list it under the `mobends` entrypoint of your `fabric.mod.json`:
  ```json
  "entrypoints": {
    "mobends": ["com.example.mymod.MyAddon"]
  }
  ```
- **NeoForge**: put `@MoBendsAddon` on the class. Mo' Bends finds it in your jar.

A mod on both loaders does both. Your mod's id is the one in `fabric.mod.json` or
`neoforge.mods.toml` (on NeoForge, the jar's first mod). Make Mo' Bends an optional dependency
(`suggests` / `type = "optional"`): without it, the addon class is never loaded.

Addons only run on the client. Their content is registered at start-up, before any animator,
model definition or type file loads; registering later throws.

## A mob of your own

A mob is a model definition (`assets/<modid>/bends/models/my_mob.json`, see
[content.md](content.md)) and a type file that gives it to your entities
(`assets/<modid>/bends/types/my_mob.json`), both in your mod's resources; no addon is needed for
them. The type file gives the model to your entities, the way Mo' Bends gives its own mobs theirs:

```json
{
  "formatVersion": 2,
  "id": "mymod:mymod/my_mob",
  "selector": {"core:entity_type": ["mymod:my_mob"]},
  "model": "mymod:bends/models/my_mob.json"
}
```

Give it its model's key as id: the definition's namespace, then your entity's id with its namespace
kept in the path (`mymod:mymod/my_mob`), or the definition's `key` in its place (`"key": "my_mob"`
makes it `mymod:my_mob`), so extensions and the user's settings name it the way they name Mo' Bends'
mobs. The selector says which entities get the model: list every entity type of yours it's for (a
subclass of your mob isn't covered unless it's listed). See *Type files* in `misc/kumo-format.md`.

The definition names your entity by its
registry id (`mymod:my_mob`, and every other entity type of yours it's for), your model by its full
class name, which loaders don't rename, and each bone's part by its path in your
model's part tree (the names you gave `addOrReplaceChild`), or by your model's `ModelPart` field:

```json
{
  "formatVersion": 2,
  "entity": "mymod:my_mob",
  "model": "com.example.mymod.client.MyMobModel",
  "animator": "mymod:bends/animators/my_mob.json",
  "bones": [
    {"name": "body", "vanilla": {"part": "body"}},
    {"name": "head", "vanilla": {"part": "body/head"}, "parent": "body"},
    {"name": "leftArm", "vanilla": {"field": "leftArm"}, "parent": "body",
     "split": {"at": [0.5], "names": ["leftForeArm"]}}
  ]
}
```

Any model can be bent, as long as it's built from a layer definition (`LayerDefinition.bakeRoot`,
as `context.bakeLayer` does) and holds its parts in fields, as models do. A model that draws its
parts its own way is drawn bent in its place, but a layer that draws its own copy of it isn't.

## Callbacks

`IAddon` also has, all optional, on the client's thread:

- `onRenderTick(partialTicks)`: each frame in a world, unless the game is paused.
- `onClientTick()`: each client tick in a world, unless the game is paused.
- `onRefresh()`: on every resource reload, the Mo' Bends menu's Refresh and a change to its
  settings. Free what you cache here.

## Layers

A layer your definition names follows the bones when it asks where to draw. Add the layer to the
renderer as you would without Mo' Bends, register its class (`registerLayer("glow", GlowLayer.class)`),
name it in your definition's `layers` (`"mymod:glow": {}`), and in its `render`:

```java
if (BendsLayers.translateToBone(entity, "mymod:glow", "head", poseStack)) {
    // poseStack is now in the bent head's frame
}
```

It returns false when the entity isn't bent or its definition doesn't name the layer; draw as
you would without Mo' Bends then. A layer that draws its own copy of the entity's model is
registered with `registerCopyLayer` instead, and drawn bent with no change to it.

## Coming from 1.12

The API is 1.12's `IAddon` and `AddonAnimationRegistry`, with these differences:

- **Found, not registered.** Addons are found through the entrypoint or the annotation;
  `AddonHelper.registerAddon` still works, but isn't needed.
- **No Java benders.** `registerNewEntity` and `registerEntity` are gone: every mob is a model
  definition and a type file in your mod's resources now, which no code registers.
- **Layers.** `registerLayer` takes the layer class model definitions name, not a factory that
  replaces a vanilla layer: the vanilla layer stays and follows the bones. Layers drawing a copy
  of the model have `registerCopyLayer`.
- Mo' Bends' own content is registered as an addon too (`standard/DefaultAddon.java`), the
  fullest example.
