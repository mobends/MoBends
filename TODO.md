# TODO

What's here is only for Minecraft 1.12.2. Plans for Mo' Bends as a whole, the engine and the other versions are in
[`main`'s TODO.md](https://github.com/mobends/MoBends/blob/main/TODO.md).

## Keeping up with `main`

This branch doesn't merge from `main`, so whatever `main` changes that this branch has to follow
comes here as steps: a release of `core` to build with, a change to the shared asset format, an asset
changed on `main` (this branch keeps its own copy of `assets/mobends/bends/`), a new definition or
animator key, goldens the lab has to re-record. Every pull request on `main` that makes such a change
comes with a pull request here that adds its steps below, under the `main` PR's number (see
CONTRIBUTING.md, *Branches*). Steps that need a new `core` wait for its release; the others can be
done right away. Once a group is done and merged here, delete it.

### #602: The skeleton's and zombie's knees are open

`main` no longer draws the faces closing the cut at these knees, as they never bend far enough to show
them (70° at most, and it takes more than 90°). The player's stay closed: they reach 108° on ladders.
Nothing looks different, and no golden moves.

- [ ] Remove `"caps": true` from the legs in `models/skeleton.json` and `models/zombie.json`, and in the
      Legacy pack's `models/zombie.json`.
- [ ] `LayerCopyGeometryTest` (`theStraysClothesAreOpenAtTheKnees`) expects the skeleton's own knees to
      be closed. Set `split.caps` on both legs of the definition it reads, and use that definition for
      the clothes too, so it still checks that clothes stay open over closed knees.
- [ ] In CHANGELOG.md, tell pack authors to give the legs' `split` `"caps": true` in their own model if
      they bend these knees past 90°.
- [ ] Check in the game that zombies and skeletons look the same walking, jumping and riding.
