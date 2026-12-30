---
title: Sharing your pack
description: Understand what servers let resource packs do, test your pack before sharing it, and decode common load errors.
section: kumo-tutorials
order: 14
devOnly: true
---

## What servers allow

An animation can be a cheat: a model drawn far from its hitbox, or made invisible or giant. So a
server decides what the resource packs its players enable may do. By default (`LIMITED`):

- rotations are free;
- offsets and scales are held close to what Mo' Bends' own animation gives each part;
- custom model definitions are refused.

So a wave extension works exactly as written, while a pack that tries to move a player's body three
blocks away is held near where it should be. A server can also allow everything, or nothing.

Two things to remember:

- **Singleplayer has no limits.** What works there may be limited on a server.
- **A server without Mo' Bends uses the default**, `LIMITED`.

[Server configuration](../../configuration/server.md) has the policies, the limits and what counts as
trusted; [Resource pack limits](../reference/resource-pack-limits.md) has the exact rules.

## Model definitions need trust

On a server that limits resource packs, a type of yours that names your own model definition is
ignored as a whole. If your pack adds a new mob (see
[Animating a new mob](animating-a-new-mob.md)), it only works on servers when it
ships as a mod or as the server's resource pack.

## Testing checklist

Before you share your pack:

1. **Load cleanly.** Press **Refresh Animations** in the Mo' Bends menu and check the chat and the
   game log for Mo' Bends errors. A broken animator means the entity doesn't animate; a broken
   extension is left out with a message.
2. **Test without other packs.** Then with them, if people will combine yours with others.
   Extensions stack: the user orders them in the Mo' Bends menu (**G** → **Settings** → **Extensions**).
3. **Test left-handed** (Options → Skin Customization → Main Hand) if anything is side-specific.
4. **Test baby mobs** if you animate a mob with babies.
5. **Test on a server** with the default `LIMITED` policy if you move parts or the whole model.
6. **Leave `debug` off** on raycasts and step searches.
7. **Name everything with your namespace** (`mypack:...`), so your ids never collide with another pack's.
8. **Describe it with `@comment`s.** Others will learn from your files, just as you learned from
   Mo' Bends' own (`assets/mobends/bends/animators/` in the mod's jar).

## Common load errors

KUMO's errors name the file and say what's wrong. Here's what the common ones mean:

| The error is about...                                        | Usually because...                                                                                                      | Fix                                                                          |
| ------------------------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------- |
| a missing or different `formatVersion`                       | the file has none, or was written for another version                                                                   | add `"formatVersion": 2`                                                     |
| a key the object doesn't take                                | a typo (`"transitonDuration"`), or a key in the wrong place (`"pose"` directly on a node instead of inside `core:pose`) | check the spelling and the [Reference](../reference/conventions.md)          |
| an object with more than one key that doesn't start with `@` | an item with two types, or a modifier written without its `@` (`"space"` instead of `"@space"`)                         | one item per object; prefix modifiers with `@`                               |
| an upper-case value (`"PRE"`, `"X"`)                         | fixed values are lower case                                                                                             | `"pre"`, `"x"`                                                               |
| an unknown name                                              | a misspelt built-in, or a definition its scope doesn't declare (`layer.combo` when only the node declares it)           | check [Built-in values](../reference/built-ins.md) and where you declared it |
| a number where a boolean goes, or the reverse                | `"@when": "entityLimbSwing"`                                                                                            | compare: `{"gt": ["entityLimbSwing", 0]}`                                    |
| mixing numbers and doubles                                   | `{"add": ["entityWorldX", "entityLimbSwing"]}`                                                                          | convert with `toFloat` / `toDouble`                                          |
| an operation's argument                                      | `'core:holds_item' argument 1 (hand) must be one of main_hand, off_hand, got 'left_hand'`                               | use one of the listed values                                                 |
| `@mirror` / `@swapSides` without a rule                      | the layer has no `mirror` rule                                                                                          | add one to the layer                                                         |
| `field` outside a model definition                           | animators may only read `entity.` names                                                                                 | declare the value in the model definition's `@define`                        |
| a definition that depends on itself                          | two definitions read each other in a loop                                                                               | break the loop with a `state`                                                |
| setting a state you may not                                  | a resource pack's file setting a trusted file's state, or a scope setting an inner scope's state                        | declare the state in your own file, in the right scope                       |
| an extension reading an unknown `entity.` name               | the mob's model definition doesn't declare it                                                                           | only use names that mob provides                                             |

## Where to go from here

You've seen every part of KUMO: extensions, poses, expressions, selectors, state, clips,
sequences, mirroring, smoothing, types, model definitions and the world. The
[Reference](../reference/conventions.md) describes each of them precisely, down to every
field and default. Mo' Bends' own animators are the best examples there are: `biped.json` and
`player.json` use nearly everything.

Happy bending!
