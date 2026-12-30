# Example: a longsword

A resource pack with one extension (`mobends_longsword:longsword`) on the built-in player type
(`mobends:player`): a diamond sword is swung as a longsword, with both hands on the grip, in a combo
of three. Every other sword keeps Mo' Bends' own combo, so the two are easy to compare.

1. A swing from low on the right, across to the left.
2. The blade pivots over to the right, and slashes down to low on the left.
3. A lunge, stabbing ahead.

* `assets/mobends_longsword/bends/extensions/longsword.json`: the extension.
* `assets/mobends_longsword/bends/animators/longsword.json`: one layer. Its `combo` state says which
  swing the next attack makes. Each swing has a `guard_` node, which holds its last frame while the
  player stands, until three and a half seconds after the attack; then the combo starts over. `through` (a
  `core:fallthrough`) shows the player's own animation. Using an item, swimming, climbing, crawling
  and the like turn the layer off.
* `assets/mobends_longsword/bends/animations/longsword_swing_1.json`, `longsword_swing_2.json` and
  `longsword_lunge.json`: the swings, as posed for the whole body. Each starts where the one before
  it ends.
* The same names with `_moving`: the body of each swing for a player on the move, whose legs keep
  walking. The turn of the hips (`root`) is in the body's track there.

To give the combo to other items, change `longsword` in the animator's `@define`:

```json
"live": {"or": [
  {"core:holds_item": ["main_hand", "minecraft:diamond_sword"]},
  {"core:holds_item": ["main_hand", "minecraft:netherite_sword"]}
]}
```

To try it, copy or link this folder into the game's `resourcepacks` folder and enable it. In third
person, attack three times with a diamond sword, then with an iron one.
