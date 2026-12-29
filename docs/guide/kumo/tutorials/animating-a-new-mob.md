---
title: Animating a new mob
description: Describe a vanilla or modded mob's model in a model definition, give it knees and a body that bends, and write its first animator.
section: kumo-tutorials
order: 12
devOnly: true
---

## What a model definition does

Mo' Bends ships animations for many mobs, but not all of them. To animate a new one, you describe
its model in a **model definition**: which parts of the vanilla model become bones, where to cut
them for knees and elbows, and which values of the entity your animators may read. From that,
Mo' Bends builds the model, the renderer and the entity data. No Java required.

In this tutorial you'll give the **ocelot** bendable legs and a walk.

## Step 1: the model definition

Create `assets/mypack/bends/models/ocelot.json`:

```json
{
  "formatVersion": 2,
  "entity": "minecraft:ocelot",
  "animator": "mypack:bends/animators/ocelot.json",
  "childScale": 0.5,
  "bones": [
    { "name": "head", "vanilla": { "part": "head" } },
    {
      "name": "body",
      "vanilla": { "part": "body" },
      "restRotation": [90, 0, 0]
    },
    {
      "name": "tail",
      "vanilla": { "part": "tail1" },
      "restRotation": [51.6, 0, 0]
    },
    {
      "name": "tailTip",
      "vanilla": { "part": "tail2" },
      "restRotation": [99, 0, 0]
    },
    {
      "name": "leg1",
      "vanilla": { "part": "left_hind_leg" },
      "split": {
        "axis": "y",
        "at": [0.5],
        "names": ["foreLeg1"],
        "hinge": "front",
        "caps": true
      }
    },
    {
      "name": "leg2",
      "vanilla": { "part": "right_hind_leg" },
      "split": {
        "axis": "y",
        "at": [0.5],
        "names": ["foreLeg2"],
        "hinge": "front",
        "caps": true
      }
    },
    {
      "name": "leg3",
      "vanilla": { "part": "left_front_leg" },
      "split": {
        "axis": "y",
        "at": [0.5],
        "names": ["foreLeg3"],
        "hinge": "back",
        "caps": true
      }
    },
    {
      "name": "leg4",
      "vanilla": { "part": "right_front_leg" },
      "split": {
        "axis": "y",
        "at": [0.5],
        "names": ["foreLeg4"],
        "hinge": "back",
        "caps": true
      }
    }
  ]
}
```

Going through it:

- `entity` is the entity it's for: its registry id (`minecraft:ocelot`, that type alone), or its Java
  class (with its subclasses), or a list of them. Another mod's mob is named the same way
  (`mymod:my_mob`).
- `animator` is the animator the mob gets by default.
- `childScale` is how big a baby is drawn.
- Each bone takes over a **vanilla part**: `vanilla.part` is its path in the model's part tree, the
  names the model's layer definition gives its parts, such as `head` or, for a part inside another,
  `body/left_arm`. It works for any model, another mod's too.
- Mo' Bends' own definitions name classes and fields instead, as Minecraft 1.12 did
  (`"entity": "net.minecraft.entity.passive.EntityCow"`, `"vanilla": {"field": "leg1"}`, and a
  `model` class that restricts the definition to that model). On 1.20.1 and later, those names are
  only translated for the mobs Mo' Bends ships definitions for (see
  [Field names](../reference/model-definitions.md#field-names)).
- One definition serves every version from 1.20.1 on. Where a version needs something else (another
  model, an extra bone), [`@variants`](../reference/model-definitions.md#variants) merge fields
  in when `core:minecraft_version` says so.

### On Minecraft 1.12.2

Mo' Bends 1.12.2 reads neither ids nor part paths. There, name the entity and the model by class, and
each part by the model's field (its development, or MCP, name). For array fields, add `element` (the
index in the array). For the ocelot:

```json
"entity": "net.minecraft.entity.passive.EntityOcelot",
"model": "net.minecraft.client.model.ModelOcelot",
```

| Part              | Field                 |
| ----------------- | --------------------- |
| `head`            | `ocelotHead`          |
| `body`            | `ocelotBody`          |
| `tail1`           | `ocelotTail`          |
| `tail2`           | `ocelotTail2`         |
| `left_hind_leg`   | `ocelotBackLeftLeg`   |
| `right_hind_leg`  | `ocelotBackRightLeg`  |
| `left_front_leg`  | `ocelotFrontLeftLeg`  |
| `right_front_leg` | `ocelotFrontRightLeg` |

So its head is `{"name": "head", "vanilla": {"field": "ocelotHead"}}`.

### Rest rotations

Vanilla models often hold parts at a constant angle in code: the ocelot's body box is modelled
upright and turned 90° about X to lie flat, and its two tail pieces hang at about 0.9 and 1.73
radians (51.6° and 99°). `restRotation` (X, Y, Z degrees) applies that constant before your
animation, so to your animator a rotation of 0 means "as vanilla draws it at rest". Look at the
vanilla model's layer definition and `setupAnim` for such constants (on 1.12.2, its constructor,
`setLivingAnimations` and `setRotationAngles`).

The two tail pieces are separate parts in vanilla's model (the tip isn't a child of the base), so
they're separate bones here too, each turning about its own pivot.

### Splits: knees and elbows

`split` cuts a part's boxes along an `axis` at fractions (`at`). Each cut adds a bone, named in
`names`, which is a child of the segment before it and pivots at the cut, with the matching strip
of texture. `[0.5]` cuts a leg in the middle: `leg1` becomes the thigh and `foreLeg1` the shin.

- `hinge` puts the joint on an edge of the cut instead of its middle: `front` / `back` (-Z / +Z)
  or `top` / `bottom` (-Y / +Y). A joint hinges on the side **opposite** to where it bends: a knee
  that bends backward hinges at the front, an elbow at the back. Then the segments stay joined when
  they bend.
- `caps: true` closes each segment at the cut, so a bent knee shows no gap.

### Other bone options

| Key        | Use                                                                                                                                                  |
| ---------- | ---------------------------------------------------------------------------------------------------------------------------------------------------- |
| `parent`   | draw the bone inside another one declared before it (a beak inside the head, a hand on a forearm segment); `position` is then relative to the parent |
| `position` | where the bone sits                                                                                                                                  |
| `pivot`    | where the bone turns, if not where the vanilla part does (a body that bends at the hips)                                                             |
| `overlay`  | a bone that lies over another (a sleeve over an arm), split and turned with it                                                                       |
| `inflate`  | extra box inflation, so faces that meet don't flicker                                                                                                |
| `boxes`    | your own boxes instead of the vanilla part's (longer legs, an extra part)                                                                            |

The [Model definitions reference](../reference/model-definitions.md) covers all of them, as
well as components and renderer layers.

## Step 2: a type file

A model definition doesn't apply by itself. A **type** gives it to the entity. Create
`assets/mypack/bends/types/ocelot.json`:

```json
{
  "formatVersion": 2,
  "id": "mypack:ocelot",
  "selector": { "core:entity_type": ["minecraft:ocelot"] },
  "model": "mypack:bends/models/ocelot.json"
}
```

No `animator` here: the model's own (`mypack:bends/animators/ocelot.json`) is used.

For a mob that only some Minecraft versions have, add an
[`@when`](../reference/types-and-extensions.md#when-types-for-some-versions-only), such as
`"@when": {"core:minecraft_version": [">=", "1.14"]}` for the fox. On the others, the type is left out.

## Step 3: a first animator

Create `assets/mypack/bends/animators/ocelot.json`. You're writing from scratch, so every frame
starts from the rest pose: a bone this animator doesn't write stays as modelled.

```json
{
  "formatVersion": 2,
  "@define": {
    "phase": { "live": { "mul": ["entityLimbSwing", 0.6662] } },
    "swing": {
      "live": {
        "mul": [{ "sin": ["animator.phase"] }, "entityLimbSwingAmount", 40]
      }
    },
    "bend": {
      "live": {
        "mul": [
          { "max": [0, { "sin": [{ "add": ["animator.phase", 1.2] }] }] },
          "entityLimbSwingAmount",
          50
        ]
      }
    }
  },
  "layers": [
    {
      "nodes": {
        "move": {
          "core:pose": {
            "pose": [
              {
                "core:rotate": { "bone": "body", "axis": "x", "angle": 0 },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "head",
                  "axis": "y",
                  "angle": "entityHeadYaw"
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "head",
                  "axis": "x",
                  "angle": "entityHeadPitch"
                },
                "@space": "post"
              },
              {
                "core:rotate": {
                  "bone": "leg1",
                  "axis": "x",
                  "angle": "animator.swing"
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "leg2",
                  "axis": "x",
                  "angle": { "neg": ["animator.swing"] }
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "leg3",
                  "axis": "x",
                  "angle": { "neg": ["animator.swing"] }
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "leg4",
                  "axis": "x",
                  "angle": "animator.swing"
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "foreLeg1",
                  "axis": "x",
                  "angle": "animator.bend"
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "foreLeg2",
                  "axis": "x",
                  "angle": "animator.bend"
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "foreLeg3",
                  "axis": "x",
                  "angle": { "neg": ["animator.bend"] }
                },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "foreLeg4",
                  "axis": "x",
                  "angle": { "neg": ["animator.bend"] }
                },
                "@space": "override"
              },
              {
                "core:rotate": { "bone": "tail", "axis": "x", "angle": 0 },
                "@space": "override"
              },
              {
                "core:rotate": {
                  "bone": "tailTip",
                  "axis": "x",
                  "angle": { "mul": ["animator.swing", 0.5] }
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

Refresh and find an ocelot (jungles). Its legs swing as it walks, and the shins bend: backward for
the hind legs, forward for the front ones.

From here, everything from the earlier tutorials applies: a selector for stand / walk / jump,
clips, springs on the tail.

## Step 4: exposing the entity's values

Animators can read the built-ins every entity has. For values specific to your mob, the model
definition declares an **entity scope** with `@define`, and is the only place allowed to read the
entity's Java fields with `field`:

```json
"@define": {
  "hurt": {"live": {"gt": [{"field": ["hurtTime"]}, 0]}}
}
```

`hurtTime` is vanilla's countdown after the entity is hit (an `int` field of `EntityLivingBase`,
which the client sets too), so `entity.hurt` holds for a moment after every hit. Animators (and
every extension written for this mob) read it as `entity.hurt`: a flinch node chosen while it
holds, say.

Pick fields the client actually knows. Many fields only change on the server (an animal's
`inLove` timer, for one) and always read their starting value in your game.

- `{"field": ["ridingEntity", "motionX"]}` walks a **path** of fields, one per step, starting at
  the entity. Minecraft's fields use their 1.12 development (MCP) names on every version; a mod's,
  their own.
- `@fallback` gives a value when the path can't be found on this entity's class, or a step is
  `null` while animating: `{"field": ["ridingEntity", "renderYawOffset"], "@fallback": 0}`.
  Without a fallback, a path that can't be resolved is a load error.
- `{"exists": ["ridingEntity"]}` holds while every step of the path is there.
- Interpolate between ticks yourself:
  `{"lerp": [{"field": ["oFlap"]}, {"field": ["wingRotation"]}, "partialTicks"]}` (from the chicken).

Why only in the model definition? It keeps animators portable: how a mob provides a value stays
in that mob's files, and every animator and extension reads the same `entity.` names.

A word of warning: a vanilla field Mo' Bends can't translate takes its `@fallback`. On 1.12.2,
only vanilla **numeric** fields work in the released game: vanilla boolean fields, and steps
through vanilla object fields (like `ridingEntity`), are found only in a development environment.
Fields of modded entities work everywhere.

## Model definitions and servers

Custom geometry could be abused on a server (giant or invisible models), so model definitions
from a **resource pack** are refused whenever the server limits resource packs, which is the
default. They always work in singleplayer. To use your model on servers, ship it in a mod or in
the server's own resource pack. See [Sharing your pack](sharing-your-pack.md).

**Next:** [Reaching into the world](reaching-into-the-world.md)
