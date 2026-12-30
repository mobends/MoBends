# TODO

## Web animation editor

The *Customize* entry of the Mo' Bends menu (`GuiBendsMenu`) is meant to open the web animation
editor, which is in the works. It opens the `officialAnimationEditorUrl` of
[static-api.json](https://github.com/mobends/mobends-resources/blob/master/static-api.json)
(`WebLink.EDITOR`), currently `https://mobends.com/roadmap`, which is also the fallback.

- [ ] Point `officialAnimationEditorUrl` at the web editor once it is live (no release needed).
- [ ] Decide how animations made in the editor get into the game (a resource pack to download, or
      something the mod fetches).

## Supporters

The *Supporters* entry of the Mo' Bends menu (`GuiSupportersWindow`) shows every supporter
accessory on the player. Its *Support Mo' Bends* button opens the `supportUrl` of
[static-api.json](https://github.com/mobends/mobends-resources/blob/master/static-api.json)
(`WebLink.SUPPORT`). The `accountUrl` (`WebLink.ACCOUNT`) is opened by the linked account's name
on the Mo' Bends menu (`GuiBendsMenu`) and by *Open Dashboard* on the linking screen
(`GuiLinkAccount`). Both fall back to `https://mobends.com`.

- [ ] Show the tiers (one-time collection, subscription, editor tier) once they exist.

## Animations

- [ ] IK for cows and sheep (feet planted on the ground), switched off while they run.

## Multiple Minecraft versions and loaders

The modern Minecraft versions and loaders are built on `main`, and its TODO.md tracks that plan.
This branch shares only the engine with them: `mobends-core`, released from `core/` on `main` and
used here at `core_version` (gradle.properties).

## Keeping up with `main`

This branch doesn't merge from `main`, so whatever `main` changes that this branch has to follow
comes here as steps: a release of `core` to build with, a change to the shared asset format, assets
changed on `main` (copied with `misc/shared-assets.sh`, never edited here: see CONTRIBUTING.md,
*Shared assets*), a new definition or animator key, goldens the lab has to re-record. Every pull
request on `main` that makes such a change comes with a pull request here that adds its steps below,
under the `main` PR's number (see CONTRIBUTING.md, *Branches*). Steps that need a new `core` wait for
its release; the others can be done right away. Once a group is done and merged here, delete it.

### [#457]: A clip's bone with no keyframes doesn't count as written

A snapping clip that listed `head` with no keyframes snapped the head's rotation from the items before
it. Since [#457] such a bone (an empty list, or none given: `{"head": {}}`, which failed to load) doesn't
count as written by the clip item, so its `@snap` and `@smoothing` leave it alone. All of it is in
`core`; no asset changes. [#473] builds on it: naming such a bone in the item's `@smoothing` is a load
error.

Needs the first `core` release after 2.0.0-alpha.4.

- [ ] Bump `core_version` (gradle.properties) to that release.
- [ ] Copy the sentence `misc/kumo-format.md` adds on `main` after "Keyframes straddling the ±180°
      wrap interpolate the short way.", and mention the fix in CHANGELOG.md.
- [ ] Run the animation lab. Its goldens shouldn't change for this one (`main`'s didn't).

[#457]: https://github.com/mobends/MoBends/pull/457
[#473]: https://github.com/mobends/MoBends/pull/473

### [#488], [#499], [#500], [#501]: `core:vanilla_pose`, a node that starts from the vanilla model's pose

Better Combat and emote mods pose the vanilla model, so their animations were lost on the bent
player. The node starts from that pose and lets the layers bend it further. Where each part comes from:

- **[#488]**: the node, and `IKumoSubject.getVanillaPose()`, through which `core` asks for the
  pose. It returns null by default, so until this branch gives one the node poses nothing and the
  layers below show through. `IKumoSubject.setEntityFrameVanilla` says how much the entity's frame is
  vanilla's (0..1); by default it does nothing.
- **[#499]**: `IVanillaPose.read` gives each bone's scale too, as Player Animation Library scales parts.
- **[#500]**: the node reads `root` and `center` from the vanilla pose where the host gives them, so the
  entity's own turn fades with the bones. Where it doesn't, they go to rest if a model part was posed.
- **[#501]**: 1.21.1 and 1.20.1 read the pose. Nothing changes in `core`, but it's the closest
  example for this branch: it poses the model before the renderer turns the entity, and skips
  vanilla's own call so other mods' hooks run once.

Needs the first `core` release after 2.0.0-alpha.4. The only shipped animator that uses the node is
`main`'s for Player Animation Library ([#486]), which is for 26.1 and later and isn't copied here, so
no shared asset or golden changes.

- [ ] Build with that release (`core_version` in gradle.properties).
- [ ] Copy the `core:vanilla_pose` passages of `misc/kumo-format.md` from `main` (the node in the list
      of node types, and its entry under *Nodes*, without [#486]'s paragraph on `mobends_pal:player`),
      saying that on 1.8.9 it poses nothing yet.
- [ ] Check that the animation lab passes without re-recording anything, and that an animator with a
      `core:vanilla_pose` node loads in the game, showing the layers below.
- [ ] (Later) Give the entity data a vanilla pose (`IVanillaPose`) to make the node work here: the
      rotation, offset and scale of each bone that draw it where vanilla's `setRotationAngles` puts
      its part, as `VanillaPoseReader` on `main` works them out ([#488], [#499]). The mutators replace
      vanilla's parts here too, so the vanilla pose has to be read before they're posed, or from a
      copy. Read `core:orientation` components (the held item) at rest.
- [ ] (Later) Give `root` the entity's frame, as [#500] does (`DefinedRenderer.vanillaFrameAsRoot`
      solves for the `root` that makes the bent draw match vanilla's). 1.8.9 has no swimming pose, so
      here that's the golem's rock (`undoVanillaRock`) and the sneak offsets. The renderer then always
      draws a bent entity its own way, and `setEntityFrameVanilla`'s weight only fades the sword trail.

[#486]: https://github.com/mobends/MoBends/pull/486
[#488]: https://github.com/mobends/MoBends/pull/488
[#499]: https://github.com/mobends/MoBends/pull/499
[#500]: https://github.com/mobends/MoBends/pull/500
[#501]: https://github.com/mobends/MoBends/pull/501

### #492: `@when` on type and extension files

Doesn't need a new `core`. On `main` a type or extension file can say which Minecraft versions it's
for (`"@when": {"core:minecraft_version": [">=", "1.10"]}`): on the others it's left out as if it
weren't there, and a type's model isn't read. It's the way for a shared asset to leave out a mob
1.8.9 doesn't have, instead of `core/compat/SharedAssets` knowing about it.

- [ ] Port it from `main`: `LoadCondition` (shared with `DefinitionMerge.applyVariants`), the `@when`
      field and `applies()` of `EntityTypeDefinition` and `ExtensionDefinition`, and leaving out what
      doesn't apply in `TypeFiles.read` and `loadExtension` (and its caller in the registry).
- [ ] Port the lab's `aTypeWhoseWhenDoesntHoldIsLeftOut` and `anExtensionWhoseWhenDoesntHoldIsLeftOut`,
      with versions around 1.8.9 (`["<", "1.10"]` holds here).
- [ ] Take `misc/kumo-format.md`'s passages on it from `main`.
- [ ] Once a shared type file for the polar bear has its `@when` on `main` and is copied here,
      the polar bear's exception in `DefinedModelsTest` (`everyModelDefinitionIsUsed`) can go.
      Check in the game that nothing about the polar bear is logged.

### [#473], [#518]: enterPose is posed as the node starts, clip modifiers reach part offsets, and an item smooths only what it writes

- **[#473]**: a node's `enterPose` is posed as the node starts, before its `update` list and `pose`, which
  read what its drivers write on the entry frame. Since [#463] they read it a frame late.
- **[#473]**: a clip's `@smoothing`, `@snap` and `@vectorModes` on a part's position go to its offset, and
  only to the channels the item writes. A one-key clip moving the head jumped instead of easing.
- **[#473]**: an item's `@smoothing` or `@vectorModes` that names a bone the item doesn't write (one a clip
  has no track of or no keyframes for, see [#457], or its `bones` leaves out) is a load error, as is an
  `@vectorModes` for a bone whose position it doesn't write. They smoothed what other items wrote. An
  item that never says what it writes (an addon's driver with its own `ItemEffects`) keeps its
  effects as before.
- **[#518]**: the same per channel. `{"head": {"position": 3}}` on a `core:rotate` of the head is a load
  error too.

Needs the first `core` release after 2.0.0-alpha.4, which refuses the current shared animators of most
mobs: `biped.json` and `player.json` for the jump's `center` position ([#518]), so players, zombies,
zombie villagers, skeletons, wither skeletons and zombie pigmen, `player.json` also for the swimming
`body` and the sword whirl's `root`, `spider.json` for the jump's `root` and `creeper.json` for the
hunch's `lowerBody` ([#473]). The Legacy pack's biped and player are refused too. On `main` that
smoothing moved onto the items that write those bones, and it comes here as shared assets.

- [ ] Bump `core_version` (gradle.properties) to that release, and in the same pull request copy the
      shared assets from `main` at [#520]'s commit or later
      (`misc/shared-assets.sh copy 0f41e1e7781438e2e27240226deddb94e4282b34`), with the steps of the
      other groups that copy brings ([#506], [#520]). Check that every animator loads, with the Legacy
      pack too.
- [ ] With that release, `mobends:cape` (`standard/kumo/CapeDriver`) says what it writes, as
      `main`'s does since [#473] (`writes(slot, true, false)`, then `requireWritten`), so a cape
      `@smoothing` that names another bone is refused here too.
- [ ] Take `animation-lab/tools/gen_animators.ts` from the same `main` commit (it isn't a shared
      asset, but generates the player, biped and spider animators), and check that `./gradlew
      generateAnimators` leaves `git status` clean. Otherwise the next run brings back the smoothing
      the new `core` refuses.
- [ ] Copy the passages of `misc/kumo-format.md` that say so from `main`: the `enterPose` sentences
      under *Nodes*, the `@smoothing` and `@vectorModes` rows, and the paragraph after *The renderer
      applies*. Mention the load errors in CHANGELOG.md under *Changed*, and the `enterPose` and clip
      offset fixes under *Fixed*.
- [ ] Check that the animation lab passes without re-recording anything for these two (what moves
      comes from [#506]), and in the game that players, zombies and skeletons jump, a player who jumps
      off the top of a ladder eases back, the player swims and whirls the sword, the spider jumps and
      the creeper hunches as before.

[#457]: https://github.com/mobends/MoBends/pull/457
[#463]: https://github.com/mobends/MoBends/pull/463
[#473]: https://github.com/mobends/MoBends/pull/473
[#506]: https://github.com/mobends/MoBends/pull/506
[#518]: https://github.com/mobends/MoBends/pull/518
[#520]: https://github.com/mobends/MoBends/pull/520

### [#503], [#504], [#506]: A layer's smoothing stays in that layer

Three changes to which smoothing a bone gets, all in `core`:

- **[#503]**: a smoothed `root` or `center` position glides over a layer below that writes it without
  smoothing. It jumped to its target every frame.
- **[#504]**: a `root` or `center` position nothing smooths gets the model definition's base smoothing.
  It was applied as is, so keyframed root motion couldn't be eased that way.
- **[#506]**: a rotation, part offset or `root`/`center` position a layer writes outright gets that layer's
  smoothing (an item's, the node's or the layer's) or the bone's base smoothing, not what the layers
  beneath smoothed it by. An upper layer used to ease at its neighbours' values: the arm of
  `core:vanilla_pose` ([#488]) eased by the walk below it. A relative write, an axis an `override` leaves
  out and a layer fading out still smooth as the layers below do, and so do `core:step_turn`, the IK
  drivers and an `override` clip while their `weight` blends them in. A node's or layer's `smoothing`
  only reaches the channels the node writes, a number or `@default` too.

The built-in animators' upper layers relied on what they took from below, so in [#506] each such node
gives those bones the rotation smoothing it used to take. The animators
come here as shared assets.

Needs the first `core` release after 2.0.0-alpha.4.

- [ ] Bump `core_version` (gradle.properties) to that release, and in the same pull request copy the
      shared assets from `main` at [#520]'s commit or later
      (`misc/shared-assets.sh copy 0f41e1e7781438e2e27240226deddb94e4282b34`). One copy brings the animators of [#473], [#506] and [#518] and [#520]'s type files, so do those groups'
      steps with it. Copying before the bump also loads, but moves the goldens below on the old `core`.
- [ ] Take `animation-lab/tools/gen_animators.ts` from the same `main` commit (it isn't a shared
      asset, but it generates the animators the shared ones replace here: `NODE_SMOOTHING` writes
      [#506]'s node entries) and check that `./gradlew generateAnimators` leaves `git status` clean.
- [ ] Port the lab scenarios [#506] added (`Scenarios.java`, *Upper layers over a moving body*):
      `sword_combo_walking` and `sprint_jump_sneak_hits` for the player and the skeleton, the skeleton's
      `punch_and_tool`, and the villager's `jump_stand_walk` with a `VILLAGER` entity kind, and
      `CompareKumo`'s `--legacy`. Record their goldens with the new `core` and the shared assets.
- [ ] `shield_and_eat` and its left-handed one need the off hand, which 1.8.9 lacks: add the player's
      and the skeleton's to `LaterVersionsOnlyTest`. To cover those nodes here, add a player scenario
      that blocks with the sword and then eats from the main hand, both while walking.
- [ ] Copy from `misc/kumo-format.md` on `main`: the *A layer's smoothing stays in that layer*
      bullet ([#506]) and the reworded offset vector bullet after it ([#503]'s "isn't a snap" sentence)
      under *Semantics worth knowing*, and the `weight` bullets of `core:step_turn` and the IK drivers
      and the clip's `weight` paragraph ([#506]). [#504]'s own sentence is gone from `main`: [#506]'s
      bullet covers it. Mention all three in CHANGELOG.md, with what a pack has to change: a layer that
      relied on the layers below to ease its bones needs a `smoothing` of its own.
- [ ] Run the animation lab and re-record the goldens that move (`./gradlew record`), saying why in
      the commit. With `main`'s `core` and animators as of [#486], only the player's `sword_combo` (9.3°
      on the whirl's first frame) and `bow_and_eat` (2°) moved, and the same two of the Legacy pack's
      (5.5° at most). If another one does, find out why first.
- [ ] Check in the game that the player's sword, bow, torch and riding, and the planted feet of the
      walking mobs, look as before. [#506] wasn't checked in the game on `main`.

[#473]: https://github.com/mobends/MoBends/pull/473
[#486]: https://github.com/mobends/MoBends/pull/486
[#488]: https://github.com/mobends/MoBends/pull/488
[#503]: https://github.com/mobends/MoBends/pull/503
[#504]: https://github.com/mobends/MoBends/pull/504
[#506]: https://github.com/mobends/MoBends/pull/506
[#518]: https://github.com/mobends/MoBends/pull/518
[#520]: https://github.com/mobends/MoBends/pull/520

### #520 Switches per Mo' Bends type

The next shared asset copy splits cave spiders out of `mobends:spider`. 1.8.9 already maps
`CaveSpider` to `minecraft:cave_spider` and can read a model by key. The Settings window still
gives both spiders one switch. This needs no new `core` release.

- [ ] Copy the shared assets from #520 or a later commit on `main`, e.g.
      `misc/shared-assets.sh copy 0f41e1e7781438e2e27240226deddb94e4282b34`. Keep the files unchanged.
      `mobends:cave_spider` uses the `mobends:spider` model. The husk, drowned and glow squid
      selectors have no match on 1.8.9.
- [ ] Give each type a Settings row with its own switch, preview and extensions. Keep
      model options shared. Save `Animated` by type id in `CoreClientConfig`. Keep the pre-2.0
      key lookup for the original types. A saved `mobends:spider` value stays with the spider,
      and `mobends:cave_spider` starts enabled.
- [ ] Skip disabled types before choosing the winner, including for cached matches. Switching
      a type off should immediately let the next match win, or leave the mob vanilla if none
      matches. Keep `keepEntityAsVanilla` in effect across packs.
- [ ] Mention in the changelog that extensions for `mobends:spider` now cover regular spiders
      only. Authors who want both add a separate extension for `mobends:cave_spider`. Don't
      retarget existing extensions.
- [ ] Run `misc/shared-assets.sh check`, the build and the lab. Check the cave spider's type id
      and model key in the lab. In game, turn off spiders and check that cave spiders still
      bend after a restart. Disable a pack's higher-priority type and check that the built-in
      type takes over on the same mob.

### #557: Model definitions without `entity`

Doesn't need a new `core`. On `main` the model definitions, the legacy pack's too, no longer have an
`entity`. This branch already ignores it, so the copies here only carry it until the next one.

- [ ] Copy the shared assets from #557 or a later commit on `main` (`misc/shared-assets.sh copy`), and
      check that the build and the lab pass.

### [#486]: Asking which mods are installed

[#486] makes Mo' Bends follow only the player bones Player Animation Library (PAL) animates, so a
one-arm wave keeps the walk. That part is for 26.1 and later and stays on `main`. What comes here is
what packs can ask, so one pack can be for every version:

- `core:mod_loaded` and `core:mod_version` ([#486]), which `core` has but the host has to tell what's
  installed. Until it does, every use of them is a load error.
- `mobends:compat_pal_animation_playing` ([#488]) and `mobends:compat_pal_bone_active` ([#486]), which
  the mod registers. There's no PAL on 1.8.9, but an operation that isn't registered is a load error,
  even under a condition that folds to false (a `@fallback` doesn't help).

Needs the first `core` release after 2.0.0-alpha.4.

- [ ] Bump `core_version` (gradle.properties) to that release.
- [ ] In `Core.preInit`, next to `MinecraftVersion.set`, tell the core what's installed, from Forge's
      mod list (asked when an expression is compiled, so after mod loading):
      ```java
      InstalledMods.set(modId -> {
          ModContainer mod = Loader.instance().getIndexedModList().get(modId);
          return mod == null ? null : mod.getVersion();
      });
      ```
- [ ] Do the same in the lab's `LabBootstrap.ensure`, with no mods installed:
      `InstalledMods.set(modId -> null);`.
- [ ] Register both PAL operations in `DefaultAddon`, always false, as `PalOperations.register` on
      `main` does before 26.1. `compat_pal_bone_active` takes one of PAL's six bone names, and any other
      is still a load error. Leave `PalAnimations`, `PalAnimationTest` and `assets/mobends_pal` on
      `main`: they're for 26.1 and later.
- [ ] Document the four operations in `misc/kumo-format.md` as on `main` (the operations table under
      *Expressions*, the paragraph after `core:minecraft_version`'s, the registered operations table,
      the selector-safe table, and the `@variants` row), and mention them in CHANGELOG.md.
- [ ] Check in the game, with a pack whose player extension has a layer under
      `{"core:mod_loaded": ["mobends"]}` and one under `{"core:mod_loaded": ["bettercombat"]}`: only the
      first plays. Then with `misc/examples/vanilla-pose-extension` from `main` (copied into
      `resourcepacks`): it loads without an error, and the player bends as without it. The Compat+ pack
      is empty since [#486], so there's nothing to check with it.

[#486]: https://github.com/mobends/MoBends/pull/486
[#488]: https://github.com/mobends/MoBends/pull/488

### [#505]: A bone can hang from a split bone's segment

A pack should be able to hang a wrist from the forearm (`"parent": "rightForeArm"`, under a right arm
split at the elbow). Since [#505] each segment on `main` records where it turns, chained from the segment
before it, and a bone parented to one is placed from there, with `"pivot"` or `"position"`. Here
`DefinedMutator.createParts` only records whole bones' pivots, so such a bone has none to start from
and the model can't be built. No built-in definition does it yet, but a pack's that does loads on
`main`. Doesn't need a new `core`.

- [ ] Port it from `main`: `BonePivots` (`core/definition`), and `DefinedMutator` placing a bone from
      `pivots.from(parent, position)` and `pivots.relativeTo(parent, pivot)`, with the split bone's
      segments put in (`putSegments`) as `DefinedModelBuilder` does, once their positions are known.
      The rest of [#505]'s `DefinedModelBuilder` change (`vanillaPartOfOrAbove`) has nothing to port: a
      part here takes its texture size from the model, and is drawn by its parent.
- [ ] Port the lab's `BonePivotsTest`, and take the `bones[].parent` row of `misc/kumo-format.md`
      from `main`.
- [ ] Mention it in CHANGELOG.md, as `main` does under *Fixed*.
- [ ] Check in the game a pack's model with a bone under `rightForeArm`, on a bent arm, once with
      `pivot` and once with `position`, and that the split arms and legs still sit where they did.

[#505]: https://github.com/mobends/MoBends/pull/505

### [#525], [#560]: The axe combo, the stance in a sprint jump, and the poses for later items

[#525] added these on `main` and [#560] fixed them, so take both at once. What 1.8.9 gets:

- An axe has a combo of three moves, for players and skeletons. Mining with it swings it as a tool.
- The sword stays held out through a sprint jump, but not into water.

The rest (trident, spear, crossbow, spyglass, horn, brush, crawling) is for things 1.8.9 doesn't have.
Its nodes are in the same animators though, so everything they name has to be known here for the
player's, the skeleton's, the zombie's and the zombie pigman's to load. [#560]'s fixes for the off
hand, left-handed players and the elytra need nothing here, nor does `ItemActions.getItemUseAction`.

Needs the first `core` release after 2.0.0-alpha.4: those four animators have `core:vanilla_pose`
nodes. They can go in the same copy as [#506]'s, from the later commit. That copy also brings [#522]'s
`models/skeleton.json`, whose `entity` is a list: it loads once [#556] is merged.

- [ ] Copy the shared assets from `main` at [#560]'s commit or later (`misc/shared-assets.sh copy
      <commit>`), and take `animation-lab/tools/gen_animators.ts` from the same commit.
- [ ] In the same pull request, make what the animators name known. Any copy from [#524]'s commit
      (`1f839379`) on needs the rowing ones, and from [#525]'s (`251d93cc`) on the others:
  - `mobends:use_action` takes `trident`, `spyglass`, `horn`, `brush`, `crossbow` and `spear`
    (`UseActionType`). No item is used that way here, unless the config says so.
  - `mobends:attack_action` takes `axe` and `stab` (`AttackActionType`). An `ItemAxe` is `AXE`; `STAB`
    is for the config only. `tool` holds for both too, or the Legacy pack and packs from before [#525]
    stop swinging axes.
  - `entityIsCrawling`, always false: in `EntityData`, and in `EntityBuiltIns`' list.
  - `core:charged_crossbow_side` (`left` or `right`), always false, and `core:crossbow_charge_time`, a
    number above 0.
  - `mobends:rowing` (`any`, `boat` or `raft`), always false, and `mobends:oar_reach` (a number) and
    `mobends:oar_grip` (a side, then an axis; a double), always 0, until [#524]'s rowing is ported.
- [ ] Take the rows of `misc/kumo-format.md` for these operations and `entityIsCrawling` from `main`,
      saying which never hold here. Mention in CHANGELOG.md the axe combo, the stance and that
      `tool` still holds for axes.
- [ ] In the lab, add an `ItemAxe` stub and let `ScriptedEntity` start a swing over once it's halfway, as
      mining does (`main`'s condition on `in.attack`). Port from `ItemPosesTest`
      `theAxeComboChopsThreeWaysInTurn`, `aSprintJumpAfterASlashKeepsTheSwordHeldOut`,
      `sprintingIntoWaterDropsTheSwordsStance` and the axe's half of
      `miningWithAnAxeOrATridentSwingsItAsATool`, and from `LegacyPackTest` the axe's half of
      `axesAndTridentsSwingAsTools`.
- [ ] Run the animation lab, and re-record the player's `bow_and_eat` and `ladder_bow` and the skeleton's
      `bow_and_sword` and `bow_and_sword_left_handed`, as `main` did: [#560] turns the item in the other
      hand while drawing a bow (44.9° on `main`), and no other bone should move. It can't be seen here,
      with no off hand.
      Nothing else in [#525] and [#560] moves a golden: I tried them here with `main`'s `core` and
      animators, before the bow change. Next to the ones listed under [#506], the iron golem's
      `climb_given_up` (6.8°) and `climb_ledge` (2.7°) move too. That's [#524]'s change in `core`, and
      `main` re-recorded them.
- [ ] Check in the game: hit a mob with an axe three times, hold attack on obsidian with it, slash and then
      sprint-jump, and sprint into water. A skeleton with an axe has the combo too
      (`/summon Skeleton ~ ~ ~ {Equipment:[{id:"minecraft:iron_axe",Count:1b},{},{},{},{}]}`).

[#506]: https://github.com/mobends/MoBends/pull/506
[#522]: https://github.com/mobends/MoBends/pull/522
[#524]: https://github.com/mobends/MoBends/pull/524
[#525]: https://github.com/mobends/MoBends/pull/525
[#556]: https://github.com/mobends/MoBends/pull/556
[#560]: https://github.com/mobends/MoBends/pull/560

## Other tasks

- [ ] Make `field` resolve every vanilla field in production. The generated accessors
  (`VanillaEntityFields`) cover numeric fields only, so a vanilla boolean field (`isCharging`) or a
  step through a vanilla object field (`ridingEntity`) is found by reflection, under its
  development name: it resolves in development only, and in the game takes its `@fallback`.
  Generating accessors for boolean and object fields too (`GenVanillaFields.kt`) might be the
  answer. Nothing shipped reads one yet.
- [ ] Add a `machineTicksElapsed` built-in if machines that keep their own clock become common.
  Today a machine that needs one keeps it as `machine.` state advanced in its `update` list; the
  built-in would be named for its scope, as `nodeTicksElapsed` and `layerTicksElapsed` are, not
  an operation taking the scope as an argument.
- [ ] Consider an `@override` modifier on definitions, so an animator that `extends` another can
  redeclare one of the parent's `animator.` names (today that is an error). A definition's other
  `@` keys are where such per-definition rules go, as might what a type publishes to its
  extensions.
