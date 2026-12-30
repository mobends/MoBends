---
title: Choosing the node
description: Selectors, connections, transitions, entering machines, and the order of a frame's decisions.
section: kumo-reference
order: 5
devOnly: true
---

Most of what a layer does is pick one node out of many by the entity's state, in an order of
priority: asleep beats riding beats swimming beats jumping beats walking. A layer says so with a
**selector**, a decision tree of conditions. What depends on where the layer is coming from (a
combo's next move, a jump starting over, a clip that has to finish first) goes in
**connections**. Nodes that belong together are grouped in a **machine**, which has a selector and
connections of its own.

```json
{
  "@define": {
    "jumping": {
      "live": {
        "or": [
          { "not": ["entityIsOnGround"] },
          { "lt": ["entityTicksAfterTouchdown", 1] }
        ]
      }
    }
  },
  "select": [
    { "when": "entityIsSleeping", "then": "sleeping" },
    {
      "when": "layer.jumping",
      "then": [
        { "when": { "core:is_flying": [] }, "then": "flying" },
        { "then": "jump" }
      ]
    },
    { "when": "entityIsStandingStill", "then": "stand" },
    { "then": "walk", "transitionDuration": 4 }
  ],
  "nodes": {
    "stand": { "core:pose": { "pose": [] } },
    "walk": { "core:pose": { "pose": [] } },
    "jump": { "core:pose": { "pose": [] } },
    "flying": { "core:pose": { "pose": [] } },
    "sleeping": { "core:pose": { "pose": [] } }
  }
}
```

## Selectors

`select` is an ordered list of **branches**.

| Branch key           | Default                                         | Meaning                                                  |
| -------------------- | ----------------------------------------------- | -------------------------------------------------------- |
| `when`               | always holds                                    | A condition                                              |
| `then`               | required                                        | A node or machine name, or a list of branches of its own |
| `transitionDuration` | the enclosing branch's, else 0                  | Crossfade length in ticks                                |
| `transitionEasing`   | the enclosing branch's, else `ease_in_out_quad` | [Easing](#transitions)                                   |
| `do`                 | none                                            | A statement list run when the branch moves the layer     |

- **The first branch whose `when` holds is taken.** A list in its `then` is chosen from the same
  way.
- **A taken branch decides inside it.** If nothing in its list holds, the selector chooses
  nothing, rather than going on to the branches after it. So a branch never has to repeat the
  conditions of the branches before it, and those after it only apply when the ones before don't.
- **Leading to where the layer already is** (the node, or the machine it is in), the layer stays.
- **Leading somewhere else**, the layer goes there.
- **Choosing nothing**, the layer stays too. Give every branch a `when` to let a node hold on until one
  of the branches applies: the iron golem walks from 0.02 blocks a tick and stops under 0.01; in
  between it keeps doing what it was doing.
- In a nested list, branches inside take the transition of their enclosing branches unless they
  have their own. `do` lists add up, the enclosing ones first.
- A selector only names the members of its own machine: for a layer, its nodes and machines, not
  those inside its machines.

## Connections

Connections are the ways out that depend on where the layer is. A node's `@connections` lead out
of that node, a machine's out of any node inside it, and a layer's out of any of its nodes.

```json
{
  "when": "machine.attacked",
  "then": "slash_down",
  "transitionDuration": 0,
  "transitionEasing": "ease_in_out_quad",
  "do": [{ "set": ["machine.combo", 2] }]
}
```

| Key                  | Default            | Meaning                                                                                |
| -------------------- | ------------------ | -------------------------------------------------------------------------------------- |
| `when`               |                    | The condition                                                                          |
| `then`               |                    | Any node or machine of the layer. A machine is [entered](#entering-a-layer-or-machine) |
| `transitionDuration` | `0`                | Crossfade length in ticks                                                              |
| `transitionEasing`   | `ease_in_out_quad` | [Easing](#transitions)                                                                 |
| `do`                 | none               | A statement list run when the connection fires, before the scopes it enters start      |

A connection to where the layer already is starts that node over (a jump bouncing into another
jump). One into a machine that's running (the layer is in it, or one of its nodes still fades out)
leaves it first, with every machine inside it, and enters it afresh.

## Transitions

`transitionDuration` (ticks) crossfades from the old node to the new one. An interrupted
crossfade keeps running: the nodes fading out stay live until they have faded (see
[Nodes](nodes.md#interrupted-crossfades-stay-live)).

| `transitionEasing`  | Curve over the fade, t from 0 to 1 |
| ------------------- | ---------------------------------- |
| `linear`            | t                                  |
| `ease_in_quad`      | slow start (t²)                    |
| `ease_out_quad`     | slow end                           |
| `ease_in_out_quad`  | slow start and end (default)       |
| `ease_in_cubic`     | slower start (t³)                  |
| `ease_out_cubic`    | slower end                         |
| `ease_in_out_cubic` | slower start and end               |

The old names `ease_in`, `ease_out`, `ease_in_out` and `exponential` are refused.

Where one side of a crossfade poses a bone absolutely and the other only relatively (`pre` /
`post`), the relative one is first resolved against the layers below, so both are
blended as absolute values. What one side poses and the other doesn't is faded against what lies
beneath the layer: a full rotation, offset, position or scale as the layers below have it (or rest), a
relative one as nothing. That is how fading into or out of a
[`core:fallthrough`](nodes.md#corefallthrough) node shows the layers below.

## Entering a layer or machine

A layer or machine is entered the same way whether the layer is starting or a branch or a
connection leads into it:

1. Its scope is created: its definitions take their values and its `enter` list runs.
2. The conditions of its selector and connections start over (edge triggers note their current
   value).
3. Its selector chooses where it goes. Where it chooses nothing, its `defaultOnEntry` does: one of
   its own nodes or machines, by default the first node it declares (its first machine if it has
   no nodes).
4. A machine it goes to is entered the same way, down to a node.

### The first frame

A layer is entered when it starts, on the animator's first frame (where its `@when` doesn't hold,
it is left again at once), and again whenever its `@when` holds after it faded out. That is the frame's decision, and there is nothing to crossfade from: a branch's
`transitionDuration` and `transitionEasing` don't apply there, its `do` does. The node's
connections, and the selectors again, are checked from the next frame on.

So `defaultOnEntry` only matters where the selectors choose nothing. To open on a node the
selector wouldn't choose (an intro), give it a branch of its own, first, and connections out of
it.

## Every frame

Every frame but the one the layer starts on, before the layer is posed (so a change shows on the
frame it happens):

1. **Selectors**, of the layer and of every machine the current node is in, from the layer
   inwards. The first that leads somewhere else than where the layer is wins. An outer selector
   decides between machines, an inner one between what is inside one.
2. If none did, **connections**: the node's, then those of the machines around it, from the
   innermost out to the layer's. The first one met fires.

Every condition of those selectors and connections is evaluated every frame, whatever is chosen,
so edge triggers such as `decreased` stay fresh. Nothing short-circuits.

When a branch or a connection leads into a machine, the transition (duration and easing) is that
of the branch or the connection. What runs, in order:

1. the `exit` lists of what the transition disposes of at once, innermost first: without a
   crossfade, the nodes fading out, the node left and the machines it leaves; and the machines it
   enters again (a [connection](#connections) can lead back into one the layer is in, and a node of
   one the layer left may still fade out);
2. the transition's own `do`;
3. on the way in, each machine entered, from the outermost in: its definitions and `enter` list,
   then its selector, whose branch runs its `do`;
4. last, the node entered: its definitions and `enter` list, then its
   [`enterPose`](nodes.md#corepose).

Each selector sees what ran before it. A node entered this frame poses this frame.

## Following another layer's choice

A layer never reads another layer's node. It reads a definition:

- **A choice without memory** (a function of the frame's state, such as a selector whose every
  list ends with a branch that always holds) is a live definition both layers read: the choosing
  layer's selector, and every layer that follows it. The player's upper-body layers follow its
  locomotion through `animator.standing`, `animator.walking` and `animator.sprinting`.
- **A choice with memory** (a selector that holds its node in a dead band, connections, timers) is
  a state the choosing layer publishes, set in the `enter` lists of its nodes (not their `exit`
  lists, which run only when a crossfade ends): the iron golem's `animator.inJump`.

## Edge triggers and entering

`decreased`, `rose` and `fell` start over when what they are written on is entered:

| Written in                                                                       | Starts over when                                    |
| -------------------------------------------------------------------------------- | --------------------------------------------------- |
| a node's connections, items (their `@when`s and fields), the layer's mirror rule | the node is entered                                 |
| a machine's selector and connections                                             | the machine is entered, before its selector chooses |
| a layer's selector and connections                                               | the layer is entered: when it starts, and when it comes back with its `@when` |
| a layer's `@when`                                                                | the layer starts, on the animator's first frame. It's evaluated every frame from then on, so it keeps its memory while the layer is out |
