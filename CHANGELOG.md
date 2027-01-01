# Changelog

2.0.0-alpha.2 and older are in [`main`'s changelog](https://github.com/mobends/MoBends/blob/main/CHANGELOG.md).

## 2.0.0-alpha.5

Built on the same engine as 2.0.0-alpha.5 for the modern versions (`mobends-core` 2.0.0-alpha.5).
There was no alpha.4 for Minecraft 1.12.2.

### Added

- Wither skeletons are animated, as skeletons are, with a switch of their own.
- Strays are animated like skeletons, clothes included.
- Each type (`bends/types/`) has its own row in the Settings window, with a preview, a switch, options
  and extensions, so husks, cave spiders and strays can be switched off apart from zombies, spiders
  and skeletons. A type that's off is left out, and the next one that applies to the mob takes over.
  Switches set before still apply. The new ones start on.
- Type and extension files can have an `@when`, and are left out where it doesn't hold. For example,
  `{"core:minecraft_version": [">=", "1.10"]}` limits a file to some Minecraft versions.
- Axes have a combo of three moves, for players and skeletons (by [Sxilverr]). Mining with an axe
  swings it as a tool.
- Players row boats, with their hands on the oars (by [Sxilverr]).
- Mobs sit when riding a mob, a boat or a minecart: zombies, husks, zombie villagers, zombie pigmen,
  skeletons, wither skeletons, strays, villagers and witches (by [Sxilverr]).
- `mobends:attack_action` knows `axe` and `stab` (by [Sxilverr]). `["tool"]` still holds for axes, so
  existing packs keep swinging them. If your pack has moves for `axe`, check for it before `tool`.
- `entityRidingHeight`: how high the entity sits on what it rides.
- What animators for later versions name is known here, so one pack can be for every version:
  `trident`, `spyglass`, `horn`, `brush`, `crossbow` and `spear` in `mobends:use_action`,
  `core:charged_crossbow_side`, `core:crossbow_charge_time` and `entityIsCrawling`. Nothing here is
  used or moves so.
- For animating rowing: `mobends:rowing` tells whether the entity steers a boat, `mobends:oar_reach`
  how far forward the oar handles are, and `mobends:oar_grip` where a handle is in the world (by
  [Sxilverr]). There are no rafts here, so `{"mobends:rowing": ["raft"]}` never holds.
- `core:vanilla_pose`, a node that starts from the pose the entity's vanilla model has this frame,
  including what other mods add to it. The entity is still drawn bent, so the node's own items and the
  layers above can bend the pose further, and it fades in and out like any other.
- `core:mod_loaded` and `core:mod_version` tell which mods are installed, e.g.
  `{"core:mod_loaded": ["bettercombat"]}`.
- `mobends:compat_pal_animation_playing` and `mobends:compat_pal_bone_active` are known, so a pack for
  every version can ask about Player Animation Library. They never hold here.
- Addon API: `INodeState.resetClock`, called before a node's scope is made, and
  `PoseWriter.scaleSoFar`, a bone's scale as the items before have left it.

### Changed

- Weapons stay held out while sprint-jumping, though not into water or an elytra flight (by [Sxilverr]).
- Every sword swing now starts the combo's next hit. Before, a swing within 6 ticks of the last
  one continued the current hit. Model definitions no longer take `attackComboTicks`, and a
  definition that still sets it loads with the key ignored.
- Every mob Mo' Bends animates, the player included, is a type file now (`bends/types/`), not
  registered in code. Their ids are the same, so ranks, switches and options set before still apply.
- Unknown keys in type files, extension files, model definitions and clips are named in the log, so a
  misspelt one is easy to find. They're still ignored, and the file still loads.
- A type file can name a model by key whatever order the packs were read in.
- A type file needs a `model` (a bender key, a model definition or `vanilla`): there are no
  default models anymore, which a type without one used to get.
- Another mod's mob that is a subclass of a mob Mo' Bends animates (a mod's zombie) no longer
  bends with that mob's model unless a type names it.
- A type file's `selector` is now all that says which mobs get a model. Model definitions no longer
  take `entity`, and one that still sets it loads with the key ignored. A type with no selector, or a
  wider one than its model is for, now applies to every mob the selector holds for, so give it a
  `core:entity_type`.
- A model's key comes from the path of its file unless the definition sets a `key`:
  `yourmod:bends/models/crab.json` is `yourmod:crab`. The iron golem's is now `mobends:iron_golem`
  (was `mobends:villager_golem`) and the zombie pigman's `mobends:pig_zombie` (was
  `mobends:zombie_pigman`). The ids of their types stay, so settings and extensions keep working.
- Husks and cave spiders are types of their own, `mobends:husk` and `mobends:cave_spider`, on the
  zombie's and the spider's models. An extension for `mobends:zombie` or `mobends:spider` no longer
  reaches them, so add another one for the variant if it should.
- An expression in a node's or layer's `smoothing` is a load error. It used to be read and then
  ignored: only an item's `@smoothing` takes expressions.
- The player's and the skeleton's animators now declare `attacked`, `mining`, `swingEnded` and
  `sneakBent`, so an animator that extends one of them can't declare those names itself.
- A layer's smoothing stays in that layer. A bone a layer writes outright gets the smoothing that
  layer gives it, or its base smoothing, and no longer what a layer below smoothed it by. If your
  layer relied on the layers below to ease its bones, give it a `smoothing` of its own. Relative
  writes, the axes an `override` leaves out and a layer fading out still smooth as the layers below do.
- A node's or layer's `smoothing` only reaches the channels it writes (a bone's rotation or its
  position), even when it's a number or `@default`.
- An item's `@smoothing` and `@vectorModes` can only name what the item writes. Anything else is a
  load error, where it used to smooth what other items wrote: a bone the item doesn't write (one its
  clip has no keyframes for), or a channel it doesn't, e.g. `{"head": {"position": 3}}` on a
  `core:rotate` of the head. An addon's driver that doesn't say what it writes works as before.

### Fixed

- A model definition's `field` reads vanilla's boolean fields and goes through its object fields
  (`{"field": ["ridingEntity", "onGround"]}`) in the game too, instead of only in development.
- Switching a mob's animations on while it's drawn in some pose (a sneaking player) no longer leaves its
  parts where that pose had them.
- Drinking a potion with a shield in the other hand no longer raises the arm as the shield does.
- An item used in a way Mo' Bends has no pose for (a mod's wand) is no longer raised to the mouth as
  food is. `itemUseClassifications` in the config can still say it is.
- A shield in the off hand stays upright while drawing a bow, instead of cutting through the head.
- The iron golem no longer snaps upright when it stops climbing (by [Sxilverr]).
- One attack no longer plays more than once when the swing lasts longer, as with Mining Fatigue.
- `core:active_hand_side` only holds while an item is in use. It kept holding for the side of the hand
  last used, so a pack's pose for it stayed on.
- Node and layer `smoothing` (and `@default`) smooths a part's offset (`core:translate`) too, and
  smooths a bone's rotation and position each on its own: an item smoothing one of them no longer
  leaves the other unsmoothed.
- A bone's own smoothing wins over `@default`, in a node's or layer's `smoothing` and in an item's
  `@smoothing`. An expression in an item's `@default` smooths every bone the item writes.
- `enterPose` moves parts (`core:translate`) and scales them (`core:scale`), and a relative one
  builds on the layers below. Axes an `override` translate or scale leaves out start from the
  layers below, instead of NaN.
- An item with `@mirror` reads the layers below mirrored, so a weighted clip no longer blends from
  rest.
- A function's `string` and `choice` arguments are checked where it's called, so a function that
  passes its argument on to another loads, and a bad string is caught.
- A node entered again keeps nothing from its last time, and its constants and `enter` list read
  `nodeTicksElapsed` as 0.
- A state machine keeps running its `update` list while one of its nodes fades out. A transition
  into a machine that's running leaves it and enters it again, and exits run innermost first,
  then the transition's `do`, as the format says.
- Leg IK puts an angled leg's foot in the right place when the leg points straight away from its
  target.
- `core:three_bone_ik` reaches targets near its root, and turns the chain when its end points
  straight away from the target. `core:two_bone_ik` and `core:three_bone_ik` follow the scale of
  the bones in `parents`, and their `stretch` is how far the end really is from the target, in
  blocks.
- A bone in a model definition can hang from a segment of a split bone, e.g. a wrist with
  `"parent": "rightForeArm"`. The model couldn't be built before.
- `entityIsDrawingBow` no longer holds while another item is used with a bow in the other hand.
- A rotation a layer writes outright eases in even where a layer below snaps the bone (by
  [Sxilverr]).
- A position a layer smooths glides to where it's going over a layer below that writes it without
  smoothing. It jumped straight there every frame.
- A `root` or `center` position that nothing smooths gets the model definition's base smoothing, and
  a `retarget` in an item's `@vectorModes` stays one. Both used to be applied as is.
- A clip's `@smoothing`, `@snap` and `@vectorModes` work on a part's position, and leave alone what
  the clip doesn't write.
- A clip can list a bone without giving it keyframes, which failed to load. Such a bone, or one with
  an empty list, doesn't count as written.
- What a node's `enterPose` writes to its drivers is read by the node's `update` list and `pose` on
  the frame the node is entered, not a frame late.
- A left-handed player spins the right way in the sword combo's last hit. It spun the way a
  right-handed one does, with its head and sword turned against the spin.

### Removed

- `AddonAnimationRegistry.registerDefinedEntity`, `registerNewEntity` and `registerEntity`: an addon's
  mobs are type files and model definitions in its resources, as on the modern versions. Mobs
  animated by Java benders (1.X's way) and their built-in types are gone.

[Sxilverr]: https://github.com/Sxilverrr

## 2.0.0-alpha.3

Built on the same engine as 2.0.0-alpha.3 for Minecraft 1.21.1 (`mobends-core` 2.0.0-alpha.3).

### Added

- Animators and model definitions can tell the Minecraft versions apart with
  `core:minecraft_version` (`{"core:minecraft_version": [">", "1.12.2"]}`), and model definitions
  can change with them through `@variants`: a list of an `@when` and the fields it merges into the
  definition when that holds. One pack can then fit 1.12.2 and the later versions alike.
- A box's face in a model definition can be mirrored with `"flip": true`.

### Changed

- The wolf matches vanilla: its head, legs and tail sit and turn where vanilla's do, a pup's head
  is where vanilla puts it, and its mouth follows the head.
- The first-person hand is always vanilla's arm and sleeve, posed as vanilla poses them, never
  bent.
- Breaking: the `renderer.firstPersonRest` key of model definitions is gone, with the bent
  first-person hand it posed.
