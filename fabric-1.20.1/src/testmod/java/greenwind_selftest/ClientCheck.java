package greenwind_selftest;

import greenwind_sailboat.GreenwindSailboat;
import greenwind_sailboat.SailboatEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Plays the mod like a player would: new world, place the boat, get in, drive, look at it. */
public final class ClientCheck implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("greenwind_selftest");
    private static int step;
    private static int wait;
    private static double startX;
    private static double startZ;
    private static float startYaw;
    private static BlockPos water;

    @Override
    public void onInitializeClient() {
        // On the dedicated server test this class is never loaded.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            try {
                tick(client);
            } catch (Throwable problem) {
                LOGGER.error("GREENWIND CLIENT FAIL at step " + step, problem);
                client.stop();
                step = 99;
            }
        });
    }

    private static void next() {
        step++;
        wait = 0;
    }

    private static void tick(Minecraft client) throws Exception {
        wait++;
        MinecraftServer server = client.getSingleplayerServer();
        switch (step) {
            case 0 -> {
                if (client.screen instanceof TitleScreen && wait > 100) {
                    createWorld(client);
                    next();
                }
            }
            case 1 -> {
                if (client.level != null && client.player != null && client.screen == null && wait > 200) {
                    server.execute(() -> buildLake(server));
                    next();
                }
            }
            case 2 -> {
                if (wait == 60) {
                    server.execute(() -> placeAndBoard(server));
                }
                if (client.player.getVehicle() instanceof SailboatEntity boat) {
                    LOGGER.info("GREENWIND CLIENT ok: placed with the item and boarded");
                    client.player.setYRot(0.0F);
                    client.player.setXRot(25.0F);
                    client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    startX = boat.getX();
                    startZ = boat.getZ();
                    next();
                } else if (wait > 300) {
                    throw new IllegalStateException("never boarded the boat");
                }
            }
            case 3 -> {
                client.options.keyUp.setDown(true);
                if (wait == 50) {
                    LOGGER.info("GREENWIND CLIENT SHOT driving");
                }
                if (wait == 100) {
                    SailboatEntity boat = (SailboatEntity) client.player.getVehicle();
                    double moved = Math.hypot(boat.getX() - startX, boat.getZ() - startZ);
                    double speed = Math.hypot(boat.getX() - boat.xo, boat.getZ() - boat.zo) * 20.0;
                    LOGGER.info("GREENWIND CLIENT drove {} blocks, speed now {} blocks/s", moved, speed);
                    if (moved < 15.0) {
                        throw new IllegalStateException("boat barely moved");
                    }
                    startYaw = boat.getYRot();
                }
                if (wait == 101) {
                    client.options.keyRight.setDown(true);
                }
                if (wait == 121) {
                    float turned = client.player.getVehicle().getYRot() - startYaw;
                    LOGGER.info("GREENWIND CLIENT turned {} degrees with the right key", turned);
                    if (turned < 30.0F) {
                        throw new IllegalStateException("boat did not turn right");
                    }
                    client.options.keyRight.setDown(false);
                    client.options.keyUp.setDown(false);
                    next();
                }
            }
            case 4 -> {
                if (wait == 100) {
                    server.execute(() -> stepBack(server));
                }
                if (wait == 160) {
                    client.options.setCameraType(CameraType.FIRST_PERSON);
                    client.player.setYRot(-90.0F);
                    client.player.setXRot(5.0F);
                }
                if (wait == 220) {
                    LOGGER.info("GREENWIND CLIENT SHOT side");
                }
                if (wait == 320) {
                    LOGGER.info("GREENWIND CLIENT PASS");
                    client.stop();
                    next();
                }
            }
            default -> {
            }
        }
    }

    private static void createWorld(Minecraft client) {
        client.createWorldOpenFlows().createFreshLevel("greenwind-test",
                new LevelSettings("greenwind-test", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT),
                new WorldOptions(1L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    private static void buildLake(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        water = BlockPos.containing(player.getX(), player.getY() - 1.0, player.getZ());
        for (int x = -14; x <= 14; x++) {
            for (int z = -8; z <= 80; z++) {
                level.setBlockAndUpdate(water.offset(x, -1, z), Blocks.SAND.defaultBlockState());
                level.setBlockAndUpdate(water.offset(x, 0, z), Blocks.WATER.defaultBlockState());
            }
        }
    }

    private static void placeAndBoard(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        player.teleportTo(level, water.getX() + 0.5, water.getY() + 2.0, water.getZ() + 0.5, 0.0F, 90.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GreenwindSailboat.SAILBOAT_ITEM));
        GreenwindSailboat.SAILBOAT_ITEM.use(level, player, InteractionHand.MAIN_HAND);
        SailboatEntity boat = level.getEntitiesOfClass(SailboatEntity.class, player.getBoundingBox().inflate(10.0))
                .stream().findFirst().orElseThrow(() -> new IllegalStateException("item did not place a boat"));
        player.startRiding(boat);
    }

    private static void stepBack(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        SailboatEntity boat = (SailboatEntity) player.getVehicle();
        player.stopRiding();
        BlockPos stand = BlockPos.containing(boat.getX() - 8.0, water.getY() + 1.0, boat.getZ());
        level.setBlockAndUpdate(stand, Blocks.GLASS.defaultBlockState());
        player.teleportTo(stand.getX() + 0.5, stand.getY() + 1.0, stand.getZ() + 0.5);
    }

    private ClientCheck() {}
}
