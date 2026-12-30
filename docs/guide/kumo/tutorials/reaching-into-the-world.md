---
title: Reaching into the world
description: Look at the blocks around an entity with raycasts and block queries, reach for them with inverse kinematics, and plant feet with core:step_turn.
section: kumo-tutorials
order: 13
devOnly: true
---

## Animation that knows about blocks

So far, everything has been posed relative to the entity. KUMO can also look at the world around
it: find a ledge, a step, the slope of the ground. Then it can put a hand or a foot exactly there.
This tutorial is more advanced. Make sure you're comfortable with
[Remembering things](remembering-things.md) first, since these drivers write
their results into states.

## Doubles: positions in the world

A float (KUMO's normal number) is not precise enough for world positions: ten million blocks out,
it steps by a whole block. So world positions are **doubles**, a separate type:

- `entityWorldX`, `entityWorldY`, `entityWorldZ` are doubles.
- A double state is declared `{"state": {"toDouble": [0]}}`.
- Numbers and doubles never mix: `{"add": ["entityWorldX", "entityLimbSwing"]}` is an error.
- Do the arithmetic in doubles, then turn the (small) difference into a number with `toFloat`:
  `{"toFloat": [{"sub": ["node.hitY", "entityWorldY"]}]}`. `toDouble` goes the other way.
- A constant you write takes the precision of what it's used with: `{"add": ["entityWorldY", 1.75]}` is fine.

## Outputs go into states

World drivers don't pose bones. They write their findings into states you name in their `out`
map. Each output's state must be declared, of the right type:

```json
"@define": {
  "hitX": {"state": {"toDouble": [0]}},
  "hitY": {"state": {"toDouble": [0]}},
  "hitZ": {"state": {"toDouble": [0]}},
  "hitUp": {"state": 0}
}
```

Drivers run in pose-stack order every frame their node is posed, so the items after them read
this frame's results.

## Casting a ray: `core:raycast`

```json
{
  "core:raycast": {
    "from": {
      "x": "entityWorldX",
      "y": { "add": ["entityWorldY", 1.5] },
      "z": "entityWorldZ"
    },
    "direction": { "y": -1 },
    "distance": 3,
    "debug": true,
    "out": {
      "hitX": "node.hitX",
      "hitY": "node.hitY",
      "hitZ": "node.hitZ",
      "normalY": "node.hitUp"
    }
  }
}
```

It casts a ray from `from` (doubles) along `direction` (numbers, any length) for `distance` blocks,
through the blocks' real shapes, past grass and flowers, and through water unless
`"liquids": true`. Outputs: where it hit (`hitX/Y/Z`) and which way the surface faces (`normalX/Y/Z`).
Where it hits nothing, the hit is the end of the ray and the normal is zero, so
`{"gt": ["node.hitUp", 0.5]}` means "found a top to stand on".

**`"debug": true`** draws the ray in the world: green up to the hit with a cyan tick along the
normal, grey for a miss. Turn it on while you develop.

## A spread of rays: `core:raycast_array`

One ray easily misses a ledge that's a little off. `core:raycast_array` casts `count` rays (default
16, up to 64) in a cone `spread` degrees (default 15) around `direction`, and keeps the hit closest
to the middle:

```json
{
  "core:raycast_array": {
    "from": {
      "x": "entityWorldX",
      "y": { "add": ["entityWorldY", 2] },
      "z": "entityWorldZ"
    },
    "direction": { "x": 0, "y": -1, "z": 0 },
    "distance": 2.5,
    "count": 24,
    "spread": 25,
    "surface": { "y": 1 },
    "debug": true,
    "out": {
      "hitX": "node.hitX",
      "hitY": "node.hitY",
      "hitZ": "node.hitZ",
      "normalY": "node.hitUp"
    }
  }
}
```

`surface` keeps only hits on surfaces facing that way (within 60°): `{"y": 1}` keeps tops, so a ray
striking a wall's face doesn't win over one that found its top. In debug, the kept hit is green,
other hits yellow, wrong-facing hits red.

## Reading the ground

- **`core:block_below`** finds the block the entity stands on, or the first one at most `distance`
  blocks under its feet. Outputs: `blockX/Y/Z` (doubles) and `found` (1 or 0). With
  `"solid": true`, only blocks something collides with count.
- **`core:block_gradient`** looks at the 3×3×3 blocks around `at` and says which way the ground
  rises: `normalX/Y/Z` (straight up on flat ground) and `gradientX/Y/Z`, the way uphill, whose length
  is the sine of the slope.
- **`core:step_up`** looks ahead along a `direction` for a one-block step with `height` blocks of room
  on it. Outputs: `found`, the step's block `stepX/Y/Z`, and the way into its face `faceX`, `faceZ`.

Lean a mob into a slope with these two:

```json
"@define": {
  "bx": {"state": {"toDouble": [0]}},
  "by": {"state": {"toDouble": [0]}},
  "bz": {"state": {"toDouble": [0]}},
  "upX": {"state": 0},
  "upZ": {"state": 0}
},
"core:pose": {
  "pose": [
    {"core:block_below": {"distance": 1, "solid": true, "out": {"blockX": "node.bx", "blockY": "node.by", "blockZ": "node.bz"}}},
    {"core:block_gradient": {"at": {"x": "node.bx", "y": "node.by", "z": "node.bz"}, "solid": true,
                             "out": {"gradientX": "node.upX", "gradientZ": "node.upZ"}}},
    {"core:rotate": {"bone": "body", "axis": "x", "angle": {"mul": ["node.upZ", 30]}}, "@space": "pre"}
  ]
}
```

(The gradient is in world directions; a polished version would turn it into the body's frame using
`entityBodyYaw`.)

## Reaching: `core:two_bone_ik`

Inverse kinematics puts the end of a chain of bones on a point. Here a player puts their right
hand on whatever top the ray found:

```json
{
  "core:two_bone_ik": {
    "segments": [
      { "bone": "rightArm", "pivot": [-5, -10, 0] },
      {
        "bone": "rightForeArm",
        "pivot": [-1, 4, 2],
        "bend": -1,
        "bendDirection": { "x": 0, "y": 0, "z": -1 }
      }
    ],
    "end": [0, 6, -2],
    "target": { "x": "node.hitX", "y": "node.hitY", "z": "node.hitZ" },
    "weight": { "if": [{ "gt": ["node.hitUp", 0.5] }, 1, 0] },
    "parents": [{ "bone": "body", "pivot": [0, 12, 0] }],
    "modelScale": 0.9375
  }
}
```

- `segments` lists the bones from the body outward. `pivot` is where each turns at rest, in model
  units (+Y down, -Z forward): the first in the model, or in its last parent if it has `parents`;
  the others relative to the one before.
- Where the numbers come from: the player's body turns at `[0, 12, 0]` (its hips), and vanilla's
  right arm at `[-5, 2, 0]`, so relative to the body the shoulder is `[-5, -10, 0]`. The arm's box
  runs 12 units down from 2 above the shoulder and is split in half with the hinge at the back, so
  the elbow sits 4 down, 1 in and 2 back (`[-1, 4, 2]`), and the hand's tip 6 further down at the
  middle of the box (`[0, 6, -2]`).
- From the second segment on, `bend` is the joint's direction: `1` for a knee, `-1` for an elbow.
  `bendDirection` (in the world) is where the joint sticks out to.
- `end` is the point that reaches, from the last segment's pivot.
- `parents` are the bones the chain hangs from (a player's arms hang from its body).
- `weight` blends it in. At 1 the bones snap to it, so the hand doesn't slide.
- `out` can map `stretch`: how many blocks the chain falls short when out of reach.

`core:three_bone_ik` works the same with three segments. Put IK **after** whatever moves the
model, and snap what it reads, since a smoothed bone lags behind its target.

## Staying in place: `core:anchor`

`core:anchor` draws the entity's origin at a point in the world, whatever the entity does in the
meantime: a climb onto a block plays out in the right place even if the entity's own movement gets
ahead. A point taken when the node starts is a node constant:

```json
"@define": {
  "ax": {"constant": {"floor": ["entityWorldX"]}},
  "az": {"constant": {"floor": ["entityWorldZ"]}},
  "drift": {"state": 0}
},
"core:pose": {
  "pose": [
    {"core:anchor": {"point": {"x": {"add": ["node.ax", 0.5]}, "z": {"add": ["node.az", 0.5]}},
                     "weight": {"linstep": ["nodeTicksElapsed", 0, 4]},
                     "out": {"positionDifference": "node.drift"}}}
  ]
}
```

An axis left out (`y` here) follows the entity. `positionDifference` says how far the entity really
is from the point: a connection on `{"gt": ["node.drift", 1]}` can give up when the entity has
gone elsewhere.

## Planting feet: `core:step_turn`

Vanilla turns a standing mob's body smoothly, with its feet sliding. `core:step_turn` instead plants
the feet in the world: when the body turns far enough, a foot steps, then the body follows. It
walks the same way.

Run it in **its own layer**, weighted by an accumulator that goes up while the mob is on the ground,
so jumps show beneath it:

```json
{
  "@comment": "Stands and turns on planted feet; off while jumping.",
  "nodes": {
    "planted": {
      "@define": {
        "onFeet": { "state": 0 },
        "turnSpeed": { "state": 0 },
        "armLag": { "state": 0 }
      },
      "core:pose": {
        "pose": [
          {
            "core:accumulate": {
              "inout": "node.onFeet",
              "rate": { "if": ["entityIsOnGround", 0.15, -0.15] },
              "min": 0,
              "max": 1
            }
          },
          {
            "core:step_turn": {
              "weight": "node.onFeet",
              "legs": [
                {
                  "upper": "leftLeg",
                  "lower": "leftForeLeg",
                  "hip": [-4, 11, 0],
                  "knee": [0, 5, -3],
                  "foot": [-0.5, 8, 2.5]
                },
                {
                  "upper": "rightLeg",
                  "lower": "rightForeLeg",
                  "hip": [5, 11, 0],
                  "knee": [0, 5, -3],
                  "foot": [-0.5, 8, 2.5]
                }
              ],
              "out": { "turnSpeed": "node.turnSpeed" }
            }
          },
          {
            "core:spring": {
              "inout": "node.armLag",
              "target": "node.turnSpeed",
              "stiffness": 0.12,
              "friction": 0.3
            }
          },
          {
            "core:rotate": {
              "bone": "rightArm",
              "axis": "z",
              "angle": { "mul": ["node.armLag", 3] }
            },
            "@space": "pre"
          },
          {
            "core:rotate": {
              "bone": "leftArm",
              "axis": "z",
              "angle": { "mul": ["node.armLag", 3] }
            },
            "@space": "pre"
          }
        ]
      }
    }
  }
}
```

- Each leg is two bones: `hip` is the upper bone's pivot in the model, `knee` the lower bone's
  pivot relative to it, and `foot` the sole relative to the knee, all at rest.
- Its outputs let the upper body react: `turnSpeed` (degrees per tick the body turns), `turnLag`
  (how far vanilla's yaw is ahead, which a head looking by `entityHeadYaw` should add), `stepLift`,
  `stepImpact` and `stride`. Here the arms swing out on a spring as the body turns.
- Dozens of fields tune it: step timing (`stepDuration`, `stepPause`), thresholds (`turnThreshold`,
  `maxStepAngle`), body springiness, running (`runSpeed`), hip motion (`crouch`, `weightShift`,
  `impactDepth`). See the [Drivers reference](../reference/drivers.md) for every one and its
  default.
- `"placeFromPose": true` plants the feet where the legs are drawn when the weight goes up. That's
  how the villager settles from wherever its walk clip left its legs.
- `spread` and `stagger` move where the feet stand (a wider stance), and `followRoot` keeps them on
  the ground when the whole model is lowered.

Watch a mob turn its head: once it looks far enough to the side, one foot steps, the body swings
round after it, and the other foot catches up.

**Next:** [Sharing your pack](sharing-your-pack.md)
