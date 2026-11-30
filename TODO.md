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
      `SharedAssets.MISSING_ENTITY_CLASSES` and the polar bear's exception in `DefinedModelsTest`
      (`everyModelDefinitionIsUsed`) can go. Check in the game that nothing about the polar bear is
      logged.

### #473: enterPose is posed as the node starts, clip modifiers reach part offsets, and an item names only bones it writes

Needs the first `core` release after 2.0.0-alpha.4. On `main` a node's `enterPose` is posed as the
node starts, before its `update` list and `pose`, which read what its drivers write on the entry
frame. A clip's `@smoothing`, `@snap` and `@vectorModes` on a part's position go to its offset, and
only to the channels the item writes. And an item's `@smoothing` or `@vectorModes` that names a bone
the item doesn't write (one a clip has no track of or no keyframes for, or its `bones` leaves out) is
a load error, as is an `@vectorModes` for a bone whose position it doesn't write. An item that never
says what it writes (an addon's driver with its own `ItemEffects`) keeps its effects as before.

On the current shared assets the new `core` refuses three animators and the Legacy pack's player:
the spider's jump smooths `root` (`"root": 1.67`), the player's swimming `body` (`"body": 2`), the
sword whirl's still legs `root` (in both players) and the creeper's hunch `lowerBody`, all on items
that don't write them. On `main` four animators moved that smoothing onto the items that write those bones (the
player's swimming and sword whirl, the spider's jump, the creeper's hunch), and they come here as
shared assets.

- [ ] Bump `core_version` (gradle.properties) to that release, and copy the shared assets from a
      `main` commit with #473 (`misc/shared-assets.sh copy <ref>`), with the groups that copy needs
      done first (#485's ids). Check that every animator loads.
- [ ] With that release, `mobends:cape` (`standard/kumo/CapeDriver`) says what it writes, as
      `main`'s does (`writes(slot, true, false)`, then `requireWritten`), so a cape `@smoothing` that
      names another bone is refused here too.
- [ ] Take `animation-lab/tools/gen_animators.ts` from the same `main` commit (it isn't a shared
      asset, but generates the shared player, spider and creeper animators' counterparts here), and
      check that `./gradlew generateAnimators` leaves `git status` clean. Otherwise the next run
      brings back the smoothing the new `core` refuses.
- [ ] Copy the passages of `misc/kumo-format.md` that say so from `main`: the `enterPose` sentences
      under *Nodes*, the `@smoothing` and `@vectorModes` rows, and the paragraph after *The renderer
      applies*.
- [ ] Check that the animation lab passes without re-recording anything for #473, and in the game
      that the player swims and whirls the sword, the spider jumps and the creeper hunches as before.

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
