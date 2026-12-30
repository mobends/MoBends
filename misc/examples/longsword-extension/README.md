# Example: a longsword

A resource pack with one extension (`mobends_longsword:longsword`) on the built-in player type
(`mobends:player`): a diamond sword is swung as a longsword, with both hands on the grip. Every
other sword keeps Mo' Bends' own combo, so the two are easy to compare.

* `assets/mobends_longsword/bends/extensions/longsword.json`: the extension.
* `assets/mobends_longsword/bends/animators/longsword.json`: one layer with three nodes. `swing`
  plays the clip from each attack on, `guard` holds its last frame while the player stands, for the
  rest of three seconds, and `through` (a `core:fallthrough`) shows the player's own animation.
  Using an item, swimming, climbing, crawling and the like turn the layer off.
* `assets/mobends_longsword/bends/animations/longsword_swing.json`: the swing, as posed for the whole
  body.
* `assets/mobends_longsword/bends/animations/longsword_swing_moving.json`: the body and head of the
  same swing for a player on the move, whose legs keep walking. The turn of the hips (`root`) is in
  the body's track here.

To give the swing to other items, change `longsword` in the animator's `@define`:

```json
"live": {"or": [
  {"core:holds_item": ["main_hand", "minecraft:diamond_sword"]},
  {"core:holds_item": ["main_hand", "minecraft:netherite_sword"]}
]}
```

To try it, copy or link this folder into the game's `resourcepacks` folder and enable it. In third
person, attack with a diamond sword, then with an iron one.
