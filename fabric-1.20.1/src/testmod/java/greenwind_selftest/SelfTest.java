package greenwind_selftest;

import greenwind_sailboat.GreenwindSailboat;
import greenwind_sailboat.SailboatEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Checks the boat on a real dedicated server. */
public final class SelfTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("greenwind_selftest");

    private static void check(boolean ok, String what) {
        if (!ok) {
            LOGGER.error("GREENWIND SELFTEST FAIL: {}", what);
            throw new GameTestAssertException(what);
        }
        LOGGER.info("GREENWIND SELFTEST ok: {}", what);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void sailboat(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                boolean wall = x == 0 || x == 7 || z == 0 || z == 7;
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 2, z), wall ? Blocks.STONE : Blocks.WATER);
            }
        }
        check(level.getRecipeManager()
                .byKey(new ResourceLocation("greenwind_sailboat", "greenwind_sailboat__hgitt3cu")).isPresent(),
                "crafting recipe is loaded");

        SailboatEntity boat = GreenwindSailboat.SAILBOAT.create(level);
        check(boat != null, "boat can be created");
        BlockPos middle = helper.absolutePos(new BlockPos(4, 3, 4));
        boat.setPos(middle.getX(), middle.getY(), middle.getZ());
        level.addFreshEntity(boat);

        helper.runAfterDelay(20, () -> {
            int riding = 0;
            for (int i = 0; i < 5; i++) {
                Pig pig = EntityType.PIG.create(level);
                pig.setPos(boat.getX(), boat.getY() + 0.5, boat.getZ());
                level.addFreshEntity(pig);
                if (pig.startRiding(boat)) {
                    riding++;
                } else {
                    pig.discard();
                }
            }
            check(riding == 4, "exactly four can ride (got " + riding + ")");
        });
        helper.runAfterDelay(80, () -> {
            check(boat.isAlive() && boat.getPassengers().size() == 4, "stays afloat with four aboard");
            double depth = boat.getY() - helper.absolutePos(new BlockPos(4, 2, 4)).getY();
            check(depth > 0.4 && depth < 0.65, "floats at the water line (" + depth + ")");
            boat.hurt(level.damageSources().generic(), 1000.0F);
            check(!boat.isAlive(), "can be broken");
            boolean dropped = !level.getEntitiesOfClass(ItemEntity.class, boat.getBoundingBox().inflate(4.0),
                    item -> item.getItem().is(GreenwindSailboat.SAILBOAT_ITEM)).isEmpty();
            check(dropped, "drops itself when broken");
            LOGGER.info("GREENWIND SELFTEST PASS");
            helper.succeed();
        });
    }
}
