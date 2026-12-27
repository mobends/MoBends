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
      `SharedAssets.MISSING_ENTITY_CLASSES` and the polar bear's exception in `DefinedModelsTest`
      (`everyModelDefinitionIsUsed`) can go. Check in the game that nothing about the polar bear is
      logged.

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
