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
