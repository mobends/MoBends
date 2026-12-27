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

### [#488], [#499], [#500], [#501]: `core:vanilla_pose`, a node that starts from the vanilla model's pose

Better Combat and emote mods pose the vanilla model, so their animations were lost on the bent
player. The node starts from that pose and lets the layers bend it further. Where each part comes from:

- **[#488]** (merged): the node, and `IKumoSubject.getVanillaPose()`, through which `core` asks for the
  pose. It returns null by default, so until this branch gives one the node poses nothing and the
  layers below show through. `IKumoSubject.setEntityFrameVanilla` says how much the entity's frame is
  vanilla's (0..1); by default it does nothing.
- **[#499]** (open): `IVanillaPose.read` gives each bone's scale too, as Player Animation Library scales
  parts.
- **[#500]** (open): the node reads `root` and `center` from the vanilla pose where the host gives them,
  and puts them at rest where it doesn't, so the entity's own turn fades with the bones.
- **[#501]** (open): 1.21.1 and 1.20.1 read the pose. Nothing changes in `core`, but it's the closest
  example for this branch: it poses the model before the renderer turns the entity, and skips
  vanilla's own call so other mods' hooks run once.

Needs the first `core` release after 2.0.0-alpha.4 that has [#499] and [#500]. If one comes out before
they're merged, only [#488]'s part applies, and `IVanillaPose.read` has no `scale` yet. The only shipped
animator that uses the node is `main`'s for Player Animation Library ([#486]), which is for 26.1 and
later and isn't copied here, so no shared asset or golden changes.

- [ ] Build with that release (`core_version` in gradle.properties).
- [ ] Copy the `core:vanilla_pose` passages of `misc/kumo-format.md` from `main` (the node in the list
      of node types, and its entry under *Nodes*, without [#486]'s paragraph on `mobends_pal:player`),
      saying that on 1.12.2 it poses nothing yet.
- [ ] Check that the animation lab passes without re-recording anything, and that an animator with a
      `core:vanilla_pose` node loads in the game, showing the layers below.
- [ ] (Later) Give the entity data a vanilla pose (`IVanillaPose`) to make the node work here: the
      rotation, offset and scale of each bone that draw it where vanilla's `setRotationAngles` puts
      its part, as `VanillaPoseReader` on `main` works them out ([#488], [#499]). The mutators replace
      vanilla's parts here, so the vanilla pose has to be read before they're posed, or from a copy.
      Read `core:orientation` components (the held items) at rest.
- [ ] (Later) Give `root` the entity's frame, as [#500] does (`DefinedRenderer.vanillaFrameAsRoot`
      solves for the `root` that makes the bent draw match vanilla's). 1.12.2 has no swimming pose, so
      here that's the golem's rock (`undoVanillaRock`) and the sneak offsets. The renderer then always
      draws a bent entity its own way, and `setEntityFrameVanilla`'s weight only fades the sword trail.

[#486]: https://github.com/mobends/MoBends/pull/486
[#488]: https://github.com/mobends/MoBends/pull/488
[#499]: https://github.com/mobends/MoBends/pull/499
[#500]: https://github.com/mobends/MoBends/pull/500
[#501]: https://github.com/mobends/MoBends/pull/501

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

### #520 Switches per Mo' Bends type

1.12.2 gives the zombie and the husk one switch because they share a model. The same goes for
spiders and cave spiders. Both models can stay as they are. This needs no new `core` release.

- [ ] Take `zombie.json`, `husk.json`, `spider.json` and `cave_spider.json` from `main`'s
      `bends/types/` together. The original selectors narrow to zombies and spiders. The new
      types name the same models by key. Leave squid alone. 1.12.2 has no drowned or glow squid.
- [ ] Give each type a Settings row with its own preview, switch and extensions. Keep model
      options shared. Save `Animated` by type id in `CoreClientConfig`. Keep existing values for
      matching ids and the pre-2.0 key lookup for the original types. New types start enabled.
- [ ] Skip disabled types before choosing the winner, including for cached matches. Switching
      a type off should immediately let the next match win, or leave the mob vanilla if none
      matches. Keep `keepEntityAsVanilla` in effect across packs.
- [ ] Note in the changelog that extensions for `mobends:zombie` and `mobends:spider` now cover
      just those types. Authors who want the variants too add separate extensions for
      `mobends:husk` and `mobends:cave_spider`. Don't retarget existing extensions.
- [ ] Check the two new type ids and their model keys in the lab. In game, turn off zombies
      and spiders. Husks and cave spiders should still bend after a restart. Turn off a
      pack's higher-priority type and check that the built-in type takes over on the same mob.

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
