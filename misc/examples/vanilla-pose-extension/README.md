# Example: Player Animation Library's poses, bent

Mo' Bends already follows individual bones controlled by PAL on 26.x. This example overrides
the whole pose and adds bends. Put it above `mobends_pal:player` in the player's extension
order to see the added bends.

A resource pack with one extension (`mobends_vanilla_pose:vanilla_pose`) on the built-in player
type (`mobends:player`): while Player Animation Library (PAL) plays something on a player (Better
Combat's attacks and its weapons' idle poses, an emote), Mo' Bends draws the player in the pose PAL
gives the vanilla model, with elbows and knees bent on top of it. Out of PAL's animations, Mo' Bends
animates them as usual.

* `assets/mobends_vanilla_pose/bends/extensions/vanilla_pose.json`: the extension.
* `assets/mobends_vanilla_pose/bends/animators/vanilla_pose.json`: one layer whose `@when` is
  `mobends:compat_pal_animation_playing` and whose only node is a `core:vanilla_pose` node. The
  node takes every bone the vanilla model poses from it, and its own items bend the forearms and
  the shins, which the vanilla model draws straight. It fades in and out over 2 ticks.

Compare `misc/examples/vanilla-swim-extension`, whose `core:vanilla` node hands the player to the
vanilla model altogether: no bends, and no blending.

To try it on 26.x, copy this folder into the game's `resourcepacks` folder and enable it.
`./gradlew :26.3-fabric:runClient -PbetterCombat` includes Better Combat and PAL.

On 1.20.1 and 1.21.1, `core:vanilla_pose` works but the PAL condition always returns false.
To try the same pose without PAL, change the layer's condition in your copy of
`animators/vanilla_pose.json` to `"@when": "entityIsSneaking"`. In third person, hold Sneak
to see the vanilla crouch with bent elbows and knees. Release it to blend back into the walk.
