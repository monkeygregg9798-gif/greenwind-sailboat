package greenwind_selftest;

import com.mojang.logging.LogUtils;
import greenwind_sailboat_un3tmril.GreenwindSailboat;
import greenwind_sailboat_un3tmril.SailboatEntity;
import java.lang.reflect.Method;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.event.TickEvent;
import org.slf4j.Logger;

/** Plays the mod like a player would: new world, place the boat, get in, drive, look at it. */
final class ClientCheck {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static int step;
    private static int wait;
    private static double startX;
    private static double startZ;
    private static BlockPos water;

    static void init() {
        TickEvent.ClientTickEvent.Post.BUS.addListener((TickEvent.ClientTickEvent.Post event) -> {
            try {
                tick(Minecraft.getInstance());
            } catch (Throwable problem) {
                LOGGER.error("GREENWIND CLIENT FAIL at step " + step, problem);
                Minecraft.getInstance().stop();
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
                if (client.gui.screen() instanceof TitleScreen && wait > 100) {
                    createWorld(client);
                    next();
                }
            }
            case 1 -> {
                if (client.level != null && client.player != null && client.gui.screen() == null && wait > 200) {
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

    private static void createWorld(Minecraft client) throws Exception {
        CreateWorldScreen.openFresh(client, () -> {});
        CreateWorldScreen screen = (CreateWorldScreen) client.gui.screen();
        WorldCreationUiState state = screen.getUiState();
        state.setWorldType(new WorldCreationUiState.WorldTypeEntry(state.getSettings().worldgenLoadContext()
                .lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT)));
        state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        Method create = CreateWorldScreen.class.getDeclaredMethod("onCreate");
        create.setAccessible(true);
        create.invoke(screen);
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
        player.teleportTo(water.getX() + 0.5, water.getY() + 2.0, water.getZ() + 0.5);
        player.setYRot(0.0F);
        player.setXRot(90.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GreenwindSailboat.SAILBOAT_ITEM.get()));
        GreenwindSailboat.SAILBOAT_ITEM.get().use(level, player, InteractionHand.MAIN_HAND);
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
