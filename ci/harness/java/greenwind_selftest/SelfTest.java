package greenwind_selftest;

import com.mojang.logging.LogUtils;
import greenwind_sailboat_un3tmril.GreenwindSailboat;
import greenwind_sailboat_un3tmril.SailboatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/** Used only by the build checks. It is never part of the jar that gets published. */
@Mod("greenwind_selftest")
public final class SelfTest {
    private static final Logger LOGGER = LogUtils.getLogger();

    public SelfTest(FMLJavaModLoadingContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientCheck.init();
        } else {
            ServerStartedEvent.BUS.addListener((ServerStartedEvent event) -> run(event.getServer()));
        }
    }

    private static void run(MinecraftServer server) {
        try {
            LOGGER.info("GREENWIND SELFTEST running on {}", FMLEnvironment.dist);
            check(server.getRecipeManager().getRecipes().stream().anyMatch(
                    recipe -> recipe.id().identifier().getNamespace().equals(GreenwindSailboat.MOD_ID)),
                    "crafting recipe is loaded");

            ServerLevel level = server.overworld();
            BlockPos centre = new BlockPos(0, 100, 0);
            level.getChunkAt(centre);
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    level.setBlockAndUpdate(centre.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(centre.offset(x, 0, z), Blocks.WATER.defaultBlockState());
                }
            }

            SailboatEntity boat = GreenwindSailboat.SAILBOAT.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            check(boat != null, "boat can be created");
            boat.setPos(0.5, 100.9, 0.5);
            check(level.addFreshEntity(boat), "boat can be placed in the world");

            int aboard = 0;
            for (int i = 0; i < 5; i++) {
                Pig pig = EntityTypes.PIG.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
                pig.setPos(0.5, 101.0, 0.5);
                level.addFreshEntity(pig);
                if (pig.startRiding(boat)) {
                    aboard++;
                }
            }
            check(aboard == 4, "exactly four riders fit (got " + aboard + ")");

            for (int i = 0; i < 40; i++) {
                boat.tick();
            }
            check(!boat.isRemoved(), "boat survives ticking");

            boat.hurtServer(level, level.damageSources().generic(), 1000.0F);
            check(boat.isRemoved(), "boat can be broken");
            LOGGER.info("GREENWIND SELFTEST PASS");
        } catch (Throwable problem) {
            LOGGER.error("GREENWIND SELFTEST FAIL", problem);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new IllegalStateException("Failed: " + what);
        }
        LOGGER.info("GREENWIND SELFTEST ok: {}", what);
    }
}
