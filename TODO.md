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

### #506: A layer's smoothing stays in that layer

Needs the first `core` release with it (after 2.0.0-alpha.4). On `main`, a rotation, part offset or
`root`/`center` position a layer writes outright gets that layer's smoothing (an item's, the node's
or the layer's) or the bone's base smoothing, not what the layers beneath smoothed it by. A relative
write, an axis an `override` leaves out and a layer fading out still smooth as the layers below do,
and so do `core:step_turn`, the IK drivers and an `override` clip while their `weight` blends them
in. A node's or layer's `smoothing` only reaches the channels the node writes, a number or
`@default` too (it set both channels of a `root` or `center` the node posed at all). The built-in
animators' upper layers relied on what they took from below, so on `main` each such node now gives
those bones the rotation smoothing it used to take (the planted feet need none), 15 of the lab's
goldens and 4 of the Legacy pack's were re-recorded, and new scenarios cover upper layers over
walking, sprinting, jumping and sneaking. The animators come here as shared assets.

- [ ] Bump `core_version` (gradle.properties) to that release, and copy the shared assets from a
      `main` commit that has #506 (`misc/shared-assets.sh copy <ref>`), with the groups that copy
      needs done first (#485's ids).
- [ ] Take `animation-lab/tools/gen_animators.ts` from the same `main` commit (it isn't a shared
      asset, but it generates the animators the shared ones replace here: `NODE_SMOOTHING` writes
      #506's node entries) and check that `./gradlew generateAnimators` leaves `git status` clean.
- [ ] Port the lab scenarios `main` added with it (`Scenarios.java`, *Upper layers over a moving
      body*: `sword_combo_walking` and `sprint_jump_sneak_hits` for the player and the skeleton,
      `shield_and_eat` and its left-handed one, the skeleton's `punch_and_tool`, and the villager's
      `jump_stand_walk` with a `VILLAGER` entity kind), and `CompareKumo`'s `--legacy`. Record their
      goldens with the new `core` and the shared assets.
- [ ] Copy from `misc/kumo-format.md` on `main`: the *A layer's smoothing stays in that layer*
      bullet and the reworded offset vector bullet after it (#503's "isn't a snap" sentence, #504's
      root smoothing one) under *Semantics worth knowing*, and the `weight` bullets of
      `core:step_turn` and the IK drivers and the clip's `weight` paragraph. Mention it in
      CHANGELOG.md.
- [ ] Run the animation lab and re-record the goldens that move (`./gradlew record`), saying why in
      the commit. Where 1.8.9's scenarios differ from `main`'s, check that what moved is small (on
      `main`, against the old engine, the worst is 13.5° on one frame, eating while walking).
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
