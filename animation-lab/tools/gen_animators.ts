#!/usr/bin/env bun
/**
 * Generates the animator JSON files (biped, skeleton, pig zombie, player, squid, spider and
 * most of the mobs described by model definitions) and the hand-authored clips they use. The iron
 * golem's, the creeper's and the villager's animators and clips, and the cow's, the zombie's and the
 * zombie villager's animators, are edited by hand instead.
 *
 * The animators are plain data; this script only spares us from writing the shared structure by
 * hand and from computing the quaternions of hand-authored constant poses. Run it through
 * `gradle generateAnimators` (or directly with the mod's resources dir as the argument).
 */
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { pretty } from "./kumo_format";

// Animator data is schemaless JSON built up and patched in place, like the files it becomes.
// eslint-disable-next-line @typescript-eslint/no-explicit-any
type Obj = { [key: string]: any };
type Axis = "X" | "Y" | "Z";
type Quaternion = number[];

const RES = process.argv[2] ?? join(import.meta.dir, "..", "..", "src", "main", "resources");
const ANIM = join(RES, "assets", "mobends", "bends", "animators");
const CLIPS = join(RES, "assets", "mobends", "bends", "animations");
mkdirSync(ANIM, { recursive: true });

const radians = (deg: number) => deg * (Math.PI / 180);
const degrees = (rad: number) => rad * (180 / Math.PI);
const range = (n: number, start = 0) => Array.from({ length: n - start }, (_, i) => start + i);
const round7 = (v: number) => Math.round(v * 1e7) / 1e7;
/** Floored modulo: the result takes the divisor's sign. */
const mod = (a: number, b: number) => ((a % b) + b) % b;

function clipKey(folder: string, name: string): string {
  return `mobends:bends/animations/${folder}/${name}.json`;
}

function writeClip(path: string, data: Obj): void {
  mkdirSync(dirname(path), { recursive: true });
  writeFileSync(path, JSON.stringify({ formatVersion: 2, ...data }));
}

// ---- condition helpers ----------------------------------------------------------------------
/** A condition: a boolean expression, or a boolean name. */
type Cond = Obj | string;
const COMPARISONS: Record<string, string> = { "<": "lt", "<=": "le", ">": "gt", ">=": "ge", "==": "eq", "!=": "ne" };
const cmp = (left: string | number | Obj, op: string, right: string | number | Obj): Obj => ({ [COMPARISONS[op]]: [left, right] });
/** A boolean name: a built-in (entityIsOnGround, ...), a definition (animator.jumping), or a state of the subject. */
const state = (s: string): Cond => s;
const AND = (...conditions: Cond[]): Obj => ({ and: conditions });
const OR = (...conditions: Cond[]): Obj => ({ or: conditions });
const NOT = (condition: Cond): Obj => ({ not: [condition] });

/**
 * When a selector chooses `target`: its branch's condition, the conditions of the branches before
 * it at every level negated. A layer that follows another reads this as a definition instead of
 * the other layer's node. It assumes every list ends with a branch that always holds, so the
 * selector always chooses (and the layer's node is a function of the frame's state).
 */
function chooses(branches: Obj[], target: string): Cond | null {
  const alternatives: Cond[] = [];
  const before: Cond[] = [];
  for (const b of branches) {
    const inner = Array.isArray(b.then) ? chooses(b.then, target) : b.then === target ? true : null;
    if (inner !== null) {
      const parts: Cond[] = before.map((c) => NOT(c));
      if (b.when !== undefined) parts.push(b.when);
      if (inner !== true) parts.push(inner);
      alternatives.push(parts.length === 1 ? parts[0] : AND(...parts));
    }
    if (b.when === undefined) break;
    before.push(b.when);
  }
  return alternatives.length === 0 ? null : alternatives.length === 1 ? alternatives[0] : OR(...alternatives);
}

// ---- values ----------------------------------------------------------------------------------
// A value the procedural bits computed as a variable scaled, offset, clamped, eased and shaped, as an
// expression ({"add": [{"mul": ["entityLimbSwing", 0.6662]}, 3.14]}, see docs/guide/kumo/reference/expressions.md),
// keeping the order of operations these steps always had.
type ValueOptions = { scale?: number; offset?: number; min?: number; max?: number; ease?: string; power?: number;
                      clampFirst?: boolean; fn?: string; mul?: number; add?: number };
const EASINGS: { [key: string]: string } = { pow: "pow", ease_in: "easeIn", ease_out: "easeOut", ease_in_out: "easeInOut" };

function value(variable: string | Obj, { scale = 1, offset = 0, min, max, ease, power = 2, clampFirst = false, fn, mul = 1, add = 0 }: ValueOptions = {}): unknown {
  const clamp = (e: unknown): unknown =>
    min !== undefined && max !== undefined ? { clamp: [e, min, max] }
      : min !== undefined ? { max: [e, min] }
      : max !== undefined ? { min: [e, max] }
      : e;
  const affine = (e: unknown): unknown => {
    if (scale !== 1) e = { mul: [e, scale] };
    if (offset !== 0) e = { add: [e, offset] };
    return e;
  };
  let e: unknown = variable;
  if (!ease && !clampFirst) {
    // Scale and offset first, then clamp.
    e = clamp(affine(e));
  } else {
    // Clamp the raw variable, shape it, then scale and offset.
    e = clamp(e);
    if (ease) {
      if (!(ease in EASINGS)) throw new Error("unknown easing " + ease);
      e = { [EASINGS[ease]]: [e, power] };
    }
    e = affine(e);
  }
  if (fn) e = { [fn]: [e] };
  if (mul !== 1) e = { mul: [e, mul] };
  if (add !== 0) e = { add: [e, add] };
  return e;
}

// ---- clip frames: where in a clip it is, in the clip's units (see docs/guide/kumo/reference/clips.md) ----
/** Wraps a frame around the clip, for the clips that loop. */
const looped = (frame: unknown): Obj => ({ mod: [frame, "clipLength"] });
const scaled = (variable: string, scale: number): Obj => ({ mul: [variable, scale] });

// ---- pose items: one key naming what it is, its fields, then its modifiers (docs/guide/kumo/reference/pose-items.md) ----
/** An item's modifiers, written without their "@" ({space: "pre"} is "@space"); "@when" goes first. */
type Mods = { when?: Cond; space?: string; smoothing?: Obj; snap?: boolean; mirror?: boolean; swapSides?: boolean; vectorModes?: Obj };

function item(kind: string, fields: Obj, mods: Mods = {}): Obj {
  const out: Obj = {};
  if (mods.when !== undefined) out["@when"] = mods.when;
  out[kind] = fields;
  for (const [k, v] of Object.entries(mods)) if (k !== "when") out["@" + k] = v;
  return out;
}

/** {"core:clip": {"animationKey": ..., ...fields}} */
const clip = (animationKey: string, fields: Obj = {}, mods: Mods = {}): Obj => item("core:clip", { animationKey, ...fields }, mods);

function withSmoothing(it: Obj, smoothing: Obj): Obj {
  return { ...it, "@smoothing": { ...smoothing } };
}

/** The item, applying while {@code cond} holds. */
function when(it: Obj, cond: Cond): Obj {
  const { "@when": _, ...rest } = it;
  return { "@when": cond, ...rest };
}

const mirrored = (it: Obj): Obj => ({ ...it, "@mirror": true });
const swapped = (it: Obj): Obj => ({ ...it, "@swapSides": true });
const withSnap = (it: Obj): Obj => ({ ...it, "@snap": true });

// ---- nodes and scopes: definitions, statements, connections (docs/guide/kumo/reference/definitions-and-statements.md) ----
const live = (e: unknown): Obj => ({ live: e });
/** A state, {@code initial} when its scope starts; statements and drivers change it. */
const variable = (initial: unknown = 0): Obj => ({ state: initial });
/** {"set": [target, value]}, with its "@when". */
function set(target: string, to: unknown, cond?: Cond): Obj {
  return cond === undefined ? { set: [target, to] } : { "@when": cond, set: [target, to] };
}
/** {"when": ..., "then": ...}: a connection, and the statements it runs when it moves the layer. */
function conn(then: string, cond: Cond, run: Obj[] = []): Obj {
  return run.length ? { when: cond, then, do: run } : { when: cond, then };
}

type Scope = { define?: Obj; on?: Obj; connections?: Obj[] };
/** {"core:pose": {pose, enterPose}}, with its scope's definitions, statement lists and connections. */
function poseNode(pose: Obj[], { enterPose, define, on, connections }: { enterPose?: Obj[] } & Scope = {}): Obj {
  const out: Obj = { "core:pose": enterPose ? { pose, enterPose } : { pose } };
  if (define) out["@define"] = define;
  if (on) out["@on"] = on;
  if (connections) out["@connections"] = connections;
  return out;
}
const poseOf = (node: Obj): Obj[] => node["core:pose"].pose;

// ---- quaternion helpers for hand-authored constant poses -------------------------------------
function axis(a: Axis, deg: number): number[] {
  const h = radians(deg) / 2;
  const [x, y, z] = { X: [1, 0, 0], Y: [0, 1, 0], Z: [0, 0, 1] }[a];
  const s = Math.sin(h);
  return [x * s, y * s, z * s, Math.cos(h)];
}

function mul(a: number[], b: number[]): number[] {
  const [ax, ay, az, aw] = a;
  const [bx, by, bz, bw] = b;
  return [ax * bw + aw * bx + ay * bz - az * by,
          ay * bw + aw * by + az * bx - ax * bz,
          az * bw + aw * bz + ax * by - ay * bx,
          aw * bw - ax * bx - ay * by - az * bz];
}

/** rotate*(a).rotate*(b)... in the procedural order: each call pre-multiplies (q = R * q). */
function rotations(...calls: [Axis, number][]): Quaternion {
  let q = [0, 0, 0, 1];
  for (const [a, deg] of calls) {
    q = mul(axis(a, deg), q);
  }
  return calls.length === 0 ? q : q.map((v) => round7(v));
}

/**
 * A head rotation authored on the body (when the head turned with it), as the head has it now
 * that it doesn't (the bipeds' heads: see their model definitions' inheritRotation).
 */
const onBody = (body: Quaternion, head: Quaternion): Quaternion => mul(body, head).map((v) => round7(v));

/** The entity's own bones: a clip's track of one writes only what its keyframes give (a rotation, a position). */
const ENTITY_BONES = new Set(["root", "center"]);

/** A one-keyframe clip: `bones` turned (a part also put back in place), `vectors` the entity's own bones moved. */
function poseClip(path: string, bones: Record<string, Quaternion>, vectors: Record<string, number[]> = {}): void {
  const data: Obj = { bones: {}, duration: 0 };
  for (const [bone, turn] of Object.entries(bones)) {
    const q = turn.map((v) => round7(v));
    data.bones[bone] = { keyframes: [ENTITY_BONES.has(bone) ? { rotation: q } : { position: [0, 0, 0], rotation: q }] };
  }
  for (const [bone, v] of Object.entries(vectors)) {
    if (bone in data.bones) data.bones[bone].keyframes[0] = { position: v, ...data.bones[bone].keyframes[0] };
    else data.bones[bone] = { keyframes: [{ position: v }] };
  }
  writeClip(path, data);
}

// ---- shared biped locomotion ------------------------------------------------------------------
const B = (n: string) => clipKey("biped", n);
const jumping = OR(NOT(state("entityIsOnGround")), cmp("entityTicksAfterTouchdown", "<", 1));
/** A new jump while still in the air (a bounce): the jump starts over. */
const bounced = AND(cmp("entityPrevTickMotionY", "<", 0), cmp("entityTickMotionY", ">", 0));
/** stand / walk / jump: the layer's selector over the nodes of those names (animator.jumping is the animator's definition). */
const locomotionSelect: Obj[] = [
  { when: "animator.jumping", then: "jump" },
  { when: state("entityIsStandingStill"), then: "stand" },
  { then: "walk" },
];
const limbFrame = looped(scaled("entityLimbSwing", 0.6662));
const headLook: Obj[] = [
  item("core:rotate", { bone: "head", axis: "y", angle: "entityHeadYaw" }, { space: "pre" }),
  item("core:rotate", { bone: "head", axis: "x", angle: "entityHeadPitch" }, { space: "post" }),
];
const kneel = clip(B("kneel"), { frame: "entityTicksAfterTouchdown" }, { when: cmp("entityTicksAfterTouchdown", "<", 1 / 0.15), smoothing: { body: 1 }, vectorModes: { root: "snap" } });
// The entity-level bones and the held items, eased the same in most states.
const entitySmoothing = { root: 3.33, center: 3.33,
                       rightHeldItem: 3.33, leftHeldItem: 3.33 };

const stand: Obj = poseNode([
    // The limbs ease into the stand from whatever left them (a landing, a walk, a stance).
    clip(B("stand"), { frame: looped(scaled("ticks", 0.1)) }, { smoothing: { ...entitySmoothing, body: 1, rightArm: 2.5, leftArm: 2.5, rightForeArm: 3.33, leftForeArm: 3.33,
                rightLeg: 3.33, leftLeg: 3.33, rightForeLeg: 3.33, leftForeLeg: 3.33 }, vectorModes: { root: "slide", center: "slide" } }),
    ...headLook,
    kneel,
  ], { enterPose: [clip(B("stand_enter"), {}, { when: cmp("entityTicksAfterTouchdown", "<", 0.5 / 0.15) })] });
const walk: Obj = poseNode([
    clip(B("walk_base"), { frame: limbFrame }, { smoothing: { ...entitySmoothing, body: 2, head: 2, rightArm: 1.25, leftArm: 1.25, rightForeArm: 1.25, leftForeArm: 1.25,
                 rightLeg: 1, leftLeg: 1, root: [3.33, 1.67, 3.33] }, vectorModes: { root: "retarget", center: "slide" } }),
    clip(B("walk_forelegs"), { frame: limbFrame }, { smoothing: { leftForeLeg: 2, rightForeLeg: 2 } }),
    clip(B("walk_swing"), { frame: limbFrame, weight: "entityLimbSwingAmount" }, { space: "post" }),
    item("core:rotate", { bone: "body", axis: "z", angle: value("entityHeadYaw", { scale: -0.1, min: -10, max: 10 }) }, { space: "pre" }),
    ...headLook,
    kneel,
  ]);
const jump: Obj = poseNode([
    clip(B("jump"), { frame: "entityTicksInAir" }, { smoothing: { ...entitySmoothing, center: { rotation: 1.43 }, body: 5, rightArm: 20, leftArm: 20, rightForeArm: 3.33, leftForeArm: 3.33 }, vectorModes: { root: "slide" } }),
    // The jump clip turns the center but doesn't move it: what moved it before (the ladder) eases back.
    item("core:translate", { bone: "center", x: 0, y: 0, z: 0 }, { space: "override", smoothing: { center: 3.33 } }),
    ...headLook,
    clip(B("jump_moving_base"), { frame: limbFrame }, { when: NOT(state("entityIsStandingStill")), smoothing: { rightLeg: 1, leftLeg: 1, leftForeArm: 3.33, rightForeArm: 3.33 } }),
    clip(B("jump_moving_forelegs"), { frame: limbFrame }, { when: NOT(state("entityIsStandingStill")), smoothing: { leftForeLeg: 3.33, rightForeLeg: 3.33 } }),
    clip(B("jump_moving_swing"), { frame: limbFrame, weight: "entityLimbSwingAmount" }, { space: "post", when: NOT(state("entityIsStandingStill")) }),
    clip(B("jump_still"), {}, { when: state("entityIsStandingStill"), smoothing: { rightLeg: 3.33, leftLeg: 3.33, rightForeLeg: 3.33, leftForeLeg: 3.33 } }),
  ], { enterPose: [clip(B("jump_enter"))], connections: [conn("jump", "animator.bounced")] });

const PL = (n: string) => clipKey("player", n);
const sitting: Obj = poseNode([
  clip(PL("sitting"), {}, { smoothing: { center: 3.33, body: 2, rightArm: 1.43, leftArm: 1.43, rightForeArm: 1.43, leftForeArm: 1.43,
                                         rightLeg: 1.43, leftLeg: 1.43, rightForeLeg: 1.43, leftForeLeg: 1.43 } }), ...headLook]);
// The rider's measured speed (the mount carries it) above which it rides fast, in blocks per tick:
// a little under a player's walking pace, so a galloping horse, a boat or a minecart at speed.
const RIDING_FAST = 0.2;
const riding: Obj = poseNode([
  clip(PL("riding"), {}, { smoothing: { center: 3.33, body: 2 }, vectorModes: { center: "slide" } }),
  ...headLook,
  drv("body", "Z", "entityRidingRelativeHeadYaw", { scale: -0.25, min: -20, max: 20, space: "override" }),
  clip(PL("riding_legs"), { frame: { add: ["entityRidingRelativeYaw", 180] } }),
  // the head doesn't lean with the body, so it looks where the rider looks
  when(clip(PL("riding_moving"), { bones: ["body", "leftArm", "rightArm", "leftForeArm", "rightForeArm"] }), NOT(state("entityIsStandingStill"))),
  when(clip(PL("riding_fast"), { frame: looped(scaled("ticks", 0.5)) }, { smoothing: { root: [null, 1.67, null] }, vectorModes: { root: "retarget" } }),
       AND(NOT(state("entityIsStandingStill")), cmp("entityXZSpeed", ">", RIDING_FAST))),
]);
poseOf(riding)[poseOf(riding).length - 1] = when(clip(PL("riding_fast"), { bones: ["body", "leftArm", "rightArm", "root.position"], frame: looped(scaled("ticks", 0.5)) }, { smoothing: { root: [null, 1.67, null] }, vectorModes: { root: "retarget" } }), AND(NOT(state("entityIsStandingStill")), cmp("entityXZSpeed", ">", RIDING_FAST)));
const ridingBranch: Obj = { when: state("entityIsRiding"), then: [{ when: state("entityIsRidingLiving"), then: "riding" }, { then: "sitting" }] };
const bipedSelect: Obj[] = [ridingBranch, ...locomotionSelect];

// The layers of the animators extending it follow the locomotion through these, not its nodes.
const biped: Obj = {
  formatVersion: 2,
  "@define": { jumping: live(jumping), bounced: live(bounced), standing: live(chooses(bipedSelect, "stand")),
               walking: live(chooses(bipedSelect, "walk")) },
  layers: [
    { select: bipedSelect, nodes: { stand, walk, jump, riding, sitting } },
  ] };

// ---- skeleton: strafing legs ------------------------------------------------------------------------
const S = (n: string) => clipKey("skeleton", n);
const skeleton: Obj = {
  formatVersion: 2,
  extends: "mobends:bends/animators/biped.json",
  layers: [
    { "@when": AND("animator.walking", state("entityIsStrafing")), "@fade": 2, defaultOnEntry: "strafe", nodes: { strafe: poseNode([
          clip(S("strafe_base"), { frame: limbFrame }, { smoothing: { rightLeg: 1, leftLeg: 1 } }),
          clip(S("strafe_swing"), { frame: limbFrame, weight: "entityLimbSwingAmount" }, { space: "post" }),
        ]) } },
  ] };

// ---- pig zombie: hunched pose + slash attack -------------------------------------------------------
const P = (n: string) => clipKey("pigzombie", n);
/** The arm as vanilla holds the spear; `trunk`: what a mob's own bend would tilt the arm with, as vanilla has it too. */
const spearNode = (side: string, trunk: string[] = []): Obj => ({ "core:vanilla_pose": { bones: [...trunk, `${side}Arm`, `${side}ForeArm`, `${side}HeldItem`], pose: [] } });
const spearLayer: Obj = { "@when": prop("useActionType", "SPEAR"), "@fade": 2,
                          select: ["right", "left"].map((side) => ({ when: prop("activeHandSide", side.toUpperCase()), then: `spear_${side}` })),
                          nodes: { spear_right: spearNode("right", ["body", "head"]), spear_left: spearNode("left", ["body", "head"]) } };
// The constant pose is the rotate* / localRotate* calls of the pig zombie stand/walk bits.
poseClip(join(CLIPS, "pigzombie", "pose_post.json"), { body: rotations(["X", 20]) });
// The head turned back from the body's bend (X 20, in POST space); it doesn't turn with the body any
// more, so only the body's tilt (Z -10, in PRE space), which it leaned with, is left.
poseClip(join(CLIPS, "pigzombie", "pose_pre.json"), {
  body: rotations(["Z", -10]),
  head: rotations(["Z", -10]),
  rightArm: rotations(["X", -20], ["Z", 10]),
  leftArm: rotations(["X", -20], ["Z", 10]),
  rightLeg: rotations(["Z", 10], ["X", -30]),
  leftLeg: rotations(["Z", -10], ["X", -10], ["Y", -10]),
  rightForeLeg: rotations(["X", 25]),
  leftForeLeg: rotations(["X", 25]),
});
poseClip(join(CLIPS, "pigzombie", "stand_offset.json"), {}, { root: [0, -3, 0] });
const pigZombie: Obj = {
  formatVersion: 2,
  extends: "mobends:bends/animators/biped.json",
  layers: [
    { "@when": OR("animator.standing", "animator.walking"), "@fade": 2, defaultOnEntry: "hunch", nodes: { hunch: poseNode([
          clip(P("pose_post"), {}, { space: "post" }),
          clip(P("pose_pre"), {}, { space: "pre" }),
          clip(P("stand_offset"), {}, { when: "animator.standing", smoothing: { root: [null, 1.67, null] }, vectorModes: { root: "retarget" } }),
          clip(P("walk_bob"), { frame: limbFrame }, { when: "animator.walking", smoothing: { root: [null, 1.67, null] }, vectorModes: { root: "retarget" } }),
        ]) } },
    { "@when": cmp("entitySwingProgress", ">", 0), "@fade": 1, defaultOnEntry: "slash",
      mirror: { "@when": state("entityIsLeftHanded"),
                pairs: [["leftArm", "rightArm"], ["leftForeArm", "rightForeArm"], ["leftLeg", "rightLeg"], ["leftForeLeg", "rightForeLeg"],
                        ["leftHeldItem", "rightHeldItem"]] },
      nodes: { slash: poseNode([
          clip(P("slash"), { frame: "entityTicksAfterAttack" }, { mirror: true, smoothing: { body: 1.11, head: 1.11, rightArm: 1.11, leftArm: 3.33, rightForeArm: 3.33, leftForeArm: 3.33, center: 3.33 }, vectorModes: { center: "slide" } }),
          // the head looks where the zombie looks, whichever hand it uses: not mirrored
          headLook[0], mirrored(headLook[1]),
          // the still-standing legs are the same for both hands; the render rotation is not
          clip(P("slash_still"), { bones: ["leftLeg", "rightLeg", "rightForeLeg", "root.position"] }, { when: AND(state("entityIsStandingStill"), NOT(state("entityIsRiding"))), smoothing: { root: [null, 1.67, null] }, vectorModes: { root: "retarget" } }),
          clip(P("slash_still"), { bones: ["root.rotation"] }, { mirror: true, when: AND(state("entityIsStandingStill"), NOT(state("entityIsRiding"))), smoothing: { root: 3.33 } }),
          item("core:rotate", { bone: "rightHeldItem", axis: "x", angle: 50 }, { space: "override", snap: true, mirror: true, smoothing: { rightHeldItem: 1.11 } }),
        ]) } },
    spearLayer,
  ] };


// ---- player ----------------------------------------------------------------------------------------

/** Minecraft's table-based cosine, so analytic clips match the procedural output exactly. */
function mcCos(v: number): number {
  const i = (Math.trunc(v * 10430.378) + 16384) & 65535;
  return Math.sin(i * Math.PI * 2 / 65536);
}

/** Generates a clip meant to loop (its last keyframe is its first) from a function phase -> {bone: quaternion}. */
function cycleClip(path: string, boneFn: (phase: number) => Record<string, Quaternion>, count = 64, period = 2 * Math.PI): void {
  const frames = range(count + 1).map((i) => boneFn(i < count ? period * i / count : 0.0));
  const data: Obj = { bones: {}, duration: period };
  for (const bone of Object.keys(frames[0])) {
    data.bones[bone] = { keyframes: frames.map((f) => ({ position: [0, 0, 0], rotation: f[bone] })) };
  }
  writeClip(path, data);
}

// The underwater arm pose is Rx(c) * Ry(-90 t) * Rx(a) with a, c on the tick clock and t a ramp;
// the two clock-driven parts are generated here so the ramp can sit between them.
const armSway = (phase: number) => (mcCos(phase) + 1) / 2;
cycleClip(join(CLIPS, "player", "swim_deep_arm_inner.json"),
          (p) => ({ leftArm: rotations(["X", armSway(p) * -120]), rightArm: rotations(["X", armSway(p) * -120]) }));
cycleClip(join(CLIPS, "player", "swim_deep_arm_outer.json"),
          (p) => ({ leftArm: rotations(["X", armSway(p) * 20]), rightArm: rotations(["X", armSway(p) * 20]) }));

type DrvOptions = ValueOptions & { space?: string; const?: number };

function drv(bone: string, ax: Axis, variable: string | Obj | null = null, { space = "pre", const: constant, ...shape }: DrvOptions = {}): Obj {
  const angle = constant !== undefined ? constant : variable === null ? 0 : value(variable, shape);
  return item("core:rotate", { bone, axis: ax.toLowerCase(), angle }, { space });
}

const resetItems = { rightHeldItem: rotations(), leftHeldItem: rotations() };
poseClip(join(CLIPS, "player", "reset_items.json"), resetItems);
poseClip(join(CLIPS, "player", "torch_forearm_right.json"), { rightForeArm: rotations(["X", -5]) });
poseClip(join(CLIPS, "player", "torch_forearm_left.json"), { leftForeArm: rotations(["X", -5]) });
poseClip(join(CLIPS, "player", "elytra.json"), {
  body: rotations(), leftForeArm: rotations(), rightForeArm: rotations(),
  leftLeg: rotations(["Z", -5]), rightLeg: rotations(["Z", 5]),
  leftForeLeg: rotations(), rightForeLeg: rotations(),
  center: rotations(), root: rotations(), head: rotations(),
  leftArm: rotations(), rightArm: rotations() }, { root: [0, 0, 0] });
poseClip(join(CLIPS, "player", "fly_common.json"), { root: rotations() }, { root: [0, 0, 0] });
poseClip(join(CLIPS, "player", "fly_sprint.json"), {
  leftForeArm: rotations(), rightForeArm: rotations(), leftLeg: rotations(["Z", -5]), rightLeg: rotations(["Z", 5]),
  leftForeLeg: rotations(), rightForeLeg: rotations(), body: rotations(), head: rotations(), leftArm: rotations(), rightArm: rotations(), center: rotations() });
poseClip(join(CLIPS, "player", "fly_hover_rest.json"), { center: rotations(), head: rotations() });
poseClip(join(CLIPS, "player", "fly_moving.json"), {
  center: rotations(), body: rotations(), leftArm: rotations(), rightArm: rotations(),
  leftForeArm: rotations(), rightForeArm: rotations(),
  leftLeg: rotations(["X", -45]), rightLeg: rotations(["X", -6]), leftForeLeg: rotations(["X", 30]), rightForeLeg: rotations(["X", 10]), head: rotations() });
poseClip(join(CLIPS, "player", "falling_head.json"), { head: rotations(["X", -20]) });
poseClip(join(CLIPS, "player", "falling_rest.json"), { body: rotations(), center: rotations(), head: rotations() });
for (const leg of ["right", "left"]) {
  const m = leg === "right" ? 1 : -1;
  poseClip(join(CLIPS, "player", `sprint_jump_${leg}.json`), {
    body: rotations(["Y", 20 * m]),
    rightLeg: rotations(["Z", 5], ["X", -45 * m]), leftLeg: rotations(["Z", -5], ["X", 45 * m]),
    rightArm: rotations(["Z", 10], ["X", 50 * m]), leftArm: rotations(["Z", -10], ["X", -50 * m]),
    center: rotations(), head: rotations() }, { root: [0, 0, 0] });
}
poseClip(join(CLIPS, "player", "ladder_rest.json"), { center: rotations(), head: rotations(), root: rotations() });
poseClip(join(CLIPS, "player", "ladder_ledge_forearms.json"), { leftForeArm: rotations(["X", -10]), rightForeArm: rotations(["X", -10]) });
poseClip(join(CLIPS, "player", "swim_common.json"), { head: rotations(), root: rotations() }, { center: [0, 0, 0] });
poseClip(join(CLIPS, "player", "riding_head.json"), { head: rotations() });
type V3 = number[];
const vnorm = (v: V3): V3 => { const l = Math.hypot(v[0], v[1], v[2]); return v.map((c) => c / l); };
const vmix = (...terms: [number, V3][]): V3 => [0, 1, 2].map((i) => terms.reduce((sum, [k, v]) => sum + k * v[i], 0));
const vdot = (a: V3, b: V3) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const vcross = (a: V3, b: V3): V3 => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];

function aim(along: V3, front: V3): Quaternion {
  const y = vnorm(along);
  const z = vnorm(vmix([1, front], [-vdot(front, y), y])).map((c) => -c);
  const x = vcross(y, z);
  const [m00, m10, m20, m01, m11, m21, m02, m12, m22] = [...x, ...y, ...z];
  const tr = m00 + m11 + m22;
  let q: number[];
  if (tr > 0) {
    const r = Math.sqrt(tr + 1) * 2;
    q = [(m21 - m12) / r, (m02 - m20) / r, (m10 - m01) / r, r / 4];
  } else if (m00 > m11 && m00 > m22) {
    const r = Math.sqrt(1 + m00 - m11 - m22) * 2;
    q = [r / 4, (m01 + m10) / r, (m02 + m20) / r, (m21 - m12) / r];
  } else if (m11 > m22) {
    const r = Math.sqrt(1 + m11 - m00 - m22) * 2;
    q = [(m01 + m10) / r, r / 4, (m12 + m21) / r, (m02 - m20) / r];
  } else {
    const r = Math.sqrt(1 + m22 - m00 - m11) * 2;
    q = [(m02 + m20) / r, (m12 + m21) / r, r / 4, (m10 - m01) / r];
  }
  return q;
}

function sampledClip(path: string, boneFn: (t: number) => Record<string, Quaternion>, count: number, duration: number, loop: boolean): void {
  const frames = range(count + 1).map((i) => boneFn(loop && i === count ? 0 : duration * i / count));
  const data: Obj = { bones: {}, duration };
  for (const bone of Object.keys(frames[0])) {
    let previous: Quaternion | null = null;
    const keys = frames.map((f) => {
      let q = f[bone];
      if (previous && vdot(q, previous) + q[3] * previous[3] < 0) q = q.map((c) => -c);
      previous = q;
      return { position: [0, 0, 0], rotation: q.map((v) => round7(v)) };
    });
    data.bones[bone] = { keyframes: keys };
  }
  writeClip(path, data);
}

const FWD: V3 = [0, -1, 0], BACK: V3 = [0, 1, 0], FLOOR: V3 = [0, 0, -1], CEILING: V3 = [0, 0, 1];
const sideOut = (side: string): V3 => (side === "right" ? [-1, 0, 0] : [1, 0, 0]);
const sideIn = (side: string): V3 => (side === "right" ? [1, 0, 0] : [-1, 0, 0]);
const deg = (d: number) => radians(d);
const conj = (q: number[]): Quaternion => [-q[0], -q[1], -q[2], q[3]];
const qrot = (q: number[], v: V3): V3 => mul(mul(q, [...v, 0]), conj(q)).slice(0, 3);
const upright = (q: Quaternion): Quaternion => mul(rotations(["X", -90]), q);
const crawlGrip = (side: string): Quaternion => rotations(["X", 80], ["Z", side === "right" ? 12 : -12]);

function holding(hand: Quaternion, blade: V3): Quaternion {
  const from = qrot(hand, [0, 0, -1]), to = vnorm(blade);
  const turn = [...vcross(from, to), 1 + vdot(from, to)];
  const n = Math.hypot(...turn);
  return mul(mul(conj(hand), turn.map((c) => c / n)), hand);
}

const ITEM_TILT = rotations(["X", 10]);
function grip(hand: Quaternion, blade: V3, edge: V3): Quaternion {
  const b = vnorm(blade);
  return mul(mul(conj(hand), aim(vmix([1, edge], [-vdot(edge, b), b]), b)), conj(ITEM_TILT));
}

type ArmPose = { along: V3; front: V3; fore: number; blade?: V3; edge?: V3 };
type ArmKey = ArmPose & { at: number; roll?: number; turn?: number; lift?: number };

const ahead = (side: string, fwd: number, inward: number, up: number): V3 => vmix([fwd, FWD], [inward, sideIn(side)], [up, CEILING]);

function reach(elbow: V3, hand: V3): ArmPose {
  const along = vnorm(elbow), fore = vnorm(vmix([1, hand], [-1, elbow])), c = vdot(along, fore);
  return { along, front: vmix([1, fore], [-c, along]), fore: -degrees(Math.acos(Math.min(1, c))) };
}

function crawlReach(side: string, pull: number, lift: number): ArmPose {
  const sweep = deg(5 + 80 * pull), rise = deg(lift);
  return {
    along: vmix([Math.cos(rise) * Math.cos(sweep), FWD], [Math.cos(rise) * Math.sin(sweep), sideOut(side)], [Math.sin(rise), CEILING], [0.05, FLOOR]),
    front: vmix([1, FWD], [0.8, sideIn(side)], [0.2, FLOOR]),
    fore: -(15 + 85 * pull),
  };
}

function armBones(side: string, p: ArmPose): Record<string, Quaternion> {
  const arm = aim(p.along, p.front), fore = rotations(["X", p.fore]);
  const out: Record<string, Quaternion> = { [side + "Arm"]: arm, [side + "ForeArm"]: fore };
  if (p.blade) out[side + "HeldItem"] = p.edge ? grip(mul(arm, fore), p.blade, p.edge) : holding(mul(arm, fore), p.blade);
  return out;
}

function heldAs(side: string, p: ArmPose, standing: Quaternion): Record<string, Quaternion> {
  const bones = armBones(side, p);
  return { ...bones, [side + "HeldItem"]: mul(conj(mul(bones[side + "Arm"], bones[side + "ForeArm"])), upright(standing)) };
}

const crawlArm = (side: string, pull: number, lift: number) => armBones(side, crawlReach(side, pull, lift));

function crawlLeg(side: string, draw: number): Record<string, Quaternion> {
  const sweep = deg(4 + 22 * draw), roll = deg(10 * draw);
  const along = vmix([Math.cos(sweep), BACK], [Math.sin(sweep), sideOut(side)]);
  const front = vmix([Math.cos(roll), FLOOR], [Math.sin(roll), sideOut(side)]);
  return { [side + "Leg"]: aim(along, front), [side + "ForeLeg"]: rotations(["X", 4 + 16 * draw]) };
}

function crawlCycle(phase: number): Record<string, Quaternion> {
  const c = Math.cos(2 * Math.PI * phase), s = Math.sin(2 * Math.PI * phase);
  return {
    ...crawlArm("right", (1 - c) / 2, 25 * Math.max(-s, 0)),
    ...crawlArm("left", (1 + c) / 2, 25 * Math.max(s, 0)),
    ...crawlLeg("right", (1 - c) / 2),
    ...crawlLeg("left", (1 + c) / 2),
    body: rotations(["Y", -8 * c], ["Z", 6 * c]),
  };
}

poseClip(join(CLIPS, "player", "crawl.json"), {
  ...crawlArm("right", 0.6, 0), ...crawlArm("left", 0.6, 0), ...crawlLeg("right", 0.1), ...crawlLeg("left", 0.1),
  rightHeldItem: crawlGrip("right"), leftHeldItem: crawlGrip("left"),
  body: rotations(), head: rotations(), center: rotations(), root: rotations() }, { root: [0, -2, 0], center: [0, 0, 0] });
sampledClip(join(CLIPS, "player", "crawl_cycle.json"), crawlCycle, 64, 1, true);

function armKeys(side: string, keys: ArmKey[]): (t: number) => Record<string, Quaternion> {
  const h = side === "right" ? 1 : -1;
  return (t) => {
    const next = keys.findIndex((k) => k.at > t);
    const b = next < 0 ? keys.length - 1 : Math.max(next, 1), k0 = keys[b - 1], k1 = keys[b];
    const x = Math.min(Math.max((t - k0.at) / (k1.at - k0.at), 0), 1), e = x * x * (3 - 2 * x);
    const v = (p: V3, q: V3) => vmix([1 - e, p], [e, q]), n = (p = 0, q = 0) => p + (q - p) * e;
    return { ...armBones(side, { along: v(k0.along, k1.along), front: v(k0.front, k1.front), fore: n(k0.fore, k1.fore), blade: v(k0.blade!, k1.blade!),
                                      edge: k0.edge && k1.edge ? v(k0.edge, k1.edge) : undefined }),
             body: rotations(["X", n(k0.lift, k1.lift)], ["Y", h * n(k0.roll, k1.roll)], ["Z", h * n(k0.turn, k1.turn)]) };
  };
}

function crawlRest(side: string): ArmKey {
  const p = crawlReach(side, 0.6, 0), item = mul(mul(mul(aim(p.along, p.front), rotations(["X", p.fore])), crawlGrip(side)), ITEM_TILT);
  return { at: 0, ...p, blade: qrot(item, [0, 0, -1]), edge: qrot(item, [0, 1, 0]) };
}

function carry(from: V3, front: V3, to: V3): V3 {
  const a = vnorm(from), b = vnorm(to), turn = [...vcross(a, b), 1 + vdot(a, b)], n = Math.hypot(...turn);
  return qrot(turn.map((c) => c / n), front);
}

type AttackKey = Omit<ArmKey, "at" | "front"> & { front?: V3 };
function attackClip(name: string, side: string, ticks: number, spin: V3, keys: (O: V3, I: V3) => AttackKey[], at: number[], samples = 2 * ticks): void {
  const rest = crawlRest(side), poses = keys(sideOut(side), sideIn(side));
  const all: ArmKey[] = [rest, ...poses.map((p, i) => ({ ...p, front: p.front ?? carry(rest.along, rest.front, p.along),
                                                         edge: p.edge ?? vcross(spin, p.blade!), at: at[i] })), { ...rest, at: 1 }];
  sampledClip(join(CLIPS, "player", `${name}.json`), (t) => armKeys(side, all)(t / ticks), samples, ticks, false);
}

const CRAWL_SLASH_TICKS = 12, CRAWL_CHOP_TICKS = 14, CRAWL_STAB_TICKS = 14, CRAWL_PUNCH_TICKS = 10;
const slashAt = [0.2, 0.42, 0.58, 0.72];
attackClip("crawl_slash_in", "right", CRAWL_SLASH_TICKS, CEILING, (O, I) => {
  const done = { along: vmix([1, FWD], [0.05, I], [0.15, CEILING]), fore: -10, blade: vmix([0.7, FWD], [0.7, I]), roll: -5, turn: 12 };
  return [
    { along: vmix([0.3, FWD], [0.9, O], [0.25, CEILING]), fore: -15, blade: vmix([0.3, FWD], [0.9, O], [0.25, BACK], [0.2, CEILING]), roll: 8, turn: -8 },
    { along: vmix([1, FWD], [0.1, O], [0.2, CEILING]), fore: -10, blade: vmix([1, FWD], [0.3, O], [0.1, CEILING]), turn: 6 },
    done, done];
}, slashAt);
attackClip("crawl_slash_out", "right", CRAWL_SLASH_TICKS, FLOOR, (O, I) => {
  const done = { along: vmix([0.45, FWD], [0.9, O], [0.15, CEILING]), fore: -10, blade: vmix([0.3, FWD], [1, O], [0.05, CEILING]), roll: 8, turn: -10 };
  return [
    { along: vmix([1, FWD], [0.05, I], [0.2, CEILING]), fore: -15, blade: vmix([0.65, FWD], [0.75, I], [0.1, CEILING]), roll: -5, turn: 8 },
    { along: vmix([1, FWD], [0.35, O], [0.15, CEILING]), fore: -10, blade: vmix([1, FWD], [0.2, I], [0.05, CEILING]) },
    done, done];
}, slashAt);
const chopAt = [0.22, 0.42, 0.65];
const crawlChop = (name: string, raised: ArmPose, struck: ArmPose, lift: number, turn: number) =>
  attackClip(name, "right", CRAWL_CHOP_TICKS, vnorm(vcross(raised.blade!, struck.blade!)), () => [{ ...raised, roll: 4, turn: -turn, lift: -lift }, { ...struck, roll: -2, turn, lift: 2 }, { ...struck, roll: -2, turn, lift: 2 }], chopAt);
const rightAt = (fwd: number, inward: number, up: number) => ahead("right", fwd, inward, up);
const chopDown: ArmPose = { ...reach(rightAt(3.8, -1.2, 0.5), rightAt(9.65, -0.5, 0.8)), blade: vmix([1, FWD], [0.1, CEILING]) };
crawlChop("crawl_chop",
  { ...reach(rightAt(0.8, -3, 2.6), rightAt(6.7, -3.2, 3.6)), blade: vmix([0.75, BACK], [0.4, sideOut("right")], [0.45, CEILING]) },
  chopDown, 6, 0);
crawlChop("crawl_chop_diagonal",
  { ...reach(rightAt(0.8, -3, 2.5), rightAt(5.6, -5.4, 5.2)), blade: vmix([0.2, BACK], [0.75, sideOut("right")], [0.35, CEILING]) },
  { ...reach(rightAt(3.9, -0.8, 0.4), rightAt(9.7, 0.6, 0.7)), blade: vmix([0.8, FWD], [0.55, sideIn("right")], [0.1, CEILING]) }, 4, 8);
attackClip("crawl_stab", "right", CRAWL_STAB_TICKS, sideIn("right"), (O, I) => {
  const thrust = { along: vmix([1, FWD], [0.03, O], [0.12, CEILING]), fore: -5, blade: vmix([1, FWD], [0.15, CEILING]), turn: 4 };
  return [
    { along: vmix([0.6, FWD], [0.65, O], [0.15, CEILING]), fore: -95, blade: vmix([1, FWD], [0.15, CEILING]), turn: -4 },
    thrust, thrust];
}, [0.15, 0.32, 0.6]);
for (const side of ["right", "left"]) {
  attackClip(`crawl_punch_${side}`, side, CRAWL_PUNCH_TICKS, sideIn(side), (O, I) => {
    const jab = { along: vmix([1, FWD], [0.03, O], [0.12, CEILING]), fore: -5, blade: vmix([1, FWD], [0.15, CEILING]), roll: -3, turn: 5 };
    return [
      { along: vmix([0.55, FWD], [0.7, O], [0.1, CEILING]), fore: -100, blade: vmix([1, FWD], [0.15, CEILING]), roll: 4, turn: -4 },
      jab, jab];
  }, [0.15, 0.35, 0.6]);
}
const toolRaised: ArmPose = { ...reach(rightAt(1.2, -2.6, 2.8), rightAt(7, -2.4, 4.2)), blade: vmix([0.6, BACK], [0.35, sideOut("right")], [0.5, CEILING]) };
attackClip("crawl_tool", "right", 1, vnorm(vcross(toolRaised.blade!, chopDown.blade!)), () => [toolRaised, chopDown], [0.3, 0.6], 20);

for (const side of ["right", "left"]) {
  const h = side === "right" ? 1 : -1, other = side === "right" ? "left" : "right";
  const at = (fwd: number, inward: number, up: number) => ahead(side, fwd, inward, up);
  const otherAt = (fwd: number, inward: number, up: number) => ahead(other, fwd, inward, up);
  // what the off hand holds (a shield) lies along the flank, clear of the head and the floor
  const alongFlank = rotations(["X", -10]);
  const clipOf = (name: string, bones: Record<string, Quaternion>) => poseClip(join(CLIPS, "player", `crawl_${name}_${side}.json`), bones);
  clipOf("eat", { ...armBones(side, { along: vmix([0.12, sideOut(side)], [0.93, FWD], [0.35, CEILING]), front: vmix([1, sideIn(side)], [0.12, FWD]), fore: -50 }),
                  [side + "HeldItem"]: rotations() });
  clipOf("bow", {
    [side + "Arm"]: mul(rotations(["Y", 50 * h], ["X", -25]), upright(rotations(["X", -90], ["Y", 3 * h]))),
    [side + "ForeArm"]: rotations(), [side + "HeldItem"]: rotations(),
    ...heldAs(other, reach(otherAt(2.1, -2.9, 1.7), otherAt(7.5, -1.2, 3)), alongFlank) });
  const shield = upright(rotations(["X", -54], ["Y", -30 * h]));
  const shieldArm = mul(rotations(["X", -35]), shield), shieldFore = rotations(["X", -10]);
  clipOf("shield", { [side + "Arm"]: shieldArm, [side + "ForeArm"]: shieldFore, [side + "HeldItem"]: mul(conj(mul(shieldArm, shieldFore)), mul(rotations(["X", -50]), shield)) });
  clipOf("trident", armBones(side, { ...reach(at(0.5, -3, 2.6), at(4, -1, 7.5)), blade: vmix([1, BACK], [0.05, CEILING]) }));
  clipOf("spear", heldAs(side, { along: vmix([1, FWD], [0.05, sideOut(side)], [0.15, CEILING]), front: CEILING, fore: -8 }, rotations(["X", degrees(0.8 - Math.PI / 2)], ["Y", degrees(-0.1) * h])));
  clipOf("spyglass", heldAs(side, reach(at(3.8, -1.3, 0.5), at(9.6, 0.3, 1.6)), rotations(["X", -110], ["Y", -15 * h])));
  clipOf("horn", heldAs(side, reach(at(3.9, -1, 0.4), at(9.6, 1, 0.2)), mul(rotations(["X", -70], ["Y", -30 * h]), rotations(["X", -15]))));
  clipOf("brush", heldAs(side, { along: vmix([1, FWD], [0.15, sideOut(side)]), front: FLOOR, fore: -10 }, mul(rotations(["X", -60], ["Y", -10 * h]), rotations(["X", -25]))));
  clipOf("crossbow_aim", {
    [side + "Arm"]: mul(rotations(["X", -15]), upright(rotations(["X", -90]))), [side + "ForeArm"]: rotations(), [side + "HeldItem"]: rotations(),
    ...crawlArm(other, 0.25, 0), [other + "HeldItem"]: crawlGrip(other) });
  const loading = { along: vmix([1, FWD], [0.02, sideOut(side)], [0.3, CEILING]), front: CEILING, fore: -10 };
  const pullFrom = reach(otherAt(3.8, -0.8, 1.2), otherAt(9.5, -0.5, 1.5)), pullTo = reach(otherAt(1.5, -3.2, 2), otherAt(6.5, -1.5, 4));
  sampledClip(join(CLIPS, "player", `crawl_crossbow_${side}.json`), (t) => ({
    ...heldAs(side, loading, rotations(["X", -55.6], ["Y", -45.8 * h])),
    ...heldAs(other, { along: vmix([1 - t, pullFrom.along], [t, pullTo.along]), front: vmix([1 - t, pullFrom.front], [t, pullTo.front]), fore: pullFrom.fore + (pullTo.fore - pullFrom.fore) * t }, alongFlank) }), 10, 1, false);
}

// --- locomotion nodes shared with bipeds, plus the player's head override while attacking -----------
const attackHead = [
  when(clip(PL("riding_head"), {}, { smoothing: { head: 2 } }), cmp("entityTicksAfterAttack", "<", 10)),
  when(drv("head", "Y", "entityHeadYaw", { space: "pre" }), cmp("entityTicksAfterAttack", "<", 10)),
  when(drv("head", "X", "entityHeadPitch", { space: "post" }), cmp("entityTicksAfterAttack", "<", 10)),
];
const pWalk = structuredClone(walk);
poseOf(pWalk).push(...attackHead);
const sprintFrame = looped(scaled("entityLimbSwing", 0.6662 * 0.8));
const pSprint: Obj = poseNode([
    clip(PL("sprint_base"), { frame: sprintFrame }, { smoothing: { ...entitySmoothing, body: 1.25, head: 2, rightArm: 1.25, leftArm: 1.25, rightLeg: 1, leftLeg: 1,
                 rightForeLeg: 1.43, leftForeLeg: 1.43, root: { rotation: 3.33, position: [10, 1.11, 10] } }, vectorModes: { root: "retarget", center: "slide" } }),
    clip(PL("sprint_forearms"), { frame: sprintFrame }, { smoothing: { leftForeArm: 3.33, rightForeArm: 3.33 } }),
    clip(PL("sprint_swing"), { frame: sprintFrame, weight: "entityLimbSwingAmount" }, { space: "post" }),
    drv("body", "Z", "entityHeadYaw", { scale: -0.3, min: -10, max: 10 }),
    ...headLook,
    ...attackHead,
  ]);

/**
 * The locomotion's elytra node: flying with an elytra, past the first ticks of the glide. A live
 * definition of every animator whose layers read it (the player's, and the skeleton's, which runs
 * the player's action layer): read as {@code animator.elytraFlying}.
 */
const elytraFlyingDefinition = { elytraFlying: live(cmp("entityTicksElytraFlying", ">", 4)) };
const elytraFlying = "animator.elytraFlying";
const rowing = { "mobends:rowing": ["any"] };
/**
 * The locomotion leaves the head to the action layer: in every node but the elytra one, which keeps
 * it looking ahead along the flight. An action that turns the head to the look direction (a slash,
 * a tool swing) does so only then (#89).
 */
const locomotionLeavesHead = NOT(elytraFlying);

/**
 * The PlayerController decision tree: the first state that applies, most important first (see
 * docs/guide/kumo/reference/choosing-the-node.md, "Selectors").
 */
const playerSelect: Obj[] = [
  { when: state("entityIsSleeping"), then: "sleeping" },
  { when: state("entityIsRiding"), then: [{ when: state("entityIsRidingLiving"), then: "riding" }, { when: rowing, then: "rowing", transitionDuration: 4 }, { then: "sitting" }] },
  { when: elytraFlying, then: "elytra" },
  { when: state("entityIsClimbing"), then: "ladder" },
  { when: state("entityIsInWater"), then: "swimming" },
  { when: state("entityIsCrawling"), then: "crawling" },
  { when: "animator.jumping", then: [
    { when: { "core:is_flying": [] }, then: "flying" },
    { when: cmp("entityTicksFalling", ">", 10), then: "falling" },
    // the sprint jump leads with the leg the entity data picked
    { when: state("entityIsSprinting"), then: [{ when: state("entity.sprintJumpLeg"), then: "sprint_jump_right" }, { then: "sprint_jump_left" }] },
    { then: "jump" },
  ] },
  { when: state("entityIsStandingStill"), then: "stand" },
  { when: state("entityIsSprinting"), then: "sprint" },
  { then: "walk" },
];

const pStand = structuredClone(stand);
const pJump = structuredClone(jump);

const pSleeping: Obj = poseNode([
  clip(PL("sleeping"), { frame: looped(scaled("ticks", 0.1)) }, { smoothing: { ...entitySmoothing, head: 1, rightArm: 2.5, leftArm: 2.5 }, vectorModes: { root: "slide", center: "slide" } })]);
const yawRadians = { mul: ["entityBodyYaw", Math.PI / 180] };
function oarHand(side: "left" | "right"): Obj {
  const s = side === "left" ? 1 : -1;
  const sinYaw = { sin: [yawRadians] }, cosYaw = { cos: [yawRadians] };
  const grip = (a: string) => ({ "mobends:oar_grip": [side, a] });
  return item("core:two_bone_ik", {
    segments: [
      { bone: side + "Arm", pivot: [5 * s, -10, 0] },
      { bone: side + "ForeArm", pivot: [0, 4, 2], bend: -1,
        bendDirection: { x: { add: [sinYaw, { mul: [cosYaw, s] }] }, y: -0.3, z: { sub: [{ mul: [sinYaw, s] }, cosYaw] } } },
    ],
    end: [s, 5.5, -2],
    target: { x: grip("x"), y: grip("y"), z: grip("z") },
    parents: [{ bone: "body", pivot: [0, 12, 0] }],
    modelScale: 0.9375,
  });
}
const oarReach = { "mobends:oar_reach": [] };
const pRowing: Obj = poseNode([
  ...structuredClone(poseOf(sitting)),
  item("core:rotate", { bone: "body", axis: "x", angle: { if: [{ "mobends:rowing": ["raft"] }, { lerp: [-4, 8, oarReach] }, { lerp: [-12, -2, oarReach] }] } },
       { space: "override", smoothing: { body: 1 } }),
  oarHand("right"),
  oarHand("left"),
]);

const pElytra: Obj = poseNode([
  clip(PL("elytra"), {}, { smoothing: { head: 1, body: 1.43, leftArm: 1.43, rightArm: 1.43, leftForeArm: 1.43, rightForeArm: 1.43,
                                           leftLeg: 1.43, rightLeg: 1.43, leftForeLeg: 1.43, rightForeLeg: 1.43, center: 1, root: 1.43 }, vectorModes: { root: "slide" } }),
  drv("head", "Y", "entityHeadYaw", { space: "override" }), drv("head", "X", null, { const: -90 }),
  drv("leftArm", "Z", null, { const: -60 }), drv("leftArm", "Z", "entity.flightSpeedFactor", { scale: 55 }), drv("leftArm", "Z", { abs: ["entityHeadYaw"] }, { scale: -0.5 }),
  drv("rightArm", "Z", null, { const: 60 }), drv("rightArm", "Z", "entity.flightSpeedFactor", { scale: -55 }), drv("rightArm", "Z", { abs: ["entityHeadYaw"] }, { scale: 0.5 }),
]);

const flySprint = AND(state("entityIsSprinting"), NOT(state("entityIsDrawingBow")), cmp("entityTicksAfterAttack", ">=", 10));
const flyHover = AND(NOT(flySprint), cmp("entitySpeed", "<", 0.1));
const flyMoving = AND(NOT(flySprint), cmp("entitySpeed", ">=", 0.1));
const bodyRotXDrv = (bone: string, sign: number, space: string) =>
  drv(bone, "X", "entityHeadPitch", { scale: 0.8 * sign, min: Math.min(0, -60 * sign), max: Math.max(0, -60 * sign), space });
// the forward and sideways momentum are clamped to [-1, 1] before they are scaled, as the bit did
const momentum: ValueOptions = { min: -1, max: 1, clampFirst: true };
const pFlying: Obj = poseNode([
  clip(PL("fly_common"), {}, { smoothing: { root: 1.43 }, vectorModes: { root: "slide" } }),
  // sprint-flying
  when(clip(PL("fly_sprint"), {}, { smoothing: { center: 1, head: 1, body: 1.43, leftArm: 1.43, rightArm: 1.43, leftForeArm: 1.43, rightForeArm: 1.43,
                                                    leftLeg: 1.43, rightLeg: 1.43, leftForeLeg: 1.43, rightForeLeg: 1.43 } }), flySprint),
  when(drv("center", "X", "entity.flightPitch", { space: "override" }), flySprint), when(drv("center", "Z", "entityHeadYaw"), flySprint),
  when(bodyRotXDrv("body", 1, "override"), flySprint),
  when(drv("head", "Y", "entityHeadYaw", { space: "override" }), flySprint), when(drv("head", "X", "entityHeadPitch"), flySprint),
  // the body pitches with the look, the head doesn't turn with it; the whole model pitches with the flight (center), the head back from it
  when(drv("head", "X", "entity.flightPitch", { scale: -1 }), flySprint),
  when(bodyRotXDrv("leftArm", -1, "override"), flySprint), when(drv("leftArm", "Z", null, { const: -60 }), flySprint), when(drv("leftArm", "Z", "entity.flightSpeedFactor", { scale: 55 }), flySprint), when(drv("leftArm", "Z", { abs: ["entityHeadYaw"] }, { scale: -0.5 }), flySprint),
  when(bodyRotXDrv("rightArm", -1, "override"), flySprint), when(drv("rightArm", "Z", null, { const: 60 }), flySprint), when(drv("rightArm", "Z", "entity.flightSpeedFactor", { scale: -55 }), flySprint), when(drv("rightArm", "Z", { abs: ["entityHeadYaw"] }, { scale: 0.5 }), flySprint),
  // hovering
  when(clip(PL("fly_hover_arms"), { frame: looped(scaled("ticks", 0.0825)) }, { smoothing: { leftArm: 3.33, rightArm: 3.33, leftForeArm: 3.33, rightForeArm: 3.33 } }), flyHover),
  when(clip(PL("fly_hover_legs"), { frame: looped(scaled("ticks", 0.125)) }, { smoothing: { leftLeg: 3.33, rightLeg: 3.33, leftForeLeg: 2.5, rightForeLeg: 2.5 } }), flyHover),
  when(clip(PL("fly_hover_rest"), {}, { smoothing: { head: 1 } }), flyHover),
  when(drv("head", "X", "entityHeadPitch", { space: "override" }), flyHover), when(drv("head", "Y", "entityHeadYaw"), flyHover),
  // moving
  when(clip(PL("fly_moving"), {}, { smoothing: { head: 1 } }), flyMoving),
  when(drv("center", "X", "entityForwardMomentum", { ...momentum, scale: 50 }), flyMoving),
  when(drv("leftArm", "X", "entityForwardMomentum", { ...momentum, scale: 90, space: "override" }), flyMoving), when(drv("leftArm", "Z", "entitySidewaysMomentum", { ...momentum, scale: -80, offset: -20, space: "post" }), flyMoving),
  when(drv("rightArm", "X", "entityForwardMomentum", { ...momentum, scale: 90, space: "override" }), flyMoving), when(drv("rightArm", "Z", "entitySidewaysMomentum", { ...momentum, scale: -80, offset: 20, space: "post" }), flyMoving),
  when(drv("leftLeg", "Z", "entitySidewaysMomentum", { ...momentum, scale: -40, offset: -5, space: "post" }), flyMoving),
  when(drv("rightLeg", "Z", "entitySidewaysMomentum", { ...momentum, scale: -40, offset: 5, space: "post" }), flyMoving),
  when(drv("head", "X", "entityHeadPitch", { space: "override" }), flyMoving), when(drv("head", "X", "entityForwardMomentum", { ...momentum, scale: -50 }), flyMoving),
  when(drv("center", "Y", "entityHeadYaw", { scale: -1, space: "post" }), AND(flyMoving, NOT(state("entityIsDrawingBow")))),
]);

// Frozen as the fall starts, then quicker and quicker, down to 1.11 ticks.
const fallSmoothing = { div: [1, value("entityTicksFalling", { scale: 0.9 / 80, offset: -0.9 * 10 / 80, min: 0, max: 0.9 })] };
const fallBones = ["leftArm", "rightArm", "leftForeArm", "rightForeArm", "leftLeg", "rightLeg", "leftForeLeg", "rightForeLeg", "root"];
const pFalling: Obj = poseNode([
  clip(PL("falling_rest"), {}, { smoothing: { center: 3.33, body: 2 } }),
  drv("head", "X", "entityHeadPitch", { space: "override" }), drv("head", "Y", "entityHeadYaw"),
  clip(PL("falling"), { frame: looped(scaled("ticks", 0.5)) }, { smoothing: Object.fromEntries(fallBones.map((b) => [b, fallSmoothing])) }),
  clip(PL("falling_head"), {}, { space: "pre", smoothing: { head: fallSmoothing } }),
]);

function sprintJumpNode(leg: string): Obj {
  const m = leg === "right" ? 1 : -1;
  const [mainFl, offFl] = leg === "right" ? ["rightForeLeg", "leftForeLeg"] : ["leftForeLeg", "rightForeLeg"];
  return poseNode([
    clip(PL(`sprint_jump_${leg}`), {}, { smoothing: { center: 3.33, root: 2, body: 3.33, rightLeg: 1.25, leftLeg: 1.25, rightArm: 3.33, leftArm: 3.33 }, vectorModes: { root: "slide" } }),
    // body lean from the vertical motion, applied *inside* the Y twist (orientX then rotateY)
    drv("body", "X", "entityMotionY", { scale: -100, offset: 20, min: -0.2, max: 0.2, clampFirst: true, space: "post" }),
    drv(mainFl, "X", "node.relax", { scale: -80, offset: 80, ease: "pow", power: 0.25, min: 0, max: 1, space: "override" }),
    drv(offFl, "X", "node.relax", { scale: 70, ease: "pow", power: 0.25, min: 0, max: 1, space: "override" }),
    drv("head", "X", "entityHeadPitch", { space: "override" }), drv("head", "Y", "entityHeadYaw"),
  ], {
    // the legs relax over the first ten ticks
    define: { relax: live({ linstep: ["nodeTicksElapsed", 0, 10] }) },
    // a bounce starts the sprint jump over, like the jump
    connections: [conn(`sprint_jump_${leg}`, "animator.bounced")] });
}
// the sprint-jump body: orientX(lean).rotateY(20m) = Ry(20m) * Rx(lean): the clip holds Ry, the driver adds Rx in POST space

const pLadder: Obj = poseNode([
  clip(PL("ladder"), { frame: looped("entityClimbingCycle") }, { smoothing: { body: 2, leftArm: 2, rightArm: 2, leftForeArm: 2, rightForeArm: 2, leftLeg: 2, rightLeg: 2, leftForeLeg: 2, rightForeLeg: 2, center: [null, null, 1.67] }, vectorModes: { center: "slide" } }),
  clip(PL("ladder_rest"), {}, { smoothing: { center: 3.33, root: 1.67 } }),
  drv("root", "Y", "entityClimbingRenderYaw", { space: "override" }),
  drv("head", "X", "entityHeadPitch", { space: "override" }), drv("head", "Y", "entityClimbingHeadYaw"),
  when(drv("body", "X", "entityLedgeHeight", { scale: 50, offset: -30, space: "override" }), cmp("entityLedgeHeight", ">=", 0.6)),
  // over the ledge the head bows with the body, as far
  when(drv("head", "X", "entityLedgeHeight", { scale: 50, offset: -30 }), cmp("entityLedgeHeight", ">=", 0.6)),
  when(drv("leftArm", "X", "entityLedgeHeight", { scale: 40, offset: -124, space: "override" }), cmp("entityLedgeHeight", ">=", 0.6)),
  when(drv("rightArm", "X", "entityLedgeHeight", { scale: 40, offset: -124, space: "override" }), cmp("entityLedgeHeight", ">=", 0.6)),
  when(clip(PL("ladder_ledge_forearms"), {}, { smoothing: { leftForeArm: 2, rightForeArm: 2 } }), cmp("entityLedgeHeight", ">=", 0.6)),
]);
for (const it of poseOf(pLadder)) {
  const rotate = it["core:rotate"];
  if (rotate && ["body", "leftArm", "rightArm"].includes(rotate.bone)) {
    it["@smoothing"] = { [rotate.bone]: 2 };
  } else if (rotate && rotate.bone === "head" && rotate.angle?.add) {
    it["@smoothing"] = { head: 2 };
  }
}

const surface = OR(state("entityIsStandingStill"), state("entityIsDrawingBow"), cmp("entityTicksAfterAttack", "<", 10), NOT(state("entityIsUnderwater")));
const deep = NOT(surface);
const deepT: ValueOptions = { ease: "ease_in_out", power: 3, min: 0, max: 1 };
const pSwimming: Obj = poseNode([
  // 0 at the surface, going to 1 over ten ticks under it, and back
  item("core:accumulate", { inout: "node.deep", rate: { if: [deep, 0.1, -0.1] }, min: 0, max: 1 }),
  clip(PL("swim_common"), {}, { smoothing: { head: 1, root: 1.43, center: 3.33 }, vectorModes: { center: "slide" } }),
  // The body is the surface arms' (swim_common has no track of it).
  when(clip(PL("swim_surface_arms"), { frame: looped(scaled("ticks", 0.0825)) }, { smoothing: { leftArm: 3.33, rightArm: 3.33, leftForeArm: 3.33, rightForeArm: 3.33, body: 2 } }), surface),
  when(clip(PL("swim_surface_legs"), { frame: looped(scaled("ticks", 0.2625)) }, { smoothing: { leftLeg: 3.33, rightLeg: 3.33, leftForeLeg: 2.5, rightForeLeg: 2.5 } }), surface),
  when(clip(PL("swim_deep_arm_inner"), { frame: looped(scaled("ticks", 0.1625)) }, { smoothing: { leftArm: 3.33, rightArm: 3.33 } }), deep),
  when(drv("leftArm", "Y", "node.deep", { scale: -90, ease: "ease_in_out", power: 3, min: 0, max: 1 }), deep),
  when(drv("rightArm", "Y", "node.deep", { scale: 90, ease: "ease_in_out", power: 3, min: 0, max: 1 }), deep),
  when(clip(PL("swim_deep_arm_outer"), { frame: looped(scaled("ticks", 0.1625)) }, { space: "pre" }), deep),
  when(clip(PL("swim_deep_arms"), { frame: looped(scaled("ticks", 0.1625)) }, { smoothing: { leftForeArm: 3.33, rightForeArm: 3.33, body: 2, rightHeldItem: 3.33 } }), deep),
  when(clip(PL("swim_deep_legs"), { frame: looped(scaled("ticks", 0.4625)) }, { smoothing: { leftLeg: 3.33, rightLeg: 3.33, leftForeLeg: 2.5, rightForeLeg: 2.5 } }), deep),
  drv("head", "X", "entityHeadPitch", { space: "override" }), drv("head", "Y", "entityHeadYaw"), drv("head", "X", "node.deep", { scale: -80, ease: "ease_in_out", power: 3, min: 0, max: 1 }),
  drv("root", "X", "node.deep", { scale: 80, ease: "ease_in_out", power: 3, min: 0, max: 1, space: "override" }),
  item("core:translate", { bone: "root", y: value("node.deep", { ...deepT, scale: 14 }), z: value("node.deep", { ...deepT, scale: -20 }) }, { space: "override", smoothing: { root: [null, 1.43, 1.43] }, vectorModes: { root: "slide" } }),
], { define: { deep: variable(0) } });

const crawlLimbs = { rightArm: 1.5, leftArm: 1.5, rightForeArm: 1.5, leftForeArm: 1.5, rightLeg: 1.5, leftLeg: 1.5, rightForeLeg: 1.5, leftForeLeg: 1.5, body: 2 };
const pCrawling: Obj = poseNode([
  clip(PL("crawl"), {}, { smoothing: { ...crawlLimbs, head: 1.25, center: 3.33, root: 3.33, rightHeldItem: 2, leftHeldItem: 2 }, vectorModes: { root: "slide", center: "slide" } }),
  clip(PL("crawl_cycle"), { frame: looped(scaled("entityLimbSwing", 0.21)), weight: value("entityLimbSwingAmount", { scale: 5, min: 0, max: 1 }) }, { smoothing: crawlLimbs }),
  drv("head", "X", "entityHeadPitch", { min: -20, space: "override" }), drv("head", "Y", "entityHeadYaw"), drv("head", "X", null, { const: -70 }),
]);

const nodes: Record<string, Obj> = {
  stand: pStand, walk: pWalk, sprint: pSprint, jump: pJump, sprint_jump_right: sprintJumpNode("right"),
  sprint_jump_left: sprintJumpNode("left"), falling: pFalling, flying: pFlying, swimming: pSwimming,
  ladder: pLadder, elytra: pElytra, riding, sitting, rowing: pRowing, sleeping: pSleeping, crawling: pCrawling,
};

// ---- player: the action layer (BipedActionController and its item actions) ---------------------------
// Right-handed only (the bits read the primary hand); use actions get a clip per active hand.
function mcSin(v: number): number {
  const i = Math.trunc(v * 10430.378) & 65535;
  return Math.sin(i * Math.PI * 2 / 65536);
}

/** A clip with explicit keyframe times: boneFn(t) -> {bone: quaternion}. */
function curveClip(path: string, boneFn: (t: number) => Record<string, Quaternion>, samples: number[], duration: number): void {
  const data: Obj = { bones: {}, duration, times: samples.map((t) => round7(t)) };
  const frames = samples.map((t) => boneFn(t));
  for (const bone of Object.keys(frames[0])) {
    data.bones[bone] = { keyframes: frames.map((f) => ({ position: [0, 0, 0], rotation: f[bone] })) };
  }
  writeClip(path, data);
}

/** What the old string properties asked, as the operations that ask it now. */
function prop(name: string, value: string | null = null): Obj {
  switch (name) {
    case "mainHandItem": return { "core:holds_item": ["main_hand", value] };
    case "offHandItem": return { "core:holds_item": ["off_hand", value] };
    case "activeHandSide": return { "core:active_hand_side": [value!.toLowerCase()] };
    case "attackActionType": return { "mobends:attack_action": [value!.toLowerCase()] };
    case "useActionType": return { "mobends:use_action": [value!.toLowerCase()] };
  }
  throw new Error(`unknown property ${name}`);
}

// An action bit's slideY() over a base layer that re-slides the same vector restarts every
// frame; the core detects the conflicting write and restarts the slide, so SLIDE is exact.
const tAA = "entityTicksAfterAttack";
// A swing that starts soon after the last one, while that is still going, is mining, or something like
// it: vanilla starts it over halfway through (after 3 or 4 ticks, 7 with Mining Fatigue III) for as long
// as the button is held. An axe or a trident then swings as a tool, until the next swing that starts from
// rest; its attack would start over every few ticks. A spear's swing outlasts its cooldown (13 ticks at
// least), so a stab can follow another that is still going: past MINING_TICKS it counts as ended.
// "swinging" can come true some frames before the count drops, so it is noted when the swing ends. Not
// from entitySwingProgress, which runs up to 1 in the tick a held swing starts over.
const MINING_TICKS = 10;
const attackDefinitions = { attacked: live({ decreased: [tAA] }), mining: variable(0), swingEnded: variable(1) };
const attackUpdate = [
  set("animator.mining", { sub: [1, "animator.swingEnded"] }, "animator.attacked"),
  set("animator.swingEnded", 0, "animator.attacked"),
  set("animator.swingEnded", 1, OR(NOT(state("entityIsSwinging")), cmp(tAA, ">=", MINING_TICKS))),
];
const attacked = "animator.attacked";
const mining = cmp("animator.mining", "==", 1);
const stillNotRiding = AND(state("entityIsStandingStill"), NOT(state("entityIsRiding")));
const stanceWindow = AND(cmp(tAA, ">=", 10), cmp(tAA, "<", 60), state("entityIsOnGround"));
const onGroundOrJumping = OR(state("entityIsOnGround"), AND(cmp("entityTicksInAir", "<=", 14), NOT(state("entityIsInWater")), NOT(elytraFlying)));
const stanceSprintCond = AND(cmp(tAA, ">=", 10), cmp(tAA, "<", 60), onGroundOrJumping, state("entityIsSprinting"));
const stanceStillCond = AND(stanceWindow, NOT(state("entityIsSprinting")), state("entityIsStandingStill"));
/** The combo starts over a while after the last attack. */
const comboReset = set("machine.combo", 0, cmp(tAA, ">", 20));
/** A combo's first move as its machine's first branch: an attack can be what enters the machine, whose connections are only checked from the next frame on. */
const firstMove = (move: string): Obj => ({ when: AND(attacked, cmp("machine.combo", "==", 0)), then: move, do: [set("machine.combo", 1)] });
/** The connections for the moves after it. */
const nextMoves = (order: string[]): Obj[] => order.map((n, k) =>
  conn(n, AND(attacked, cmp("machine.combo", "==", k)), [set("machine.combo", (k + 1) % order.length)])).slice(1);
const centerZero = clip(PL("center_zero"), {}, { smoothing: { center: 3.33 }, vectorModes: { center: "slide" } });
poseClip(join(CLIPS, "player", "center_zero.json"), {}, { center: [0, 0, 0] });


// --- sword slashes: baked clips, the look direction wrapped around the baked head part -------------------
// Everything the bit computes with its hand multiplier is marked "@mirror"; the still-standing legs
// are not (the bit poses them the same way for both hands).
function slashNode(name: string, clipname: string, byAttack: boolean, mainSmoothing: number, mainSnap: boolean, headSmoothing: number | null,
                   stillCond: Obj, itemSmoothing: number | null, itemSnap: boolean, stillExtra: Obj[] | null = null): Obj {
  const frame = byAttack ? tAA : null;
  const part = (bones: string[], mods: Mods): Obj => clip(PL(clipname), frame ? { bones, frame } : { bones }, mods);
  const pose = [
    mirrored(part(["body", "leftArm", "leftForeArm", "rightForeArm", "center.position"],
                  { smoothing: { body: 1.11, leftArm: 3.33, leftForeArm: 3.33, rightForeArm: 3.33, center: 3.33 }, vectorModes: { center: "slide" } })),
    mirrored(part(["rightArm"], { smoothing: { rightArm: mainSmoothing }, snap: mainSnap })),
    mirrored(part(["rightHeldItem"], { smoothing: itemSmoothing ? { rightHeldItem: itemSmoothing } : {}, snap: itemSnap })),
    alsoWhen(mirrored(headSmoothing ? withSmoothing(drv("head", "X", "entityHeadPitch", { space: "override" }), { head: headSmoothing }) : drv("head", "X", "entityHeadPitch", { space: "override" })), locomotionLeavesHead),
    alsoWhen(mirrored(part(["head"], { space: "pre" })), locomotionLeavesHead),
    // the head looks where the player looks, whichever hand swings: not mirrored
    alsoWhen(drv("head", "Y", "entityHeadYaw"), locomotionLeavesHead),
    when(clip(PL(clipname + "_still"), { bones: ["leftLeg", "rightLeg", "leftForeLeg", "rightForeLeg", "root.position"] }, { smoothing: { leftLeg: 3.33, rightLeg: 3.33, leftForeLeg: 3.33, rightForeLeg: 3.33, root: [null, 1.67, null] }, vectorModes: { root: "slide" } }), stillCond),
    when(mirrored(clip(PL(clipname + "_still"), { bones: ["root.rotation"] }, { smoothing: { root: 3.33 } })), stillCond),
  ];
  if (stillExtra) pose.push(...stillExtra.map((x) => when(mirrored(x), stillCond)));
  return poseNode(pose);
}

// up / inward: the legs and fore legs are left to the locomotion's smoothing
function slashNodeKeepLegs(node: Obj): Obj {
  poseOf(node).at(-2)["@smoothing"] = { root: [null, 1.67, null] };
  return node;
}

const swordTrail = when(item("mobends:sword_trail", { resetOnEnter: true }), AND(cmp(tAA, "<", 4), prop("attackActionType", "SWORD")));
const slashes: Record<string, Obj> = {
  slash_up: slashNodeKeepLegs(slashNode("attack_slash_up", "slash_up", true, 1.11, false, 1.11, stillNotRiding, 1.11, true)),
  slash_inward: slashNodeKeepLegs(slashNode("attack_slash_inward", "slash_inward", true, 1.11, false, 1.11, stillNotRiding, 1.11, true)),
  slash_down: slashNode("attack_slash_down", "slash_down", false, 3.33, true, 1.11, stillNotRiding, null, true, [drv("head", "Y", null, { const: -30 })]),
  slash_outward: slashNode("attack_slash_outward", "slash_outward", false, 3.33, true, 1.11, stillNotRiding, null, true, [drv("head", "Y", null, { const: -30 })]),
};
// the whirl: head unsmoothed, render rotation snapped, the global offset dips moving too. A rider
// can't start one (animator.canSpinAttack), but can mount during one: the crouch and the dip then
// stop, or the legs would go through the mount (#238).
const whirl = slashNode("attack_whirl_slash", "slash_whirl", true, 3.33, true, null, stillNotRiding, 1.11, false);
poseOf(whirl)[poseOf(whirl).length - 1] = when(clip(PL("slash_whirl_still"), {}, { smoothing: { leftLeg: 3.33, rightLeg: 3.33, leftForeLeg: 3.33, rightForeLeg: 3.33 } }), stillNotRiding);
poseOf(whirl).splice(3, 0, when(clip(PL("slash_whirl"), { bones: ["root.position"], frame: tAA }, { smoothing: { root: [null, 1.67, null] }, vectorModes: { root: "slide" } }), NOT(state("entityIsRiding"))));
poseOf(whirl).splice(4, 0, mirrored(clip(PL("slash_whirl"), { bones: ["root.rotation"], frame: tAA }, { snap: true })));
// The whirl's still clip has no root position track, so slashNode's still legs item (legs and root
// position) goes: the one above writes the legs.
const whirlPose = poseOf(whirl) as Obj[];
whirlPose.splice(whirlPose.findIndex((item) => {
  const c = item["core:clip"] as Obj | undefined;
  return c?.animationKey === PL("slash_whirl_still") && (c.bones as string[] | undefined)?.includes("root.position");
}), 1);
slashes.slash_whirl = whirl;
for (const node of Object.values(slashes)) {
  poseOf(node).unshift(swordTrail);
}
// the whirl feeds the trail for its whole duration and clears it while its first half tick lasts
poseOf(whirl)[0] = item("mobends:sword_trail", {});
poseOf(whirl).unshift(when(item("mobends:sword_trail", { add: false, resetEachFrame: true }), cmp(tAA, "<", 0.5)));

// --- attack stance: two breathing clocks (sin(t/5), cos(t/5.7)) split into two clips ----------------------
// The bit's arm angles are 60h + 5 sin(t/5) etc.: the constant carries the hand multiplier, the
// breathing does not, so the constants mirror while the sways only change arm.
cycleClip(join(CLIPS, "player", "stance_breath0.json"), (p) => ({
  body: rotations(["X", 20 + Math.sin(p) * 2]),
  rightArm: rotations(["Z", Math.sin(p) * 5]),
  head: onBody(rotations(["X", 20 + Math.sin(p) * 2]), rotations(["Y", -30], ["X", -(20 + Math.sin(p) * 2)])) }));
cycleClip(join(CLIPS, "player", "stance_breath1.json"), (p) => ({
  leftArm: rotations(["Z", Math.cos(p) * 5]),
  rightArm: rotations(["Y", Math.cos(p) * 5]) }));
poseClip(join(CLIPS, "player", "stance_arms.json"), { rightArm: rotations(["Z", 60]), leftArm: rotations(["Z", -60]) });
poseClip(join(CLIPS, "player", "stance_const.json"), {
  rightLeg: rotations(["X", -30], ["Z", 10], ["Y", 25]), leftLeg: rotations(["X", -30], ["Z", -10], ["Y", -25]),
  rightForeLeg: rotations(["X", 30]), leftForeLeg: rotations(["X", 30]),
  rightForeArm: rotations(["X", -20]), leftForeArm: rotations(["X", -60]),
  rightHeldItem: rotations(["X", 65]), root: rotations(["Y", -30]) }, { root: [0, -2, 0] });
const b0frame = looped(scaled("ticks", 1 / 5.0));
const b1frame = looped(scaled("ticks", 1 / 5.7));
const stance: Obj = poseNode([
  mirrored(clip(PL("stance_arms"), {}, { smoothing: { rightArm: 3.33, leftArm: 3.33 } })),
  clip(PL("stance_breath0"), { frame: b0frame, bones: ["body"] }, { smoothing: { body: 3.33 } }),
  swapped(clip(PL("stance_breath0"), { frame: b0frame, bones: ["rightArm"] }, { space: "post" })),
  mirrored(clip(PL("stance_breath0"), { frame: b0frame, bones: ["head"] }, { space: "pre" })),
  swapped(clip(PL("stance_breath1"), { frame: b1frame, bones: ["leftArm"] }, { space: "post" })),
  swapped(clip(PL("stance_breath1"), { frame: b1frame, bones: ["rightArm"] }, { space: "pre" })),
  mirrored(clip(PL("stance_const"), {}, { smoothing: { rightLeg: 3.33, leftLeg: 3.33, rightForeLeg: 3.33, leftForeLeg: 3.33, rightForeArm: 3.33, leftForeArm: 3.33,
                                                          rightHeldItem: 3.33, root: { rotation: 3.33, position: [null, 1.67, null] } }, vectorModes: { root: "slide" } })),
  clip(PL("stance_kneel"), { frame: "entityTicksAfterTouchdown" }, { when: cmp("entityTicksAfterTouchdown", "<", 1 / 0.15), smoothing: { body: 1 }, vectorModes: { root: "snap" } }),
], { on: { update: [comboReset] } });
poseClip(join(CLIPS, "player", "stance_sprint_abs.json"), { rightArm: rotations(["Z", 60], ["Y", 60]), rightHeldItem: rotations(["X", 45]) });
poseClip(join(CLIPS, "player", "stance_sprint_pre.json"), { body: rotations(["Y", 20]), leftArm: rotations(["Z", -30]) });
const stanceSprint: Obj = poseNode([
  when(item("mobends:sword_trail", { velocity: [0, 0, -10] }), prop("attackActionType", "SWORD")),
  centerZero,
  mirrored(clip(PL("stance_sprint_abs"), {}, { smoothing: { rightHeldItem: 3.33 } })),
  mirrored(clip(PL("stance_sprint_pre"), {}, { space: "pre" })),
], { on: { update: [comboReset] } });
const swordIdle: Obj = poseNode([], { on: { update: [comboReset] } });

// --- fists: punches (alternating arm) and the guard -----------------------------------------------------
const legsStill = { rightLeg: rotations(["X", -30], ["Z", 10]), leftLeg: rotations(["X", -30], ["Y", -25], ["Z", -10]),
                    rightForeLeg: rotations(["X", 30]), leftForeLeg: rotations(["X", 30]) };
poseClip(join(CLIPS, "player", "punch_still.json"), legsStill, { root: [0, -2, 0] });
poseClip(join(CLIPS, "player", "punch_right_abs.json"), {
  rightArm: rotations(["Y", -90]), leftArm: rotations(["Z", -20], ["X", -90]),
  rightForeArm: rotations(), leftForeArm: rotations(["X", -80]), body: rotations(["Y", -20]), root: rotations() });
poseClip(join(CLIPS, "player", "punch_right_pre.json"), { rightArm: rotations(["Y", 10]) });
poseClip(join(CLIPS, "player", "punch_right_still.json"), { body: rotations(["Y", -40]), root: rotations(["Y", -20]) });
poseClip(join(CLIPS, "player", "punch_left_abs.json"), {
  leftArm: rotations(["Y", 100]), rightArm: rotations(["X", -90], ["Z", 20]),
  leftForeArm: rotations(), rightForeArm: rotations(["X", -80]), body: rotations(["Y", 20]), root: rotations() });
poseClip(join(CLIPS, "player", "punch_left_pre.json"), { leftArm: rotations(["Y", -16]) });
// Standing, the body twists 20° further than the head turned back from it (to the right, after
// either fist), and the head went with it.
poseClip(join(CLIPS, "player", "punch_still_head.json"), { head: rotations(["Y", -20]) });
poseClip(join(CLIPS, "player", "punch_left_still.json"), { body: rotations(), root: rotations(["Y", -20]) });
// The still-standing parts (crouched legs, lowered root, turned model) only off a mount, as the slashes (#238).
function punchNode(side: string): Obj {
  const [arm, other] = side === "right" ? ["rightArm", "leftArm"] : ["leftArm", "rightArm"];
  const [fore, otherFore] = [arm.replace("Arm", "ForeArm"), other.replace("Arm", "ForeArm")];
  return poseNode([
    clip(PL(`punch_${side}_abs`), {}, { smoothing: { [arm]: 1.11, [other]: 3.33, [fore]: 1.11, [otherFore]: 3.33, body: 1.67 } }),
    drv(arm, "X", "entityHeadPitch", { offset: -90 }),
    clip(PL(`punch_${side}_pre`), {}, { space: "pre" }),
    when(clip(PL("punch_still"), {}, { smoothing: { rightLeg: 3.33, leftLeg: 3.33, rightForeLeg: 3.33, leftForeLeg: 3.33, root: [null, 1.67, null] }, vectorModes: { root: "slide" } }), stillNotRiding),
    when(clip(PL(`punch_${side}_still`), {}, { smoothing: { body: 1.67 } }), stillNotRiding),
    when(clip(PL("punch_still_head"), {}, { space: "pre" }), stillNotRiding),
  ]);
}
poseClip(join(CLIPS, "player", "fist_guard_abs.json"), {
  ...legsStill,
  root: rotations(["Y", -20]),
  rightArm: rotations(["X", -90], ["Z", 20]), leftArm: rotations(["X", -90], ["Z", -20]),
  rightForeArm: rotations(["X", -80]), leftForeArm: rotations(["X", -80]) }, { root: [0, -2, 0] });
poseClip(join(CLIPS, "player", "fist_guard_pre.json"), { body: rotations(["X", 10]), head: onBody(rotations(["X", 10]), rotations(["X", -10], ["Y", -20])) });
const fistGuardBones = ["rightArm", "leftArm", "rightForeArm", "leftForeArm", "rightLeg", "leftLeg", "rightForeLeg", "leftForeLeg", "root.position"];
// Standing still, not riding: on a mount the crouched legs and the lowered root would go through it (#238).
const fistGuard: Obj = poseNode([
  when(clip(PL("fist_guard_abs"), { bones: fistGuardBones }, { smoothing: { rightArm: 3.33, leftArm: 3.33, rightForeArm: 3.33, leftForeArm: 3.33,
                                                                              rightLeg: 3.33, leftLeg: 3.33, rightForeLeg: 3.33, leftForeLeg: 3.33, root: [null, 1.67, null] }, vectorModes: { root: "slide" } }), stillNotRiding),
  when(mirrored(clip(PL("fist_guard_abs"), { bones: ["root.rotation"] }, { smoothing: { root: 3.33 } })), stillNotRiding),
  when(clip(PL("fist_guard_pre"), { bones: ["body"] }, { space: "pre" }), stillNotRiding),
  when(mirrored(clip(PL("fist_guard_pre"), { bones: ["head"] }, { space: "pre" })), stillNotRiding),
]);
const fistsIdle: Obj = poseNode([]);

// --- tool swing: curves over the swing progress (sin(sqrt(p) * 2pi) is steep near 0: dense samples there) -
const swingSamples = range(129).map((k) => (k / 128) ** 2);
const swingPhase = (p: number) => Math.sqrt(p) * 6.2831855;
curveClip(join(CLIPS, "player", "tool_body.json"), (p) => ({ body: rotations(["Y", mcSin(swingPhase(p)) * 30]) }), swingSamples, 1);
curveClip(join(CLIPS, "player", "tool_arm.json"), (p) => ({ rightArm: rotations(["X", mcSin(swingPhase(p)) * 50 - 30]) }), swingSamples, 1);
curveClip(join(CLIPS, "player", "tool_arm_post.json"), (p) => ({ rightArm: rotations(["Z", mcCos(swingPhase(p)) * -20 + 10]) }), swingSamples, 1);
poseClip(join(CLIPS, "player", "tool_rest.json"), { center: rotations() }, { center: [0, 0, 0] });
poseClip(join(CLIPS, "player", "tool_sneak_body.json"), { body: rotations(["X", 20]) });
const swingFrame = "entitySwingProgress";
function alsoWhen(it: Obj, cond: Obj): Obj {
  return when(it, "@when" in it ? AND(it["@when"], cond) : cond);
}
const tool: Obj = poseNode([
  clip(PL("tool_rest"), {}, { smoothing: { center: 3.33 }, vectorModes: { center: "slide" } }),
  clip(PL("tool_body"), { frame: swingFrame }, { smoothing: { body: 1.25 } }),
  when(clip(PL("tool_sneak_body"), {}, { space: "pre" }), state("entityIsSneaking")),
  alsoWhen(withSmoothing(drv("head", "X", "entityHeadPitch", { space: "override" }), { head: 1.25 }), locomotionLeavesHead),
  alsoWhen(drv("head", "Y", "entityHeadYaw"), locomotionLeavesHead),
  clip(PL("tool_arm"), { frame: swingFrame }, { snap: true }),
  clip(PL("tool_arm_post"), { frame: swingFrame }, { space: "post" }),
].map((x) => {
  const it = alsoWhen(x, state("entityIsSwinging"));
  // the head looks where the player looks, whichever hand swings: not mirrored
  const rotate = x["core:rotate"];
  if (rotate && rotate.bone === "head" && rotate.axis === "y") return it;
  return (JSON.stringify(x).includes("tool_arm") ? swapped : mirrored)(it);
}));

// Sneaking bends the body (sneak_body: 25 +- 5 degrees over the stride), and the arms with it: an arm
// that aims or points is turned back, to hold as it does standing.
const sneakBend = value("entityLimbSwing", { scale: 2 * 0.6662, fn: "cos", mul: -5, add: -25 });
const levelArm = (arm: string, amount?: string): Obj => when(drv(arm, "X", (amount ? { mul: [sneakBend, amount] } : sneakBend) as Obj), "animator.sneakBent");

// --- item use: eating, bow, shield; one node per active hand ---------------------------------------------
function useNodes(): Record<string, Obj> {
  const nodes: Record<string, Obj> = {};
  for (const [side, h] of [["right", 1], ["left", -1]] as const) {
    const [arm, other] = side === "right" ? ["rightArm", "leftArm"] : ["leftArm", "rightArm"];
    const [fore, otherFore] = [arm.replace("Arm", "ForeArm"), other.replace("Arm", "ForeArm")];
    const otherSide = side === "right" ? "left" : "right";
    const eatSamples = range(65).map((k) => k / 64);
    curveClip(join(CLIPS, "player", `eat_arm_${side}.json`), (b) => ({ [arm]: rotations(["X", b * -80], ["Z", 45 * b * h]) }), eatSamples, 1);
    cycleClip(join(CLIPS, "player", `eat_head_${side}.json`), (p) => ({ head: rotations(["X", mcCos(p) * 5], ["Y", 15 * h]) }));
    // the arm comes up over 1 / 0.15 ticks, then the head chews
    const eatUp = 1 / 0.15;
    nodes[`eat_${side}`] = poseNode([
      clip(PL(`eat_arm_${side}`), { frame: "node.bringUp" }),
      drv(fore, "X", "node.bringUp", { scale: -45, space: "override" }),
      when(clip(PL(`eat_head_${side}`), { frame: looped("ticks") }), cmp("nodeTicksElapsed", ">=", eatUp)),
    ], { define: { bringUp: live({ linstep: ["nodeTicksElapsed", 0, eatUp] }) } });
    // bow: the off arm's Z part is a curve over the head pitch
    const pitchSamples = range(65).map((k) => -90 + 180 * k / 64);
    // keyframe times run 0..180 for a pitch of -90..90
    curveClip(join(CLIPS, "player", `bow_offarm_${side}.json`),
              (t) => ({ [other]: rotations(["Z", (-mcCos((t - 90) / 180 * 3.1415927) * 40 + 40) * h]) }), pitchSamples.map((p) => p + 90), 180);
    nodes[`bow_${side}`] = poseNode([
      centerZero,
      withSmoothing(drv("head", "X", "entityHeadPitch", { space: "override" }), { head: 2 }),
      // the head looks along the aim, not turning with the body; on a ladder the body faces the wall, and the head with it
      when(drv("head", "Y", "entityHeadYaw"), NOT(state("entityIsClimbing"))),
      when(drv("head", "Y", "entityClimbingBodyYaw"), state("entityIsClimbing")),
      when(withSmoothing(drv("body", "Y", "node.aimedBowTicks", { scale: 5 * h, offset: -50 * h, space: "override" }), { body: 1.25 }), NOT(state("entityIsClimbing"))),
      when(drv("body", "Y", "entityHeadYaw"), NOT(state("entityIsClimbing"))),
      when(withSmoothing(drv("body", "Y", "entityClimbingBodyYaw", { space: "override" }), { body: 1.25 }), state("entityIsClimbing")),
      withSmoothing(drv(arm, "X", "entityHeadPitch", { offset: -90, space: "override" }), { [arm]: 1.25 }),
      drv(arm, "Y", "node.aimedBowTicks", { scale: -5 * h, offset: 50 * h }),
      withSmoothing(drv(other, "Y", null, { const: 80 * h, space: "override" }), { [other]: 1 }),
      clip(PL(`bow_offarm_${side}`), { frame: { add: ["entityHeadPitch", 90] } }, { space: "pre" }),
      drv(other, "X", "entityHeadPitch", { offset: -90, min: -160 }),
      withSmoothing(drv(fore, "X", null, { const: 0, space: "override" }), { [fore]: 1 }),
      drv(otherFore, "X", "node.aimedBowTicks", { scale: -3, space: "override" }),
      // what the off hand holds (a shield) stays upright, as vanilla has it: turned back by the arm's roll and the elbow's bend
      withSmoothing(drv(`${otherSide}HeldItem`, "Y", null, { const: -80 * h, space: "override" }), { [`${otherSide}HeldItem`]: 2 }),
      drv(`${otherSide}HeldItem`, "X", "node.aimedBowTicks", { scale: 3 }),
    ], { define: { aimedBowTicks: live({ min: ["entityItemUseTicks", 15] }) } });
    nodes[`shield_${side}`] = poseNode([
      drv(arm, "Y", "node.bringUp", { scale: -45 * h, space: "override" }),
      drv(fore, "X", "node.bringUp", { scale: -45, space: "override" }),
    ], { define: { bringUp: live({ linstep: ["nodeTicksElapsed", 0, 1 / 0.7] }) } });
    const raise = (ticks: number): Obj => ({ bringUp: live({ linstep: ["nodeTicksElapsed", 0, ticks] }) });
    const up = (angle: unknown): Obj => ({ mul: [angle, "node.bringUp"] });
    nodes[`trident_${side}`] = poseNode([
      withSmoothing(drv(arm, "X", up(value("entityHeadPitch", { scale: 0.25, offset: -160 })), { space: "override" }), { [arm]: 2 }),
      withSmoothing(drv(fore, "X", "node.bringUp", { scale: -20, space: "override" }), { [fore]: 2 }),
      levelArm(arm, "node.bringUp"),
    ], { define: raise(4) });
    nodes[`spyglass_${side}`] = poseNode([
      withSmoothing(drv(arm, "X", up(value("entityHeadPitch", { offset: -110, min: -137.5 })), { space: "override" }), { [arm]: 1 }),
      drv(arm, "Y", up(value("entityHeadYaw", { offset: -15 * h }))),
      withSmoothing(drv(fore, "X", null, { const: 0, space: "override" }), { [fore]: 1 }),
      levelArm(arm, "node.bringUp"),
    ], { define: raise(1 / 0.35) });
    nodes[`horn_${side}`] = poseNode([
      withSmoothing(drv(arm, "X", up(value("entityHeadPitch", { min: -68.75, max: 68.75, clampFirst: true, offset: -70 })), { space: "override" }), { [arm]: 2 }),
      drv(arm, "Y", up(value("entityHeadYaw", { offset: -30 * h }))),
      withSmoothing(drv(fore, "X", "node.bringUp", { scale: -15, space: "override" }), { [fore]: 2 }),
      levelArm(arm, "node.bringUp"),
    ], { define: raise(1 / 0.3) });
    nodes[`brush_${side}`] = poseNode([
      withSmoothing(drv(arm, "X", up(value("entityHeadPitch", { min: -20, max: 90, clampFirst: true, scale: 0.4, offset: -60 })), { space: "override" }), { [arm]: 2 }),
      drv(arm, "Y", up({ add: [value("entityHeadYaw", { offset: -10 * h }), value("entityItemUseTicks", { scale: 2 * Math.PI / 10, fn: "sin", mul: 15 })] })),
      withSmoothing(drv(fore, "X", "node.bringUp", { scale: -25, space: "override" }), { [fore]: 2 }),
      levelArm(arm, "node.bringUp"),
    ], { define: raise(3) });
    nodes[`crossbow_${side}`] = poseNode([
      withSmoothing(drv(arm, "X", null, { const: degrees(-0.97079635), space: "override" }), { [arm]: 2 }),
      drv(arm, "Y", null, { const: degrees(-0.8) * h }),
      withSmoothing(drv(other, "X", { lerp: [degrees(-0.97079635), -90, "node.charge"] }, { space: "override" }), { [other]: 2 }),
      drv(other, "Y", { lerp: [degrees(0.4) * h, degrees(0.85) * h, "node.charge"] }),
      withSmoothing(drv(fore, "X", null, { const: 0, space: "override" }), { [fore]: 2 }),
      withSmoothing(drv(otherFore, "X", null, { const: 0, space: "override" }), { [otherFore]: 2 }),
    ], { define: { charge: live({ linstep: ["entityItemUseTicks", 0, { "core:crossbow_charge_time": [] }] }) } });
    nodes[`crossbow_aim_${side}`] = poseNode([
      withSmoothing(drv(arm, "X", "entityHeadPitch", { offset: degrees(0.1 - Math.PI / 2), space: "override" }), { [arm]: 2.5 }),
      drv(arm, "Y", "entityHeadYaw", { offset: degrees(-0.3) * h }),
      withSmoothing(drv(other, "X", "entityHeadPitch", { offset: degrees(-1.5), space: "override" }), { [other]: 2.5 }),
      drv(other, "Y", "entityHeadYaw", { offset: degrees(0.6) * h }),
      withSmoothing(drv(fore, "X", null, { const: -5, space: "override" }), { [fore]: 2.5 }),
      withSmoothing(drv(otherFore, "X", null, { const: -20, space: "override" }), { [otherFore]: 2.5 }),
      levelArm(arm), levelArm(other),
    ]);
    nodes[`spear_${side}`] = spearNode(side);
  }
  return nodes;
}

const axeMoves: Record<string, Record<string, [number, number]>> = {
  axe_chop: { armX: [-170, -15], armY: [0, 0], armZ: [25, -10], foreArmX: [-50, -10], bodyX: [-10, 25], bodyY: [25, -20], itemY: [30, 0] },
  axe_diagonal: { armX: [-150, -30], armY: [20, -30], armZ: [40, -35], foreArmX: [-45, -10], bodyX: [-5, 20], bodyY: [30, -40], itemY: [45, 20] },
  axe_sweep: { armX: [0, 0], armY: [-100, 40], armZ: [70, 80], foreArmX: [-50, -10], bodyX: [5, 15], bodyY: [-40, 35], itemY: [0, 0] },
};
const axeSwing = (bone: string, ax: Axis, pose: [number, number], space = "pre"): Obj => drv(bone, ax, { "machine.swing": pose }, { space });
const lungeCond = AND(stillNotRiding, NOT(state("entityIsSneaking")), NOT(state("entityIsInWater")));
function axeNode(m: Record<string, [number, number]>): Obj {
  return poseNode([
    when(item("mobends:sword_trail", { add: false, resetEachFrame: true }), cmp(tAA, "<", 2.5)),
    when(item("mobends:sword_trail", {}), AND(cmp(tAA, ">=", 2.5), cmp(tAA, "<", 5), prop("attackActionType", "AXE"))),
    centerZero,
    mirrored(withSmoothing(axeSwing("body", "X", m.bodyX, "override"), { body: 1.11 })),
    mirrored(axeSwing("body", "Y", m.bodyY)),
    mirrored(withSmoothing(axeSwing("rightArm", "X", m.armX, "override"), { rightArm: 1.11 })),
    mirrored(axeSwing("rightArm", "Z", m.armZ)),
    mirrored(axeSwing("rightArm", "Y", m.armY)),
    mirrored(withSmoothing(axeSwing("rightForeArm", "X", m.foreArmX, "override"), { rightForeArm: 1.11 })),
    mirrored(withSmoothing(axeSwing("leftArm", "X", [-35, 20], "override"), { leftArm: 3.33 })),
    mirrored(drv("leftArm", "Z", "machine.strength", { scale: -10 })),
    mirrored(withSmoothing(drv("leftForeArm", "X", "machine.strength", { scale: -30, space: "override" }), { leftForeArm: 3.33 })),
    mirrored(withSmoothing(axeSwing("rightHeldItem", "Y", m.itemY, "override"), { rightHeldItem: 1.11 })),
    ...([["leftLeg", -35], ["leftForeLeg", 35], ["rightLeg", 20], ["rightForeLeg", 15]] as const).map(([bone, angle]) =>
      when(mirrored(withSmoothing(drv(bone, "X", "machine.lunge", { scale: angle, space: "override" }), { [bone]: 3.33 })), lungeCond)),
    when(item("core:translate", { bone: "root", y: { mul: ["machine.lunge", -2] } }, { space: "override", smoothing: { root: [null, 1.67, null] }, vectorModes: { root: "slide" } }), lungeCond),
  ]);
}
const axeStanceSprint: Obj = poseNode([
  centerZero,
  mirrored(drv("body", "Y", null, { const: 20 })),
  mirrored(withSmoothing(drv("rightArm", "X", null, { const: 30, space: "override" }), { rightArm: 3.33 })),
  mirrored(drv("rightArm", "Z", null, { const: 20 })),
  mirrored(withSmoothing(drv("rightForeArm", "X", null, { const: 0, space: "override" }), { rightForeArm: 3.33 })),
  mirrored(drv("leftArm", "Z", null, { const: -30 })),
  mirrored(withSmoothing(drv("rightHeldItem", "Y", null, { const: 0, space: "override" }), { rightHeldItem: 3.33 })),
], { on: { update: [comboReset] } });
const axeOrder = Object.keys(axeMoves);
const axeMachine: Obj = {
  defaultOnEntry: "axe_idle",
  "@define": {
    combo: variable(0),
    windUp: live({ smoothstep: [tAA, 0, 2.5] }), strike: live({ smoothstep: [tAA, 2.5, 5] }),
    strength: live({ sub: [1, { smoothstep: [tAA, 8, 14] }] }), lunge: live({ mul: ["machine.strike", "machine.strength"] }),
  },
  "@functions": {
    swing: { params: { windUp: "constant", strike: "constant" },
             body: { mul: [{ add: [{ mul: ["arg.windUp", "machine.windUp"] }, { mul: [{ sub: ["arg.strike", "arg.windUp"] }, "machine.strike"] }] }, "machine.strength"] } },
  },
  select: [
    firstMove(axeOrder[0]),
    { when: AND(cmp(tAA, ">=", 14), cmp(tAA, "<", 60), onGroundOrJumping, state("entityIsSprinting"), NOT(state("entityIsInWater"))), then: "axe_stance_sprint" },
    { when: cmp(tAA, ">=", 14), then: "axe_idle" },
  ],
  "@connections": nextMoves(axeOrder),
  nodes: {
    axe_idle: poseNode([], { on: { update: [comboReset] } }), axe_stance_sprint: axeStanceSprint,
    ...Object.fromEntries(Object.entries(axeMoves).map(([name, m]) => [name, axeNode(m)])),
  },
};

const STAB_TICKS = 18;
const stabbing = cmp(tAA, "<", STAB_TICKS);
const stab: Obj = poseNode([
  centerZero,
  mirrored(withSmoothing(drv("body", "Y", "node.bodyYaw", { space: "override" }), { body: 1.25 })),
  when(drv("body", "X", null, { const: 20 }), state("entityIsSneaking")),
  mirrored(withSnap(drv("rightArm", "X", { add: [value("entityHeadPitch", { offset: -44.16, min: -120, max: 30 }),
                                                  { mul: ["node.prepare", 90] }, { mul: ["node.attack", -120] }, { mul: ["node.retract", 30] }, "node.bend"] }, { space: "override" }))),
  swapped(drv("rightArm", "Y", "entityHeadYaw")),
  mirrored(drv("rightArm", "Y", "node.bodyYaw", { scale: -1, offset: -5.73 })),
  mirrored(withSnap(drv("rightForeArm", "X", "node.bend", { scale: -1, space: "override" }))),
  mirrored(withSnap(drv("rightHeldItem", "X", { mul: [{ sub: ["node.attack", "node.retract"] }, 70] }, { space: "override" }))),
].map((it) => alsoWhen(it, stabbing)), { define: {
  prepare: live({ smoothstep: [tAA, 0, 0.05 * STAB_TICKS] }),
  attack: live({ pow: [{ linstep: [tAA, 0.05 * STAB_TICKS, 0.2 * STAB_TICKS] }, 2] }),
  retract: live({ easeInOut: [{ linstep: [tAA, 0.4 * STAB_TICKS, STAB_TICKS] }, 4] }),
  bodyYaw: live({ add: [{ mul: ["node.prepare", 20] }, { mul: ["node.attack", -35] }, { mul: ["node.retract", 15] }] }),
  bend: live({ mul: [{ sub: ["node.prepare", "node.attack"] }, 30] }),
} });

// --- the node graph ---------------------------------------------------------------------------------------
// Using an item comes first (a node per active hand), then the attack family of the held item. A family
// is a machine: its selector says where it rests, its connections play the moves on every attack.
const useTypes: [string, string][] = [["eat", "FOOD"], ["bow", "BOW"], ["shield", "SHIELD"], ["trident", "TRIDENT"], ["spyglass", "SPYGLASS"],
                                       ["horn", "HORN"], ["brush", "BRUSH"], ["crossbow", "CROSSBOW"], ["spear", "SPEAR"]];
const useBranches: Obj[] = useTypes.map(([base, typ]) => ({
  when: prop("useActionType", typ),
  then: ["right", "left"].map((side) => ({ when: prop("activeHandSide", side.toUpperCase()), then: `${base}_${side}` })),
}));
const chargedCrossbow = (side: string): Obj => ({ "core:charged_crossbow_side": [side] });
// A loaded crossbow is aimed by the hand it is in, the main hand first. One in the other hand waits for
// the main hand's attacks: it isn't aimed until a combo is over. Rowing keeps both hands on the oars.
const mainSide = (side: string) => (side === "left" ? state("entityIsLeftHanded") : NOT(state("entityIsLeftHanded")));
const aimsMain = (side: string) => AND(chargedCrossbow(side), mainSide(side));
const aimsOff = (side: string) => AND(chargedCrossbow(side), cmp(tAA, ">=", 20));
const aimsCrossbow = AND(NOT(rowing), NOT(state("entityIsSwinging")), OR(aimsMain("right"), aimsMain("left"), aimsOff("right"), aimsOff("left")));
const crossbowAim = (node: string): Obj => ({ when: aimsCrossbow, then: [
  { when: aimsMain("right"), then: `${node}_right` },
  { when: aimsMain("left"), then: `${node}_left` },
  { when: chargedCrossbow("right"), then: `${node}_right` },
  { then: `${node}_left` },
] });
const crawlAttack = (side: string) => ({ [side + "Arm"]: 1, [side + "ForeArm"]: 1, [side + "HeldItem"]: 1, body: 1.5 });
const crawlMove = (name: string, side = "right", wrap = mirrored) => poseNode([wrap(clip(PL(name), { frame: tAA }, { smoothing: crawlAttack(side) }))]);
function crawlCombo(rest: string, ticks: number, moves: Record<string, Obj>): Obj {
  const order = Object.keys(moves);
  return {
    defaultOnEntry: rest,
    "@define": { combo: variable(0) },
    select: [firstMove(order[0]), { when: cmp(tAA, ">=", ticks), then: rest }],
    "@connections": nextMoves(order),
    nodes: { [rest]: poseNode([], { on: { update: [comboReset] } }), ...moves },
  };
}
const crawlMachines: Record<string, Obj> = {
  crawl_sword: crawlCombo("crawl_sword_rest", CRAWL_SLASH_TICKS, { crawl_slash_in: crawlMove("crawl_slash_in"), crawl_slash_out: crawlMove("crawl_slash_out") }),
  crawl_axe: crawlCombo("crawl_axe_rest", CRAWL_CHOP_TICKS, { crawl_chop: crawlMove("crawl_chop"), crawl_chop_diagonal: crawlMove("crawl_chop_diagonal") }),
  crawl_fists: crawlCombo("crawl_fists_rest", CRAWL_PUNCH_TICKS, { crawl_punch_right: crawlMove("crawl_punch_right", "right", (it) => it),
                                                crawl_punch_left: crawlMove("crawl_punch_left", "left", (it) => it) }),
};
const crawlNodes: Record<string, Obj> = {
  crawl_stab: crawlMove("crawl_stab"),
  crawl_tool: poseNode([mirrored(alsoWhen(clip(PL("crawl_tool"), { frame: swingFrame }, { smoothing: crawlAttack("right") }), state("entityIsSwinging")))]),
};
for (const side of ["right", "left"]) {
  const other = side === "right" ? "left" : "right";
  const held = (b: string) => ({ [b + "Arm"]: 2, [b + "ForeArm"]: 2, [b + "HeldItem"]: 2 });
  const aimUp = (b: string) => drv(b + "Arm", "X", "entityHeadPitch", { scale: 0.5, min: -30, max: 0 });
  const pose = (name: string, both = false, frame?: Obj) => clip(PL(`crawl_${name}_${side}`), frame ?? {}, { smoothing: both ? { ...held(side), ...held(other) } : held(side) });
  crawlNodes[`crawl_eat_${side}`] = poseNode([pose("eat"), drv("head", "X", { mul: [{ sin: [{ mul: ["ticks", 1.4] }] }, 4] }, { space: "post" })]);
  crawlNodes[`crawl_bow_${side}`] = poseNode([pose("bow", true), aimUp(side), aimUp(other)]);
  crawlNodes[`crawl_shield_${side}`] = poseNode([pose("shield")]);
  crawlNodes[`crawl_trident_${side}`] = poseNode([pose("trident")]);
  crawlNodes[`crawl_spear_${side}`] = poseNode([pose("spear"), aimUp(side)]);
  crawlNodes[`crawl_spyglass_${side}`] = poseNode([pose("spyglass")]);
  crawlNodes[`crawl_horn_${side}`] = poseNode([pose("horn")]);
  crawlNodes[`crawl_brush_${side}`] = poseNode([pose("brush"),
    drv(side + "Arm", "Z", value("entityItemUseTicks", { scale: 2 * Math.PI / 10, fn: "sin", mul: 12 }))]);
  crawlNodes[`crawl_crossbow_${side}`] = poseNode([pose("crossbow", true, { frame: "node.charge" })],
    { define: { charge: live({ linstep: ["entityItemUseTicks", 0, { "core:crossbow_charge_time": [] }] }) } });
  crawlNodes[`crawl_crossbow_aim_${side}`] = poseNode([pose("crossbow_aim", true), aimUp(side)]);
}
const crawlUse = (base: string): Obj => ({ then: ["right", "left"].map((side) => ({ when: prop("activeHandSide", side.toUpperCase()), then: `crawl_${base}_${side}` })) });
const crawlBranch: Obj = { when: state("entityIsCrawling"), then: [
  ...useTypes.map(([base, typ]) => ({ when: prop("useActionType", typ), ...crawlUse(base) })),
  crossbowAim("crawl_crossbow_aim"),
  { when: prop("attackActionType", "SWORD"), then: "crawl_sword" },
  { when: AND(prop("attackActionType", "AXE"), NOT(mining)), then: "crawl_axe" },
  { when: prop("attackActionType", "FISTS"), then: "crawl_fists" },
  { when: AND(prop("attackActionType", "STAB"), NOT(mining)), then: [{ when: cmp(tAA, "<", CRAWL_STAB_TICKS), then: "crawl_stab" }, { then: "idle" }] },
  { when: prop("attackActionType", "TOOL"), then: "crawl_tool" },
  { then: "idle" },
] };
const attackBranch: Obj = {
  then: [
    // a fresh SwordAction or PunchingAction starts its count over: the machine's state does on entry
    { when: prop("attackActionType", "SWORD"), then: "sword" },
    { when: prop("attackActionType", "FISTS"), then: "fists" },
    // before the tools, which mobends:attack_action takes an axe and a trident for as well
    { when: AND(prop("attackActionType", "AXE"), NOT(mining)), then: "axe" },
    { when: AND(prop("attackActionType", "STAB"), NOT(mining)), then: "stab" },
    { when: prop("attackActionType", "TOOL"), then: [{ when: AND(rowing, NOT(state("entityIsSwinging"))), then: "idle", transitionDuration: 5 }, { then: "tool" }] },
  ],
};
const slashOrder = ["slash_up", "slash_down", "slash_inward", "slash_outward", "slash_whirl"];
// The player's sword combo ends with a whirl, where the animator allows it (animator.canSpinAttack:
// the player's spinAttack option, not riding, and not flying with an elytra); otherwise the combo
// starts over.
const canSpin = "animator.canSpinAttack";
const slashByCombo = [
  ...slashOrder.map((n, k) => conn(n, AND(attacked, cmp("machine.combo", "==", k), ...(k === 4 ? [canSpin] : [])), [set("machine.combo", (k + 1) % 5)])).slice(1),
  conn(slashOrder[0], AND(attacked, cmp("machine.combo", "==", 4), NOT(canSpin)), [set("machine.combo", 1)]),
];
const punchConns = [conn("punch_right", AND(attacked, cmp("machine.fist", "==", 0)), [set("machine.fist", 1)]),
                    conn("punch_left", AND(attacked, cmp("machine.fist", "==", 1)), [set("machine.fist", 0)])];

// No move plays until the next attack; the stance while in its window. A slash isn't in the
// selector, which chooses nothing for ten ticks after an attack, so it plays until then.
const swordMachine: Obj = {
  defaultOnEntry: "sword_idle",
  "@define": { combo: variable(0) },
  select: [
    firstMove(slashOrder[0]),
    { when: AND(rowing, cmp(tAA, ">=", 10)), then: "sword_idle", transitionDuration: 5 },
    { when: stanceSprintCond, then: "stance_sprint" },
    { when: stanceStillCond, then: "stance" },
    { when: cmp(tAA, ">=", 10), then: "sword_idle" },
  ],
  "@connections": slashByCombo,
  nodes: { sword_idle: swordIdle, stance, stance_sprint: stanceSprint, ...slashes },
};
// A fresh PunchingAction starts with the left fist; after a punch the guard, then the fists rest.
const fistsMachine: Obj = {
  defaultOnEntry: "punch_left",
  "@define": { fist: variable(0) },
  select: [
    { when: AND(rowing, cmp(tAA, ">=", 10)), then: "fists_idle", transitionDuration: 5 },
    { when: AND(cmp(tAA, ">=", 10), cmp(tAA, "<", 60)), then: "fist_guard" },
    { when: cmp(tAA, ">=", 60), then: "fists_idle" },
  ],
  "@connections": punchConns,
  nodes: { fists_idle: fistsIdle, punch_right: punchNode("right"), punch_left: punchNode("left"), fist_guard: fistGuard },
};

const actionLayer: Obj = { "@when": NOT(state("entityIsSleeping")), "@fade": 2, defaultOnEntry: "idle",
                           select: [crawlBranch, ...useBranches, crossbowAim("crossbow_aim"), attackBranch],
                           nodes: { idle: poseNode([]), tool, stab, ...useNodes(), ...crawlNodes },
                           machines: { sword: swordMachine, fists: fistsMachine, axe: axeMachine, ...crawlMachines },
                           // a left-handed player plays the hand-dependent items as their mirror image
                           mirror: { "@when": state("entityIsLeftHanded"),
                                     pairs: [["leftArm", "rightArm"], ["leftForeArm", "rightForeArm"], ["leftLeg", "rightLeg"], ["leftForeLeg", "rightForeLeg"],
                                             ["leftHeldItem", "rightHeldItem"]] } };

const groundAction = OR("animator.standing", "animator.walking", "animator.sprinting");

// --- standing on its feet: core:step_turn while the player stands still ------------------------------
// The player's legs as the IK sees them: the biped's legs turn at the middle of the hips, and their
// knees (split at half, hinged at the front) sit under it; the soles are 1.9 to the side.
const playerLeg = (upper: string, lower: string, side: number): Obj =>
  ({ upper, lower, hip: [0, 12, 0], knee: [0, 6, -2], foot: [1.9 * side, 6, 2] });
// Aiming an item other than the bow (entityIsDrawingBow), from loading a crossbow to holding it aimed.
const aiming = OR(...["TRIDENT", "SPYGLASS", "HORN", "BRUSH", "CROSSBOW", "SPEAR"].map((typ) => prop("useActionType", typ)), aimsCrossbow);
// The sword's stance, as the action layer takes it: on its feet too, wider apart.
const inStance = AND(prop("attackActionType", "SWORD"), stanceStillCond);
// Standing still on the ground, not sneaking (the sneak poses the legs), well after an attack or in
// the sword's stance (the slashes, the punches and the fist guard pose the legs and turn the whole
// model, and a swing turns vanilla's body to the head), not aiming a bow or another item (the arms
// aim from the body), and once a landing's kneel is over (it lowers the whole model).
const onFeet = AND("animator.standing", NOT(state("entityIsSneaking")), OR(cmp(tAA, ">=", 60), inStance), NOT(state("entityIsDrawingBow")), NOT(aiming),
                   cmp("entityTicksAfterTouchdown", ">=", 6.666666666666667));
const plantedLayer: Obj = {
  "@comment": "The player stands on its feet as the villager and the zombie do: while it stands still (see onFeet), and in the sword's stance, its feet wider apart, core:step_turn plants them in the world and turns the body only as far as they have stepped. It walks, runs and does the rest by its clips, the driver off; it comes back on at once when the player stands, each foot planted where the legs are drawn (placeFromPose), a foot further than finishDrift from its place stepping back under the body; it goes off over two ticks as the player sets off, and at once otherwise (an attack, the sneak, a bow), whatever comes next smoothing the legs and the whole model from where the driver drew them. RenderPlayer draws the model at 0.9375 of its size, so a block is 16 / 0.9375 model units. The head keeps looking where the player looks.",
  defaultOnEntry: "planted",
  nodes: { planted: poseNode([
    // On at once; off over two ticks as it sets off (the hips ease back up with it), and at once
    // otherwise, as an attack, a ladder or the sneak take over: what poses the legs and the whole model
    // then smooths them from where the driver drew them (fading out, it would snap them on its way).
    item("core:accumulate", { inout: "node.onFeet", rate: { if: [onFeet, 4, { if: [state("entityIsStandingStill"), -4, -0.5] }] }, min: 0, max: 1 }),
    item("core:step_turn", {
      weight: "node.onFeet",
      unitsPerBlock: 17.0667,
      legs: [playerLeg("rightLeg", "rightForeLeg", -1), playerLeg("leftLeg", "leftForeLeg", 1)],
      placeFromPose: true,
      // In the sword's stance the feet stand wide apart, the left one ahead (the right one for a
      // left-handed player, whose stance is mirrored); its lowering (the root) and its side-on turn
      // (the render rotation, eased in) are followed, the feet staying planted.
      spread: { if: [inStance, 4, 0] },
      stagger: { if: [inStance, { if: [state("entityIsLeftHanded"), -3, 3] }, 0] },
      followRoot: true, rootTicks: 1.7,
      beneathTurnTicks: 3,
      // Turning in few, large steps: a foot steps once the body is 40° past it (squaring up only past
      // 25° after a step), up to 120° at a time, the next lifting before the body has caught up, the
      // body following its feet on a stiff spring (a stiffness of 1.6 and a damping of 2.2 over
      // 3-tick steps, played 1.5 times slower).
      turnThreshold: 40, finishThreshold: 25, finishWindow: 30, maxStepAngle: 120,
      stepDuration: 4.5, stepHeight: 3, stepPause: 0, strideLength: 12, minStepDuration: 3,
      finishDrift: 4, driftThreshold: 5, settleAngle: 35, resetDistance: 20,
      bodyStiffness: 0.711, bodyDamping: 1.467,
      crouch: 0, walkCrouch: 1, crouchDrop: 4,
      impactDepth: 0.6, impactTime: 3, weightShift: 0.6, weightRoll: 1.5,
      out: { turnLag: "node.turnLag" },
    }),
    item("core:rotate", { bone: "head", axis: "y", angle: { sub: [{ clamp: [{ add: ["entityHeadYaw", "node.turnLag"] }, -85, 85] }, "entityHeadYaw"] } }, { space: "pre" }),
  ], { define: { onFeet: variable(0), turnLag: variable(0) } }) },
};
function torchArm(side: string): Obj[] {
  const arm = side + "Arm";
  return [drv(arm, "X", "entityHeadPitch", { scale: 0.5, offset: -90, space: "override" }), drv(arm, "Y", "entityHeadYaw", { scale: 0.7 }),
          clip(PL(`torch_forearm_${side}`))];
}
const torchMain = prop("mainHandItem", "minecraft:torch");
const torchOff = prop("offHandItem", "minecraft:torch");
// The upper-body layers follow the locomotion through these, not its nodes.
const player: Obj = {
  formatVersion: 2,
  "@define": { jumping: live(jumping), bounced: live(bounced), standing: live(chooses(playerSelect, "stand")),
               walking: live(chooses(playerSelect, "walk")), sprinting: live(chooses(playerSelect, "sprint")),
               ...elytraFlyingDefinition, ...attackDefinitions,
               // the sneaking layer bends the body
               sneakBent: live(AND(state("entityIsSneaking"), groundAction)),
               // unless the player turned it off, is riding, or flies with an elytra
               canSpinAttack: live(AND("option.spinAttack", NOT(state("entityIsRiding")), NOT(elytraFlying))) },
  "@on": { update: attackUpdate },
  layers: [
    // item rotations are reset every frame before the layers run, easing back once a layer above lets go
    { defaultOnEntry: "reset", nodes: { reset: poseNode([clip(PL("reset_items"), {}, { smoothing: { rightHeldItem: 3.33, leftHeldItem: 3.33 } })]) } },
    { select: playerSelect, nodes },
    // sneaking overlay on the ground states
    { "@when": "animator.sneakBent", "@fade": 2, defaultOnEntry: "sneak", nodes: { sneak: poseNode([
          clip(PL("sneak_base"), { frame: limbFrame }, { smoothing: { rightLeg: 1, leftLeg: 1, rightArm: 1.25, leftArm: 1.25, root: [null, 1.67, null], center: 3.33 }, vectorModes: { root: "retarget", center: "slide" } }),
          clip(PL("sneak_forelegs"), { frame: limbFrame }, { smoothing: { leftForeLeg: 3.33, rightForeLeg: 3.33 } }),
          clip(PL("sneak_swing"), { frame: limbFrame, weight: "entityLimbSwingAmount" }, { space: "post" }),
          clip(PL("sneak_body"), { frame: limbFrame }, { space: "post" }),
        ]) } },
    // torch holding while standing or walking (not sprinting)
    { "@when": AND(OR("animator.standing", "animator.walking"), OR(torchMain, torchOff)), "@fade": 2, defaultOnEntry: "torch", nodes: { torch: poseNode([
          // the main hand holds the torch if it has one, else the off hand; the arm follows the primary hand
          ...torchArm("right").map((x) => when(x, AND(torchMain, NOT(state("entityIsLeftHanded"))))),
          ...torchArm("left").map((x) => when(x, AND(torchMain, state("entityIsLeftHanded")))),
          ...torchArm("left").map((x) => when(x, AND(NOT(torchMain), torchOff, NOT(state("entityIsLeftHanded"))))),
          ...torchArm("right").map((x) => when(x, AND(NOT(torchMain), torchOff, state("entityIsLeftHanded")))),
        ]) } },
    // items and attacks (the BipedActionController)
    actionLayer,
    // standing on its feet
    plantedLayer,
    // the cape is physics, kept as a driver
    { defaultOnEntry: "cape", nodes: { cape: poseNode([item("mobends:cape", { bone: "cape" })]) } },
  ] };


// ---- squid: the vanilla tentacle wave over the interpolated squid rotation --------------------------
const SQ = (n: string) => clipKey("squid", n);
function squidBase(t: number, active: boolean): Record<string, Quaternion> {
  const out: Record<string, Quaternion> = {};
  const sr = t + 1.1;
  const f = Math.max(0.0, sr / Math.PI);
  const angle = active ? mcSin(f * f * Math.PI) * 60 : 0;
  for (const i of range(8)) {
    out[`tentacle_${i}_0`] = rotations(["X", angle], ["Y", i * -360.0 / 8 + 90.0]);
  }
  return out;
}
function squidSections(t: number, active: boolean): Record<string, Quaternion> {
  const out: Record<string, Quaternion> = {};
  for (const i of range(8)) {
    for (const j of range(9, 1)) {
      out[`tentacle_${i}_${j}`] = rotations(["X", active ? -(mcSin((t + 1.1) + j * 0.1) * 10) : 0]);
    }
  }
  return out;
}
const squidSamples = range(513).map((k) => 2 * Math.PI * k / 512);
curveClip(join(CLIPS, "squid", "swim_base.json"), (t) => squidBase(t, true), squidSamples, 2 * Math.PI);
poseClip(join(CLIPS, "squid", "swim_base_rest.json"), squidBase(0, false));
curveClip(join(CLIPS, "squid", "swim_sections.json"), (t) => squidSections(t, true), squidSamples, 2 * Math.PI);
poseClip(join(CLIPS, "squid", "swim_sections_rest.json"), squidSections(0, false));
const squidBaseSmoothing = Object.fromEntries(range(8).map((i) => [`tentacle_${i}_0`, 10]));
const squidSectionSmoothing = Object.fromEntries(range(8).flatMap((i) => range(9, 1).map((j) => [`tentacle_${i}_${j}`, 10])));
const squidFrame = "entity.rotation";
const squid: Obj = { formatVersion: 2, layers: [{ defaultOnEntry: "swim", nodes: { swim: poseNode([
  when(clip(SQ("swim_base"), { frame: squidFrame }, { smoothing: squidBaseSmoothing }), state("entity.prevRotationLow")),
  when(clip(SQ("swim_base_rest"), {}, { smoothing: squidBaseSmoothing }), NOT(state("entity.prevRotationLow"))),
  when(clip(SQ("swim_sections"), { frame: squidFrame }, { smoothing: squidSectionSmoothing }), state("entity.rotationLow")),
  when(clip(SQ("swim_sections_rest"), {}, { smoothing: squidSectionSmoothing }), NOT(state("entity.rotationLow"))),
]) } }] };


// ---- spider: IK leg drivers for the ground gaits, data for the jump and the death ----------------------
const SP = (n: string) => clipKey("spider", n);
const spiderHead = [withSnap(drv("head", "X", "entityHeadPitch", { space: "override" })), drv("head", "Y", "entityHeadYaw")];
poseClip(join(CLIPS, "spider", "rest.json"), { center: rotations(), root: rotations() }, { center: [0, 0, 0] });
const spiderRest = clip(SP("rest"), {}, { smoothing: { center: 1 }, vectorModes: { center: "slide" } });
const spiderLimbs = [
  { phase: 0, minDist: 20, maxDist: 10, minRot: -80, maxRot: -50 }, { phase: 0.3, minDist: 20, maxDist: 10, minRot: -80, maxRot: -50 },
  { phase: 0.3, minDist: 15, maxDist: 15, minRot: -30, maxRot: 10 }, { phase: 0, minDist: 15, maxDist: 15, minRot: -30, maxRot: 10 },
  { phase: 0.4, minDist: 7, maxDist: 15, minRot: 20, maxRot: 50 }, { phase: 0.7, minDist: 7, maxDist: 15, minRot: 20, maxRot: 50 },
  { phase: 0.7, minDist: 10, maxDist: 20, minRot: 60, maxRot: 80 }, { phase: 0.4, minDist: 10, maxDist: 20, minRot: 60, maxRot: 80 },
];
/**
 * The legs drivers' state: where they publish the ground level (a node state, which the body
 * follows), and the layer state that has them replant the feet.
 */
const spiderLegsState = (publishes: boolean): Obj =>
  (publishes ? { out: { groundLevel: "node.groundLevel" }, reset: "layer.resetLimbs" } : { reset: "layer.resetLimbs" });
const bodyBob = (fn: string, sign: number) => value("ticks", { scale: 0.2, fn, mul: 0.4 * sign });
const spIdle: Obj = poseNode([
  item("mobends:spider_idle_legs", { groundLevel: value("ticks", { scale: 0.1, fn: "sin", mul: 0.5 }), bodyX: bodyBob("sin", 1), bodyZ: bodyBob("cos", 1), kneelDuration: 10, kneelAmplitude: 4, kneelLead: 0,
                                     ...spiderLegsState(true) }),
  withSnap(item("core:translate", { bone: "root", x: bodyBob("sin", 1), y: value("node.groundLevel", { scale: -1 }), z: bodyBob("cos", -1) }, { space: "override" })),
  ...spiderHead, spiderRest,
], { define: { groundLevel: variable(0) } });
const spMove: Obj = poseNode([
  item("mobends:spider_moving_legs", { swing: value("entityLimbSwing", { scale: 0.6662 }), groundLevel: value("ticks", { scale: 0.6, fn: "mcsin", mul: 1.2 }), kneelDuration: 10, kneelAmplitude: 3, kneelLead: 0.2, limbs: spiderLimbs,
                                       ...spiderLegsState(true) }),
  withSnap(item("core:translate", { bone: "root", x: bodyBob("mcsin", 1), y: value("node.groundLevel", { scale: -1 }), z: bodyBob("mccos", -1) }, { space: "override" })),
  ...spiderHead, spiderRest,
], { define: { groundLevel: variable(0) } });
poseClip(join(CLIPS, "spider", "crawl_rest.json"), { center: rotations() }, { center: [0, -10, 0] });
const spCrawl: Obj = poseNode([
  item("mobends:spider_moving_legs", { swing: value("entityDistanceMoved", { scale: 5 }), groundLevel: value("entityDistanceMoved", { scale: 3, fn: "mcsin", mul: 1.2 }), limbs: spiderLimbs,
                                       ...spiderLegsState(false) }),
  ...spiderHead,
  withSmoothing(drv("root", "X", null, { const: -90, space: "override" }), { root: 1.67 }), drv("root", "Y", "entity.crawlYaw"),
  clip(SP("crawl_rest"), {}, { smoothing: { center: 2 }, vectorModes: { center: "slide" } }),
]);
// jump: legs fan out to their natural yaw and bend with the vertical motion
function naturalYaw(i: number): number {
  const ny = -((i / 7) * 2 - 1);
  return degrees(i % 2 === 1 ? -ny * 1.3 : ny * 1.3);
}
poseClip(join(CLIPS, "spider", "jump.json"), Object.fromEntries(range(8).map((i) => [`leg${i + 1}`, rotations(["Y", naturalYaw(i)])])), { root: [0, 0, 0] });
const jumpMotion = (mul: number, add: number) => value("entityMotionY", { scale: -5, min: -1, max: 1, mul, add });
const alternate = (i: number) => (i % 2 ? -1 : 1);
// Nothing in the jump reads resetLimbs: the next legs driver to start does, and replants the feet.
const spJump: Obj = poseNode([
  withSnap(clip(SP("jump"), { bones: ["root.position"] })),
  clip(SP("jump"), { bones: range(8).map((i) => `leg${i + 1}`) }, { smoothing: Object.fromEntries(range(8).map((i) => [`leg${i + 1}`, 1])) }),
  ...range(8).map((i) => drv(`leg${i + 1}`, "Z", jumpMotion(25 * alternate(i), -20 * alternate(i)), { space: "post" })),
  ...range(8).map((i) => withSmoothing(drv(`foreLeg${i + 1}`, "Z", jumpMotion(-40 * alternate(i), -70 * alternate(i)), { space: "override" }),
                                     { [`foreLeg${i + 1}`]: 1 })),
  // The root is the rest clip's (the jump clip's legs item has no track of it).
  ...spiderHead, clip(SP("rest"), {}, { smoothing: { center: 1, root: 1.67 }, vectorModes: { center: "slide" } }),
], { on: { enter: [set("layer.resetLimbs", 1)] } });
// death: legs splay (instant), sway with the last limb swing, and wiggle with a decaying speed
const deathZ = [-45, 45, -33.3, 33.3, -33.3, 33.3, -45, 45];
const deathY = [45, -45, 22.5, -22.5, -22.5, 22.5, -45, 45];
poseClip(join(CLIPS, "spider", "death.json"), {
  ...Object.fromEntries(range(8).map((i) => [`leg${i + 1}`, rotations(["Z", deathZ[i]], ["Y", deathY[i]])])),
  ...Object.fromEntries(range(8).map((i) => [`foreLeg${i + 1}`, rotations(["Z", i % 2 ? 89 : -89])])) });
const swingPhases = [0.0, 0.0, Math.PI, Math.PI, Math.PI / 2, Math.PI / 2, Math.PI * 3 / 2, Math.PI * 3 / 2];
cycleClip(join(CLIPS, "spider", "death_sway_y.json"), (ls) => Object.fromEntries(range(8).map((i) =>
  [`leg${i + 1}`, rotations(["Y", -(mcCos(ls * 2.0 + swingPhases[i]) * 0.4) * alternate(i)])])), 128);
cycleClip(join(CLIPS, "spider", "death_sway_z.json"), (ls) => Object.fromEntries(range(8).map((i) =>
  [`leg${i + 1}`, rotations(["Z", Math.abs(mcSin(ls + swingPhases[i]) * 0.4) * alternate(i)])])), 128);
const wigglePhases = [0, Math.PI / 4, Math.PI / 2, Math.PI / 4 * 3];
cycleClip(join(CLIPS, "spider", "death_wiggle.json"), (ph) => Object.fromEntries(range(8).map((i) =>
  [`leg${i + 1}`, rotations(["Z", mcCos(ph + wigglePhases[i % 4])])])), 128);
const amountDeg = value("entityLimbSwingAmount", { scale: 180 / Math.PI });
const spDeath: Obj = poseNode([
  item("core:accumulate", { inout: "node.wiggleSpeed", rate: -0.1, min: 0 }),
  item("core:accumulate", { inout: "node.wigglePhase", rate: value("node.wiggleSpeed", { scale: 2, offset: 0.3 }) }),
  item("core:translate", { bone: "root", y: 10 }, { space: "override", smoothing: { root: [null, 3.33, null] }, vectorModes: { root: "slide" } }),
  ...spiderHead,
  withSnap(clip(SP("death"))),
  clip(SP("death_sway_y"), { frame: limbFrame, weight: amountDeg }, { space: "pre" }),
  clip(SP("death_sway_z"), { frame: limbFrame, weight: amountDeg }, { space: "pre" }),
  clip(SP("death_wiggle"), { frame: looped("node.wigglePhase"), weight: value("node.wiggleSpeed", { scale: 10, offset: 10 }) }, { space: "pre" }),
], { define: { wiggleSpeed: variable(1), wigglePhase: variable(0) } });
// the controller's decision chain
const spider: Obj = { formatVersion: 2, layers: [{ "@define": { resetLimbs: variable(1), jumping: live(jumping) }, defaultOnEntry: "idle",
  select: [
    { when: cmp("entityHealth", "<=", 0), then: "death" },
    { when: { "mobends:is_beside_climbable": [] }, then: "crawl" },
    { when: "layer.jumping", then: "jump" },
    { when: state("entityIsStandingStill"), then: "idle" },
    { then: "move" },
  ],
  nodes: { idle: spIdle, move: spMove, jump: spJump, crawl: spCrawl, death: spDeath } }] };

// the skeleton's controller runs the biped action controller as well: bow, sword, tool, fists
const skeletonActions = structuredClone(actionLayer);
delete skeletonActions["@when"]; delete skeletonActions["@fade"]; // only players sleep
skeletonActions.select = skeletonActions.select.filter((b: Obj) => JSON.stringify(b) !== JSON.stringify(crawlBranch));
for (const name of Object.keys(crawlNodes)) delete skeletonActions.nodes[name];
for (const name of Object.keys(crawlMachines)) delete skeletonActions.machines[name];
// Only players whirl: the skeleton's combo is the first four slashes, starting over after the fourth.
const skeletonSword = skeletonActions.machines.sword;
delete skeletonSword.nodes.slash_whirl;
skeletonSword["@connections"] = nextMoves(slashOrder.slice(0, 4));
skeleton.layers.push(skeletonActions);
// the action layer reads animator.elytraFlying and animator.sneakBent (a skeleton never flies nor
// sneaks, but its tool swing and its aiming ask)
skeleton["@define"] = { ...elytraFlyingDefinition, ...attackDefinitions, sneakBent: live(false) };
skeleton["@on"] = { update: attackUpdate };

// --- the skeleton standing on its feet: core:step_turn while it stands still -------------------------
// ModelSkeleton's legs are 2 wide and turn where vanilla's do, 2 to the side of the middle; their
// knees (split at half, hinged at the front) sit 1 ahead of it, the soles right under the hips.
const skeletonLeg = (upper: string, lower: string, side: number): Obj =>
  ({ upper, lower, hip: [2 * side, 12, 0], knee: [0, 6, -1], foot: [0, 6, 1] });
// Standing still on the ground, well after an attack (the slashes and the punches pose the legs and
// turn the whole model), not aiming a bow or another item (the arms aim from the body, which would lag the head),
// and once a landing's kneel is over (it lowers the whole model).
const skeletonOnFeet = AND("animator.standing", cmp(tAA, ">=", 60), NOT(state("entityIsDrawingBow")), NOT(aiming),
                           cmp("entityTicksAfterTouchdown", ">=", 6.666666666666667));
skeleton.layers.push({
  "@comment": "The skeleton stands on its feet as the player and the zombie do, lightly: while it stands still (see onFeet), core:step_turn plants them in the world and turns the body only as far as they have stepped, in quick steps. It walks, strafes and attacks by its clips, the driver off; it comes back on at once when the skeleton stands, each foot planted where the legs are drawn (placeFromPose), a foot further than finishDrift from its place stepping back under the body; it goes off over two ticks as the skeleton sets off, and at once otherwise (an attack, a bow). The head keeps looking where the skeleton looks.",
  defaultOnEntry: "planted",
  nodes: { planted: poseNode([
    item("core:accumulate", { inout: "node.onFeet", rate: { if: [skeletonOnFeet, 4, { if: [state("entityIsStandingStill"), -4, -0.5] }] }, min: 0, max: 1 }),
    item("core:step_turn", {
      weight: "node.onFeet",
      unitsPerBlock: 16,
      legs: [skeletonLeg("rightLeg", "rightForeLeg", -1), skeletonLeg("leftLeg", "leftForeLeg", 1)],
      placeFromPose: true,
      turnThreshold: 25, maxStepAngle: 45,
      stepDuration: 5, stepHeight: 2.5, stepPause: 1, strideLength: 12, minStepDuration: 3,
      finishDrift: 4, driftThreshold: 5, settleAngle: 4, resetDistance: 20,
      bodyStiffness: 0.2, bodyDamping: 0.7,
      crouch: 0, walkCrouch: 1, crouchDrop: 4,
      impactDepth: 0.4, impactTime: 2, weightShift: 0.4, weightRoll: 1,
      out: { turnLag: "node.turnLag" },
    }),
    item("core:rotate", { bone: "head", axis: "y", angle: { sub: [{ clamp: [{ add: ["entityHeadYaw", "node.turnLag"] }, -85, 85] }, "entityHeadYaw"] } }, { space: "pre" }),
  ], { define: { onFeet: variable(0), turnLag: variable(0) } }) },
});



// ---- mobs described by model definitions (bends/models/*.json): generic walkers ---------------------
// Their legs are split at the knee by the definition; the gait swings the upper segment like the
// vanilla model did and bends the lower one when the leg trails.
type Leg = [upper: string, lower: string | null, phase: number];
const W = (folder: string, n: string) => clipKey(folder, n);
const legBones = (legs: Leg[]) => legs.flatMap(([upper, lower]) => (lower ? [upper, lower] : [upper]));

/** legs: list of (upper, lower, phase). A looping cycle over the limb swing at unit amplitude. */
function walkerGait(folder: string, legs: Leg[], upperAmp = 55, lowerAmp = 35): Obj {
  const frame = (p: number) => {
    const out: Record<string, Quaternion> = {};
    for (const [upper, lower, phase] of legs) {
      const swing = mcCos(p + phase);
      out[upper] = rotations(["X", swing * upperAmp]);
      if (lower) {
        out[lower] = rotations(["X", (1 - swing) * 0.5 * lowerAmp]);
      }
    }
    return out;
  };
  cycleClip(join(CLIPS, folder, "walk.json"), frame);
  return clip(W(folder, "walk"), { frame: limbFrame, weight: "entityLimbSwingAmount" }, { smoothing: Object.fromEntries(legBones(legs).map((b) => [b, 1.25])) });
}

/** A slow breathing sway of the listed bones on the tick clock. */
function walkerIdle(folder: string, bones: [string, number][]): Obj {
  cycleClip(join(CLIPS, folder, "idle.json"), (p) => Object.fromEntries(bones.map(([b, amp]) => [b, rotations(["X", mcCos(p) * amp])])));
  return clip(W(folder, "idle"), { frame: looped(scaled("ticks", 0.09)) }, { smoothing: Object.fromEntries(bones.map(([b]) => [b, 2])) });
}

/**
 * The legs hanging straight: under the idle, so a mob that stops walking settles instead of
 * holding its last stride (nothing else in the stand pose touches the legs).
 */
function walkerRest(folder: string, bones: string[], smoothing = 2): Obj {
  poseClip(join(CLIPS, folder, "rest.json"), Object.fromEntries(bones.map((b) => [b, rotations()])));
  return clip(W(folder, "rest"), {}, { smoothing: Object.fromEntries(bones.map((b) => [b, smoothing])) });
}

function walkerJump(folder: string, legs: Leg[], upperAngle = -20, lowerAngle = 35): Obj {
  poseClip(join(CLIPS, folder, "jump.json"), {
    ...Object.fromEntries(legs.map(([upper]) => [upper, rotations(["X", upperAngle])])),
    ...Object.fromEntries(legs.filter(([, lower]) => lower).map(([, lower]) => [lower!, rotations(["X", lowerAngle])])) });
  return clip(W(folder, "jump"), {}, { smoothing: Object.fromEntries(legBones(legs).map((b) => [b, 3.33])) });
}

/**
 * The head following the look direction. Over a clip that poses the head, the yaw composes onto it
 * (PRE); where nothing else poses the head it has to set it (OVERRIDE): a PRE / POST rotation with
 * nothing under it composes onto the bone's last target, so it would add up frame after frame.
 */
function headLookOver(headBone: string, clipPosesHead: boolean): Obj[] {
  return [withSmoothing(drv(headBone, "Y", "entityHeadYaw", { space: clipPosesHead ? "pre" : "override" }), { [headBone]: 2 }),
          drv(headBone, "X", "entityHeadPitch", { space: "post" })];
}

function walkerAnimator(folder: string, legs: Leg[], idleBones: [string, number][], extra: Obj[] = [], headBone = "head"): Obj {
  const look = headLookOver(headBone, false);
  const idleLook = headLookOver(headBone, idleBones.some(([bone]) => bone === headBone));
  const stand = poseNode([walkerRest(folder, legBones(legs)), walkerIdle(folder, idleBones), ...idleLook, ...extra]);
  const walk = poseNode([walkerGait(folder, legs), ...look, ...extra]);
  const jump = poseNode([walkerJump(folder, legs), ...look, ...extra]);
  return { formatVersion: 2, "@define": { jumping: live(jumping) }, layers: [{ select: locomotionSelect, nodes: { stand, walk, jump } }] };
}

// vanilla ModelQuadruped: legs 1 and 4 swing together, 2 and 3 opposite
const quadLegs: Leg[] = [["leg1", "foreLeg1", 0.0], ["leg2", "foreLeg2", Math.PI], ["leg3", "foreLeg3", Math.PI], ["leg4", "foreLeg4", 0.0]];
const quadruped = walkerAnimator("quadruped", quadLegs, [["head", 2.0], ["body", 1.0]]);
// the cow's layer, which extends it, follows the walk through it
quadruped["@define"].walking = live(chooses(locomotionSelect, "walk"));
const chickenWings = [withSmoothing(drv("rightWing", "Z", "entity.wingAngle", { space: "override" }), { rightWing: 1 }),
                      withSmoothing(drv("leftWing", "Z", "entity.wingAngle", { scale: -1, space: "override" }), { leftWing: 1 })];
const chicken = walkerAnimator("chicken", [["rightLeg", "foreRightLeg", 0.0], ["leftLeg", "foreLeftLeg", Math.PI]], [["head", 2.0]], chickenWings);

const animators: [string, Obj][] = [
  ["biped", biped], ["skeleton", skeleton], ["pig_zombie", pigZombie], ["player", player], ["squid", squid], ["spider", spider],
  ["quadruped", quadruped], ["chicken", chicken],
];
// ---- biped body smoothing --------------------------------------------------------------------
// The smoothing above is the procedural bits', but biped entity data used to advance the whole
// model's offset and rotation (now the root's) twice per frame, so on bipeds they got there in half the time. The
// smoothing is linear, so asking for half of it once per frame looks exactly the same.
const BIPEDS = new Set(["biped", "skeleton", "pig_zombie", "player"]);
const DOUBLED_BONES = ["root"];

function halved(smoothing: unknown): unknown {
  if (typeof smoothing === "number") return smoothing / 2;
  if (Array.isArray(smoothing)) return smoothing.map((s) => (s === null ? null : halved(s)));
  // A rotation's and a position's apart, {"rotation": ..., "position": ...}: both.
  const split = smoothing as Obj;
  if (typeof smoothing === "object" && smoothing !== null && Object.keys(split).every((k) => k === "rotation" || k === "position")) {
    return Object.fromEntries(Object.entries(split).map(([k, v]) => [k, halved(v)]));
  }
  return { mul: [smoothing, 0.5] };
}

function halveBodySmoothing(node: unknown): void {
  if (Array.isArray(node)) {
    node.forEach(halveBodySmoothing);
    return;
  }
  if (typeof node !== "object" || node === null) return;
  for (const [key, value] of Object.entries(node as Obj)) {
    if ((key === "smoothing" || key === "@smoothing") && typeof value === "object" && value !== null && !Array.isArray(value)) {
      for (const bone of DOUBLED_BONES) {
        if (bone in (value as Obj)) (value as Obj)[bone] = halved((value as Obj)[bone]);
      }
    } else {
      halveBodySmoothing(value);
    }
  }
}

// ---- definitions first ----------------------------------------------------------------------
// Every object's @define comes first, after only what says what the file is (formatVersion,
// extends, @comment), so its names are known before anything reading them. The order means nothing
// to the loader: builders add a scope's definitions wherever is handy.
const HEADER_KEYS = ["formatVersion", "extends", "@comment"];

function definitionsFirst(node: unknown): unknown {
  if (Array.isArray(node)) return node.map(definitionsFirst);
  if (typeof node !== "object" || node === null) return node;
  const object = node as Obj;
  const first = [...HEADER_KEYS, "@define"].filter((key) => key in object);
  const out: Obj = {};
  for (const key of [...first, ...Object.keys(object).filter((key) => !first.includes(key))]) {
    out[key] = definitionsFirst(object[key]);
  }
  return out;
}

// ---- what the upper layers took from below --------------------------------------------------
// A layer's smoothing stays in that layer (see docs/guide/kumo/reference/pose-items.md): a bone an upper layer writes
// outright no longer eases as the layers beneath smoothed it. These nodes give the rotations they
// took from below before that a smoothing of their own, so they look as they did. Added after the
// biped halving: the values are as the files have them.
const rot = (ticks: number) => ({ rotation: ticks });
const heldItems = { leftHeldItem: rot(3.33), rightHeldItem: rot(3.33) };
const slashLegs = { leftLeg: rot(3.33), rightLeg: rot(3.33), rightForeLeg: rot(3.33) };
const punchRoot = { root: rot(1.665) };
const handNodes = (bowForeArm: number): Record<string, Obj> => ({
  tool: { leftArm: rot(2.5), rightArm: rot(2.5) },
  eat_right: { rightArm: rot(2.5), rightForeArm: rot(3.33) },
  eat_left: { leftArm: rot(2.5), leftForeArm: rot(3.33) },
  shield_right: { rightArm: rot(2.5), rightForeArm: rot(3.33) },
  shield_left: { leftArm: rot(2.5), leftForeArm: rot(3.33) },
  bow_right: { leftForeArm: rot(bowForeArm) },
  bow_left: { rightForeArm: rot(bowForeArm) },
  stance_sprint: { leftArm: rot(1.25), rightArm: rot(1.25) },
  slash_up: slashLegs, slash_inward: slashLegs, slash_down: heldItems, slash_outward: heldItems,
  punch_right: punchRoot, punch_left: punchRoot,
});
const NODE_SMOOTHING: Record<string, Record<string, Obj>> = {
  player: {
    ...handNodes(2),
    riding: heldItems, sitting: heldItems,
    torch: { leftArm: rot(2.5), leftForeArm: rot(3.33), rightArm: rot(2.5), rightForeArm: rot(3.33) },
    slash_whirl: { root: rot(1.665), head: rot(2) },
  },
  biped: { riding: heldItems, sitting: heldItems },
  skeleton: handNodes(3.33),
  pig_zombie: { slash: slashLegs },
};

/** Gives every node named in {@code table} its smoothing, first in its core:pose. */
function addNodeSmoothing(node: unknown, table: Record<string, Obj>): void {
  if (Array.isArray(node)) {
    node.forEach((child) => addNodeSmoothing(child, table));
    return;
  }
  if (typeof node !== "object" || node === null) return;
  const nodes = (node as Obj).nodes as Obj | undefined;
  for (const [name, smoothing] of Object.entries(table)) {
    const state = nodes?.[name] as Obj | undefined;
    const pose = state?.["core:pose"] as Obj | undefined;
    if (pose !== undefined) state!["core:pose"] = { smoothing, ...pose };
  }
  Object.values(node as Obj).forEach((child) => addNodeSmoothing(child, table));
}

for (const [name, built] of animators) {
  // A deep copy: the builders share value objects between items.
  const data = definitionsFirst(JSON.parse(JSON.stringify(built))) as Obj;
  if (BIPEDS.has(name)) halveBodySmoothing(data);
  if (name in NODE_SMOOTHING) addNodeSmoothing(data, NODE_SMOOTHING[name]);
  writeFileSync(join(ANIM, name + ".json"), pretty(data) + "\n");
  console.log("wrote", name + ".json");
}
