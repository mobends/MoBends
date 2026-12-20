# Mo' Bends Compat+

This pack is reserved for custom animations for other mods. It's empty and unpublished.

Mo' Bends already follows the parts of the player that Player Animation Library animates
on Minecraft 26.x. The [built-in extension](../../src/main/resources/assets/mobends_pal/bends/animators/player.json)
uses `core:vanilla_pose` for each part independently. A one-arm emote leaves the walk intact.

Add an animation here when a mod needs a custom pose or movement beyond what its vanilla
model provides. Use `core:mod_loaded` or `core:mod_version` to load it only where it applies.
