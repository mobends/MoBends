---
title: Introduction to KUMO
description: What the KUMO animation system is, how its files fit together, and how to set up a resource pack to experiment in.
section: kumo-tutorials
order: 1
devOnly: true
---

## What is KUMO?

KUMO is the animation engine inside Mo' Bends. Every animated entity, from the player to a spider,
is driven by an **animator**: a JSON file that says, every frame, where each bone of the model
should be. There is no hand-written animation code per mob. Everything you see in game is data
that you can read, copy and change.

One idea runs through all of it: **the animator only sets targets**. It says "the right arm should
be raised 90°", and the bone then _moves towards_ that target over its own time (its smoothing). That
is why Mo' Bends motion looks smooth even when an animator switches abruptly from one pose to
another. You will learn to control that smoothing later, in
[Smoothing and snapping](smoothing.md).

## The pieces

Everything lives in the `assets/<namespace>/bends/` folder of a mod or a resource pack. The
namespace is any lower-case name you choose for your pack (for example `mypack`).

| Folder              | What it holds                                                      | You'll use it to...                              |
| ------------------- | ------------------------------------------------------------------ | ------------------------------------------------ |
| `bends/animators/`  | Animators: layers of nodes that pose the bones                     | describe how something moves                     |
| `bends/animations/` | Clips: keyframed animations exported from a tool                   | play hand-made motion                            |
| `bends/extensions/` | Extensions: "add these layers on top of that mob's animator"       | change part of an existing animation             |
| `bends/types/`      | Entity types: "entities matching this get that model and animator" | replace an animation entirely, for some entities |
| `bends/models/`     | Model definitions: how a vanilla model is cut into bendable bones  | make a new mob animatable                        |

You don't need all of them. The most common thing to make is an **extension**, which needs only
two small files: the extension and its animator. That is what the next tutorial builds.

## Setting up a resource pack

1. Open your Minecraft folder and go into `resourcepacks`.
2. Create a folder for your pack, for example `my-bends-pack`.
3. Inside it, create `pack.mcmeta`:

   ```json
   {
     "pack": {
       "pack_format": 3,
       "description": "My Mo' Bends experiments"
     }
   }
   ```

   `pack_format` is your Minecraft version's resource pack format: 3 for 1.12.2, 15 for 1.20.1, 34
   for 1.21.1. 26.x takes a range in its place: `"min_format": 84, "max_format": 97` is 26.1 to 26.3.
   A pack made for another version still loads, after a warning, but 1.21.1 and older don't list one
   that has only a range.

4. Create the folders `assets/mypack/bends/animators` and `assets/mypack/bends/extensions`.

Your pack now looks like this:

```text
my-bends-pack/
├── pack.mcmeta
└── assets/
    └── mypack/
        └── bends/
            ├── animators/
            └── extensions/
```

5. Start the game, open **Options → Resource Packs** and enable your pack.

## The edit-reload loop

You don't need to restart the game to see changes:

- Press **G** to open the Mo' Bends menu, and click **Refresh Animations** in its bottom-left corner to
  reload every animation (types, extensions, animators, clips and model definitions). Edit a
  file, save it, refresh, look.
- The menu's **Settings** turn each type of mob on or off, order types and extensions, and set
  options (see [Client configuration](../../configuration/client.md)).

In singleplayer, resource packs can do anything. On a multiplayer server, the server decides how
much your pack may move models; see [Sharing your pack](sharing-your-pack.md).

## When something goes wrong

KUMO checks your files thoroughly when they load, and it is strict on purpose:

- **Every file needs `"formatVersion": 2`.** A file without it, or for another version, is refused
  with a message saying so.
- **A key an object doesn't take is an error.** A typo such as `"tranistionDuration"` never passes
  silently. The one key every object accepts is `"@comment"`, a note the engine ignores. Use it
  freely to explain your files.
- **Values are type-checked.** Putting a number where a condition goes, or a condition where a
  number goes, is reported with the reason.

When an animator fails to load, the error is shown once, in chat and in the game log, and the entity
simply doesn't animate. A broken extension is left out with an error shown the same way, while the
mob's own animation and other extensions keep working. So when your change seems to do nothing,
check the chat and the log first.

## How to read these tutorials

Each tutorial adds one concept and ends with something you can see in game. The
[Reference](../reference/conventions.md) describes every key and value in detail. Keep it
open next to you when you start writing your own animators.

**Next:** [Your first extension](first-extension.md)
