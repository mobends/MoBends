---
title: Resource pack limits
description: How each file and layer is judged, and exactly what a server's policy does to a resource pack's animation.
section: kumo-reference
order: 16
devOnly: true
---

A server decides what players' resource packs may do to animation. [Server
configuration](../../configuration/server.md) says why, which content is
[trusted](../../configuration/server.md#trusted-and-untrusted-content), what the settings are, and when
they [reach the players](../../configuration/server.md#how-players-get-the-rules). This page has the
exact rules, for writing files.

## Trust

What is judged:

- **A layer** is untrusted when the file declaring it is (an animator's own layers; a parent's,
  through `extends`, are judged by the parent's file), or when any clip its nodes play is.
- **A model definition** is untrusted when it, or any definition in its `extends` chain, is.
- **A type or an extension** is judged by its own file.
- **A pack signed by Mo' Bends** is trusted for the animators, clips and model definitions its
  signature lists, as long as they weren't changed. Its type and extension files count as any
  resource pack's.
- **State.** An untrusted file may only set (or have its drivers write) a state an untrusted file
  declares, so it can't steer the trusted layers.

## `LIMITED`

- Every untrusted layer is limited.
- After the trusted layers, the pose is noted. After the untrusted ones, every part's offset and the
  positions of `root` and `center` are brought back to within `maxPartOffset` / `maxBodyOffset` of
  what the trusted layers gave them this frame (rest where they didn't write them). So an extension
  moves a swimming player's arm a little, not the swim, and an untrusted animator on its own is held
  near the rest position.
- Every part's scale, on each axis, is brought back within a factor of `maxPartScale` (up or down)
  of what the trusted layers gave it this frame (one where they didn't), keeping the trusted
  scale's sign. A part can't be scaled to nothing, turned inside out or blown up to cover the
  screen. A part carries its children, so a child scaled along with its parent can reach the
  product of their factors.
- An offset axis or a scale that isn't a finite number goes back to the trusted one, and a rotation
  that isn't goes to rest, so no part can be made to vanish.
- Rotations are otherwise free.
- Model definitions (geometry) come only from trusted sources. An untrusted type that names one is
  ignored as a whole (so it can't replace a trusted type with the same id, and its animator never
  runs on a model it wasn't made for), and a resource pack's version of a trusted definition is
  skipped for the trusted one.

## `DENY`

Untrusted types and extensions are ignored, and for every animator, clip and model definition the
trusted version is loaded. If there is none, it fails to load, with a warning.

## Writing for limited servers

- Keep offsets small. Rotations are free, so most motion survives; whole-body moves (a jump, a
  bounce through `root`) are clamped to `maxBodyOffset` from the trusted pose.
- Don't rely on a custom model definition from a resource pack: it is refused under `LIMITED` and
  `DENY`. Ship models in a mod or the server's resource pack.
- Test with the policy your players will meet: joining a server without Mo' Bends gives `LIMITED`.
