# Animation System (KUMO)

Every animated entity is driven by an **animator asset**
(`assets/<namespace>/bends/animators/*.json`) running on the KUMO engine in the `core/` module.
There is no hand-written per-entity animation code any more: what used to be controllers and
animation bits is data, and the few things that must stay code (the spider's leg IK, turning and walking on planted feet, reaching
for a point in the world, casting rays through the blocks, the sword trail, the cape) are *drivers* an animator places like any other item. The asset format is
documented in [guide/kumo/reference](guide/kumo/reference/); this page is about how the
runtime is put together.

## Pieces

| Piece | Where | Role |
|-------|-------|------|
| `IKumoSubject` | `core/kumo` | All KUMO knows about an entity: bones resolved by name into rotation/vector sinks, plus named numeric variables and boolean states, and the entity itself, which operations and `field` read (`field` through `EntityFields`, which the mod backs with its generated accessors). `EntityData` implements it; data classes register what they expose (`entityLimbSwing`, `entityHeadYaw`, `entityTicksAfterTouchdown`, ...). |
| `KumoAnimatorState` | `core/kumo/state` | One running animator: its layers, their trust, the resource-pack limits. |
| `LayerState` | `core/kumo/state` | A layer: decides its node each frame, cross-fades between nodes, and composites onto the animator's pose, each bone as its items' `@space` says. |
| `MachineState` | `core/kumo/state` | A machine (the layer's own, and any nested one): its members, its selector (`Selector`) and its connections. |
| `PoseNode` | `core/kumo/state/node` | A node: an ordered *pose stack* of items (clips, drivers), each with an optional `when`, a composition space and smoothing. |
| `Pose` | `core/kumo/pose` | Per-bone rotation / offset / vector targets for one frame, bound to the subject's sinks by index. |
| `Expression`, `ExpressionOperations` | `core/kumo/expr` | The expression language: every value and condition an animator computes, typed (number, double or boolean) and checked when the animator loads. |
| `ExpressionScope` | `core/kumo/expr` | What a place in an animator sees: the scopes around it, whose definitions it reads by scoped name (`layer.combo`), and the built-ins. |
| `DefinitionScope`, `ScopeLists` | `core/kumo/state` | A scope's definitions (constant, state, live) and their values for the entity, and its `enter` / `update` / `exit` statement lists. |
| `VariableTable` | `core/kumo/state` | The names an animator reads and writes, numbered when it is instanced and resolved against the entity on its first frame. |
| `KumoAnimatorController` | `core/kumo` (mod) | Animates one entity data: loads the animator (and its extensions) through `AnimatorResources` and updates it each frame. A broken asset, or one that fails while animating, is logged and said in chat once (`ErrorReporter`) and the entity simply doesn't animate. |

## Per-frame Pipeline

1. `DataUpdateHandler.updateAnimations` fires each render tick; `EntityDatabase` updates every
   tracked entity's data.
2. The data's controller (`KumoAnimatorController`) updates the animator state:
   * each layer first decides its transitions (its selectors from the layer inwards, then the
     connections from the node outwards; see below), so a node entered this frame also poses
     this frame; on the first frame, entering the layer takes the place of that decision;
   * the current node (and, mid-transition, every node still fading out, a chain of up to three)
     evaluates its pose stack into a `Pose`, and the chain is crossfaded, oldest first;
   * layers composite in order onto the animator's pose; extensions' layers come last;
   * with an untrusted layer present, the result is clamped around the trusted pose
     (`AnimationLimits`, see [content.md](content.md));
   * the final pose is written once into the subject's sinks: every bone, and what no layer wrote
     this frame at rest. Poses are declarative: nothing an earlier frame wrote carries over, and
     beneath the first layer is the rest pose.
3. The sinks are the bones' `SmoothOrientation` / `SmoothVector3f`: the animator only sets
   *targets*, and the bones smooth towards them over their smoothing (in ticks). Smoothing is
   therefore a property of the animator (per node and per item) rather than of any code.
4. `EntityRenderHandler` puts the entity's mutated model in place before Minecraft renders it
   (see [rendering.md](rendering.md)).

## Choosing the Node

A layer chooses its node with a **selector** (a decision tree: first match wins, a taken branch
decides inside it), and uses **connections** for what depends on the node it is in. Nodes that
form a sequence are grouped in a **machine**, with its own selector and connections; the layer
itself is the outermost machine. Each has its runtime counterpart (`MachineState`, `Selector`,
`ConnectionState`):

1. Entering a machine (`LayerState.enter`) starts the conditions of its selector and connections
   over, then follows its selector, or its `defaultOnEntry` where the selector chooses nothing,
   down through the machines it leads into to a node, which it starts. A layer enters its own
   machine when it starts (`LayerState.start`), on its first frame and with nothing to crossfade
   from; a transition into a machine enters it the same way.
2. `LayerState` keeps the path from its machine down to the current node. Every later frame it
   evaluates the selector of every machine on the path, outermost first; the first that leads to a
   member off the path is taken.
3. Otherwise it evaluates the connections of the node, then of each machine on the path, innermost
   first; the first met fires.

Every condition on the path is evaluated each frame, and nothing short-circuits, so edge
triggers (`decreased`, `rose`, `fell`) never miss a frame. A live definition is computed once a
frame (one that remembers something, every frame its scope exists), so its memory is one,
however many places read it.

## Where an Entity's Animator Comes From

An entity's *type* decides its model and animator (see [content.md](content.md)); the type's data
factory creates the entity data and gives it the animator, with the extensions for that type
stacked on top (`EntityData.setAnimator(animator, extensions)`). Animators can `extends` a parent
(the zombie, skeleton, pig zombie and player all extend `biped.json`), and every cache involved
is cleared by `CoreClient.reloadAnimation()` after a resource reload.

## Clips

Keyframe clips (`assets/<namespace>/bends/animations/**.json`) are loaded by `AnimatorResources`
into `KeyframeAnimation`s and sampled by `ClipSampler` (hemisphere-corrected, so a track crossing
±180° takes the short way). A clip item's `frame` is an expression in clip units, so a clip can
run on a node's clock (`nodeTicksElapsed`), on any variable (`entityLimbSwing`, `entityTicksInAir`, ...) or loop with `mod`. JSON is
the only clip format.

## Program and Per-entity State

An animator is compiled once into a `KumoProgram`: its layers, machines, nodes and items, its
expressions with their names resolved and operations bound, its bones as indices. Every entity it
animates shares it; each has a `KumoAnimatorState`, which holds only that entity's
`EntityState`: a flat `float[]`, `double[]` and `int[]` of slots and its pose buffers.

* While compiling, every stateful element takes its slots in the program's `StateLayout`: a
  node's clock and pending snaps, a layer's current node (an index), the chain of nodes fading out
  and its six pose buffers, an edge trigger's memory, a definition's value, an operation's or a driver's
  declared state (`core:step_turn` keeps its world positions in doubles). A definition's value is
  a double whatever its type, which holds a number or a boolean exactly. Evaluation reads and
  writes them through the context (`context.getState()`).
* What reads nothing per entity is computed once, when the program compiles: a language operation
  of constant arguments (`{"mul": [{"add": [1, 2]}, 4]}`), a registered pure one, and a `constant`
  definition of them, which then takes no slot.
* An entity's state also holds what binds it to its subject on the first frame: its bones' sinks
  and the indices of the values the animator reads.
* `KumoAnimatorController` caches programs by animator, extensions and entity (class and entity
  scope), and the reason one failed, so a broken animator is compiled and reported once; the
  cache is cleared with every reload (`CoreClient.reloadAnimation`, which a change of the
  server's policy also runs).

Measured on a synthetic animator shaped like `player.json`, before the split: instancing 100
entities took 27 times as long as with a shared program (1,000: 48 times), a compile hitch of
~2.7 ms in a 16.7 ms frame when 100 players appear at once, and the per-entity trees took about five
times the memory (63 KB per entity, against 13.8 KB); frames ran at the same speed up to about a
thousand entities, and 9–21 % faster beyond.

## What the Host Tells the Engine

`core` can't know which game it runs in, so the host says so at start-up (`MoBends` in the mod,
`LabBootstrap` in the lab): the Minecraft version (`MinecraftVersion.set`, for
`core:minecraft_version`) and the installed mods (`InstalledMods.set`, for `core:mod_loaded` and
`core:mod_version`). In a host that doesn't, every use of those operations is a load error.

## Operations in Java

A mod (or Mo' Bends itself) brings logic to animators as **registered operations**, named
`namespace:id` (an addon's `AddonAnimationRegistry` adds its mod id; bare names are the language's
and can't be registered). The API lives in `core/kumo/api`, so it names no Minecraft type: the
entity is an opaque `Object` and its `Class<?>`, and the mod layer's helpers add the typed casts.
There are three levels:

```java
// A pure function of numbers: with its argument written out, computed once, when the animator loads.
registry.registerFunction("smoothstep", t -> t * t * (3 - 2 * t));

// Reads the entity. The class is where it applies: an entity of another class takes the
// operation's @fallback, or the animator fails to load. The reader never casts.
registry.registerEntityBooleanReader("is_wet", Entity.class, entity -> entity.isWet());
registry.registerEntityFloatReader("air", EntityLivingBase.class, entity -> entity.getAir());

// Everything else: the full signature, bind and evaluate, and declared state.
registry.registerOperation(KumoOperation.named("distance_to_nearest")
        .param("entityType", Kind.STRING)
        .returns(Expression.Type.NUMBER)
        .withFallback()
        .bind(args -> {
            Class<? extends Entity> target = EntityList.getClass(new ResourceLocation(args.string(0)));
            if (target == null) throw args.error(0, "is no entity type");
            return (NumberEvaluator) (context, values) -> nearestDistance((Entity) context.entity(), target);
        }));
```

* **The signature** (`KumoOperation`) declares the parameters (`NUMBER`, `DOUBLE` and `BOOLEAN`
  take any expression of that type, a constant where a double goes taking it as one, `CONSTANT` a number written out, `STRING` a string written out, and
  `choice(...)` one of a set; the last may repeat), the result type, whether it takes a
  `@fallback`, whether it is **pure** (same arguments, same result: with constant arguments it is
  computed once, at load) and whether a type file's selector may use it (**selector-safe**:
  `selectorSafe(stable)`, for an operation that reads the entity alone, and says whether its
  answer for one entity can change during the entity's life).
  Arguments are checked when the animator loads, and mistakes are reported in the operation's own
  words (`args.error(i, ...)`). An operation takes a few arguments, about three at most: anything
  with more configuration is a driver, with named fields. The entity readers are three methods
  (`registerEntityFloatReader`, `registerEntityDoubleReader`, `registerEntityBooleanReader`)
  because lambdas returning a number and a boolean can't overload one name in Java, and a float
  and a double reader take the same lambda.
* **Bind** runs once per use, when the animator is loaded for an entity class (`args.entityClass()`):
  it reads the written-out arguments (`string(i)`, `constant(i)`), does its one-time work (an item
  looked up, a pattern compiled) and returns a `NumberEvaluator`, a `DoubleEvaluator` or a
  `BooleanEvaluator` (the one its result type says), or null
  where the operation doesn't apply to the class (its `@fallback` is used, or the load fails).
* **Evaluate** runs every frame with the entity (`context.entity()`, an instance of the bound
  class), the frame's length (`context.deltaTime()`) and the arguments, already evaluated
  (`values.number(i)`, `values.doubleNumber(i)`, `values.bool(i)`: nothing short-circuits). Both views are reused from frame
  to frame, so evaluating allocates nothing.
* **State** is declared at bind, floats (a boolean is 0 or 1): `args.slot(name, initial)` or,
  sized by what bind saw, `args.slots(name, size, initial)`; and doubles, for positions in the
  world: `args.doubleSlot(name, initial)`, `args.doubleSlots(name, size, initial)`. Every place the operation is written
  keeps its own, back to its initial values whenever the scope holding that place starts (a node,
  when it is entered).

**Drivers** are registered the same way, with named fields instead of positional arguments: a
Gson template class (extending `DriverItemTemplate`) holds the fields as written, and the binder
turns them into what it evaluates with, each named by its field for the errors:

```java
public class WagTemplate extends DriverItemTemplate
{
    public String bone;
    public ExpressionTemplate speed;
    public Map<String, String> out;
}

registry.registerDriver(KumoDriver.of("wag", WagTemplate.class, (template, args) -> {
    int bone = args.bone("bone", template.bone);                        // a bone, by index
    NumberInput speed = args.number("speed", template.speed, 1);        // an expression, or 1
    StateHandle phase = args.outputs(template.out, "phase").get("phase"); // an output, if mapped
    FloatSlot t = args.slot("t", 0);                                    // declared state
    Quaternion rotation = new Quaternion();
    return (context, pose) -> {
        t.set(context, t.get(context) + speed.get(context) * context.deltaTime());
        if (phase != null) phase.set(context, t.get(context));
        PoseMath.axisAngleDegrees(0, 1, 0, 30 * MathHelper.sin(t.get(context)), rotation);
        pose.rotate(bone, rotation, Pose.Space.PRE);
    };
}));
```

* Inputs (`number`, `doubleNumber`, `bool`) are expressions, evaluated for the frame before the
  driver runs, every one of them. A position in the world is a `doubleNumber` (`DoubleInput`),
  `entityWorldX` by default, which a file can replace with any double expression.
* A driver writes states two ways: the state it steps, named by `inout` (`args.inout`, or
  `args.doubleInout` for a double), and its **outputs**, which a file maps to states in `out`
  (`args.outputs`, which refuses an output the driver doesn't have; then `get` for a number,
  `getDouble` for a double). A state of another type than the driver asks for is a load error.
  Either way, a file from a resource pack can't name a trusted file's state.
* It poses through a `PoseWriter`: the bones by index, what the items before it made of them
  (`rotationSoFar`, `vectorSoFar`, ...), how a bone is drawn (`rotationDrawn`: smoothed, as of the
  last frame), writes composed in a space, and `snapRotation` /
  `snapVector` to jump a bone past its smoothing this frame. A narrow view, so the pose buffers can
  change without breaking drivers.
* Its declared state starts over when its node is entered. `DriverEvaluator.restart` runs then
  too, for what isn't declared state yet (`core:step_turn` publishes its outputs at rest).

`core:spring`, `core:step_turn`, `core:anchor` and the IK (`core:two_bone_ik`, `core:three_bone_ik`, solved by `ChainIk`) are written this way (`SpringDriver`, `StepTurnDriver`, `AnchorDriver`, `ChainIkDriver`), and so are `core:raycast` and `core:raycast_array` (`RaycastDriver`, `RaycastArrayDriver`), which the mod registers with its other `core:` operations because it reads the world.
A template's fields stay as written (`ExpressionTemplate`, bone and state names as strings) and
the binder (`DriverBindArgs`) gives each its kind, so generating a driver's documentation from
its template class would need the binder's knowledge. The other drivers stay `IPoseItem`s: the
core pose writers (`core:rotate`, `core:translate`, `core:scale`, `core:accumulate`) use the
pose's internals (which bones an item wrote, for mirroring and the item modifiers), and Mo'
Bends' own (the cape, the sword trail, the spider's legs) read the entity's components, which
the API's `EvalContext` doesn't give. No driver keeps per-entity state in Java fields, so every
program is shared; what several drivers share per entity is a component (the spider's feet,
`mobends:spider_legs`).

## Components and Layers for Model Definitions

What a model definition can switch on besides bones is registered the same way:

* **Components** (`registerComponent`) are what an entity's data carries besides its bones: the
  sword trail (`mobends:sword_trail`), how a held item turns in the hand (`core:orientation`),
  the cape's ripple (`mobends:cape_wave`). A definition names them (`"components":
  {"swordTrail": "mobends:sword_trail"}`); the layers and drivers that use one look it up by that
  name (`EntityData.getComponent`), whatever class the data is. A component is updated with the
  parts, may draw in the entity's frame (`renderLocal`, the sword trail), and an
  `OrientationComponent` is a bone animators pose.
* **Layers** (`registerLayer`) replace a vanilla layer class on the renderer (vanilla's armour,
  held-item and head layers draw their own unanimated copy of the model) or are added after the
  renderer's own (the supporter accessories). The factory gets the definition's options for the
  layer and finds bones by name. Mo' Bends' layers read bones by name too: armour follows
  `body`, `head`, the arms and legs and their fore segments; the held item `rightHeldItem` /
  `leftHeldItem`; the cape `body` and `cape`; the elytra `body`.

Registration closes when the first animator loads (`KumoRegistry.close()`): what an animator was
compiled against can't change under it. An addon registered before the client core exists has its
content registered as soon as it does.
