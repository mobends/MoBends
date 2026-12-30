# TODO

What's here is only for Minecraft 1.8.9. Plans for Mo' Bends as a whole, the engine and the other versions are in
[`main`'s TODO.md](https://github.com/mobends/MoBends/blob/main/TODO.md).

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
- [ ] Say in docs/README.md that `core:vanilla_pose` poses nothing here yet.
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

### #492: The polar bear, once `main` limits it to later versions

1.8.9 has no polar bears. Its definition is a shared asset, so `DefinedModelsTest`
(`everyModelDefinitionIsUsed`) makes an exception for it.

- [ ] Once `main` has a type file for the polar bear with an `@when` and it's copied here, remove that
      exception. Check in the game that nothing about the polar bear is logged.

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
- [ ] Mention the four operations in CHANGELOG.md.
- [ ] Check in the game, with a pack whose player extension has a layer under
      `{"core:mod_loaded": ["mobends"]}` and one under `{"core:mod_loaded": ["bettercombat"]}`: only the
      first plays. Then with `misc/examples/vanilla-pose-extension` from `main` (copied into
      `resourcepacks`): it loads without an error, and the player bends as without it. The Compat+ pack
      is empty since [#486], so there's nothing to check with it.

[#486]: https://github.com/mobends/MoBends/pull/486
[#488]: https://github.com/mobends/MoBends/pull/488

## Other tasks

- [ ] Make `field` resolve every vanilla field in production. The generated accessors
  (`VanillaEntityFields`) cover numeric fields only, so a vanilla boolean field (`isCharging`) or a
  step through a vanilla object field (`ridingEntity`) is found by reflection, under its
  development name: it resolves in development only, and in the game takes its `@fallback`.
  Generating accessors for boolean and object fields too (`GenVanillaFields.java`) might be the
  answer. Nothing shipped reads one yet.
