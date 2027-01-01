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

### #602: The skeleton's and zombie's knees are open

`main` no longer draws the faces closing the cut at these knees, as they never bend far enough to show
them (70° at most, and it takes more than 90°). The player's stay closed: they reach 108° on ladders.
Nothing looks different, and no golden moves. It needs no changelog entry, as 2.X isn't out for 1.8.9
yet. If it is by then, tell pack authors to give the legs' `split` `"caps": true` in their own model if
they bend these knees past 90°.

- [ ] Copy the shared assets from `main` at #602's commit or later (`misc/shared-assets.sh copy
      <commit>`).
- [ ] Check in the game that zombies and skeletons look the same walking, jumping and riding.
