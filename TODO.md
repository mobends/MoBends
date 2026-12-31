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

### #492: The polar bear, once `main` limits it to later versions

1.8.9 has no polar bears. Its definition is a shared asset, so `DefinedModelsTest`
(`everyModelDefinitionIsUsed`) makes an exception for it.

- [ ] Once `main` has a type file for the polar bear with an `@when` and it's copied here, remove that
      exception. Check in the game that nothing about the polar bear is logged.

## Other tasks

- [ ] Make `field` resolve every vanilla field in production. The generated accessors
  (`VanillaEntityFields`) cover numeric fields only, so a vanilla boolean field (`isCharging`) or a
  step through a vanilla object field (`ridingEntity`) is found by reflection, under its
  development name: it resolves in development only, and in the game takes its `@fallback`.
  Generating accessors for boolean and object fields too (`GenVanillaFields.java`) might be the
  answer. Nothing shipped reads one yet.
