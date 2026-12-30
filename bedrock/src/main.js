import { system, world, GameMode, ItemStack } from "@minecraft/server";

const BOAT = "greenwind:sailboat";
const SOUND = "greenwind.light_wind_ocean";
const SOUND_TICKS = 60; // the wind-and-waves clip is three seconds long
const RAD = Math.PI / 180;

const boats = new Map(); // boat id -> how it is moving
const listeners = new Map(); // player id -> { player, nextSound, aboard }

const clamp = (value, low, high) => Math.min(high, Math.max(low, value));

/** The direction the wind blows towards, as a Minecraft yaw. Once around in about 20 minutes. */
export function windYaw(time) {
    const yaw = ((time % 24000) / 24000) * 360 + Math.sin(time / 2900) * 40;
    return ((((yaw + 180) % 360) + 360) % 360) - 180;
}

/** Compass point the wind comes from. */
export function windFrom(yaw) {
    const points = ["S", "SW", "W", "NW", "N", "NE", "E", "SE"];
    return points[((Math.round((yaw + 180) / 45) % 8) + 8) % 8];
}

function isWater(block) {
    if (!block) return false;
    return block.typeId === "minecraft:water" || block.typeId === "minecraft:flowing_water" || block.isWaterlogged;
}

/** Height of the water the boat is in or just above, or undefined on dry land. */
function waterSurface(dimension, location) {
    const x = Math.floor(location.x);
    const z = Math.floor(location.z);
    const base = Math.floor(location.y);
    try {
        for (let y = base + 2; y >= base - 1; y--) {
            if (isWater(dimension.getBlock({ x, y, z }))) return y + 0.89;
        }
    } catch {
        // Chunk not loaded yet, or outside the world.
    }
    return undefined;
}

function tickBoat(boat, time) {
    let state = boats.get(boat.id);
    const location = boat.location;
    if (!state) {
        state = { speed: 0, turn: 0, gain: 1, last: location, heading: { x: 0, z: 1 }, lean: 0, pace: 0, surge: 0, shown: {} };
        boats.set(boat.id, state);
    }

    // How far the boat really went last tick.
    const movedX = location.x - state.last.x;
    const movedZ = location.z - state.last.z;
    const moved = Math.min(Math.hypot(movedX, movedZ), 2);
    const along = movedX * state.heading.x + movedZ * state.heading.z;
    const expected = Math.abs(state.speed);
    if (expected > 0.05) {
        if (Math.abs(along) > expected * 0.4) {
            // Water drag can eat some of the push, so trim it until the boat does the speed it should.
            state.gain = clamp(state.gain + ((expected - Math.abs(along)) / expected) * 0.05, 0.8, 2);
        } else {
            state.speed *= 0.7; // something is in the way
        }
    }

    const rideable = boat.getComponent("minecraft:rideable");
    const riders = rideable ? rideable.getRiders() : [];
    const driver = riders.find((rider) => rider.typeId === "minecraft:player");
    let forward = 0;
    let right = 0;
    if (driver) {
        const input = driver.inputInfo.getMovementVector();
        forward = input.y;
        right = -input.x;
    }

    const surface = waterSurface(boat.dimension, location);
    const afloat = surface !== undefined && location.y - surface < 0.3;
    const wind = windYaw(time);
    let yaw = boat.getRotation().y;

    // Same numbers as the Java version: 8 blocks/s into the wind, about 9.3 across it, 11.2 with it behind.
    state.turn = state.turn * 0.75 + clamp(right, -1, 1) * (afloat ? 1 : 0.25);
    yaw += state.turn;
    if (afloat) {
        const boost = driver ? 1 + 0.016 * (1 + Math.cos((yaw - wind) * RAD)) : 1;
        const push = forward > 0.1 ? 0.04 * forward : forward < -0.1 ? 0.005 * forward : 0;
        state.speed = state.speed * 0.9 * boost + push;
    } else {
        state.speed *= 0.5;
    }
    if (Math.abs(state.speed) < 0.003) state.speed = 0;

    const heading = { x: -Math.sin(yaw * RAD), z: Math.cos(yaw * RAD) };
    const velocity = boat.getVelocity();
    let rise;
    if (surface !== undefined && location.y - surface < 0.6) {
        rise = clamp((surface - 0.35 - location.y) * 0.2, -0.15, 0.15);
    } else {
        rise = Math.max(velocity.y - 0.04, -0.6); // falling
    }
    boat.setRotation({ x: 0, y: yaw });
    boat.applyImpulse({
        x: heading.x * state.speed * state.gain - velocity.x,
        y: rise - velocity.y,
        z: heading.z * state.speed * state.gain - velocity.z,
    });
    state.heading = heading;
    state.last = location;

    // Values the resource pack uses for the animations.
    const oldPace = state.pace;
    state.lean += (clamp(state.turn / 4, -1, 1) - state.lean) * 0.2;
    state.pace += (clamp(moved / 0.5, 0, 1) - state.pace) * 0.1;
    state.surge += (clamp((state.pace - oldPace) * 25, -1, 1) - state.surge) * 0.15;
    show(boat, state, "greenwind:steer", state.lean);
    show(boat, state, "greenwind:speed", state.pace);
    show(boat, state, "greenwind:surge", state.surge);
    show(boat, state, "greenwind:wind_side", Math.sin((wind - yaw) * RAD));

    if (afloat && moved > 0.08) spawnWake(boat.dimension, location, heading, surface);

    if (system.currentTick % 5 === 0) {
        const alignment = Math.cos((yaw - wind) * RAD);
        const point = alignment > 0.5 ? "wind behind you" : alignment < -0.5 ? "into the wind" : "crosswind";
        const text = `Wind from ${windFrom(wind)}  |  ${point}  |  ${(moved * 20).toFixed(1)} blocks/s`;
        for (const rider of riders) {
            if (rider.typeId !== "minecraft:player") continue;
            const listener = listeners.get(rider.id);
            // Wait a few seconds so the dismount hint can be read first.
            if (listener && system.currentTick - listener.since > 60) rider.onScreenDisplay.setActionBar(text);
        }
    }

    for (const rider of riders) {
        if (rider.typeId !== "minecraft:player") continue;
        let listener = listeners.get(rider.id);
        if (!listener) {
            listener = { player: rider, since: system.currentTick, nextSound: system.currentTick };
            listeners.set(rider.id, listener);
        }
        listener.seen = system.currentTick;
        if (system.currentTick >= listener.nextSound) {
            rider.playSound(SOUND, { volume: 0.6 });
            listener.nextSound = system.currentTick + SOUND_TICKS;
        }
    }
}

function show(boat, state, name, value) {
    const rounded = Math.round(clamp(value, -1, 1) * 50) / 50;
    if (state.shown[name] === rounded) return;
    state.shown[name] = rounded;
    boat.setProperty(name, rounded);
}

function spawnWake(dimension, location, heading, surface) {
    const side = Math.random() < 0.5 ? 1 : -1;
    const spread = side * (0.45 + Math.random() * 0.2);
    for (const reach of [1.8, -2.1]) {
        try {
            dimension.spawnParticle("minecraft:water_splash_particle_manual", {
                x: location.x + heading.x * reach - heading.z * spread,
                y: surface + 0.1,
                z: location.z + heading.z * reach + heading.x * spread,
            });
        } catch {
            // Edge of the loaded world.
        }
    }
}

system.runInterval(() => {
    const time = world.getAbsoluteTime();
    const alive = new Set();
    for (const name of ["overworld", "nether", "the_end"]) {
        for (const boat of world.getDimension(name).getEntities({ type: BOAT })) {
            alive.add(boat.id);
            try {
                tickBoat(boat, time);
            } catch (error) {
                console.warn(`Greenwind sailboat: ${error}`);
            }
        }
    }
    for (const id of boats.keys()) if (!alive.has(id)) boats.delete(id);
    for (const [id, listener] of listeners) {
        if (listener.seen === system.currentTick) continue;
        listeners.delete(id);
        try {
            listener.player.runCommand(`stopsound @s ${SOUND}`);
        } catch {
            // The player has left the game.
        }
    }
}, 1);

/** Using the item while looking at water puts a boat there. */
function placeBoat(player) {
    const hit = player.getBlockFromViewDirection({ includeLiquidBlocks: true, maxDistance: 6 });
    if (!hit || !isWater(hit.block)) return;
    const boat = player.dimension.spawnEntity(BOAT, {
        x: hit.block.x + hit.faceLocation.x,
        y: hit.block.y + 0.55,
        z: hit.block.z + hit.faceLocation.z,
    });
    boat.setRotation({ x: 0, y: player.getRotation().y });
    if (player.getGameMode() !== GameMode.Creative) {
        const container = player.getComponent("minecraft:inventory").container;
        const held = container.getItem(player.selectedSlotIndex);
        if (held && held.typeId === BOAT) {
            container.setItem(player.selectedSlotIndex, held.amount > 1 ? new ItemStack(BOAT, held.amount - 1) : undefined);
        }
    }
}

system.beforeEvents.startup.subscribe((event) => {
    event.itemComponentRegistry.registerCustomComponent("greenwind:place_on_water", {
        onUse: (use) => placeBoat(use.source),
    });
});
