package greenwind_sailboat_un3tmril;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class SailboatItem extends Item {
    public SailboatItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // Same aim check as the vanilla boat: where the player is looking right now.
        BlockHitResult blockHit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (blockHit.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.PASS;
        }
        BlockPos pos = blockHit.getBlockPos();
        if (!level.getFluidState(pos).is(Fluids.WATER)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            SailboatEntity boat = GreenwindSailboat.SAILBOAT.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            if (boat == null) {
                return InteractionResult.FAIL;
            }
            boat.setPos(blockHit.getLocation().x, pos.getY() + 1.0, blockHit.getLocation().z);
            boat.setYRot(player.getYRot());
            if (!level.addFreshEntity(boat)) {
                return InteractionResult.FAIL;
            }
            if (!player.isCreative()) {
                stack.shrink(1);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
