---
title: Sharing your pack
description: Understand what servers let resource packs do, test your pack before sharing it, and decode common load errors.
section: kumo-tutorials
order: 14
devOnly: true
---

## Trusted and untrusted content

Anyone can install a resource pack, and an animation can be a cheat: a model drawn far from its
hitbox, or made invisible or giant. So Mo' Bends sorts content into two kinds:

- **Trusted**: Mo' Bends itself, other mods, vanilla, the **server's own** resource pack, and
  resource packs signed by Mo' Bends (such as the Legacy Mo' Bends pack).
- **Untrusted**: anything a resource pack the player enabled supplies, including its version of
  a trusted file (if your pack replaces `mobends:bends/animators/player.json`, that copy is
  untrusted).

## What servers allow

A server with Mo' Bends decides what untrusted content may do, and tells each player when they join:

| Policy                  | What your resource pack can do                                                                       |
| ----------------------- | ---------------------------------------------------------------------------------------------------- |
| `ALLOW`                 | everything, as freely as a mod                                                                       |
| `LIMITED` (the default) | animate, but offsets stay close to the trusted animation's, and custom model definitions are refused |
| `DENY`                  | nothing: untrusted types and extensions are ignored, trusted versions of files are used              |

Under `LIMITED`, after the trusted layers have posed, Mo' Bends notes the pose. After the untrusted
layers (an extension's, say), it brings every part's offset back within **4 model units**
(`maxPartOffset`) and the whole model's offset within **16 model units** (`maxBodyOffset`) of
where the trusted animation put them, and every part's scale within a factor of **1.5**
(`maxPartScale`). Rotations are free. So a wave extension works exactly as
written, while a pack that tries to move a player's body three blocks away is held near where it
should be.

Server owners set these in the server's `mobends-server.json` (`mobends.cfg` on 1.12.2); see
[Server configuration](../../configuration/server.md).

Two things to remember:

- **Singleplayer is always `ALLOW`.** What works in singleplayer may be limited on a server.
- **A server without Mo' Bends never answers**, so its players get the defaults: `LIMITED`, 4 and 16.

## Model definitions need trust

Custom geometry is the riskiest thing a pack can add. Under `LIMITED` and `DENY`, a type from a
resource pack that names a model definition is ignored as a whole, and a pack's version of a
trusted definition is skipped. If your pack adds a new mob (see
[Animating a new mob](animating-a-new-mob.md)), it only works on servers when it
ships as a mod or as the server's resource pack.

## Testing checklist

Before you share your pack:

1. **Load cleanly.** Press **Refresh** in the Mo' Bends menu and check the game log for Mo' Bends errors. A broken animator means
   the entity doesn't animate; a broken extension is left out with a message.
2. **Test without other packs.** Then with them, if people will combine yours with others.
   Extensions stack: the user orders them in the Mo' Bends menu (**G** → Extensions).
3. **Test left-handed** (Options → Skin Customization → Main Hand) if anything is side-specific.
4. **Test baby mobs** if you animate a mob with babies.
5. **Test on a server** with the default `LIMITED` policy if you move parts or the whole model.
6. **Leave `debug` off** on raycasts and step searches.
7. **Name everything with your namespace** (`mypack:...`), so your ids never collide with another pack's.
8. **Describe it with `@comment`s.** Others will learn from your files, just as you learned from
   Mo' Bends' own (`assets/mobends/bends/animators/` in the mod's jar).

## Common load errors

KUMO's errors name the file and say what's wrong. Here's what the common ones mean:

| The error is about...                                        | Usually because...                                                                                                      | Fix                                                                               |
| ------------------------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------- |
| a missing or different `formatVersion`                       | the file has none, or was written for another version                                                                   | add `"formatVersion": 2`                                                          |
| a key the object doesn't take                                | a typo (`"transitonDuration"`), or a key in the wrong place (`"pose"` directly on a node instead of inside `core:pose`) | check the spelling and the [Reference](../reference/conventions.md)          |
| an object with more than one key that doesn't start with `@` | an item with two types, or a modifier written without its `@` (`"space"` instead of `"@space"`)                         | one item per object; prefix modifiers with `@`                                    |
| an upper-case value (`"PRE"`, `"X"`)                         | fixed values are lower case                                                                                             | `"pre"`, `"x"`                                                                    |
| an unknown name                                              | a misspelt built-in, or a definition its scope doesn't declare (`layer.combo` when only the node declares it)           | check [Built-in values](../reference/built-ins.md) and where you declared it |
| a number where a boolean goes, or the reverse                | `"@when": "entityLimbSwing"`                                                                                            | compare: `{"gt": ["entityLimbSwing", 0]}`                                         |
| mixing numbers and doubles                                   | `{"add": ["entityWorldX", "entityLimbSwing"]}`                                                                          | convert with `toFloat` / `toDouble`                                               |
| an operation's argument                                      | `'core:holds_item' argument 1 (hand) must be one of main_hand, off_hand, got 'left_hand'`                               | use one of the listed values                                                      |
| `@mirror` / `@swapSides` without a rule                      | the layer has no `mirror` rule                                                                                          | add one to the layer                                                              |
| `field` outside a model definition                           | animators may only read `entity.` names                                                                                 | declare the value in the model definition's `@define`                             |
| a definition that depends on itself                          | two definitions read each other in a loop                                                                               | break the loop with a `state`                                                     |
| setting a state you may not                                  | a resource pack's file setting a trusted file's state, or a scope setting an inner scope's state                        | declare the state in your own file, in the right scope                            |
| an extension reading an unknown `entity.` name               | the mob's model definition doesn't declare it                                                                           | only use names that mob provides                                                  |

## Where to go from here

You've seen every part of KUMO: extensions, poses, expressions, selectors, state, clips,
sequences, mirroring, smoothing, types, model definitions and the world. The
[Reference](../reference/conventions.md) describes each of them precisely, down to every
field and default. Mo' Bends' own animators are the best examples there are: `biped.json` and
`player.json` use nearly everything.

Happy bending!
