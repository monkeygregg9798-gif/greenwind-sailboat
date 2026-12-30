// Runs the real add-on script against a small stand-in world:  node test/simulate.mjs
// This checks the sailing logic only. It is not Minecraft.
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import assert from "node:assert/strict";
import { pathToFileURL } from "node:url";

const dir = fs.mkdtempSync(path.join(os.tmpdir(), "greenwind-"));
const fake = path.join(dir, "node_modules/@minecraft/server");
fs.mkdirSync(fake, { recursive: true });
fs.writeFileSync(path.join(fake, "package.json"), '{"type":"module","main":"index.js"}');
fs.writeFileSync(path.join(fake, "index.js"), `
export const sim = { tick: 0, time: 0, loops: [], boats: [], components: {} };
export const GameMode = { Creative: "Creative", Survival: "Survival" };
export class ItemStack { constructor(typeId, amount = 1) { this.typeId = typeId; this.amount = amount; } }
export const system = {
  get currentTick() { return sim.tick; },
  runInterval(fn) { sim.loops.push(fn); },
  beforeEvents: { startup: { subscribe(fn) {
    fn({ itemComponentRegistry: { registerCustomComponent(n, c) { sim.components[n] = c; } } }); } } },
};
export const world = {
  getAbsoluteTime: () => sim.time,
  getDimension: (name) => ({ getEntities: () => name === "overworld" ? sim.boats.filter(b => b.alive) : [] }),
};`);
fs.writeFileSync(path.join(dir, "package.json"), '{"type":"module"}');
fs.copyFileSync(new URL("../src/main.js", import.meta.url), path.join(dir, "main.js"));
const script = await import(pathToFileURL(path.join(dir, "main.js")));
const { sim } = await import(pathToFileURL(path.join(fake, "index.js")));

const SEA = 63; // top water block; the surface is at 63.89
const dimension = {
  getBlock: ({ x, y }) => ({ x, y, isWaterlogged: false, typeId: y <= SEA && x < 500 ? "minecraft:water" : "minecraft:air" }),
  spawnParticle() {},
};

function makePlayer(id) {
  const player = {
    id, typeId: "minecraft:player", move: { x: 0, y: 0 }, sounds: 0, commands: [], bar: "",
    inputInfo: { getMovementVector: () => player.move },
    onScreenDisplay: { setActionBar: (t) => (player.bar = t) },
    playSound: () => player.sounds++,
    runCommand: (c) => player.commands.push(c),
  };
  return player;
}

function makeBoat(yaw, dragFirst) {
  const boat = {
    id: "boat" + Math.random(), alive: true, dimension, riders: [], properties: {},
    location: { x: 0, y: SEA + 1, z: 0 }, velocity: { x: 0, y: 0, z: 0 }, yaw, dragFirst,
    getRotation: () => ({ x: 0, y: boat.yaw }),
    setRotation: (r) => (boat.yaw = r.y),
    getVelocity: () => ({ ...boat.velocity }),
    applyImpulse: (v) => { for (const k of "xyz") boat.velocity[k] += v[k]; },
    getComponent: () => ({ getRiders: () => boat.riders }),
    setProperty: (name, value) => {
      assert.ok(value >= -1 && value <= 1, `${name} out of range: ${value}`);
      boat.properties[name] = value;
    },
  };
  return boat;
}

/** One game tick. Drag is applied before or after moving, since the game's order is not documented. */
function step(boat) {
  sim.tick++;
  sim.loops.forEach((fn) => fn());
  const drag = 0.8;
  if (boat.dragFirst) for (const k of "xz") boat.velocity[k] *= drag;
  for (const k of "xyz") boat.location = { ...boat.location, [k]: boat.location[k] + boat.velocity[k] };
  if (!boat.dragFirst) for (const k of "xz") boat.velocity[k] *= drag;
}

function topSpeed(offset, dragFirst) {
  sim.time = 6000;
  const boat = makeBoat(script.windYaw(sim.time) + offset, dragFirst);
  const player = makePlayer("p");
  boat.riders = [player];
  sim.boats = [boat];
  player.move = { x: 0, y: 1 };
  for (let i = 0; i < 200; i++) step(boat);
  const before = boat.location;
  step(boat);
  return { boat, player, speed: Math.hypot(boat.location.x - before.x, boat.location.z - before.z) * 20 };
}

for (const dragFirst of [false, true]) {
  for (const [name, offset, want] of [["wind behind", 0, 11.24], ["across", 90, 9.35], ["into the wind", 180, 8]]) {
    const { boat, player, speed } = topSpeed(offset, dragFirst);
    console.log(`${dragFirst ? "drag first" : "move first"}  ${name}: ${speed.toFixed(2)} blocks/s  height ${boat.location.y.toFixed(2)}`);
    assert.ok(Math.abs(speed - want) < 0.2, `${name} should be about ${want}`);
    assert.ok(Math.abs(boat.location.y - (SEA + 0.54)) < 0.05, "floats at the waterline");
    assert.match(player.bar, /^Wind from \w+ {2}\| {2}.+ blocks\/s$/);
    assert.ok(player.sounds > 2, "ambience repeats");

    // Let go: it coasts to a stop rather than running on.
    player.move = { x: 0, y: 0 };
    for (let i = 0; i < 150; i++) step(boat);
    assert.ok(Math.hypot(boat.velocity.x, boat.velocity.z) < 0.01, "stops after letting go");

    // Steering: "left" input is +x, so -x turns right, which raises Minecraft yaw.
    const yaw = boat.yaw;
    player.move = { x: -1, y: 1 };
    for (let i = 0; i < 20; i++) step(boat);
    assert.ok(boat.yaw - yaw > 30, "turns right");
    assert.ok(boat.properties["greenwind:steer"] > 0.5, "rudder animates");
    player.move = { x: 1, y: 0 };
    for (let i = 0; i < 40; i++) step(boat);
    assert.ok(boat.properties["greenwind:steer"] < -0.5, "turns left too");

    // Getting out stops the sound and the boat.
    boat.riders = [];
    for (let i = 0; i < 100; i++) step(boat);
    assert.deepEqual(player.commands.slice(-1), ["stopsound @s greenwind.light_wind_ocean"]);
    assert.ok(Math.hypot(boat.velocity.x, boat.velocity.z) < 0.01);
  }
}

// On dry land it falls and does not sail.
const beached = makeBoat(0, false);
beached.location = { x: 600, y: 80, z: 0 };
sim.boats = [beached];
for (let i = 0; i < 10; i++) step(beached);
assert.ok(beached.location.y < 79, "falls when there is no water");

// Placing with the item: only on water, and survival players use one up.
let spawned = 0;
let held = { typeId: "greenwind:sailboat", amount: 1 };
const placer = (typeId) => ({
  selectedSlotIndex: 0,
  getBlockFromViewDirection: () => ({ block: { x: 1, y: SEA, z: 2, typeId }, faceLocation: { x: 0.5, y: 1, z: 0.5 } }),
  getRotation: () => ({ x: 0, y: 45 }),
  getGameMode: () => "Survival",
  getComponent: () => ({ container: { getItem: () => held, setItem: (_, item) => (held = item) } }),
  dimension: { spawnEntity: () => (spawned++, { setRotation() {} }) },
});
sim.components["greenwind:place_on_water"].onUse({ source: placer("minecraft:grass_block") });
assert.equal(spawned, 0);
sim.components["greenwind:place_on_water"].onUse({ source: placer("minecraft:water") });
assert.equal(spawned, 1);
assert.equal(held, undefined);
console.log("All sailing checks passed.");
fs.rmSync(dir, { recursive: true, force: true });
