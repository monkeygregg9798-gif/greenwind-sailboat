package greenwind_sailboat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class SailboatEntity extends Boat {

    /** Seat positions as {sideways, forward}, in blocks. Stern pair first, so the driver sits by the tiller. */
    private static final double[][] SEATS = {{-0.28, -0.97}, {0.28, -0.97}, {-0.28, 1.03}, {0.28, 1.03}};

    // Client-side animation values, taken from how the boat actually moves so every player sees them.
    private float steer, oldSteer, speed, oldSpeed, surge, oldSurge, lastYaw;
    private double lastX, lastZ;
    private boolean animationStarted;

    public SailboatEntity(EntityType<? extends Boat> type, Level level) {
        super(type, level);
    }

    @Override
    public Item getDropItem() {
        return GreenwindSailboat.SAILBOAT_ITEM;
    }

    @Override
    protected int getMaxPassengers() {
        return 4;
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.17;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (!hasPassenger(passenger)) {
            return;
        }
        double[] seat = SEATS[Math.max(0, getPassengers().indexOf(passenger)) % SEATS.length];
        Vec3 offset = new Vec3(seat[0], 0.0, seat[1]).yRot(-getYRot() * Mth.DEG_TO_RAD);
        double height = (isRemoved() ? 0.01 : getPassengersRidingOffset()) + passenger.getMyRidingOffset();
        move.accept(passenger, getX() + offset.x, getY() + height, getZ() + offset.z);

        // Riders turn with the boat, as in a vanilla boat.
        float turn = Mth.wrapDegrees(getYRot() - yRotO);
        passenger.setYRot(passenger.getYRot() + turn);
        passenger.setYHeadRot(passenger.getYHeadRot() + turn);
        clampRotation(passenger);
        if (passenger instanceof Animal animal && getPassengers().size() > 1) {
            float facing = passenger.getId() % 2 == 0 ? 90.0F : -90.0F;
            animal.setYBodyRot(getYRot() + facing);
            animal.setYHeadRot(getYRot() + facing);
        }
    }

    /** A vanilla boat smashes into planks after a fall. This one just lands. */
    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        resetFallDistance();
    }

    @Override
    public void tick() {
        super.tick();
        if (isControlledByLocalInstance() && getControllingPassenger() != null && isOnWater()) {
            // Water drag keeps 90% of the speed each tick and a vanilla boat adds 0.04, topping out at
            // 8 blocks/s. The wind boosts that to about 9.3 across the wind and 11.2 with it behind you.
            // Straight into the wind gives no boost, so this boat is never slower than a vanilla one.
            // The boost must stay below 1 / 0.9, or the boat would keep speeding up after you let go.
            Vec3 motion = getDeltaMovement();
            double boost = 1.0 + 0.016 * (1.0 + Wind.alignment(getYRot(), Wind.yaw(level())));
            setDeltaMovement(motion.x * boost, motion.y, motion.z * boost);
        }
        if (level().isClientSide()) {
            tickAnimation();
        }
    }

    private boolean isOnWater() {
        return level().getFluidState(BlockPos.containing(getX(), getY() - 0.1, getZ())).is(FluidTags.WATER);
    }

    /** Spray off the bow and a foam trail off the stern, heavier the faster the boat goes. */
    private void spawnWake(double moved) {
        if (moved < 0.08 || !isOnWater()) {
            return;
        }
        double forwardX = -Math.sin(getYRot() * Mth.DEG_TO_RAD);
        double forwardZ = Math.cos(getYRot() * Mth.DEG_TO_RAD);
        int drops = 1 + (int) (moved * 6.0);
        for (int i = 0; i < drops; i++) {
            double side = random.nextBoolean() ? 1.0 : -1.0;
            double spread = side * (0.45 + random.nextDouble() * 0.2);
            level().addParticle(ParticleTypes.SPLASH,
                    getX() + forwardX * 1.8 - forwardZ * spread, getY() + 0.25,
                    getZ() + forwardZ * 1.8 + forwardX * spread,
                    -forwardZ * side * 0.1, 0.1, forwardX * side * 0.1);
            double trail = 1.9 + random.nextDouble() * 0.5;
            level().addParticle(ParticleTypes.SPLASH,
                    getX() - forwardX * trail - forwardZ * spread * 0.6, getY() + 0.15,
                    getZ() - forwardZ * trail + forwardX * spread * 0.6,
                    0.0, 0.0, 0.0);
        }
    }

    private void tickAnimation() {
        if (!animationStarted) {
            animationStarted = true;
            lastYaw = getYRot();
            lastX = getX();
            lastZ = getZ();
        }
        float turn = Mth.wrapDegrees(getYRot() - lastYaw);
        double moved = Math.hypot(getX() - lastX, getZ() - lastZ);
        lastYaw = getYRot();
        lastX = getX();
        lastZ = getZ();

        oldSteer = steer;
        oldSpeed = speed;
        oldSurge = surge;
        steer += (Mth.clamp(turn / 4.0F, -1.0F, 1.0F) - steer) * 0.2F;
        speed += (Mth.clamp((float) (moved / 0.5), 0.0F, 1.0F) - speed) * 0.1F;
        // Positive while speeding up, negative while slowing down.
        surge += (Mth.clamp((speed - oldSpeed) * 25.0F, -1.0F, 1.0F) - surge) * 0.15F;
        spawnWake(moved);
    }

    /** -1 (turning left) to 1 (turning right). */
    public float steerAmount(float partialTick) {
        return Mth.lerp(partialTick, oldSteer, steer);
    }

    /** -1 (braking) to 1 (accelerating). */
    public float surgeAmount(float partialTick) {
        return Mth.lerp(partialTick, oldSurge, surge);
    }

    /** 0 (still) to 1 (full speed). */
    public float speedAmount(float partialTick) {
        return Mth.lerp(partialTick, oldSpeed, speed);
    }
}
