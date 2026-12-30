# KUMO animator format, version 2

An animator is a JSON asset (`assets/mobends/bends/animators/<entity>.json`) that says how an
entity's bones get their targets every frame. The entity data (the model's bones with their
per-bone smoothing) is the *subject*; the animator only ever writes targets, the subject
smooths them.

```json
{
  "formatVersion": 2,
  "extends": "mobends:bends/animators/biped.json",
  "@define": { ... },
  "@on": { ... },
  "layers": [ ... ]
}
```

`formatVersion` is required, in animators and in every other Mo' Bends file (clips, types,
extensions, model definitions); each format is numbered on its own, and all of
them are at 2. A file written for another version of its format is refused with a message saying
so (an older one would be upgraded on load, once there is one to upgrade from). `extends` puts a parent animator's layers first; the parent's version is checked too.
`@define` declares the animator's definitions and `@on` its statement lists (see *Definitions and
statements*); layers, machines and nodes have their own too.

## How it is written

Pose items and nodes are written the same way: an object with **exactly one key that doesn't
start with `@`**. That key names what it is (`core:clip`, `core:rotate`, `core:pose`), and
its value is what that takes:

```json
{"@when": "entityIsSwinging", "core:rotate": {"bone": "head", "axis": "y", "angle": -30}, "@space": "pre"}
```

Every other key starts with `@`: what the engine does with it (an item's `@when`, `@space`,
`@smoothing`, ...), or what a scope has whatever else it is (`@define`, `@functions`, `@on`, `@connections`). These
are a closed set, so an addon's driver or node type can have any field of its own without ever
colliding with them. Structured objects (layers, machines, selector branches, connections, the
mirror rule) keep fixed keys; their own conditions are `@when` on layers and the mirror rule, and
`when` on branches and connections, which are `{"when": ..., "then": ...}`.

How the three kinds of construct compare:

| | operation | statement | driver |
|---|---|---|---|
| produces | a value | a change to state | a contribution to the pose (and side effects) |
| written | `{"name": [args]}`, positional | `{"set": ["layer.x", <value>]}` | `{"name": {named fields}}` |
| appears in | any expression | a scope's `@on` lists, a transition's `do` | a node's `pose` (and `enterPose`) |
| order | doesn't matter: expressions change nothing | list order | pose-stack order |
| state | an edge trigger's memory, per place | the state it names | its own, and the states its `inout` / `out` name |

**The format's words are lower case**: every fixed set of values (`@space` `pre`, an `axis` `x`,
a `transitionEasing` `ease_in_out_quad`, a hinge `front`) is written in
lower_snake_case, as registered names and operations' choices are; `"PRE"` is an error. A map from bones
to values (`@smoothing`, a clip's `@space`) names the value for every other bone `@default`, so any
bone name can be a key.

**A key an object doesn't take is an error** when the animator loads, in every object of the
file: a misspelt key never passes silently. The one key every object takes is **`@comment`**, a
string the engine ignores. Put `@when` first when there is one, so a reader knows something
applies conditionally before reading what (JSON objects are unordered; this is a convention, not
something the loader checks).

## Layers

Layers evaluate in order into one pose. Each is a state machine of nodes: its current node's pose
stack produces the layer's pose, which composites onto the result. How the layer picks its current
node is in *Choosing the node*.

| key | meaning |
|---|---|
| `@when` | a condition (a boolean expression): the layer is posed while it holds. When it stops, the layer fades out (over `@fade`) and is left: its nodes, machines and the layer itself are disposed (their `exit` lists run), and it writes nothing. When it holds again, the layer starts over (as on its first frame) and fades in |
| `@fade` | the ticks the layer takes to fade in and out with its `@when`, eased in and out (default 0, at once). It fades against the layers below, as a transition fades a bone one side doesn't pose; while it fades out its nodes keep running, and smoothing and snapping follow what is fading in (the layers below) |
| `@define`, `@on` | the layer's definitions and statement lists (see *Definitions and statements*) |
| `smoothing` | default smoothing for the bones the layer writes (nodes and items override). A bone's own entry comes first, and `@default` smooths only what no entry of its own does: `{"@default": 10, "head": {"rotation": 0}}` snaps the head's rotation and eases its position, and every other bone, over 10 ticks. A bone's rotation and position take it apart: an item that smooths only the rotation leaves the position to the node's or the layer's smoothing. It, and a node's `smoothing`, is written as an item's `@smoothing`, but in numbers of ticks only: an expression is a load error |
| `mask` | `{"mode": "include_only", "includedParts": ["mouth"]}` (or `exclude_only`): the bones the layer may write |
| `mirror` | `{"@when": <condition>, "pairs": [["leftArm","rightArm"], ...]}`: the rule items with `@mirror` / `@swapSides` follow (see *Mirroring*) |
| `nodes`, `machines` | the layer's nodes and machines, as maps by name |
| `select`, `@connections`, `defaultOnEntry` | how the layer picks its node (see *Choosing the node*) |

## Nodes

```json
"walk": {
  "core:pose": {
    "pose": [ ...items... ],
    "enterPose": [ ...items evaluated once on entry; their bones snap to it... ],
    "snapOnEnter": ["body"],
    "smoothing": {...}
  },
  "@define": {"stride": {"live": {"mul": ["entityLimbSwing", 2]}}},
  "@on": {"enter": [{"set": ["layer.combo", 0]}]},
  "@connections": [{"when": "layer.bounced", "then": "jump"}]
}
```

* The node's one key without `@` is its type: `core:pose`, `core:fallthrough`, `core:vanilla` or
  `core:vanilla_pose`. `core:pose` takes the pose stack and what goes with it (`pose`, `enterPose`,
  `snapOnEnter`, `smoothing`), and `core:vanilla_pose` takes the same and `bones`; the other two
  pose nothing and take `{}`. `enterPose` is posed
  once, as the node is entered (its items at the node's first tick), before its `update` list and
  its `pose` run, so they read what its drivers write on that frame. It's posed on top of the
  layers below, as `pose` is: what it writes relatively (`pre`, `post`), an axis an `override` in
  it leaves out and a weighted clip build on them and on its items before. Its bones start from
  there.
* `@define` and `@on` are the node's definitions and statement lists (see *Definitions and
  statements*): `node.` names, and what runs when the node is entered, every frame it is posed
  and when it is left.
* `@connections` are the node's own ways out (see *Choosing the node*).
* Operations with a memory (`decreased`, `rose`, `fell`) start over when what they are written on
  is entered: a node for its connections, everything its items compute (their `@when`s and their
  own fields) and the layer's mirror rule; a machine for its selector and
  its connections, before its selector chooses. A layer's own `@when` starts with the layer, and
  its selector and connections as a machine's: the layer is entered when it starts (see
  *Machines*).
* A `core:fallthrough` node poses nothing, so the layers below show through; it has
  connections, definitions and statement lists like any node. A transition into or out of it
  fades between the layer's pose and the one below, as every transition fades what one side poses
  and the other doesn't (see *Semantics worth knowing*). It is how an extension lets the animation
  it extends show until it has something to add, but any layer can use it.
* A `core:vanilla` node hands the entity back to Minecraft: while any layer is in one (and that
  layer's `@when` holds), the entity is drawn with its vanilla model and vanilla animation, and a
  player's first-person hand is vanilla too. The animator keeps running underneath, so its
  layer still decides its node every frame and leaving the node brings the animated model back
  where it would have been. The switch is immediate: the two models can't be blended. It poses nothing
  and has connections, definitions and statement lists like any node. It is meant for extensions
  that bring back animations made for the vanilla model (another mod's, say) while a condition
  holds:

  ```json
  "select": [{"when": "entityIsInWater", "then": "theirs"}, {"then": "animated"}],
  "nodes": {
    "animated": {"core:fallthrough": {}},
    "theirs": {"core:vanilla": {}}
  }
  ```

  The example pack `misc/examples/vanilla-swim-extension` makes players vanilla while they are in
  water: one layer with `"@when": "entityIsInWater"` and a single `core:vanilla` node.

  Rendering: the render puts the mutated model in place and animates as usual, then, if the
  animator asks for vanilla, puts the vanilla renderer state back before the model is drawn (the
  same swap as between entities, see *Rendering: swap per render*).
* A `core:vanilla_pose` node is a `core:pose` node whose stack starts with the pose the entity's
  own vanilla model has this frame: what vanilla's animation gives its parts, with whatever other
  mods add to it (Player Animation Library, which Better Combat and emote mods animate the player
  with, poses the vanilla model). Unlike `core:vanilla`, the entity is still drawn bent: the node's
  own items and the layers above build on that pose (elbows, knees, the body's twist), and
  transitions and a layer's `@fade` blend into and out of it like any pose.

  On 26.x the built-in `mobends_pal:player` extension uses one layer per PAL part. For example,
  `{"mobends:compat_pal_bone_active": ["right_arm"]}` enables a `core:vanilla_pose` node with
  `"bones": ["rightArm", "rightForeArm"]`. The legs keep walking during a wave.

  ```json
  "theirs": {"core:vanilla_pose": {"pose": [
    {"core:rotate": {"bone": "rightForeArm", "axis": "x", "angle": -25}}
  ]}}
  ```

  * Each bone that takes over a vanilla part (its model definition's `vanilla`) is written
    `override`, its rotation, its offset and its scale, so that it's drawn where and as large as vanilla draws the part,
    through the bones above it as the vanilla pose has them: a body that bends at the hips, a head
    that doesn't turn with it and arms that hang from the body all end up where vanilla's
    (unparented) parts are. A bone keeps where its pivot sits from its part at rest, and the
    quarter turns its boxes are modelled by against the part's (the wolf's body lies along Z,
    vanilla's stands up and is turned down); any other angle between them at rest is a rest pose
    the definition doesn't share, and vanilla's angle shows (vanilla's wolf tail tilts back, the
    definition's hangs straight). A bone vanilla draws as a piece of an ancestor's part, straight with it,
    is written at rest: a split bone's further segments (forearms, shins), and a bone with boxes of
    its own and no part, under one that has (the wolf's shins, nose and ears). A `core:orientation`
    component (`rightHeldItem`, `leftHeldItem`: how a held item turns in the hand) is written at
    rest, as vanilla holds the item. Any other bone that stands for no vanilla part (the cape, the
    wolf's tongue) isn't written: the layers below decide it.
  * A part's scale relative to its rest scale applies to both the boxes and the pivot. The node
    accounts for scale inherited from the parent, so stretching the arm stretches the forearm
    only once. Quarter turns map the axes exactly. At other angles, an unevenly scaled parent
    can shear the bone. The node approximates this by matching the lengths of the turned axes
    and taking each axis's mirror sign from the nearest parent axis.
  * The entity's own bones, `root` and `center`, are given the entity's frame as vanilla draws it,
    replacing what the layers below move it by (the wolf's sitting lowers `root`, which would move
    the pose twice): `center` is written at rest, and `root` turns and moves the entity as vanilla
    does where Mo' Bends draws it otherwise for the animator. That is vanilla's own turns, which
    the bent entity leaves out (a player's swimming tilt and its shift, an iron golem's walking rock
    with `renderer.undoVanillaRock`), less what Mo' Bends does in their place (a definition's
    `renderer.sneakOffset` and 1.12's sneaking drop, a swimming player's drop); dying, sleeping and
    gliding are vanilla's under any node. Mo' Bends' sword trail fades out. As `root` carries the
    frame, it blends as any bone does: while a layer's `@fade` or a transition goes into or out of
    the node, a swimming player turns from the animator's swimming pose to vanilla's tilt about one
    pivot, by the same weight as its arms. It's smoothed as `root` is (its base smoothing, unless
    the node's `smoothing` says otherwise: `{"root": 0}` follows vanilla's frame as it is). While
    the node leaves `root` and `center` out (`bones`), the animator keeps the entity's frame.
  * `bones` lists the bones it takes, `root` and `center` included; by default, every bone the
    animator names anywhere (any layer, its extensions' included), which for the shipped animators
    is every bone that moves. Use `"bones": ["root"]` to take just the whole-body turn and
    shift, leaving the limbs to the layers below.
  * If there is no vanilla pose to read (e.g. in the animation lab), the node writes nothing
    and the layers below show through.
  * A transform a mod applies after the renderer turns the entity, such as Player Animation
    Library's `body` transform, isn't part of the pose.

  The example pack `misc/examples/vanilla-pose-extension` bends Player Animation Library's poses
  while it plays something on the player.

  Rendering (26.x): the entity is animated once its render state is filled (every renderer's
  `extractRenderState`, and what mods add to it), and the vanilla model is posed from that state
  with its own `setupAnim` ahead of its draw, the first time the node reads a model part in a frame; the
  model is posed again before every draw, so this leaves nothing behind. Player Animation Library
  works out its animation only as the player is submitted, after that, so it's asked to do so
  first.

  On 1.20.1 and 1.21.1 the first part read runs the model's `prepareMobModel` and `setupAnim`
  just before the renderer turns the entity. The renderer reuses that pose for the draw.

## Choosing the node

Most of what a layer does is pick one node out of many by the entity's state, in an order of
priority: asleep beats riding beats swimming beats jumping beats walking. A layer says so with a
**selector**, a decision tree of conditions. What depends on where the layer is coming from (a
combo's next move, a jump starting over, a clip that has to finish first) goes in
**connections**. Nodes that belong together (the sword's moves) are grouped in a **machine**, which
has a selector and connections of its own.

```json
{
  "@define": {
    "jumping": {"live": {"or": [{"not": ["entityIsOnGround"]}, {"lt": ["entityTicksAfterTouchdown", 1]}]}}
  },
  "select": [
    {"when": "entityIsSleeping", "then": "sleeping"},
    {"when": "layer.jumping", "then": [
      {"when": {"core:is_flying": []}, "then": "flying"},
      {"then": "jump"}
    ]},
    {"when": "entityIsStandingStill", "then": "stand"},
    {"then": "walk", "transitionDuration": 4}
  ],
  "nodes": {"stand": {...}, "walk": {...}, "jump": {...}, "flying": {...}, "sleeping": {...}}
}
```

### Selectors

`select` is an ordered list of branches. A branch has a `when` (a condition; left out, it always
holds) and a `then`: the name of a node or a machine, or a list of branches of its own. The first
branch whose `when` holds is taken; a list in its `then` is chosen from the same way. Once a
branch is taken the choice is made inside it: if nothing in its list holds, the selector chooses
nothing, rather than going on to the branches after it. So a branch never has to repeat the
conditions of the branches before it, and those after it only apply when the ones before don't.

* Where the selector leads to what the layer is already in (the node, or the machine it is in),
  the layer stays. Where it leads somewhere else, the layer goes there. Where it chooses nothing,
  the layer stays too: leave out the last `then` to let a node hold on until one of the branches
  applies (the iron golem walks from 0.02 blocks a tick and stops under 0.01; in between it keeps
  doing what it was doing).
* A branch can carry `transitionDuration`, `transitionEasing` and `do`, as a connection does. In
  a nested list, the branches inside take the transition of their enclosing branches unless they
  have their own; `do` lists add up, the enclosing ones first.
* A selector only names the members of its own machine (for a layer: its nodes and machines,
  not those inside its machines).

### Machines

`machines` is a map of machines by name, next to `nodes`. A machine has `nodes` and `machines` of
its own, and its own `select`, `@connections`, `defaultOnEntry`, `@define` and `@on`. A layer
is a machine too, with the extra fields in the table under *Layers*. Every node and machine of a
layer has a name of its own, whatever machine it is in.

* A machine has no clock and no phases of its own: the layer crossfades between nodes, never
  between machines. A machine that needs a clock keeps one as `machine.` state advanced in its
  `update` list.
* The layer is in one node at a time, and so in every machine around it. Each of them checks its
  selector, from the layer inwards: an outer selector decides between the machines, an inner one
  between what is inside one.
* A layer or machine is entered the same way whether the layer is starting or a branch or a
  connection leads into it: the conditions of its selector and connections start over, then its
  selector chooses where it goes. Where the selector chooses nothing, its `defaultOnEntry` does: one
  of its own nodes or machines, by default the first node it declares (its first machine if it
  has no nodes). A machine it goes to is entered the same way, down to a node.
* A layer is entered when it starts, on the animator's first frame (whether or not its `@when`
  holds; where it doesn't, the layer is left again at once), and again whenever its `@when` holds
  after it was faded out. That is the frame's decision, and there is nothing to crossfade from: a branch's
  `transitionDuration` and `transitionEasing` don't apply there, its `do` does. The node's
  connections, and the selectors again, are checked from the next frame on. So `defaultOnEntry`
  only matters where the selectors choose nothing; to open on a node the selector wouldn't choose
  (an intro), give it a branch of its own, first, and connections out of it.

### Connections

Connections are the ways out that depend on where the layer is. A node's `@connections` lead out
of that node, a machine's lead out of any node inside it, and a layer's out of any of its nodes.
A connection is written like a selector branch:

```json
{"when": "machine.attacked", "then": "slash_down", "transitionDuration": 0,
 "transitionEasing": "ease_in_out_quad", "do": [{"set": ["layer.combo", 2]}]}
```

* `when` is its condition, and `then` any node or machine of the layer: a machine is entered as
  above. A connection to where the layer already is starts that node over (a jump bouncing into
  another jump). One into a machine whose scope exists (the layer is in it, or one of its nodes
  still fades out) leaves it first, with every machine inside it, and enters it afresh.
* `do` is a statement list, run when the connection fires (see *Definitions and statements*).
  `transitionDuration` (ticks)
  crossfades (an interrupted crossfade continues from what was on screen); easings `linear`,
  `ease_in_quad`, `ease_out_quad`, `ease_in_out_quad` (the default), `ease_in_cubic`,
  `ease_out_cubic`, `ease_in_out_cubic`. Where one side of a crossfade poses a bone absolutely and
  the other only relatively (`pre` / `post`, additive), the relative one is first resolved against
  the layers below, so both are blended as absolute values.

### Every frame

Every frame but the one the layer starts on, before the layer is posed, so a change shows on the
frame it happens:

1. The selectors of the layer and of every machine the node is in are checked, from the layer
   inwards. The first that leads somewhere else than where the layer is wins.
2. If none did, the connections are checked: the node's, then those of the machines around it,
   from the innermost out to the layer's. The first one met fires.

Every condition of those selectors and connections is evaluated every frame, whatever is chosen
(edge triggers such as `decreased` stay fresh). When a branch or a connection leads into a
machine, the transition (its duration and easing) is that of the branch or the connection. What
runs, in order: the `exit` lists of what the transition disposes of at once, innermost first
(without a crossfade, the nodes fading out, the node left and the machines it leaves; and the
machines it enters again, see *Connections*), the transition's own `do`, then, on the way in, each
machine entered from the outermost in (its definitions and `enter` list, then its
selector, whose branch runs its `do`), and last the node entered. Each selector sees what ran
before it.

## Pose items

A node's `pose` is a stack; later items compose over earlier ones. An item is a clip
(`core:clip`) or a driver (`core:rotate`, ...): its one key without `@` names it, and its value
holds the item's own fields. The modifiers, the same for every item:

| modifier | meaning |
|---|---|
| `@when` | a condition; the item is skipped while it does not hold |
| `@space` | `override` (replace), `pre` (rotate in the parent's space, the `rotate*` idiom), `post` (the bone's own space, the `localRotate*` idiom). Default: `override` for clips, `pre` for drivers. A clip writes many bones, so its `@space` can also be one per bone: `{"@default": "pre", "body": "post", "root": "override"}`. |
| `@smoothing` | per bone the item writes (naming any other bone is a load error: smooth a bone on the item that writes it), the ticks it takes to reach its target (0: at once; for a `slide`, the tween's length), `{"body": 2, "root": [null, 1.67, null]}`; an expression is allowed (a name or an operation, evaluated every frame); a bone's rotation and position can be given apart, `{"root": {"rotation": 1.67, "position": [3, 1.7, 3]}}` (numbers), each only of what the item writes (a `position` on a `core:rotate` is a load error); it holds for the frames the item applies, and a bone nothing smooths in a frame gets its base smoothing (see *Model definitions*' `smoothing`; otherwise 0, at once). A bone's position is its offset on a part, its vector on `root` and `center` |
| `@vectorModes` | for the positions the item writes, of `root` and `center` and of parts (their offsets); naming a bone whose position the item doesn't write is a load error: `slide` (tween restarted when the target changes), `retarget` (exponential approach re-aimed every frame), `snap` |
| `@snap` | the written bones jump to their target this frame (`orientInstant`, `finish`) |
| `@mirror` | evaluate as the left-right mirror image while the layer's mirror condition holds (paired bones swapped, Y and Z rotations and X offsets negated; see *Mirroring*) |
| `@swapSides` | like `@mirror`, but only the paired bones swap; rotations and offsets are kept |

```json
{"@when": "entityIsSwinging", "core:clip": {"animationKey": "mobends:bends/animations/player/tool_arm.json", "frame": "entitySwingProgress"},
 "@snap": true, "@swapSides": true}
```

### Mirroring

A layer's `mirror` rule says when its mirrored items mirror, and which bones pair up:

```json
"mirror": {
  "@when": "entityIsLeftHanded",
  "pairs": [["leftArm", "rightArm"], ["leftForeArm", "rightForeArm"],
            ["leftLeg", "rightLeg"], ["leftForeLeg", "rightForeLeg"]]
}
```

While the rule's `@when` holds, an item with `@mirror` or `@swapSides` runs on a reflection of the
pose built so far, and its result is reflected back. Reflecting twice gives back the original, so
the item's composition rules don't change. What it reads of the layers below is reflected with it:
a weighted clip blends from the layers below's mirror image, as it would blend from them
unmirrored. An item that sets either without a rule on its layer
is a load error.

| | paired bones swap | Y and Z rotations, X offset negated |
|---|---|---|
| `@mirror` | yes | yes: the item's left-right mirror image |
| `@swapSides` | yes | no: the same motion, moved to the other side |

**Values are never negated**: every variable and expression reads the same, mirrored or not.
What an item does mirrored follows from how it is marked:

- **`@mirror`** for motion that belongs to a side: swings, clips, a head turned toward the weapon
  (`head`, Y, `-30` becomes `+30`).
- **Neither** for an item on an unpaired bone that follows a world direction. The head turned by
  `entityHeadYaw` must look where the entity looks, so it isn't mirrored.
- **`@swapSides`** for an item on a paired bone that follows a world direction: the right arm
  turned by `entityHeadYaw` becomes the left arm turned by the same angle, still pointing where the
  entity looks.
- An item that mixes the two is split into two items.

(Earlier versions negated a rule's `negate` list of variables inside mirrored items; a rule
with `negate` is now a load error.)

### Clips

```json
{"core:clip": {"animationKey": "mobends:bends/animations/biped/walk_base.json",
               "frame": {"mod": [{"mul": ["entityLimbSwing", 0.6662]}, "clipLength"]},
               "weight": "entityLimbSwingAmount", "bones": ["leftLeg", "rightLeg"]}}
```

A clip's own fields are `animationKey`, `frame`, `duration`, `weight` and `bones`.

* `frame` (an expression) is where in the clip it is, in the clip's own units: from 0 to
  `clipLength` (the clip file's `duration`, or its keyframe count − 1 if it has none). A frame
  before 0 or past `clipLength` holds the first or last keyframe; a clip loops by wrapping its
  frame with `mod`, as above.
* `duration` (optional, in ticks) is how long the item runs, whatever its frame does: the clip
  is finished (`nodeIsFinished`) once `nodeTicksElapsed` reaches it. Without one it never
  finishes.
* The default `frame` is `{"mul": [{"div": ["nodeTicksElapsed", "clipDuration"]}, "clipLength"]}`
  with a `duration` (the clip is fitted to it), and `"nodeTicksElapsed"` without one (a unit per
  tick).
* Inside `frame`, `clipLength` and (when the item has a `duration`) `clipDuration` are built-ins.
  `{"mod": ["nodeTicksElapsed", "clipLength"]}` with `"duration": 30` loops for 30 ticks, then
  finishes.

`weight` (an expression) is how much of the clip is applied. For a bone the clip writes relatively
(`pre` / `post`) it scales the rotation angle and the offset; for a bone it replaces (`override`)
it blends from what the bone has so far this frame (from the layers below and the items before)
to the clip, or from the rest pose where nothing has written the bone yet; short of 1, that blend
is written on top of what is beneath, so the bone smooths as it does there (see *A layer's
smoothing stays in that layer*), unless the item gives a smoothing of its own. `bones` restricts the
clip; `"root.rotation"` or `"root.position"` there applies only that of one of the entity's own
bones (below).
Clip files (`animations/...json`) hold their `formatVersion` (2), `bones` with keyframes (`position`, `rotation` as a
quaternion `[x, y, z, w]`; each may be left out for no offset, no rotation),
and optionally `duration`, `interpolation: "step"` and explicit keyframe `times` (in the clip's
units). Keyframes straddling the ±180° wrap interpolate the short way. A bone with no keyframes
(an empty list, or none given) writes nothing, so a clip item's `@snap` and `@smoothing` leave it
alone.

Bone names are the subject's named parts, plus the entity's own two bones, which the whole model
hangs from:

* `root` moves the model (its position, in model units: root motion), then turns it about the
  entity's feet. It is the parent of `center`.
* `center` moves the model in the frame `root` leaves, then turns it about its pivot: half the
  entity's height (`centerPivotX`, `centerPivotY`, `centerPivotZ`, in blocks), unless the model
  definition's `center.pivot` says otherwise.

The renderer applies, outermost first: the body's yaw, `root`'s position and rotation, `center`'s
position and rotation (about its pivot), then the model's own transforms. Their positions are
smoothed vectors, with a base smoothing, `@vectorModes` and `@snap` of their own (a part's offset
has neither); a clip's keyframe positions on them are taken as they are, not negated like a
part's. A clip's track of one of them writes only what its keyframes give: a `root` track of
positions alone (root motion) leaves the root's rotation to the rest of the animator. So does an
item, of these and of parts: its `@snap`, `@smoothing` and `@vectorModes` go to what it writes of
a bone (a `core:rotate` to the rotation, a `core:translate` to the position, a clip to what its
tracks and its `bones` give: a clip of `"head.rotation"` leaves the head's offset another item
gives it as it is). They can't name a bone the item doesn't write (one a clip has no track of or
no keyframes for, or its `bones` leaves out), and a smoothing given apart can't name a channel of
it the item doesn't write (`{"head": {"position": 3}}` on a `core:rotate` of the head): that is a
load error.

### Drivers

Each driver is `{"<driver>": {fields}}` plus the modifiers.

| driver | fields |
|---|---|
| `core:rotate` | `bone`, `axis` (`x`/`y`/`z`), `angle` (expression, degrees) |
| `core:translate` | `bone`, `x`, `y`, `z` (expressions, model units): moves a part (its position offset) or the position of `root` or `center`. Default space `pre`, like every driver's; there and in `post` an axis left out moves by nothing, in `override` it keeps what the bone has so far this frame (from the items before and the layers below; rest where nothing wrote it). On a part, the item's `@smoothing`, `@vectorModes` and `@snap` go to the offset, not the rotation: with a smoothing, it's smoothed like a vector, and without one it's applied as is. The node's and the layer's `smoothing` (the bone's, its `position`, or `@default`) smooth the offset too, where the item doesn't |
| `core:scale` | `bone`, `x`, `y`, `z`, `all` (expressions; 1 is the part as modelled): scales a part on its own axes, and with it what it carries (its child parts, a held item, its armor). `all` is for every axis not given its own. Default space `pre`, like every driver's; there and in `post` it multiplies the part's scale (an axis left out by one), in `override` it replaces it (an axis left out keeps what the part has so far this frame, as `core:translate`'s). A part nothing scales is at its modelled scale, so a node that stops scaling it lets it go back. Scales aren't smoothed (no `@smoothing`, `@vectorModes` or `@snap`), but a transition crossfades them. So in a node's `enterPose` a scale holds for the frame the node is entered, unless the node's `pose` scales the part too: then that one wins. `root` and `center` can't be scaled; a negative axis mirrors the part |
| `core:accumulate` | `inout` (a number state), `rate` (expression, per tick, any sign), `min`, `max`: steps the state by the rate; with `min` 0 and `max` 1 and a rate that changes sign with a condition, it ramps up and down |
| `core:spring` | `inout` (a number state), `target` (expression), `stiffness` (per tick²), `friction` (per tick): pulls the state towards `target` like a mass on a spring, so it lags, overshoots and settles (follow-through); its velocity is its own, at rest when the node is entered |
| `core:step_turn` | the body stands, turns and walks on feet planted in the world (see *Turning on the feet*) |
| `core:anchor` | `point` (`{"x", "y", "z"}`, double expressions, in blocks; an axis left out follows the entity), `weight` (0..1, default 1), `out` (`positionDifference`): draws the entity's origin (where `x`, `y`, `z` are: doubles, `entityWorldX`, `entityWorldY`, `entityWorldZ` unless written) at a point in the world, whatever the entity does meanwhile. The point is read every frame, so it can move along a path; one taken when the node starts is a node constant (`{"constant": {"floor": ["entityWorldX"]}}`, the block the feet are in). `positionDifference` is how far the entity really is from the point, in blocks, whatever the weight: what tells a staged sequence (climbing onto a block) to give up. It moves the whole model (`root`, or its `bone`) past its smoothing, turned by the body's `yaw` (`entityBodyYaw`) |
| `core:two_bone_ik`, `core:three_bone_ik` | `segments` (each a `bone` and its rest `pivot`; after the first, `bend` and `bendDirection`), `end`, `target` (`{"x", "y", "z"}`, double expressions, in the world), `weight` (0..1, default 1), `parents`, `out` (`stretch`): puts the end of a chain of two or three bones (an arm, a leg) on a point in the world, each joint pointing a way in the world (see *Reaching into the world*) |
| `core:raycast` | `from` (`{"x", "y", "z"}`, double expressions, in the world), `direction` (number expressions, any length), `distance` (blocks), `liquids` (default false), `debug` (default false: draws the ray), `out` (`hitX`, `hitY`, `hitZ`: doubles; `normalX`, `normalY`, `normalZ`): casts a ray through the blocks every frame, and says where it hit and which way the surface faces (see *Reaching into the world*) |
| `core:raycast_array` | `core:raycast`'s fields, and `count` (rays, 1 to 64, default 16), `spread` (degrees from `direction` to the edge of the cone, default 15), `surface` (number expressions: only hits on surfaces facing that way count): casts a spread of rays round `direction` and keeps the hit closest to it, with `core:raycast`'s outputs (see *Reaching into the world*) |
| `core:block_below` | `distance` (blocks), `solid` (default false), `out` (`blockX`, `blockY`, `blockZ`: doubles; `found`): the block the entity stands on, or the first one under its feet no more than `distance` below them (see *Reaching into the world*) |
| `core:block_gradient` | `at` (`{"x", "y", "z"}`, double expressions, in the world), `solid` (default false), `out` (`gradientX`, `gradientY`, `gradientZ`, `normalX`, `normalY`, `normalZ`): which way the ground rises round a block, from the 3x3x3 blocks round it, and which way it faces (see *Reaching into the world*) |
| `core:step_up` | `direction` (number expressions, `x` and `z`), `distance` (blocks), `height` (blocks), `solid` (default false), `debug` (default false), `out` (`found`; `stepX`, `stepY`, `stepZ`: doubles; `faceX`, `faceZ`): the step one block up ahead, with room on it for something `height` tall, that a mob walking that way would climb onto (see *Reaching into the world*) |
| `mobends:cape` | the player's cape physics |
| `mobends:sword_trail` | `add`, `resetOnEnter`, `resetEachFrame`, `velocity`: feeds the sword trail |
| `mobends:spider_idle_legs`, `mobends:spider_moving_legs` | the spider's inverse-kinematics gaits (see the templates' fields); `out` (`groundLevel`), `reset` (a state that, non-zero when the node starts, re-plants the feet, and is cleared) |

A driver writes the animator's state only where its fields say: `inout` is the state it steps,
`out` maps its outputs to the states they go to (`{"groundLevel": "node.groundLevel"}`). Each is a
state declared like any other (see *Definitions and statements*), of the type the driver writes
there: a number, unless the driver's documentation says a double (a position in the world,
`{"state": {"toDouble": [0]}}`); a state of the other type is a load error. The driver steps it
once per frame, in pose-stack order, so the items after it read this frame's value. The value
lives where its state is declared, and the driver writes it only while its node is posed.

```json
"@define": {"onFeet": {"state": 0}, "turnSpeed": {"state": 0}, "armLag": {"state": 0}},
"core:pose": {"pose": [
  {"core:accumulate": {"inout": "node.onFeet", "rate": {"if": ["layer.jumping", -0.15, 0.15]}, "min": 0, "max": 1}},
  {"core:step_turn": {"weight": "node.onFeet", "legs": [...], "out": {"turnSpeed": "node.turnSpeed"}}},
  {"core:spring": {"inout": "node.armLag", "target": "node.turnSpeed", "stiffness": 0.12, "friction": 0.3}}
]}
```

### Turning on the feet

`core:step_turn` takes over which way the body faces. Vanilla turns a standing mob's body
smoothly towards its head; the driver instead keeps the yaw the body is *shown* at, turns the
model back from vanilla's yaw to it (`rotationBone`, `root` by default, put before
whatever lies beneath), and plants the feet in the world. When vanilla's body yaw gets
`turnThreshold` degrees ahead of a foot, that foot steps (at most `maxStepAngle` past the shown
body, re-aimed while it rises), the leg on the side of the turn first; the body turns towards the
mean of where its feet point, like a mass on a spring (`bodyStiffness`, `bodyDamping`), so it
follows once the foot is down; the next foot lifts once the body has settled to within
`settleAngle`. For `finishWindow` ticks after a landing a foot already steps at `finishThreshold`
degrees, so a turn ends squared up. A foot pushed `driftThreshold` model units from under the
body steps back (`finishDrift` within the finish window, so a walk ends with the feet together);
past `resetDistance` every foot is placed anew.

It walks the same way. The foot left behind by the moving body steps to where it will be under the
body once it has landed and stood half its time, judged by the entity's velocity (measured from
its position, smoothed over `velocitySmoothing` ticks), so it lands as far ahead as it lifts
behind; walking, the feet don't wait for the body to settle. The faster it goes, the shorter the
steps (down to `minStepDuration`) and the pauses after them, so a foot travels at most
`strideLength` model units a step, and a step in the air hurries when a planted foot is about to
be left out of its leg's reach (setting off, say). The hips go down a further `walkCrouch` while
walking, for reach, or as far as feet planted apart need, easing down over `crouchDrop` ticks.

Going `runSpeed` blocks a tick or faster (easing in from 80% of it; 0, the default, never), it
runs: the body turns the way it goes (not vanilla's yaw) instead of waiting for its feet, on a
stiffer spring (`runBodyStiffness`, `runBodyDamping`), the feet catching up with the next steps;
the steps lengthen to `runStrideLength` with no pause between them and lift `runStepHeight`. Only
one foot is up at a time, so there is no moment with both off the ground. The speed is smoothed
apart from the direction, so a mob swinging round keeps running, and the way it goes is smoothed
over `runFacingSmoothing` ticks, so a path zigzagging between blocks doesn't swing the body about.
A hurried step never takes less than 60% of `minStepDuration`: faster than the legs can keep up
with, the planted foot drags rather than the feet flickering.

With `placeFromPose`, a foot is planted where the legs are drawn with it when the weight goes up
from 0, rather than at rest under the body, and the feet step back under the body as after a
landing: a mob that walks by a clip and stands on its feet (the villager) settles from wherever
the walk left its legs. It reads the legs as they are drawn (smoothed, as of the last frame), so
whatever poses them as the mob stops (a stand node) doesn't matter, hanging from hips `crouch`
lower, as they are from then on: a walk that lowers the whole mob by as much (the leaning zombie's)
is taken over without a jump.

`spread` and `stagger` (number expressions, read every frame) move where the feet stand at rest:
`spread` model units out from under each hip, `stagger` the +X side's feet ahead (towards -Z) and
the -X side's behind. As they change, the feet step to their new places once far enough off (the
player's sword stance stands wider). With `followRoot` the legs reach as far down as `rootBone`
(`root`) lowers the whole model, so a lowered stance or a landing's dip keeps the feet on the
ground: the root as the layers before the driver put it (an extension after it doesn't steer it),
eased over `rootTicks` as the root's own smoothing eases it. A turn of the whole model beneath the driver, in the rotation bone (a stance turning
side-on), is followed too: the feet stay planted as it turns, and `beneathTurnTicks` eases it in
from where it is drawn when the driver comes in.

```json
{"core:step_turn": {"weight": "standing",
  "legs": [{"upper": "leftLeg", "lower": "leftForeLeg", "hip": [-4, 11, 0], "knee": [0, 5, -3], "foot": [-0.5, 8, 2.5]},
           {"upper": "rightLeg", "lower": "rightForeLeg", "hip": [5, 11, 0], "knee": [0, 5, -3], "foot": [-0.5, 8, 2.5]}]}}
```

* Each leg is two segments: `hip` is the upper bone's pivot in the model (model units, +Y down,
  -Z forward), `knee` the lower bone's pivot relative to it and `foot` the sole relative to the
  knee, all at rest (a split's joint sits on its cut, at the hinge). `bend` is 1 for a joint that
  bends the foot back (a knee), -1 for one that bends forward; it never bends past its rest pose
  the other way. The IK turns the leg to where its foot points, then swings it onto the foot, and
  the bones snap to it at full weight. It assumes the legs have no `restRotation`.
* The hips are lowered by `crouch`, dip by `impactDepth` a moment after a foot lands and shift
  `weightShift` over the planted feet while one is up, through `offsetBone` (`center`, its position); the
  whole model rolls `weightRoll` degrees over them too, about the entity's origin on the ground
  (through the rotation bone). The legs keep the feet on the ground. The offset is written turned
  back by whatever lies beneath in the rotation bone, so a counter-rotation there (of vanilla
  rocking the model) doesn't carry the hips off.
* `weight` (an expression, 0..1) blends the driver in. At 0 it writes nothing, and the feet are
  placed anew under the body when it goes up again; in between, the legs blend from what lies
  beneath, on top of it, so they smooth as the layers beneath smooth them. Run it in its own layer with an accumulator
  that goes up while the mob is on the ground, so the jump shows beneath it and the body turns back to
  vanilla's yaw while it plays.
* It reads `yaw` (a number expression, `entityBodyYaw` unless written), `x` and `z` (double
  expressions, `entityWorldX` and `entityWorldZ`), and its outputs (the states its `out` names) are `turnLag` (degrees vanilla's body yaw is ahead of the shown one: what a
  head posed by `entityHeadYaw` has to add), `turnSpeed` (degrees per tick the shown body turns),
  `stepLift` (0..1 as the stepping foot rises, negative for a foot on the -X side),
  `stepImpact` (peaking at 1 `impactTime` ticks after a landing; quick landings add up smoothly
  rather than starting it over) and `stride` (model units the
  feet on the +X side are ahead of those on the -X side, halved: what an arm swing follows), all
  scaled by the weight, for the items after it to make the upper body react. `iron_golem.json`
  does it with springs, and turns back vanilla's rocking of a walking golem
  (`RenderIronGolem.applyRotations`) in the render rotation beneath the driver.

### Reaching into the world

`core:raycast` and `core:raycast_array` find what to reach for and `core:two_bone_ik` / `core:three_bone_ik` reach for it:
a hand put on a ledge, a foot on a step.

```json
{"core:raycast": {"from": {"x": "node.handX", "y": {"add": ["node.blockY", 1.75]}, "z": "node.handZ"},
                  "direction": {"y": -1}, "distance": 1.5,
                  "out": {"hitX": "node.hitX", "hitY": "node.hitY", "hitZ": "node.hitZ", "normalY": "node.hitUp"}}},
{"core:two_bone_ik": {"segments": [{"bone": "rightArm", "pivot": [0, -7, 0]},
                                   {"bone": "rightForeArm", "pivot": [0, 12.5, 3], "bend": -1,
                                    "bendDirection": {"x": 0, "y": 0, "z": -1}}],
                      "end": [-11, 15, -3],
                      "target": {"x": "node.hitX", "y": "node.hitY", "z": "node.hitZ"},
                      "weight": {"if": [{"gt": ["node.hitUp", 0.5]}, 1, 0]}}}
```

* **`core:raycast`** casts a ray from `from` (doubles, in the world) along `direction` for
  `distance` blocks, as vanilla casts one for what the crosshair is on: through the blocks' own
  shapes, past the ones that don't collide (grass, flowers), and through water and lava unless
  `liquids` is true. Its outputs are where it hit (`hitX`, `hitY`, `hitZ`, double states) and which
  way the face it hit looks (`normalX`, `normalY`, `normalZ`, a unit vector along an axis). Where it
  hits nothing, the hit is the end of the ray and the normal is zero: `{"gt": ["node.hitUp", 0.5]}`
  is "it found a top to stand on". It casts every frame its node is posed, in pose-stack order, so
  the items after it read this frame's hit.
* **`core:raycast_array`** is `core:raycast` as a shotgun spread: `count` rays in a cone `spread`
  degrees round `direction`, the same pattern every frame (the first along `direction`, then each a
  little further out, turning round it by the golden angle, the last at the cone's edge). Of the
  rays that hit something it keeps the one closest to `direction`, so where one ray would miss a
  ledge that is a little off where it was expected, a ray beside it finds it. With `surface`
  (number expressions, any length) only hits on a surface facing that way, within 60°, count:
  `{"y": 1}` keeps tops, so a ray striking the ledge's face near the middle doesn't win over one
  that found its top. Where none count, the outputs are a miss along `direction`. It casts every
  ray every frame its node is posed.
* **`core:block_below`** finds the ground under the entity: down the column of blocks its
  position is in, from the block its feet are in (on a block's top, the one under it), the first
  block whose top is no more than `distance` blocks below its feet. Its outputs are the block
  (`blockX`, `blockY`, `blockZ`, double states) and `found`, 1 or 0; where it finds none, the block
  is the one the feet are in. Any block but air counts, or, with `solid`, only blocks something
  collides with (not water, tall grass or a torch).
* **`core:block_gradient`** looks at the 3x3x3 blocks round `at` (the block from
  `core:block_below`) and says which way the ground rises there: the blocks that count (as
  `core:block_below`'s `solid` says) lean the surface away from them, as a plane fitted through
  them would. `normalX`, `normalY`, `normalZ` is which way it faces, a unit vector: straight up on
  flat ground. `gradientX`, `gradientY`, `gradientZ` is the way up it, the direction of quickest
  ascent: zero on flat ground, and beside a step up, pointing at the step (and up); its length is
  the sine of the slope. Where nothing round the block counts (or it is buried), every output is
  zero. It sees a step only next to the block in the middle.

* **`core:step_up`** looks for a step to climb onto, ahead of the entity: from its position it
  goes along `direction` (across the ground; `{"x": "entityMotionX", "z": "entityMotionZ"}` is the
  way it walks), column of blocks by column, for up to `distance` blocks. The first column with a
  block at the height of its feet is the step; one whose ground is gone first (a drop) ends the
  search. The step counts if it is one block up, with `height` blocks of room on it and room above
  the entity's head to rise onto it. Its outputs are `found` (1 or 0), the step's block (`stepX`,
  `stepY`, `stepZ`, double states) and the way into its near face (`faceX`, `faceZ`: one is 1 or -1,
  the other 0), the face the search went through, so walking into a ledge at an angle it is still
  the ledge's face. Where it finds none it writes only `found`, so the others keep the last step it
  found. With `"debug": true` it draws the search half a block above the feet: green up to a step,
  red up to a block it can't climb, grey where it found nothing. The iron golem looks ahead with
  it as it walks, and climbs when it jumps close to the last step it found.
* With **`"debug": true`**, either draws its rays over the world, through blocks and the model, as
  it casts them: the hit that is the output green, with a cross where it hit and a cyan tick along
  the surface's normal; `core:raycast_array`'s other hits yellow, its hits on a surface facing the
  wrong way red; misses grey, their whole length. A paused game keeps the last frame's rays.
* **`core:two_bone_ik`** and **`core:three_bone_ik`** put the `end` of a chain of bones on `target`,
  a point in the world (doubles). `segments` lists the chain's bones from the one nearest the body,
  each with where it turns at rest (`pivot`, model units, +Y down, -Z forward: the first's in the
  model, the others' from the one before; a split's joint sits on its cut, at the hinge), and `end`
  is the point that reaches, from the last segment's pivot. A joint is a hinge about the X axis of
  the segment before it, as a split's joints are, so the segments stay joined: `bend` is 1 for a
  joint that brings the end round to +Z (a knee), -1 to -Z (an elbow), and it never bends the other
  way past its rest pose. `bendDirection` (number expressions, any length, in the world) is where
  the joint points, the side it sticks out to: an elbow pointing back and out. Left out, or along
  the line to the target, the joint points the way it is posed so far. Of three segments, the
  joints bend about as much as each other, each pointing its own way; where the two ways aren't in
  one plane the middle segment twists about its own length. Out of reach the chain points at the
  target, as straight as it gets, and `stretch` says how many blocks it falls short.
* The chain is put where the renderer draws it: from the entity's position (`x`, `y`, `z`,
  `entityWorldX`, ...) and body yaw (`yaw`, `entityBodyYaw`), through the bones as the items before
  it have posed them: `rootBone` (`root`), `centerBone` (`center`, turned about `centerPivot`,
  `{"x", "y", "z"}` in blocks, the entity's own pivot unless written), and the bones it hangs from,
  `parents` (each a `bone` and its `pivot`, outermost first: a player's arms hang from its body),
  moved, turned and scaled as they are posed. So the end stays on the target wherever the entity is drawn: leaning, or held at a point by
  `core:anchor`. Write it after what moves the model, and snap what it reads (a smoothed bone is
  drawn behind its target, and the end would lag with it). `modelScale` is the renderer's scale of
  the model (vanilla draws the player at 0.9375); the bones are assumed to have no `restRotation`,
  and the chain's own bones no scale.
* `weight` (0..1) blends it in from what lies beneath. At 1 the bones snap to it, so the end
  doesn't slide; at 0 it writes nothing (and still says its `stretch`); in between, the bones blend
  on top of what lies beneath, so they smooth as the layers beneath smooth them.

### Expressions

Every value an animator computes is an expression: every number an item computes (an angle, a
weight, a vector axis, a smoothing, ...) and every condition (a layer's, an item's or a mirror
rule's `@when`, a branch's or a connection's `when`). An expression is a
JSON tree, so tools can read and write it without a parser.

| form | meaning |
|---|---|
| a number | a constant: `45` |
| `true`, `false` | a constant condition |
| a string | a name: a definition, by its scoped name (`"layer.combo"`, see *Definitions and statements*), or a bare name, which is always a built-in (`nodeTicksElapsed`, `entityIsOnGround`, `partialTicks`, see *Built-in values*) |
| an object with one key | an operation; the key is its name, the value the list of its arguments (always a list): `{"sin": ["t"]}`. Its other keys are modifiers: `@comment` on any operation, `@fallback` on one that takes it (`field`, and the registered operations that declare one) |

**Bare operation names are the language's** (`add`, `if`, `rose`): a fixed set, Mo' Bends' only,
spelled in camelCase (`wrapDegrees`, `easeInOut`). **`namespace:id` names are registered** Java
logic, spelled in snake_case as Minecraft's registry ids are, and the namespace says who
registered it: `core:` is what Mo' Bends registers directly (operations on vanilla classes, node
types, drivers), `mobends:` Mo' Bends' own content, registered through the addon API, and an
addon's names carry its mod id. Operations and drivers share one namespace: `core:spring` names
one thing.

**Every expression is a number, a double or a boolean**, and which one is checked when the
animator loads: a number where a condition goes (`"@when": "entityLimbSwing"`), or a boolean where
a number goes (`{"add": ["entityIsOnGround", 1]}`), is an error. A number is in single precision
(`float`); strings are never values, only arguments some operations take written out (an item
id, a hand).

**Doubles** are for positions in the world: ten million blocks out, a float steps by a whole
block. `entityWorldX`, `entityWorldY` and `entityWorldZ` are doubles, and so is a `field` of a
`double` or `long` Java field. Numbers and doubles never mix:

* `toDouble` makes a number a double, and `toFloat` a double a number (rounded). Do the
  subtraction in doubles, then make the difference a number:
  `{"toFloat": [{"sub": ["entityWorldX", "node.startX"]}]}`.
* `add`, `sub`, `mul`, `div`, `min`, `max`, `mod`, `neg`, `abs`, `floor`, `ceil`, `clamp`,
  `lerp`, the comparisons, `eq`, `ne`, `if` and `decreased` take numbers or doubles, the same
  for all their number arguments, and are doubles over doubles. Every other operation takes
  numbers only, and every pose item's value is a number.
* **A constant takes the precision of what it is used with**: a number written out (or an
  operation of them, computed when the animator loads) among doubles, or where a double goes,
  is the double it was written as (`0.1`, not the float `0.1` widened). Anything else mixed is
  an error: `{"add": ["entityWorldX", "entityLimbSwing"]}` says to convert one.

Operations nest freely:

```json
"angle": {"add": [
  {"mul": [{"sin": [{"mul": ["ticks", 0.1]}]}, 6]},
  {"mul": [{"sin": [{"mul": ["ticks", 0.37]}]}, 2]},
  -85
]},
"@when": {"and": ["entityIsOnGround", {"not": ["entityIsSneaking"]}, {"lt": ["entityTicksAfterAttack", 10]}]}
```

| operation | arguments | value |
|---|---|---|
| `add`, `sub`, `mul`, `div` | two or more numbers, folded left to right: `{"sub": [a, b, c]}` is (a − b) − c | number |
| `min`, `max` | two or more numbers | number |
| `mod`, `pow`, `atan2` | two numbers: `{"atan2": [y, x]}`; `mod` is floored, taking the divisor's sign (`{"mod": [-1, 20]}` is 19) | number |
| `neg`, `abs`, `sqrt`, `floor`, `ceil` | one number | number |
| `sin`, `cos` | one number, in radians; `mcsin`, `mccos` use Minecraft's sine table, like vanilla models | number |
| `clamp` | `[value, min, max]` | number |
| `lerp` | `[from, to, t]` | number |
| `easeIn`, `easeOut`, `easeInOut` | `[t, power]`: shapes a 0..1 value | number |
| `linstep` | `[x, edge0, edge1]`: 0 below `edge0`, 1 above `edge1`, linear between (with the edges equal, a step at them) | number |
| `smoothstep` | `[x, edge0, edge1]`: `linstep` eased (3t² − 2t³) | number |
| `wrapDegrees` | `[a]`: the angle in −180..180 | number |
| `lerpAngle` | `[from, to, t]` in degrees, the short way round (350 to 10 passes 360, not 180) | number |
| `lt`, `le`, `gt`, `ge` | two numbers: <, ≤, >, ≥ | boolean |
| `eq`, `ne` | two numbers or two booleans | boolean |
| `and`, `or` | one or more booleans | boolean |
| `not` | one boolean | boolean |
| `if` | `[condition, then, else]`, the two branches of one type | the branches' |
| `decreased` | one number: holds on the frame it is lower than on the previous evaluation | boolean |
| `toDouble`, `toFloat` | one number / one double: the same value as a double / as a number (rounded to a float) | double / number |
| `rose`, `fell` | one boolean: holds on the frame it turns true / false | boolean |
| `core:minecraft_version` | `[comparison, version]`: `>`, `>=`, `<`, `<=`, `==` or `!=`, and a version written out (`"1.12.2"`) | boolean: whether the running Minecraft version compares so with it |
| `core:mod_loaded` | one or more mod ids: `["bettercombat"]` | boolean: whether a mod with one of these ids is installed |
| `core:mod_version` | `[modId, comparison, version]`: a mod id, a comparison as `core:minecraft_version` takes, and a version written out (`"3.0"`) | boolean: whether the mod is installed and its version compares so with it |

**Nothing short-circuits**: `and`, `or` and `if` evaluate every argument, both branches of an
`if` included, so an edge trigger inside never misses a frame.

**`core:minecraft_version`** lets one asset, shared by every Minecraft version, say how it differs
between them: `{"core:minecraft_version": [">", "1.12.2"]}`. Versions are dot-separated numbers,
compared segment by segment as numbers, a missing segment counting as 0: `1.21` is `1.21.0`, and
`1.21.1` < `1.21.10` < `26.1`. It is the same for every entity and every frame, so it is computed
once, when the expression is compiled (and folds with the constants around it); it is
selector-safe too. The mod tells the engine the version at start-up (`MinecraftVersion.set`);
a host that doesn't makes every use of it a load error.

**`core:mod_loaded`** and **`core:mod_version`** let an asset turn on what it has for another mod
only where that mod is installed: a compat pack's layer, a type for a mod's mob, a variant.
`{"core:mod_loaded": ["bettercombat"]}` holds if Better Combat is installed; give every id the mod has
on the loaders and versions it targets (`["bettercombat", "better_combat"]`), as it holds for any of
them. `{"core:mod_version": ["bettercombat", ">=", "3.0"]}` compares the dot-separated numbers the mod's
version starts with (`3.2.2+26.3-fabric` is `3.2.2`, `1.12.2-14.23.5.2860` is `1.12.2`), as
`core:minecraft_version` compares, and holds for nothing if the mod isn't installed or its version
doesn't start with a number. Both are computed once, when the expression is compiled (they fold, and
are selector-safe), from what the mod loader says is installed (`InstalledMods.set`; a host that
doesn't set it makes every use a load error). An operation another mod registers is still checked
when the animator loads, even under a condition that folds to false, and one that isn't registered
is a load error (a `@fallback` doesn't help): put what names it in a file that's only read where it
is (a type or an extension with an `@when`), or register it everywhere, holding for nothing where
the mod isn't, as Mo' Bends does `mobends:compat_pal_animation_playing`.

`decreased`, `rose` and `fell` remember their value from the previous evaluation. Each place one
is written keeps its own memory (two uses keep two memories), and it starts over, noting the
value as it is then, when the scope holding the place starts: a node for its items' and
connections' expressions (and its layer's mirror rule), a machine for its selector and
connections, a layer for its `@when`. `{"decreased": ["entityTicksAfterAttack"]}` holds on a new attack.

### Reading the entity: `field`

`{"field": ["ridingEntity", "motionX"]}` reads the entity's `ridingEntity.motionX`: the arguments
are a **path**, one field per step, starting at the entity.

**`field` is written only in a model definition's `@define` and `@on`** (see *Model
definitions*); anywhere else it is a load error. Animators read the `entity.` names a model
definition declares and stay portable: how a mob provides a value stays in its own files.

* Resolved when the animator loads: each step is looked up on the declared type of the step
  before it, starting at the entity's class and walking up superclasses. The last field must be a
  number or a boolean; a `double` or `long` field is a double, any other number a number, and
  that is the expression's type. Fields are named by their development
  (MCP) names (see *Field names*).
* `@fallback` takes any expression of the same type: another field, a name, a constant, an
  operation. If the path can't be resolved on the entity's class, the fallback is compiled
  instead; if a step is `null` while animating (not riding anything), the fallback is evaluated
  for that frame (without one, the value is 0, or false). Without a fallback, a path that can't be
  resolved is a load error.

  ```json
  {"field": ["destPos"], "@fallback": {"field": ["flapTarget"]}}
  {"field": ["ridingEntity", "renderYawOffset"], "@fallback": 0}
  {"field": ["isCharging"], "@fallback": false}
  ```
* `{"exists": [path...]}` holds while every step of the path is there (none of them `null`); a
  path the entity's class doesn't have never holds.
* Interpolating between ticks is written out:
  `{"lerp": [{"field": ["oFlap"]}, {"field": ["wingRotation"]}, "partialTicks"]}`.

`@fallback` is refused on an operation that takes none (one that can always be computed).

**Registered operations** have a namespaced name, and take arguments of their own kinds. Each
applies to the entities of a class (and its subclasses): written in an animator for an entity of
another class, it takes its `@fallback`, or the animator fails to load. (Mods add their own: see
`docs/animation.md`, *Operations in Java*.)

| operation | arguments | value | applies to |
|---|---|---|---|
| `core:holds_item` | `[hand, item]`: `main_hand` or `off_hand`, an item id | the hand holds that item | living entities |
| `core:holds_any_item` | `[hand]` | the hand holds anything | living entities |
| `core:active_hand_side` | `[side]`: `left` or `right` | the hand on that side is using an item | living entities |
| `core:charged_crossbow_side` | `[side]`: `left` or `right` | the hand on that side holds a loaded crossbow | living entities |
| `core:crossbow_charge_time` | none | the ticks the crossbow in use takes to load (a number) | living entities |
| `core:equipment_name` | `[slot, pattern]`: `mainhand`, `offhand`, `head`, `chest`, `legs`, `feet` (`body`, an animal's armour, on 1.21+), and a regular expression | the display name of what the entity has in the slot matches the pattern as a whole | living entities |
| `core:is_flying` | none | the player flies (creative or spectator flight, not an elytra) | players |
| `core:ledge_ahead` | none | a block in front of the entity's feet, at most 1.5 blocks high, with room for the entity on top: what it climbs onto as it jumps (front is the way its body faces). Read as it lifts off, it tells a climb from a jump | living entities |
| `mobends:use_action` | `[action]`: `food`, `bow`, `shield`, `trident`, `spyglass`, `horn`, `brush`, `crossbow` or `spear` | the item in use is used as that, whatever the other hand holds. Minecraft has spears from 26.x on: before, `spear` only holds for an item the user's config names | living entities |
| `mobends:attack_action` | `[action]`: `fists`, `sword`, `tool`, `axe` or `stab` | the held item attacks as that. `tool` holds for an `axe` and a `stab` item too, so an animator without moves for them swings them as tools: one that has them asks for those first | living entities |
| `mobends:compat_pal_animation_playing` | none | Player Animation Library plays an animation on the player (any of its layers is active: Better Combat's attacks and weapon poses, emotes). Read on 26.x; without the library, or before 26.1, it holds for nothing | players |
| `mobends:compat_pal_bone_active` | one PAL bone name (`head`, `torso`, `right_arm`, `left_arm`, `right_leg`, `left_leg`) | Whether active PAL layers control this part of the player. False without PAL or before 26.1. | players |
| `mobends:is_sitting` | none | the wolf sits | wolves |
| `mobends:wolf_interested_angle` | none | the head's tilt while begging, in degrees (a number) | wolves |
| `mobends:wolf_shake_angle` | `[offset]`, a number written out: how far behind the head the part shakes (vanilla's: head 0, mane −0.08, tail −0.2) | the part's roll while shaking off water, in degrees (a number) | wolves |
| `mobends:wolf_tail_rotation` | none | the tail's raise, as vanilla's model has it, in degrees (a number) | wolves |
| `mobends:is_beside_climbable` | none | the spider is against a wall it climbs | spiders |
| `mobends:spider_wall_rotation` | none | the horizontal angle, in degrees, of the wall the spider climbs; 0 when it climbs none | spiders |
| `mobends:rowing` | `[vessel]`: `any`, `boat` or `raft` | the entity steers a boat of that kind (a raft is the bamboo one) | living entities |
| `mobends:oar_reach` | none | how far forward the oar handles are, from 0 (pulled back) to 1 (reached forward) | living entities |
| `mobends:oar_grip` | `[side, axis]`: `left` or `right`, then `x`, `y` or `z` | where that oar's handle is in the world (a double). Reading it moves the boat's oars forward, out of a passenger's way | living entities |

Mistakes (an unknown operation, a wrong number or kind of arguments, an object with more than one
key, a number where a boolean goes) are reported when the animator loads, in the operation's own
words: `'core:holds_item' argument 1 (hand) must be one of main_hand, off_hand, got 'left_hand'`.

### Built-in values

**Bare names are built-ins**: what Mo' Bends provides, always there, with no arguments. They are
the node's and the layer's clocks and phases (see *Nodes, transitions and time*), inside a clip's
`frame` its `clipLength` and `clipDuration` (see *Clips*), the time, and the entity's values. A
built-in's type is its own, whatever its case.

| built-in | value |
|---|---|
| `ticks` | the local player's age in ticks plus `partialTicks`: the same for every entity; it restarts when the local player respawns or changes dimension |
| `partialTicks` | the progress between two game ticks, 0..1 |
| `ticksPerFrame` | the ticks this frame lasted, at most 1; 0 while the game is paused |
| `random` | a random number, 0..1, new on every read, from the entity's own generator |

**The entity's values** are named `entity…`: the ones that hold for every animated entity (every
one is an `EntityLivingBase`), whatever its class. What depends on the class is a registered
operation, or a definition of the mob's model definition (see *Model definitions*).

| built-ins | from |
|---|---|
| `entityLimbSwing`, `entityLimbSwingAmount`, `entitySwingProgress`, `entityHeadYaw`, `entityHeadPitch` | the arguments the vanilla renderer passes to every model (`entitySwingProgress` is vanilla's swing progress interpolated by `partialTicks`, as `getSwingProgress` does) |
| `entityIsSprinting`, `entityIsSneaking`, `entityIsAlive`, `entityIsInWater`, `entityIsCrawling`, `entityIsRiding` | `Entity` |
| `entityIsChild`, `entityIsLeftHanded`, `entityHealth`, `entityIsSwinging`, `entityIsSleeping`, `entityIsElytraFlying` | `EntityLivingBase` (false or 0 unless a subclass says otherwise; `entityIsSleeping` holds only while alive) |
| `entityId` | vanilla's entity id (a number to vary entities by) |
| `entityTicksExisted`, `entityTicksElytraFlying` | vanilla's age and glide time, going on by `partialTicks` (the glide time while gliding) |
| `entityDistanceMoved` | how far the entity has moved, in blocks, summed tick by tick and interpolated by `partialTicks` (the spider's crawl cycle) |
| `entityItemUseTicks`, `entityItemUseTicksLeft` | ticks the item in use has been used so far, and ticks left (vanilla's `getItemInUseMaxCount` and `getItemInUseCount`), going on by `partialTicks` while an item is in use |
| `entityIsOnGround`, `entityIsClimbing` | Mo' Bends' own detection: collision boxes and stairs, with liftoff detection; ladders |
| `entityTicksInAir`, `entityTicksAfterTouchdown`, `entityTicksFalling`, `entityClimbingCycle` | Mo' Bends' counters over that detection (`entityClimbingCycle` interpolated by `partialTicks`) |
| `entityTicksAfterAttack` | ticks since the last counted swing (below) |
| `entityIsUnderwater`, `entityLedgeHeight`, `entityClimbingRotation` | Mo' Bends' block checks around the entity |
| `entityIsDrawingBow`, `entityIsRidingLiving` | the held items; whether what the entity rides is living |
| `entityIsStandingStill`, `entityIsStrafing` | Mo' Bends' measured motion |
| `entityMotionX`, `entityMotionY`, `entityMotionZ`, `entitySpeed`, `entityXZSpeed`, `entityForwardMomentum`, `entitySidewaysMomentum` | Mo' Bends' measured motion: position changes each tick, so it works for every entity (vanilla's motion fields read 0 for the entities the server moves), interpolated by `partialTicks` so it changes every frame. `entitySpeed` and `entityXZSpeed` are its magnitudes; `entityForwardMomentum` and `entitySidewaysMomentum` its parts along where the entity looks and to its right. A rider's include what carries it |
| `entityTickMotionX`, `entityTickMotionY`, `entityTickMotionZ`, `entityPrevTickMotionX`, `entityPrevTickMotionY`, `entityPrevTickMotionZ` | the same motion, not interpolated: over the last tick, and over the tick before it. They change once a tick, so they are for catching what happens from one tick to the next (`bounced`: `entityPrevTickMotionY` below 0 and `entityTickMotionY` above it), not for posing |
| `entityBodyYaw`, `entityWorldX`, `entityWorldY`, `entityWorldZ` | the body yaw and the position, interpolated as the renderer does (`core:step_turn`'s, `core:anchor`'s and the IK's default inputs). The position is in doubles (see *Expressions*) |
| `entityHeight` | the entity's height, in blocks (vanilla's `height`) |
| `centerPivotX`, `centerPivotY`, `centerPivotZ` | where the renderer turns `center` about, in blocks from the entity's feet: half its height unless its model definition's `center.pivot` says otherwise |
| `entityRidingRelativeHeadYaw`, `entityRidingRelativeYaw` | relative to the ridden entity's body (0 unless riding something living), interpolated as the renderer does |
| `entityClimbingRenderYaw`, `entityClimbingBodyYaw`, `entityClimbingHeadYaw` | the yaws while climbing, interpolated as the renderer does |

Values left out are added when something needs them; adding a built-in never breaks a file.

**`entityTicksAfterAttack`** counts swings for every entity: once per game tick it checks
vanilla's `isSwingInProgress`, counts a swing when one starts, and again whenever vanilla starts it
over while it keeps going (holding attack, mining). The counter goes back to 0 on a
counted swing and grows by `ticksPerFrame` every frame. `{"decreased": ["entityTicksAfterAttack"]}`
is the edge of a counted swing (`{"rose": ["entityIsSwinging"]}` would miss the re-counts of a
swing that keeps going).

**Values specific to a mob** are its model definition's (`entity.flightPitch`, see *Model
definitions*) or registered operations. **A bare name is only a built-in**: one that isn't is an
error when the animator loads, so a built-in added later never collides with a file's names.

The entity's values are looked up once, when the animator is bound to its entity on the first
frame, never by name while animating.

## Nodes, transitions and time

Built-in values of the node being evaluated and its layer:

| built-in | value |
|---|---|
| `nodeTicksElapsed` | ticks since the node was entered |
| `layerTicksElapsed` | ticks since the layer was entered (it starts over when a layer with a `@when` comes back) |
| `nodeFadeProgress` | the linear progress of the crossfade the node is part of (for a node fading out, the one out of it; for the current node, the one into it), the same number on both sides: 0 when the transition starts, 1 when it ends, 1 with no crossfade running. How much of a node is shown is `nodeFadeProgress` fading in and `1 − nodeFadeProgress` fading out; the transition's easing applies to the blend, not to this value |
| `nodeIsFadingIn` | the node is the layer's current node, while the crossfade into it runs |
| `nodeIsActive` | the node is the layer's current node, fully in |
| `nodeIsFadingOut` | the node is one the layer left, still posed while the crossfade out of it runs (its `update` list still runs, so a statement there can opt out with it) |
| `nodeIsFinished` | the node's timed clips are done (below) |

Exactly one of the three phases holds for a node being evaluated; the current node is
`nodeIsFadingIn` or `nodeIsActive`. Outside any node (an animator's statement lists), the clocks
read 0, `nodeFadeProgress` 1 and the phases don't hold.

The node and layer clocks advance by the ticks the frame lasted after the frame is posed (a node
reads 0 on its first frame); a layer faded out with its `@when` has none (it starts over when it comes back).

**Interrupted crossfades stay live.** A transition during a crossfade doesn't stop it: the nodes
fading out form a chain, each fading into the next and the last into the current node, every one
still running (its clocks, its `update` list, its pose) until the transition out of it ends. Up to
three nodes fade out at once; a transition past that freezes what is on screen into one pose and
fades from it, and the nodes in it are disposed (their `exit` lists run) at once.

**A node never runs twice at once.** A transition to the current node starts it over, fading from
the node as it was last posed (with a `transitionDuration`); a transition back into a node still
fading out does the same, freezing that node where it was. Either way the old node is disposed
(its `exit` list runs) just before the node starts again.

**`nodeIsFinished` holds** from the frame every clip of the node that has a `duration` has run it
(`nodeTicksElapsed >= duration`), on every frame after, until the node is left. It is not an
edge: the frame it becomes true is `{"rose": ["nodeIsFinished"]}`. A node with no items is
finished at once; a node whose items are all untimed never is.

```json
"sit_down": {"core:pose": {"pose": [{"core:clip": {"animationKey": ".../sitting_down.json", "duration": 8}}]},
             "@connections": [{"when": "nodeIsFinished", "then": "sit", "transitionDuration": 1}]}
```

**Timers are functions of a clock.** A value that rises from 0 to 1 over the first ticks of a
node is `{"linstep": ["nodeTicksElapsed", 0, 10]}`; a wait is `{"ge": ["nodeTicksElapsed", 80]}`.
Neither needs state.

## Definitions and statements

Every scope (the entity, the animator, a layer, a machine, a node) can declare **definitions** in
its `@define`, read by **scoped name** (`entity.x`, `animator.x`, `layer.x`, `machine.x`,
`node.x`), and run
**statements** in its `@on` lists. Expressions never change anything; statements (and drivers,
see *Drivers*) are the only things that do.

```json
"@define": {
  "startYaw": {"constant": "entityBodyYaw"},
  "combo":    {"state": 0},
  "stride":   {"live": {"mul": ["entityLimbSwing", 2]}}
},
"@on": {
  "enter":  [{"set": ["layer.combo", 0]}],
  "update": [{"@when": {"gt": ["entityTicksAfterAttack", 20]}, "set": ["layer.combo", 0]}]
}
```

A definition is an object with one key, its kind, whose value is an expression (a number, a
double or a boolean, which is the definition's type; `{"state": 0}` is a number, and
`{"state": {"toDouble": [0]}}` a double):

| kind | its value | changed by |
|---|---|---|
| `constant` | computed once, when its scope is created (a node constant can note the body yaw a turn started from) | nothing |
| `state` | its initial value, computed when its scope is created | `set` statements, and drivers that write it |
| `live` | computed once per frame, when it is first read (a live definition that remembers something, such as `{"decreased": [...]}`, every frame its scope exists, so it never misses one) | nothing: it follows what it reads |

**Names carry their scope.** There is no lookup through enclosing scopes and no shadowing: the
prefix says where the value lives, and a name that scope doesn't declare is an error.

* `entity.` is the entity's, declared by its model definition only (see *Model definitions*) and
  read by its animator and every extension; an entity whose model has no definition has no
  `entity.` names.
* `animator.` is the animator's, shared by every layer; `layer.` the layer the name is written
  in; `machine.` the innermost machine around the place the name is written (a layer's own nodes
  and selector are in no machine); `node.` the node the name is written in. A name can only be
  read where its scope exists: a `node.` name inside its node, a `machine.` name inside its
  machine. What two scopes share is declared on the smallest scope around both: the layer for its
  machines, the animator for its layers.
* `option.` is an option, a value the user sets in the Mo' Bends menu, which a model definition,
  a type file or an extension file declares (see *Options*). It can only be read.
* A name is one prefix and one name: a definition's own name has no dot.
* Definitions can read each other in any order; one that depends on itself is an error. Every
  definition is checked when the animator loads, used or not.
* An animator that `extends` another shares its `animator.` scope with it: the child reads the
  parent's names directly, and declaring a name the parent declares is an error. The parent's
  `@on` lists run before the child's.
* An extension's animator is a scope of its own: it never sees the names of the animator it
  extends.

**Scopes are created when they are entered** and disposed when they are left: the entity's and
the animator's on its first frame; a layer's when it starts; a machine's on every entry into it, so its definitions
start over each time, and it is disposed once the last of its nodes has faded out; a node's on
every entry. A node fading out keeps its scope until its crossfade ends; a node a transition
leaves without a crossfade, or whose crossfade a transition cuts short, is disposed at once. A
scope created again keeps nothing of its previous entry: whatever order its definitions are
declared in, none of them, nor what one remembers (an edge trigger starting from what it watches),
reads a value from before.

**Statement lists**, in a scope's `@on`:

* `enter` runs when the scope is created, right after its definitions take their values;
* `update` runs every frame the scope exists, a node fading out included (lists run once per
  frame, not per game tick: a statement that counts or integrates scales by `ticksPerFrame`; an
  entity that isn't drawn isn't animated, so its lists don't run while it is off screen);
* `exit` runs when the scope is disposed.

A selector branch and a connection have a list of their own, `do`, run when they move the layer.
A statement is `{"set": ["<state>", <value>]}`, with an optional `@when`: it sets the state to the
value (an expression of the state's type) while the condition holds.

**Following another layer's choice.** A layer that depends on what another layer chose reads a
definition, never the other layer's node:

* A choice without memory (a function of the frame's state, such as a selector whose every list
  ends with a branch that always holds) is a live definition both layers read: the choosing
  layer's selector, and every layer that follows it. The player's upper-body layers follow its
  locomotion through `animator.standing`, `animator.walking` and `animator.sprinting`, each the
  conditions under which the locomotion selector chooses that node.
* A choice with memory (a selector that holds its node in a dead band, connections, timers) is a
  state the choosing layer publishes, set in the `enter` lists of its nodes (not their `exit`
  lists, which run only when a crossfade ends): the iron golem's `animator.inJump`.

**Who may set what.** A statement sets a state of its own scope or of a scope around it (a node
can set its layer's or its animator's). A file from a resource pack may only set (or have its
drivers write) a state a file from a resource pack declares: it can't steer the trusted layers,
whose output the resource-pack limits are measured from (see *Servers*).

**Order.** Every frame, the entity's `update` list runs first, then the animator's (the
extensions' after it, in their order); then, layer by layer, after the layer has chosen its node and before it is posed:
the layer's, its machines' from the outermost in, the node fading out, the current node. When
several write one state in a frame, the last write wins: later layers see it this frame, earlier
ones the next.

### Functions

A scope can declare **functions** in its `@functions` (the animator, a layer, a machine): an
expression repeated with different inputs, written once.

```json
"@functions": {
  "wobble": {"params": {"t": "number", "amount": "constant"},
             "body": {"mul": [{"sin": [{"mul": ["arg.t", 6.28]}]}, "arg.amount"]}}
},
...
{"core:rotate": {"bone": "head", "axis": "z",
                      "angle": {"animator.wobble": [{"div": ["nodeTicksElapsed", 20]}, 5]}}}
```

* **A call is its body written out** at the call site, with the arguments in place. Every place
  a body reads an argument is the argument written out, so every call, and every read, keeps its
  own memory for edge triggers. A body is an expression: it sets nothing.
* **Called by scoped name**, as the operation's key: `{"animator.wobble": [...]}`, `layer.x` for
  a layer's, `machine.x` for a machine's (the innermost around the call, as for names). Arguments
  are positional.
* **Parameters** are read in the body as `arg.<name>`, and take the kinds operations' arguments
  have: `number`, `double` and `boolean` (any expression of that type, written at the call site,
  which reads the call site's names; a constant passed for a `double` is one), `constant` (a
  number written out), `string`, and
  `{"choice": [...]}` (one of those strings). The written-out ones are put in the body as they
  are, so they can stand where an operation takes a string or a constant.
* **A body reads** its parameters, the built-ins, and the names of the scope declaring it: an
  animator's function can't read a layer's names, wherever it is called. It is checked once, where
  it is declared, used or not. What a `string` or `choice` argument says is checked at each call: a
  body passing `arg.v` to `core:minecraft_version` loads, and a call giving it something that isn't
  a version is the error. The same goes for one passed on to another function. A `string` or
  `choice` parameter can't name a `field`, whose type depends on that name.
* A function that calls itself, through any number of others, is a load error. A function and a
  definition of one scope can't share a name, nor can two functions (across `extends` too, which
  is how files share functions).

## Options

An option is a value the user sets in the Mo' Bends menu (Settings → *Options*, next to the mob),
which an animator reads as `option.<name>`. Animators don't declare options: model definitions,
type files and extension files do, in their `options`, so the menu knows them before any animator
loads, and an animator shared by several mobs or extensions never makes them share a setting.

```json
"options": {
  "spinAttack": {"default": true, "label": "mobends.option.spin_attack"},
  "sway":       {"default": 1, "min": 0, "max": 2, "step": 0.1, "label": "yourpack.option.sway"}
}
```

| key | meaning |
|---|---|
| `default` | required: a boolean (the menu shows a switch) or a number (buttons that step it down and up); its type is the option's |
| `min`, `max` | a number's range, required for one; a boolean has none |
| `step` | optional: what a number moves by, and the values it can take (from `min`); absent, it moves by a twentieth of its range |
| `label` | optional: a language key (packs can ship their own `.lang` files); absent, or not translated, the menu shows the key, or else the name |

* **Who reads what.** A type's animator reads the options of its model definition and of its type
  file (Mo' Bends' own types declare none: their model definitions' alone); the two can't declare one
  name. An extension's animator reads only its extension file's. Reading an option nothing
  declares is an error when the animator loads, as for an `entity.` name.
* **Read only.** A `set` statement or a driver writing an option is an error, and an option is no
  function: only the user changes it.
* **Read every frame.** A change in the menu shows at once, without reloading anything.
* **Stored by its owner.** The client config keeps the values the user changed (`Options`), by
  `<owner>#<name>`: the owner is the model definition's location
  (`mobends:bends/models/player.json`), the type's id or the extension's id. A value the user never
  changed isn't stored, so an option follows its file's default, even when a new version changes it.
  A model definition that `extends` another has its options too, key by key, its own winning, under
  its own location.

The player's model definition declares `spinAttack`, which ends the sword combo with the whirl;
its animator reads it as `"canSpinAttack": {"live": {"and": ["option.spinAttack", {"not": ["entityIsRiding"]}, {"not": ["animator.elytraFlying"]}]}}`.

## Semantics worth knowing

* Transitions are decided before posing; a node entered this frame poses this frame.
* A layer's selectors only move it when they lead somewhere else: the layer stays in a node for
  as long as it is the selector's first match.
* Smoothing lives in the subject's bones. Smoothing in the animator sets how long a bone takes to
  reach its target, frame by frame: in a frame where nothing smooths a bone, it gets its base
  smoothing (0, at once, unless the model definition gives one), not what an earlier state gave it.
  A state that should ease the bones it takes over says so itself (or fades in, `transitionDuration`).
* A layer's smoothing stays in that layer. A rotation, offset or position a layer writes outright
  (not relative to what is beneath) gets the smoothing that layer gives it (an item's, the node's or
  the layer's), or else the bone's base smoothing, not what the layers below smoothed it by. A snap
  below doesn't reach a rotation written outright either. A relative write (`pre`, `post`, an
  additive offset or position), and an axis an `override` leaves out, builds on what is beneath, its
  smoothing too, unless the layer gives its own. A node's or a layer's `smoothing`, a bone's entry,
  a number or `@default` alike, only reaches what the node writes: the turn of a `root` it only
  moves keeps the smoothing of the layer that turns it, and the other way round. While a layer fades
  out (`@fade`), what it writes smooths as the layers below do; while it fades in, it smooths as it
  does itself from the first frame, so a bone its layer doesn't smooth follows the fade at once
  rather than easing after it.
* An offset vector written by two layers in one frame keeps only the last write; a vector
  re-aimed every frame on top of another writer is `retarget`. Where the write below snaps
  (`@snap`, a `snap` mode, `snapOnEnter`, `enterPose`), the smoothing above starts from the
  snapped value; a position written below without any smoothing isn't a snap, so a smoothed write
  above keeps gliding from where the bone is.
* Poses are declarative: what a frame shows depends only on what the layers write in that frame.
  Beneath the first layer is the rest pose (no rotation, no offset, a scale of one), never what an
  earlier frame left. A bone's rotation, position or scale that nothing writes in a frame goes back
  to rest, at the bone's base smoothing, and a relative write (`pre` / `post`, additive) with nothing
  beneath it builds on rest. A node that wants a bone held writes it. A value that isn't a finite
  number (a division by zero, say) is at rest too: the rotation, or the axis of an offset, position
  or scale.
* A transition fades what one side poses and the other doesn't against what lies beneath the
  layer: a full rotation, offset, vector or scale as the layers below have it (or rest); a `pre` /
  `post` rotation, an additive offset or vector or a relative scale as nothing.
* Mirroring is an involution applied around the item, so composition rules do not change.

# Model definitions: mobs without hand-written code

A mob that never had a Mo' Bends treatment is described in
`assets/<namespace>/bends/models/<mob>.json`, and a type file (see *Entity types*) gives it to the
mob. Mo' Bends' own are in `assets/mobends/bends/types/`:

```json
{
  "formatVersion": 2,
  "id": "mobends:cow",
  "selector": {"core:entity_type": ["minecraft:cow"]},
  "model": "mobends:bends/models/cow.json"
}
```

From the definition the mod builds the data class (`DefinedEntityData`), the mutator
(`DefinedMutator`) and the renderer, and registers the entity; the animator asset does the rest.

```json
{
  "formatVersion": 2,
  "entity": "net.minecraft.entity.passive.EntityCow",
  "model": "net.minecraft.client.model.ModelQuadruped",
  "animator": "mobends:bends/animators/quadruped.json",
  "childScale": 0.5,
  "bones": [
    {"name": "head", "vanilla": {"field": "head", "index": 6}},
    {"name": "body", "vanilla": {"field": "body", "index": 7}, "restRotation": [90, 0, 0]},
    {"name": "leg1", "vanilla": {"field": "leg1", "index": 2},
     "split": {"axis": "y", "at": [0.5], "names": ["foreLeg1"]}}
  ]
}
```

The chicken's definition also declares the values its animator reads, over the entity's fields:

```json
"@define": {
  "flapWave":  {"live": {"add": [{"mcsin": [{"lerp": [{"field": ["oFlap"]}, {"field": ["wingRotation"]}, "partialTicks"]}]}, 1]}},
  "flapSpeed": {"live": {"lerp": [{"field": ["oFlapSpeed"]}, {"field": ["destPos"]}, "partialTicks"]}},
  "wingAngle": {"live": {"mul": ["entity.flapWave", "entity.flapSpeed", 57.29578]}}
}
```

| field | meaning |
|---|---|
| `formatVersion` | `2` (the index, `{"formatVersion": 2, "models": [...]}`, has one too) |
| `extends` | another model definition (`mobends:bends/models/zombie.json`) this one is, with its own on top: a bone of the same name replaces the other's where it stands and new ones come after; `@define` adds names (declaring one the other declares is an error); each `@on` list runs the other's statements first; `components`, `layers`, `childBones`, `smoothing`, `renderer` and `options` merge key by key; anything else is its own if it has it. The zombie villager and the zombie pigman extend the zombie, the wither skeleton the skeleton. A chain with a resource pack's file in it is untrusted |
| `entity` | the entities it's for: a registry id (`minecraft:fox`), the entities of that type alone, or a class, those of that class and its subclasses (Minecraft's by its 1.12 name, a mod's by its full name); or a list of them (`["minecraft:zombie", "minecraft:husk"]`), any of which may name an entity. Names this version doesn't know are skipped (see *Field names*). `model` (optional) bends only models of that class and its subclasses, named as a class is |
| `animator` | the animator asset; `key` / `unlocalizedName` override the registry's |
| `bones[].vanilla` | the model's part the bone takes over: `part` is its path in the model's part tree (`body/left_arm`), for any model; `field` is the model's field holding it, a vanilla model's by its 1.12 name, a mod's model's by its own (see *Field names* below), and `element` its index for array fields. `index` (1.12's position in the model's box list) is read but has nothing to stand for in the modern versions. |
| `bones[].parent` | renders the bone inside another one; `position` is then relative to the parent. The parent can be a segment of a split bone (a hand hanging from `rightForeArm`), whose point is where its cut puts it. A stand-in takes the vanilla slot: it draws nothing, but what vanilla does through the field reaches the bone (its visibility, such as a player's skin-part toggles, and `postRender`, where vanilla attaches held items and hats) |
| `bones[].inheritRotation` | `false`: the bone sits where its parent puts it, but doesn't turn with it: its rotation is relative to the model (the whole entity), not to the parent. A biped's head, which looks where the entity looks however the body bends: a `pre` rotation of it turns it about the model's axes. Only for a bone with a `parent`; default `true` |
| `bones[].position` | where the bone sits (relative to its parent if it has one); moves its boxes with it. Default: its `pivot`, or else the vanilla rotation point, relative to the parent's |
| `bones[].pivot` | where the bone turns, in model units, when not where the vanilla part does: the boxes stay where they are (a body that bends at the hips). What vanilla attaches to the part stays where vanilla puts it |
| `bones[].overlay` | another bone this one lies over (a sleeve over an arm): it turns with that bone, at its pivot, and its boxes are split as that bone's, each piece riding its segment (and open at the joints). It has no `parent`, `position`, `pivot` or `split` of its own |
| `bones[].inflate` | extra inflation of the boxes on top of the vanilla one, `[x, y, z]` per segment (the bone's own first): a hair, so faces that meet don't flicker |
| `bones[].restRotation` | constant X, Y, Z degrees the vanilla model held the part at (`setRotationAngles` constants), applied before the animated rotation |
| `bones[].split` | cuts the part's boxes along `axis` at the `at` fractions; each cut adds a bone named in `names`, a child of the previous segment pivoting at the cut, with the matching strip of the texture. Knees, elbows, tail and tentacle joints. `hinge` puts the joints on an edge of the cut instead of its middle: `front` / `back` (-Z / +Z) or `top` / `bottom` (-Y / +Y). A joint hinges on the side opposite to where it bends (a knee at the front, an elbow at the back), so the segments stay joined when it bends. `caps: true` draws the faces at the cuts, closing each segment (a bent knee shows no gap). What vanilla attaches to the bone (`postRender`) follows every segment: a held item follows the forearm. |
| `components` | what the entity's data carries besides its bones, name to kind: `core:orientation` (a smoothed rotation animators pose as a bone, such as `rightHeldItem`), `mobends:sword_trail` (`swordTrail`), `mobends:cape_wave` (`capeWave`), `mobends:spider_legs` (`legs`: where the spider's feet are planted, which its leg drivers share). Layers and drivers find them by these names. A component can't have a bone's name |
| `layers` | the renderer layers the model draws with, id to options: `mobends:armor`, `mobends:held_item`, `mobends:custom_head` (`{"bone": "head"}`), `mobends:cape`, `mobends:elytra` replace vanilla's (which draw their own unanimated copies of the model); `mobends:creeper_charge` and `mobends:sheep_wool` replace the layers that draw their own copy of the model (a charged creeper's armour, the sheep's wool): the copy is mutated by the same definition and posed from the entity's data before the vanilla layer draws it; `mobends:accessories` and `mobends:wolf_misc` (the wolf's mouth and tongue, hung from its `head`, `nose`, `mouth` and `tongue` bones) are added. Armour follows the bones named as a biped's (`body`, `head`, `leftArm`, `leftForeArm`, ...), another mod's armour model too: what hangs off a limb (a gauntlet, a knee pad) rides the half it hangs from, the held item `rightHeldItem` / `leftHeldItem`, the cape `body` and `cape`. A vanilla layer no entry replaces is kept |
| `smoothing` | a bone's base smoothing (ticks), what it gets in a frame where nothing in the animator smooths it (otherwise 0, at once), by name: a bone, a component, `root` or `center`. A number smooths both the rotation and the position; `{"rotation": 0.5, "position": [3, 1.7, 3]}` gives them apart (the position one number or one per axis; a part left out keeps its own). A part's position has none by default, applied as is. The player's animator is tuned for `root` at 0.5 |
| `center` | where the renderer turns the `center` bone about: `{"pivot": [x, y, z]}`, in model units from the entity's feet (+Y up), scaled with the model on a baby; half the entity's height without it. A bone can't be named `root` or `center` |
| `renderer` | how the model is drawn: `sneakOffset` (model units the model is raised while the entity sneaks: vanilla lowers a sneaking player, and the bent sneak pose needs it higher), `flyingSneakOffset` (the same while a player flies; default `sneakOffset`), `undoVanillaRock` (the renderer turns the model back from the rock vanilla gives a walking iron golem, so the animator has the whole model to itself). The first-person hand is never bent: it's vanilla's, posed as vanilla poses it |
| `bones[].drawnAlone` | a bone with a `parent` drawn where vanilla draws its part, through its parents' transforms, instead of inside its parent (a wolf pup's head, which vanilla draws outside the pup's half-size body) |
| `childBones` | how bones change on a baby, by name, besides `childScale`: `offsetScale` (the scale of their offsets from their parents) and `globalOffset` ([x, y, z] before their parents' transforms); the wolf pup's head |
| `bones[].boxes` | the bone's own boxes, drawn instead of its vanilla part's (which still gives the texture size): each `{"uv": [u, v], "from": [x, y, z], "size": [x, y, z]}` as vanilla's `addBox` takes them, in the bone's frame, plus optionally `drawnSize` (the size it is drawn at, its texture stretched over it), `offset`, `inflate` ([x, y, z]), `mirror`, `hide` (faces: `left`, `right`, `top`, `bottom`, `front`, `back`) and `faces` (per face, `uvOffset` [u, v], `flip` (`true` mirrors its texture left to right, before it is turned: vanilla draws a box's bottom face mirrored, so a box laid along another axis than vanilla's, like the wolf's body, needs it where that face lands) and `rotate`: `clockwise`, `counter_clockwise`, `half_turn`). The spider's longer legs; a bone with no vanilla part of its own (a spider's foreleg). Can't be split or an overlay |
| `@define`, `@on` | the entity scope: what the mob exposes to its animators and extensions (`entity.wingAngle`) and remembers across frames, as an animator's scopes declare theirs (see *Definitions and statements*). The only place `field` and `exists` are written (see *Reading the entity*) |
| `options` | options the user sets in the Mo' Bends menu, which the entity's animator reads as `option.x` (see *Options*); extensions don't see them |
| `@variants` | conditional values: a list of objects, each an `@when` and the fields it merges into the definition when that holds, in order, the way a definition is merged into the one it `extends` (see `extends` above; a variant can't set `extends`, `formatVersion` or `@variants`). An `@when` is a boolean expression that has to be known when the definition loads: constants and constant operations only, such as `core:minecraft_version` or `core:mod_loaded` (anything else is a load error). Variants are merged after `extends`, and a parent's into the parent first, so a child's own fields and variants override them |
| `@comment` | a note, ignored |

The zombie pigman is drawn with the piglin's model after 1.12.2, so its variant names that model
and adds the player's overlays it has (new bones come after the zombie's, as with `extends`):

```json
"@variants": [
  {"@when": {"core:minecraft_version": [">", "1.12.2"]},
   "model": "net.minecraft.client.model.ModelPlayer",
   "bones": [{"name": "bodywear", "vanilla": {"field": "bipedBodyWear"}, "overlay": "body"}, ...]}
]
```

**The entity scope is the model definition's alone.** It is the one file every type, animator and
extension of the model shares: several types can choose one model (a pack's type for one player
name and the default type), and if types declared entity values, which `entity.` names exist
would depend on which type won. Extensions declare none (what an extension needs for itself is in
its own animator's `@define`), so two extensions never collide on an `entity.` name. Model
definitions can `extends` another, but not declare a name it declares (see `extends` above). A model definition from a resource pack is untrusted: an
untrusted animator may set its state, never a trusted one's.

The player, the zombie, the skeleton, the wither skeleton, the zombie villager, the zombie pigman,
the squid, the spider and the wolf are model definitions too (`player`, `zombie`, `skeleton`,
`wither_skeleton`, `zombie_villager`, `pig_zombie`, `squid`, `spider`, `wolf`), each given by a
type file as the others are. The husk and drowned share the zombie's model, the cave spider
the spider's and the glow squid the squid's. Each has its own type. Their bodies bend at the
hips, their limbs at elbows and knees (the player's sleeves and trousers ride them), and
they declare the components, layers, renderer
settings and entity values their animators and layers use (the zombie's animation set and
walking style, the squid's tentacle phase, the spider's crawl). The squid's tentacles are cut
into nine sections; the spider's legs are boxes it declares, longer than vanilla's, and so are the
wolf's body, mane, nose, mouth and ears.
The other shipped definitions (`cow`, `mooshroom`, `polar_bear`, `pig`, `sheep`, `creeper`,
`chicken`, `villager`, `witch`, `iron_golem`) give every leg a knee but the creeper's (and the golem's arms an
elbow) and share three generated animators (`quadruped`, `chicken`, `villager`: stand / walk /
jump with a smooth look, made by the lab's `tools/gen_animators.ts`). The golem's (`iron_golem`:
its attack from its timer, turning on its feet), the creeper's (`creeper`: leaning at the waist)
and the cow's (`cow`, extending `quadruped`) are edited by hand.
`DefinedModelsTest` in the lab checks every listed definition builds, covers
what its animator drives, and walks.

### Field names

Packs name Minecraft's classes and fields as 1.12 did, on every version: the names a game version
has are its own, and on Fabric they are renamed outside development, so a pack written against one
version's names would work in one place and not another. Mods' names are their own, and loaders
don't rename them. So:

* **an entity** (`entity`) is named by its registry id (`minecraft:fox`, `mymod:my_mob`), which
  no version or loader changes: the way to name a mob added after 1.12, which has no 1.12 name. Or
  by its class: Minecraft's by its 1.12 name (`net.minecraft.entity.passive.EntityCow`), which
  `VanillaNames` translates, which covers its subclasses as 1.12's did (`EntityZombie` the husk and
  the drowned); another mod's by its full name. Mo' Bends 1.12.2 reads only a single class name.
* **a model** (`model`) is Minecraft's by its 1.12 name (`net.minecraft.client.model.ModelBiped`),
  which `VanillaNames` translates; another mod's by its full name
  (`com.example.mymod.client.MyMobModel`), loaded as is. A `net.minecraft.` name is never loaded as
  is.
* **a bone's part** (`bones[].vanilla`) is, in any model, its `part` path: the names
  `ModelPart.getChild` takes from the model's root, joined by `/` (`body/left_arm`). In a vanilla
  model, a `field` is its 1.12 name, which `VanillaNames` translates to a path (array fields by
  `element`). In a mod's model, a `field` is one of the model's own `ModelPart` fields (or an
  element of a `ModelPart[]`), found by reflection, as 1.12 found every field.
* **an entity's field** (`field`) of one of Minecraft's classes is its 1.12 name, which
  `VanillaNames` translates to today's (or a getter); of a mod's class, its own name, found by
  reflection. A name `VanillaNames` doesn't translate takes the expression's `@fallback`.

Any `EntityModel` can be bent, a mod's too, as long as Mo' Bends finds the root of its part tree:
the one a `HierarchicalModel` keeps, the one a mixin keeps for the vanilla models drawn as a list
of parts (`ModelRootHolder`), or else the tree the model holds parts of in its fields, whatever
they're named, among the trees the game built from layer definitions (`ModelRoots`). A model built
from parts made by hand, not from a layer definition, is drawn as vanilla. A model that draws its
parts its own way (the camel's, the llama's, the rabbit's) is drawn bent in its place: its parts'
draws are skipped. A renderer layer that draws its own copy of such a model (the llama's carpet)
draws it unbent.

Layers that draw their own copy of the model (the sheep's wool, a charged creeper's armour) are
replaced by `mobends:sheep_wool` and `mobends:creeper_charge` (see `layers`), which mutate the
copy by the mob's definition and pose it as the mob is.

# Entity types and selectors

Decided on 2026-09-25 and implemented in `core/types`. Work on selectors, the entity registry,
mutation or the related GUI has to follow this section; change it here first if the design
changes.

## Type files

A *type* says which model and animator an entity gets while a condition holds for it. Types live
in `assets/<namespace>/bends/types/**.json` of any mod or resource pack. Mo' Bends looks for them
in every pack (mods first, then resource packs from the bottom of the list up, then folders on
the classpath no pack covered, which is how a development environment's resources are found).
Within one pack, files are read in path order. A mod or a pack animates a mob with JSON only; no
Java addon is needed unless it brings its own operations or drivers.

```json
{
  "formatVersion": 2,
  "id": "yourpack:notch_zombie_arms",
  "selector": {"and": [{"core:entity_type": ["minecraft:player"]}, {"core:player_name": ["Notch"]}]},
  "model": "mobends:player",
  "animator": "yourpack:bends/animators/zombie_arms.json"
}
```

| field | meaning |
|---|---|
| `formatVersion` | `2` |
| `id` | identifies the type; ranks are stored by it. Two types with the same id: a warning, and the one from the higher-priority pack is used (the server's resource pack, then the enabled resource packs from the top of the list, then mods) |
| `selector` | a condition on the entity, an expression (see *Selectors*); absent means the type applies to every entity |
| `model` | a model's key (`mobends:player`, `mobends:zombie`, see *Model keys*), a model definition (`yourmod:bends/models/beast.json`), or `vanilla` (the entity stays vanilla) |
| `animator` | optional: the animator asset. Absent: the model's own animator |
| `options` | optional: options the user sets in the Mo' Bends menu, which the type's animator reads as `option.x`, besides its model definition's (see *Options*) |
| `@when` | optional: a condition known when the file loads, as a model definition's variants have (see `@variants`): constants and constant operations only, such as `core:minecraft_version`. While it doesn't hold, the type is left out as if its file weren't there, and its model isn't read. For a mob some Minecraft versions don't have |

A type for a mob that only some Minecraft versions have says so with `@when`, so the versions without
it don't try to read a model of an entity class they don't have. The polar bear came in 1.10:

```json
{
  "formatVersion": 2,
  "id": "mobends:polar_bear",
  "@when": {"core:minecraft_version": [">=", "1.10"]},
  "selector": {"core:entity_type": ["minecraft:polar_bear"]},
  "model": "mobends:bends/models/polar_bear.json"
}
```

A type applies to an entity only if its model fits the entity's class (the definition's
`entity`): a type for a class never gives its model to another mob, whatever its selector says. A
`vanilla` type fits any entity. Which entities get a model is the selector's to say: a definition
for `EntityZombie` accepts the husk and the drowned. The `mobends:husk` type names
`"model": "mobends:zombie"` and selects only `{"core:entity_type": ["minecraft:husk"]}`. Another
mod's subclass of a vanilla mob bends only if a type names it. To give a mob another model, a pack
replaces its type (the same id) or adds one that takes precedence.

**Model keys.** A model a type file names by path gets a **key**: the definition's namespace, and
its `key` or else the entity's id (`mobends:player`, `mobends:zombie`, `mobends:cow`; an entity of
another mod than Minecraft keeps its namespace in the path, `mobends:othermod/beast`). Another
type names it by that key, whichever pack's type file named it by path, read before or after its
own: every type file is read, and every model one names by path made, before any key is looked
up. Types using the same model share its model options. Each type's own options, extensions,
rank and switch follow its type id.

## Selectors

A selector is a boolean expression (see *Expressions*), run against the entity before any entity
data exists: it reads no names (no built-ins, no definitions) and only the **selector-safe**
operations, which read the entity alone; anything else in a selector is a load error, and so is
an edge trigger (`decreased`, `rose`, `fell`), which would have nothing to remember. `and`, `or`,
`not` and `if` combine them. The selector-safe operations:

| operation | arguments | holds for |
|---|---|---|
| `core:entity_type` | one or more registry ids; `minecraft:player` stands for players, which have none | an entity of one of these types |
| `core:player_name` | one or more names | a player whose profile name (never the display name) is one of these, ignoring case |
| `core:player_uuid` | one or more UUIDs | a player with one of these UUIDs, which stay the same when it renames |
| `mobends:skin_variant` | `default` or `slim` | a player whose skin has these arms |
| `core:minecraft_version`, `core:mod_loaded`, `core:mod_version` | see *Expressions* | the same for every entity |

```json
"selector": {"and": [{"core:entity_type": ["minecraft:player"]},
                     {"or": [{"core:player_name": ["Notch", "jeb_"]}, {"mobends:skin_variant": ["slim"]}]}]}
```

A mod adds its own (`KumoOperation...selectorSafe(stable)`, see `docs/animation.md`, *Operations
in Java*); they can be used in animators too. An operation says whether its answer can change
during an entity's life: a player's name can't; a skin variant can, as it reads `default` until
the skin downloads. The types whose selector holds are cached per entity (weakly, so unloaded
entities aren't kept alive); types whose selector holds an operation that can change are asked
again every frame, and an entity can change type mid-life. Its data is then made anew by the new
type's factory.

Settings shows one row per loaded type, even if its selector matches several mobs. The menu
uses the first known `core:entity_type` id outside a `not` for the preview, falling back to the
model's first known mob. The preview shows that row's animator even if another type would win.

## Precedence

Disabled types are skipped. When the selectors of several enabled types hold for an entity,
exactly one type applies. If none matches, the entity stays vanilla. Candidates are
sorted by these keys, most significant first (`TypeOrder`):

1. **rank**, higher first. Every type starts at rank 0; only the user sets ranks.
2. **the number of conditions** of the selector, higher first: a broad assumption that more
   conditions make a more specific type, knowingly allowing false positives. Every operation
   other than `and`, `or`, `not` and `if` counts 1, whatever it means; `and` counts the sum of
   its conditions, `or` the fewest of any of its conditions (it only holds as narrowly as its
   broadest branch), `not` 1, and `if` its condition plus the fewer of its two branches'. A
   constant counts 0, and so does a type without a selector.
3. **id**, plain lexical order, earlier first; the final tie breaker, so the result never depends
   on load order.

Types are not deduplicated: two types with different ids are two entries, even if they do the
same thing.

## Servers: what resource packs may do

Types, extensions, animators and clips can come from anyone's resource pack, and a model drawn far
from its hitbox, or given invisible or giant geometry, is an advantage on a server. So a server
decides what resource packs may do, and sends it to every client with Mo' Bends when they join
(the `Server` category of the server's `config/mobends.cfg`):

| setting | default | meaning |
|---|---|---|
| `resourcePackAnimation` | `LIMITED` | `ALLOW`, `LIMITED` or `DENY` (below) |
| `maxPartOffset` | 4 | `LIMITED`: how far resource packs' animation may move one part from where the trusted animation puts it, in model units (1/16 block) |
| `maxBodyOffset` | 16 | `LIMITED`: the same for the positions of `root` and `center` |
| `maxPartScale` | 1.5 | `LIMITED`: by what factor, at most, resource packs' animation may scale one part, up or down, from the scale the trusted animation gives it (1: not at all) |

* **Trusted** content is what comes from Mo' Bends, another mod, vanilla, or the server's own
  resource pack. **Untrusted** is what a resource pack the player enabled supplies, including a
  resource pack's version of a trusted file (an animator, a clip or a model definition it
  replaces). `PackTrust` decides.
* **`ALLOW`**: no limits. Singleplayer always behaves like this, whatever its config says.
* **`LIMITED`**:
  * Every layer from an untrusted source is limited. A layer is untrusted when the file declaring
    it is (an animator's own layers; a parent's through `extends` are judged by the parent's
    file), or when any clip its nodes play is.
  * After the trusted layers, the pose is noted; after the untrusted ones, every part's offset and
    the whole model's offsets are brought back within `maxPartOffset` / `maxBodyOffset` of what
    the trusted layers gave them this frame (rest where they didn't write them). So an extension
    moves a swimming player's arm a little, not the swim; an untrusted animator on its own is held
    near the rest position.
  * An offset axis that isn't a finite number goes back to the trusted one (and a rotation that
    isn't goes to rest, as everywhere), so no part can be made to vanish.
  * Every part's scale, on each axis, is brought back within a factor of `maxPartScale` (up or
    down) of what the trusted layers gave it this frame (one where they didn't), keeping the trusted
    scale's sign: a part can't be scaled to nothing, turned inside out or blown up to cover the
    screen. A scale that isn't a number goes back to the trusted one. (A part carries its children,
    so a child scaled along with its parent can reach the product of their factors.)
  * Rotations are otherwise free.
  * Model definitions (geometry) come only from trusted sources: an untrusted type that names one
    is ignored as a whole (so it can't replace a trusted type with the same id, and its animator
    never runs on a model it wasn't made for), and a resource pack's version of a trusted
    definition is skipped for the trusted one.
* **`DENY`**: untrusted types and extensions are ignored, and for every animator, clip and model
  definition the trusted version is loaded (if there's none, it fails to load, with a warning).
* Changing server, or the server's answer arriving, reloads the types, extensions, animators and
  model definitions when the policy or the limits differ. A server without Mo' Bends never
  answers: its players get the defaults (`LIMITED`, 4, 16).

## User control

* **Ranks.** Settings shows an *Order* button next to every entity with more than one type. It
  lists the types in precedence order, and the user moves them up and down like resource packs.
  Each move ranks the whole list (top = highest) and stores the ranks in the client config
  (`TypeRanks`, by type id); *Reset* puts them back to 0.
* **Extension ranks.** Settings shows an *Extensions* button next to every entity whose types
  have more than one extension. It lists them in order (top = on top); moving one ranks the
  whole list and stores the ranks in the client config (`ExtensionRanks`, by extension id);
  *Reset* puts them back to 0.
* **Options.** Settings shows an *Options* button next to every entity whose model definition,
  types or extensions declare options. It lists them with where they come from and their
  default; a change applies at once and is stored in the client config (`Options`); *Reset* puts
  every one back to its default.
* **On/off.** The existing per-bender switch (`Animated`) decides whether the chosen type animates
  at all. When the winning type's bender is off, the entity is rendered vanilla.

## Extensions

An extension adds layers on top of the animator of one type, instead of replacing it: a pack can
change part of how an entity moves (the arms while it stands still, a tail) and combine with its
own animation and with other packs' extensions. Extension files are found like type files, in
`assets/<namespace>/bends/extensions/**.json` of any mod or resource pack:

```json
{
  "formatVersion": 2,
  "id": "mobends_wave:wave",
  "type": "mobends:player",
  "animator": "mobends_wave:bends/animators/wave.json"
}
```

| field | meaning |
|---|---|
| `formatVersion` | `2` |
| `id` | identifies the extension (ranks are stored by it); two with one id: the one from the higher-priority pack wins, with a warning (as for types) |
| `type` | the exact `id` of the type it extends. To extend both `mobends:zombie` and `mobends:husk`, give each its own extension file with a distinct extension id. Both can use the same animator |
| `animator` | an animator whose layers go on top of the type's animator (or, for a type without one, its model's) |
| `options` | optional: options the user sets in the Mo' Bends menu, which only the extension's animator reads as `option.x` (see *Options*) |
| `@when` | optional: a condition known when the file loads, as a type file's: while it doesn't hold, the extension is left out as if its file weren't there |

* The extension's layers come after every layer of the animator it extends (including that
  animator's parents), so they pose over it; their `core:fallthrough` nodes let it show through.
* Extensions of one type are ordered like types (`TypeOrder`): by rank, higher first, then by
  id; the first one goes on top, so its layers are added last. Every extension starts at rank 0;
  only the user sets ranks (see *User control*).
* An extension's animator is an animator of its own: it can `extends` another, and it has its own
  `animator.` scope, not that of the animator it extends, so extensions never see or pollute each
  other's names or the extended animator's. What it follows of the mob is what the entity gives
  every animator: the built-ins, and the `entity.` names its model definition declares, a
  contract between a mob's files and the extensions written for it.
* An extension that fails to load (it reads an `entity.` name the model doesn't declare, or its
  file is broken) is left out, with an error shown once: the type's animator and the other
  extensions still animate. A name has no fallback; an extension is written for a mob's files.
* An extension targets a type, not an entity: it applies wherever that type is chosen, and not
  when another type wins (see *Precedence*). A type with another model or animator needs its own
  extensions.
* An extension of a model that has no animator asset (an addon's own Java animation) is ignored,
  with a warning.

The example pack `misc/examples/wave-extension` makes players wave while they stand still;
`misc/examples/dance-extension` makes cows and chickens dance to a beat, with one animator shared
by two extensions, and moves the whole body (`root`), which the mobs' own
animators leave alone, so it returns them to rest itself instead of falling through.

## Rendering: swap per render

Renderers are shared: every player is drawn by one of two `RenderPlayer`s, and every entity of a
kind by one renderer. So a renderer is never mutated for good:

* `RendererState` captures a renderer's vanilla state (the model's part fields, the elements of
  its part arrays and lists, the layers) before its first mutation, and each bender's mutated
  state right after mutating;
* `RenderLivingEvent.Pre` (lowest priority, after anything that could cancel the render) puts the
  chosen bender's state in place, or vanilla; `Post` always puts vanilla back;
* the first-person hand puts the local player's mutation in place for the hand, and the next
  render of that renderer sets its own state.

Mutators only build (`mutate`). Nothing demutates them; refreshing drops the mutators and
restores vanilla. Rebuilding parts per render is not an option: players of different types share
a renderer in the same frame.
