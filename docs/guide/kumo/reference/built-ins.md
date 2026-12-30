---
title: Built-in values
description: Every bare name an expression can read.
section: kumo-reference
order: 10
devOnly: true
---

**Bare names are built-ins**: what Mo' Bends provides, always there, with no arguments. Any other
bare name is a load error. A built-in's type is its own: `entityIs…` names are booleans, the rest
numbers unless noted.

The entity's values are looked up once, when the animator is bound to its entity on the first
frame, never by name while animating. Built-ins are added as needed; adding one never breaks a file.

## Time

| Built-in        | Value                                                                                                                                           |
| --------------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| `ticks`         | The local player's age in ticks plus `partialTicks`: the same for every entity. It restarts when the local player respawns or changes dimension |
| `partialTicks`  | The progress between two game ticks, 0..1                                                                                                       |
| `ticksPerFrame` | The ticks this frame lasted, at most 1; 0 while the game is paused. Scale anything a statement counts or integrates by it                       |
| `random`        | A random number, 0..1, new on every read, from the entity's own generator                                                                       |

## Nodes and layers

| Built-in            | Type    | Value                                                                                     |
| ------------------- | ------- | ----------------------------------------------------------------------------------------- |
| `nodeTicksElapsed`  | number  | Ticks since the node was entered                                                          |
| `layerTicksElapsed` | number  | Ticks since the layer was entered (it starts over when a layer with a `@when` comes back) |
| `nodeFadeProgress`  | number  | The crossfade's linear progress, 0..1; 1 with no crossfade                                |
| `nodeIsFadingIn`    | boolean | The current node, while the crossfade into it runs                                        |
| `nodeIsActive`      | boolean | The current node, fully in                                                                |
| `nodeIsFadingOut`   | boolean | A node the layer left, during the crossfade out of it                                     |
| `nodeIsFinished`    | boolean | The node's timed clips are done                                                           |

Details in [Nodes](nodes.md#clocks-and-phases). Outside a node, the clocks read 0,
`nodeFadeProgress` 1 and the phases don't hold.

## Clips

Inside a [clip's](clips.md#frame) `frame` only:

| Built-in       | Value                                                 |
| -------------- | ----------------------------------------------------- |
| `clipLength`   | The clip file's `duration`, or its keyframe count − 1 |
| `clipDuration` | The item's `duration`, when it has one                |

## The entity

The values that hold for every animated entity (every one is an `EntityLivingBase`), whatever its
class. What depends on the class is a [registered operation](registered-operations.md)
or an `entity.` name of the mob's [model definition](model-definitions.md).

### What the renderer passes

| Built-in                | Value                                                                                           |
| ----------------------- | ----------------------------------------------------------------------------------------------- |
| `entityLimbSwing`       | Vanilla's limb swing: distance walked, as legs swing by                                         |
| `entityLimbSwingAmount` | Vanilla's limb swing amount: how fast it walks, 0..1                                            |
| `entitySwingProgress`   | Vanilla's arm swing progress, 0..1, interpolated by `partialTicks` (as `getSwingProgress` does) |
| `entityHeadYaw`         | The head's yaw relative to the body, degrees                                                    |
| `entityHeadPitch`       | The head's pitch, degrees                                                                       |

### State

| Built-in                                                                                                          | From               | Value                                                                                                                                                                                                                                                                                                        |
| ----------------------------------------------------------------------------------------------------------------- | ------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `entityIsSprinting`, `entityIsSneaking`, `entityIsAlive`, `entityIsInWater`, `entityIsCrawling`, `entityIsRiding` | `Entity`           |                                                                                                                                                                                                                                                                                                              |
| `entityIsChild`, `entityIsLeftHanded`, `entityIsSwinging`, `entityIsSleeping`, `entityIsElytraFlying`             | `EntityLivingBase` | False unless a subclass says otherwise; `entityIsSleeping` holds only while alive                                                                                                                                                                                                                            |
| `entityHealth`                                                                                                    | `EntityLivingBase` | Health points                                                                                                                                                                                                                                                                                                |
| `entityId`                                                                                                        |                    | Vanilla's entity id: a number to vary entities by                                                                                                                                                                                                                                                            |
| `entityTicksExisted`                                                                                              |                    | Vanilla's age in ticks, going on by `partialTicks`                                                                                                                                                                                                                                                           |
| `entityTicksElytraFlying`                                                                                         |                    | Vanilla's glide time, going on by `partialTicks` while gliding                                                                                                                                                                                                                                               |
| `entityItemUseTicks`                                                                                              |                    | Ticks the item in use has been used so far (`getItemInUseMaxCount`), going on by `partialTicks`; 0 with no item in use                                                                                                                                                                                       |
| `entityItemUseTicksLeft`                                                                                          |                    | Ticks left (`getItemInUseCount`), going on by `partialTicks`; 0 with no item in use                                                                                                                                                                                                                          |
| `entityIsDrawingBow`                                                                                              |                    | The entity draws a bow                                                                                                                                                                                                                                                                                       |
| `entityIsRidingLiving`                                                                                            |                    | What it rides is living                                                                                                                                                                                                                                                                                      |
| `entityHeight`                                                                                                    |                    | Its height in blocks (vanilla's `height`)                                                                                                                                                                                                                                                                    |
| `entityRidingHeight`                                                                                              |                    | How far its feet are above the feet of what it rides, in blocks (0 unless riding), interpolated as the renderer does. Vanilla seats entities by where their feet go, so it differs by the entity, by what it rides and by the Minecraft version, and is below 0 for one whose feet are under what it sits on |
| `centerPivotX`, `centerPivotY`, `centerPivotZ`                                                                    |                    | Where the renderer turns `center`, in blocks from the entity's feet: half its height unless its model definition's `center.pivot` says otherwise                                                                                                                                                             |

### Mo' Bends' detection

| Built-in                    | Value                                                                                           |
| --------------------------- | ----------------------------------------------------------------------------------------------- |
| `entityIsOnGround`          | On the ground, by Mo' Bends' own detection (collision boxes and stairs, with liftoff detection) |
| `entityIsClimbing`          | On a ladder                                                                                     |
| `entityTicksInAir`          | Ticks since it left the ground                                                                  |
| `entityTicksAfterTouchdown` | Ticks since it landed                                                                           |
| `entityTicksFalling`        | Ticks it has been falling                                                                       |
| `entityClimbingCycle`       | A phase that advances with vertical motion while climbing (the ladder cycle), interpolated      |
| `entityTicksAfterAttack`    | Ticks since the last counted swing (below)                                                      |
| `entityIsUnderwater`        | In water, with water still two blocks above its feet: deep, not wading                          |
| `entityLedgeHeight`         | Where the ladder or vine it climbs ends, relative to it: the ledge it climbs over               |
| `entityClimbingRotation`    | The horizontal angle of the ladder or vine it climbs, degrees                                   |
| `entityIsStandingStill`     | Not moving horizontally, by measured motion (under 0.05 blocks a tick)                          |
| `entityIsStrafing`          | Moving 30° to 150° off the way it looks, to either side                                         |
| `entityDistanceMoved`       | Blocks moved, summed tick by tick and interpolated by `partialTicks` (the spider's crawl cycle) |

### Motion

Measured from position changes each tick, so they work for every entity (vanilla's motion fields
read 0 for entities the server moves). A rider's include what carries it. Except for the tick values,
they are interpolated by `partialTicks`, so they change every frame.

| Built-in                                          | Value                                                                                                     |
| ------------------------------------------------- | --------------------------------------------------------------------------------------------------------- |
| `entityMotionX`, `entityMotionY`, `entityMotionZ` | Blocks per tick along each axis, interpolated                                                             |
| `entitySpeed`                                     | Speed, blocks per tick, interpolated                                                                      |
| `entityXZSpeed`                                   | Horizontal speed, blocks per tick, interpolated                                                           |
| `entityForwardMomentum`                           | Horizontal motion along the way it looks, blocks per tick; 0 while still                                  |
| `entitySidewaysMomentum`                          | Horizontal motion to the right of the way it looks, blocks per tick (negative to the left); 0 while still |

The tick values are the same motion, not interpolated. They change once a tick, so they are for
catching what happens from one tick to the next, not for posing:

| Built-in                                                                  | Value                              |
| ------------------------------------------------------------------------- | ---------------------------------- |
| `entityTickMotionX`, `entityTickMotionY`, `entityTickMotionZ`             | The motion over the last tick      |
| `entityPrevTickMotionX`, `entityPrevTickMotionY`, `entityPrevTickMotionZ` | The motion over the tick before it |

A bounce off the ground, for example, is `entityPrevTickMotionY` below 0 and `entityTickMotionY`
above it. `entityPrevMotionY` and `entityInterpolatedMotionY` are gone: use
`entityPrevTickMotionY` and `entityMotionY`.

### Orientation and position

| Built-in                                                                    | Type       | Value                                                                                                     |
| --------------------------------------------------------------------------- | ---------- | --------------------------------------------------------------------------------------------------------- |
| `entityBodyYaw`                                                             | number     | The body yaw, interpolated as the renderer does                                                           |
| `entityWorldX`, `entityWorldY`, `entityWorldZ`                              | **double** | The position, interpolated as the renderer does                                                           |
| `entityRidingRelativeHeadYaw`, `entityRidingRelativeYaw`                    | number     | Relative to the ridden entity's body; 0 unless riding something living. Interpolated as the renderer does |
| `entityClimbingRenderYaw`, `entityClimbingBodyYaw`, `entityClimbingHeadYaw` | number     | The yaws while climbing, interpolated as the renderer does                                                |

`entityBodyYaw` and `entityWorld*` are the default inputs of `core:step_turn`, `core:anchor` and the
IK drivers.

## `entityTicksAfterAttack`

Counts swings for every entity. Once per game tick it checks vanilla's `isSwingInProgress`, counts a
swing when one starts, and again whenever vanilla starts it over while it keeps going
(holding attack, mining). The counter goes back to 0 on a counted swing and grows by
`ticksPerFrame` every frame.

- `{"decreased": ["entityTicksAfterAttack"]}` is the edge of a counted swing.
  `{"rose": ["entityIsSwinging"]}` would miss the re-counts of a swing that keeps going.
