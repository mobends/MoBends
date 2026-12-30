---
title: Bones
description: The bone names animators can write, for every entity and every shipped model.
section: kumo-reference
order: 17
devOnly: true
---

Animators write bones by name. A bone name is one of the subject's named parts: the bones of its
model definition (including the segments its splits add), its components, and the two bones of
the entity's own that the whole model hangs from.

## Every entity

| Name     | What it does                                                                                                                                                           |
| -------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `root`   | Moves the whole model (root motion), then turns it about the entity's feet. The parent of `center`                                                                     |
| `center` | Moves the whole model in the frame `root` leaves, then turns it about its pivot: half the entity's height, unless the model definition's `center.pivot` says otherwise |

Each has a rotation and a position. The renderer applies, outermost first: the body's yaw, `root`'s
position and rotation, `center`'s position and rotation (about its pivot), then the model's own
bones. So turning `root` also turns `center`'s position.

- Move them with [`core:translate`](drivers.md#coretranslate) or a clip's keyframe
  positions, and turn them with `core:rotate` or a clip's rotations. A clip's track of one writes
  only what its keyframes give: a `root` track of positions alone (root motion) leaves the root's
  rotation to the rest of the animator.
- Their positions are smoothed vectors, with [`@vectorModes`](pose-items.md#vector-modes)
  and a base smoothing of their own (the model definition's `smoothing`). An item's `@smoothing`
  and `@snap` go to what it writes of them, or can give the rotation and the position apart.
- They can't be scaled, and no bone of a model definition can be named `root` or `center`.
- `centerPivotX`, `centerPivotY` and `centerPivotZ` read where `center` turns, in blocks from the
  feet.

They replace the four whole-model bones of earlier versions: `root` takes over `globalOffset` and
`renderRotation`, `center` takes over `localOffset` and `centerRotation`. The old names are gone.

Mo' Bends' own animators leave `root` alone on most mobs. Nothing written goes back to rest, so an
extension that moves the whole model doesn't have to put it back; to put it back at once rather
than at its base smoothing, write it in a `rest` node with `@snap`.

## Components

Components a model declares can be posed like bones by their names:

| Name                            | Kind                                                     | On                                                         |
| ------------------------------- | -------------------------------------------------------- | ---------------------------------------------------------- |
| `rightHeldItem`, `leftHeldItem` | `core:orientation`: a smoothed rotation of the held item | player, zombie, skeleton (and the models that extend them) |

The other components (`swordTrail`, `capeWave`, `legs`) are fed by drivers, not posed.

## Players and humanoids

### Player (`mobends:player`)

| Bone                          | Parent  | Notes                                    |
| ----------------------------- | ------- | ---------------------------------------- |
| `body`                        |         | Bends at the hips                        |
| `head`                        | `body`  |                                          |
| `headwear`                    | `head`  | The hat layer                            |
| `bodywear`                    |         | Overlay of `body` (the jacket layer)     |
| `rightArm`, `leftArm`         | `body`  | Split at the elbow                       |
| `rightForeArm`, `leftForeArm` | the arm | The forearm segments                     |
| `rightArmwear`, `leftArmwear` |         | Sleeve overlays, riding the arm segments |
| `rightLeg`, `leftLeg`         |         | Split at the knee                        |
| `rightForeLeg`, `leftForeLeg` | the leg | The lower leg segments                   |
| `rightLegwear`, `leftLegwear` |         | Trouser overlays                         |
| `cape`                        | `body`  | Posed by `mobends:cape`                  |

Components: `rightHeldItem`, `leftHeldItem`, `swordTrail`, `capeWave`.
Entity values: `entity.flightSpeedFactor`, `entity.flightPitch`, `entity.liftedOff`,
`entity.standingOnLeftLeg`, `entity.nextSprintJumpLeg`, `entity.sprintJumpLeg`,
`entity.sprintJumpLegSwitched`.

The mirror pairs the shipped player layers use: `leftArm`/`rightArm`, `leftForeArm`/`rightForeArm`,
`leftLeg`/`rightLeg`, `leftForeLeg`/`rightForeLeg`.

### Zombie, skeleton

| Model             | Bones                                                                                                                                                                               |
| ----------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `zombie`          | `body`, `head`, `headwear`, `rightArm`, `rightForeArm`, `leftArm`, `leftForeArm`, `rightLeg`, `rightForeLeg`, `leftLeg`, `leftForeLeg`                                              |
| `skeleton`        | the same                                                                                                                                                                            |
| `wither_skeleton` | extends `skeleton`: the same bones                                                                                                                                                  |
| `zombie_villager` | extends `zombie`: the same bones                                                                                                                                                    |
| `pig_zombie`      | extends `zombie`: the same bones, and after 1.12.2, where it's the zombified piglin, the player's overlays `bodywear`, `rightArmwear`, `leftArmwear`, `rightLegwear`, `leftLegwear` |

The husk and the drowned use the `zombie` model, and the stray, the bogged and the parched the
`skeleton` model, so they have its bones, but each has a [type of its own](types-and-extensions.md#mo-bends-own-types).

Components: `rightHeldItem`, `leftHeldItem`, `swordTrail`. The zombie's entity values, which the models
that extend it have too:
`entity.animationSet`, `entity.walkingState`, `entity.ticksBeforeWalkingStateChange`.

## Other mobs

| Model                                            | Bones                                                                                                                      | Entity values                                                     |
| ------------------------------------------------ | -------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------- |
| `cow`, `mooshroom`, `pig`, `sheep`, `polar_bear` | `head`, `body`, `leg1`…`leg4`, `foreLeg1`…`foreLeg4`                                                                       |                                                                   |
| `chicken`                                        | `head`, `bill`, `chin`, `body`, `rightLeg`, `foreRightLeg`, `leftLeg`, `foreLeftLeg`, `rightWing`, `leftWing`              | `entity.flapWave`, `entity.flapSpeed`, `entity.wingAngle`         |
| `creeper`                                        | `head`, `body`, `lowerBody`, `leg1`…`leg4`                                                                                 |                                                                   |
| `iron_golem`                                     | `head`, `body`, `rightArm`, `rightForeArm`, `leftArm`, `leftForeArm`, `leftLeg`, `leftForeLeg`, `rightLeg`, `rightForeLeg` | `entity.attackTimer`                                              |
| `villager`                                       | `head`, `nose`, `body`, `arms`, `rightLeg`, `foreRightLeg`, `leftLeg`, `foreLeftLeg`                                       |                                                                   |
| `witch`                                          | `head`, `body`, `arms`, `rightLeg`, `foreRightLeg`, `leftLeg`, `foreLeftLeg`                                               |                                                                   |
| `wolf`                                           | `body`, `head`, `mane`, `leg1`…`leg4`, `foreLeg1`…`foreLeg4`, `tail`, `nose`, `mouth`, `tongue`, `leftEar`, `rightEar`     |                                                                   |
| `spider`                                         | `head`, `neck`, `body`, `leg1`…`leg8`, `foreLeg1`…`foreLeg8`                                                               | `entity.crawlYaw`                                                 |
| `squid`                                          | `body`, `tentacle_<t>_<s>` for tentacle `t` 0–7 and section `s` 0–8 (`tentacle_0_0` at the root)                           | `entity.rotation`, `entity.rotationLow`, `entity.prevRotationLow` |

The spider also has the `legs` component, shared by its leg drivers. The cave spider uses the `spider`
model and the glow squid the `squid` model, each with a type of its own.

The `cow`, `mooshroom`, `pig`, `sheep`, `polar_bear` and `chicken` definitions ship
[without a type file](model-definitions.md#shipped-definitions): those mobs stay vanilla unless a pack
adds one.

## Your own models

A model definition's bone names are whatever its `bones[].name` and `split.names` say; see
[Model definitions](model-definitions.md). To find out what a mob from another mod
calls its parts, look at its model: on 1.20.1 and later, its part tree (the names its layer
definition gives its parts, such as `body/left_arm`); on 1.12.2, its model class's `ModelRenderer`
fields (by their development names).
