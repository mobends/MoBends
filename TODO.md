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
comes here as steps: a release of `core` to build with, a change to the shared asset format, an asset
changed on `main` (this branch keeps its own copy of `assets/mobends/bends/`), a new definition or
animator key, goldens the lab has to re-record. Every pull request on `main` that makes such a change
comes with a pull request here that adds its steps below, under the `main` PR's number (see
CONTRIBUTING.md, *Branches*). Steps that need a new `core` wait for its release; the others can be
done right away. Once a group is done and merged here, delete it.

### #392: The pig zombie's variant for later versions

Doesn't need a new `core`. On `main` the zombified piglin bends: `pig_zombie.json` (the mod's and the
legacy pack's) got a `@variants` entry that names the piglin's model on versions after 1.12.2. Nothing
changes in 1.12.2: the entry's `@when` doesn't hold on 1.12.2.

- [ ] Copy `assets/mobends/bends/models/pig_zombie.json` and
      `misc/legacy-pack/assets/mobends/bends/models/pig_zombie.json` from `main`.
- [ ] Check that the animation lab passes (`LegacyPackTest` compares the two), and in the game that the
      zombie pigman still bends as before, with the mod and with the legacy pack.

### #437: Wither skeletons are animated

Doesn't need a new `core`. On `main` the wither skeleton bends as the skeleton does. The skeleton's
definition names `EntitySkeleton`, which the wither skeleton isn't (both extend `AbstractSkeleton`, in
1.12.2 too), so it was left vanilla here as well.

- [ ] Copy `src/main/resources/assets/mobends/bends/models/wither_skeleton.json` from `main`. It
      extends the skeleton's and names `net.minecraft.entity.monster.EntityWitherSkeleton`, a single
      class name, which this branch reads as is.
- [ ] Give it a type file, as the skeleton has: copy
      `src/main/resources/assets/mobends/bends/types/wither_skeleton.json` from `main` (id
      `mobends:wither_skeleton`, selector `{"core:entity_type": ["minecraft:wither_skeleton"]}`).
      Mobs aren't registered in `DefaultAddon` any more (`registerDefinedEntity` is gone).
- [ ] Add `"mobends:wither_skeleton"` to the lab's `DefinedModelsTest` (`theShippedTypesKeepTheirIds`'s
      expected ids, and next to the skeleton in `IDLE_MOVES` and `STAND_WHERE_THEY_STOPPED`), and
      `DefinitionExtendsTest`'s `theWitherSkeletonIsTheSkeletonOfItsOwnEntity`, as on `main`.
- [ ] Mention it in `misc/kumo-format.md` (the list of model definitions, and `extends`) and in
      CHANGELOG.md.
- [ ] Check in the game (`/summon wither_skeleton`): it walks, attacks with its stone sword and stands
      on its feet as the skeleton does, at its bigger size, and the Settings menu lists it with its
      own switch. The skeleton, the stray and the wither (the boss) are unchanged.

### #492: `@when` on type and extension files

Doesn't need a new `core`. On `main` a type or extension file can say which Minecraft versions it's
for (`"@when": {"core:minecraft_version": [">=", "1.10"]}`): on the others it's left out as if it
weren't there, and a type's model isn't read. 1.12.2 reads a file with an `@when` already (Gson skips
the key) but uses it whatever it says, so a file meant for other versions only would load here too.

- [ ] Port it from `main`: `LoadCondition` (shared with `DefinitionMerge.applyVariants`), the `@when`
      field and `applies()` of `EntityTypeDefinition` and `ExtensionDefinition`, and leaving out what
      doesn't apply in `TypeFiles.read` and `loadExtension` (and its caller in the registry).
- [ ] Port the lab's `aTypeWhoseWhenDoesntHoldIsLeftOut` and `anExtensionWhoseWhenDoesntHoldIsLeftOut`,
      with versions around 1.12.2 (`["<", "1.10"]` doesn't hold here).
- [ ] Take `misc/kumo-format.md`'s passages on it from `main`.

### #473: enterPose is posed as the node starts, clip modifiers reach part offsets, and an item names only bones it writes

Needs the first `core` release after 2.0.0-alpha.4. On `main` three things in the engine work as the
format says. A node's `enterPose` is posed as the node starts, on top of the layers below, before
its `update` list and `pose`, which read what its drivers write on the entry frame (since #463 it
was posed when used, after them, so they read it a frame late). A clip's `@smoothing`, `@snap` and
`@vectorModes` on a part's position go to its offset (they went to the position vector, which only
`root` and `center` have), and only to the channels the item writes: a clip of `"head.rotation"`
with `@snap` leaves an earlier translate of the head easing. And an item's `@smoothing` or
`@vectorModes` that names a bone the item doesn't write (one a clip has no track of or no keyframes
for, or its `bones` leaves out) is a load error (they smoothed what other items wrote); so is an
`@vectorModes` for a bone whose position it doesn't write. An item that never says what it writes (a
driver here with its own `ItemEffects` that doesn't call `requireWritten`) keeps its effects as
before: on a part's rotation, not its offset, and on what `writes` says of `root` and `center`.
`core`'s API only grows: `INodeState.start(context, below)`, a default method, and `LayerState.start(context, below)`;
the lab's `layer.start(context)` still works. The lab's goldens didn't move on `main`.

- [ ] Right away (it changes nothing on the current `core`): move the smoothing four animators give
      bones their items don't write onto the items that write them, as `main` does. In `player.json`
      and the legacy pack's: the swimming node's `"body": 2` from `swim_common`'s clip to
      `swim_surface_arms`', and in the sword's `slash_whirl`, drop `"root.position"` and the root's
      `@smoothing` and `@vectorModes` from `slash_whirl_still`'s clip (it has no root track). In
      `spider.json`, the jump node's `"root": 1.67` from the leg clip to the `rest.json` clip. In
      `creeper.json`, the hunch node's `"lowerBody": 2` from the body's rotate to the lowerBody's.
- [ ] The same in `animation-lab/tools/gen_animators.ts`, which generates `player.json` and
      `spider.json` (`main`'s #473 has it): `swim_common`'s `body: 2` onto `swim_surface_arms`, the
      whirl's `slash_whirl_still` item without `root.position`, and the spider jump's `root: 1.67`
      onto its `rest` clip. Check that `./gradlew generateAnimators` then leaves `git status` clean,
      or the next run undoes the JSON, which the new `core` refuses.
- [ ] Build with that release (`core_version` in gradle.properties), and check that every animator
      loads.
- [ ] With that release, `mobends:cape` (`standard/kumo/CapeDriver`) says what it writes, as
      `main`'s does (`writes(slot, true, false)`, then `requireWritten`), so a cape `@smoothing` that
      names another bone is refused here too.
- [ ] Copy the passages of `misc/kumo-format.md` that say so from `main`: the `enterPose` sentences
      under *Nodes* (they replace the ones this branch has), the `@smoothing` and `@vectorModes`
      rows, and the paragraph after *The renderer applies*.
- [ ] Check that the animation lab passes without re-recording anything, and in the game that the
      player, the biped mobs and the iron golem still enter their nodes as before, and that the
      player swims and whirls the sword, the spider jumps and the creeper hunches as before.

### #457: A clip's bone with no keyframes doesn't count as written

Needs the first `core` release after 2.0.0-alpha.4. On `main` a clip's bone with no keyframes (an
empty list, `"keyframes": []`, or none given, `{"head": {}}`, which failed to load) no longer counts
as written by the clip item: its `@snap` and `@smoothing` leave that bone alone (a snapping clip that
listed `head` with no keyframes snapped the head's rotation from the items before it). All of it is in
`core`; no asset changes.

- [ ] Bump `core_version` (gradle.properties) to that release.
- [ ] Copy the sentence `misc/kumo-format.md` adds on `main` after "Keyframes straddling the ±180°
      wrap interpolate the short way." (this branch's copy differs elsewhere, so don't copy the whole
      file).
- [ ] Run the animation lab. Its goldens shouldn't change (`main`'s didn't).

### #506: A layer's smoothing stays in that layer

Needs the first `core` release with it (after 2.0.0-alpha.4). On `main`, a rotation, part offset or
`root`/`center` position a layer writes outright gets that layer's smoothing (an item's, the node's
or the layer's) or the bone's base smoothing, not what the layers beneath smoothed it by. A relative
write, an axis an `override` leaves out and a layer fading out still smooth as the layers below do,
and so do `core:step_turn`, the IK drivers and an `override` clip while their `weight` blends them
in. A node's or layer's `smoothing` only reaches the channels the node writes, a number or
`@default` too (it set both channels of a `root` or `center` the node posed at all). The built-in
animators' upper layers relied on what they took from below, so on `main` each such node now gives
those bones the rotation smoothing it used to take (`"smoothing": {"leftLeg": {"rotation": 3.33}}`);
the planted feet need none. 15 of the lab's goldens and 4 of the Legacy pack's were re-recorded, and
new scenarios cover upper layers over walking, sprinting, jumping and sneaking.

- [ ] Bump `core_version` (gradle.properties) to that release.
- [ ] Port `main`'s `animation-lab/tools/gen_animators.ts` changes: the `NODE_SMOOTHING` table and
      `addNodeSmoothing` (it writes the node entries above into the player, skeleton and pig zombie
      animators), and the whirl's root turn `mirrored` (#483). Check that `./gradlew
      generateAnimators` leaves `git status` clean, or the next run drops the entries.
- [ ] Port the lab scenarios `main` added with it (`Scenarios.java`, *Upper layers over a moving
      body*: `sword_combo_walking` and `sprint_jump_sneak_hits` for the player and the skeleton,
      `shield_and_eat` and its left-handed one, the skeleton's `punch_and_tool`, and the villager's
      `jump_stand_walk` with a `VILLAGER` entity kind), and `CompareKumo`'s `--legacy`. Record their
      goldens on the current `core` first: they're what "what it took from below" is measured on.
- [ ] Give this branch's animators the node `smoothing` entries `main` has after #506, for the
      nodes this branch has too: `player.json` (torch, riding, sitting, and the idle layer's bow,
      eat, shield, tool, punch, slash, whirl and sprint stance nodes), `skeleton.json` (the same hand
      and sword nodes), `pig_zombie.json` (the slash), and the legacy pack's `player.json`; on `main`
      they're in `animation-lab/tools/gen_animators.ts` (`NODE_SMOOTHING`). Where a node here
      writes other bones than on `main`, find what it took from below before the bump: log, in
      `LayerState.composite`, each rotation a layer writes outright with no smoothing over one a lower
      layer smoothed (the layer, its node, the bone and the value), run the lab's scenarios, and give
      each node its most common value.
- [ ] Copy from `misc/kumo-format.md` on `main`: the *A layer's smoothing stays in that layer*
      bullet and the reworded offset vector bullet after it (#503's "isn't a snap" sentence, #504's
      root smoothing one) under *Semantics worth knowing*, and the `weight` bullets of
      `core:step_turn` and the IK drivers and the clip's `weight` paragraph. Mention it in
      CHANGELOG.md.
- [ ] Run the animation lab and re-record the goldens that still move (`./gradlew record`), saying
      why in the commit. On `main`, against the old engine, everything is within 0.01° but a few
      short transitions: eating while walking (13.5° on one frame), the whirl standing (9.3° on its
      first frame), the bow (2°) and the torch (1.6°).
- [ ] Check in the game that the player's sword, bow, torch and riding, and the planted feet of the
      walking mobs, look as before.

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
