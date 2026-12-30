package greenwind_sailboat_un3tmril;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

public final class SailboatEntity extends AbstractBoat {
    private static final double SPEED_BOOST = 1.022;

    /** Seat positions as {sideways, forward}, in blocks. Stern pair first, so the driver sits by the tiller. */
    private static final double[][] SEATS = {{-0.28, -0.97}, {0.28, -0.97}, {-0.28, 1.03}, {0.28, 1.03}};

    // Client-side animation values, taken from how the boat actually moves so every player sees them.
    private float steer, oldSteer, speed, oldSpeed, surge, oldSurge, lastYaw;
    private double lastX, lastZ;
    private boolean animationStarted;

    public SailboatEntity(EntityType<? extends AbstractBoat> type, Level level) {
        super(type, level, () -> GreenwindSailboat.SAILBOAT_ITEM.get());
    }

    @Override
    protected double rideHeight(EntityDimensions dimensions) {
        return 0.42;
    }

    @Override
    protected int getMaxPassengers() {
        return 4;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        double[] seat = SEATS[Math.max(0, getPassengers().indexOf(passenger)) % SEATS.length];
        return new Vec3(seat[0], 0.42, seat[1]).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    public void tick() {
        super.tick();
        if (getControllingPassenger() != null && isOnWater()) {
            // Water drag keeps 90% of the speed each tick and a vanilla boat adds 0.04, topping out at
            // 0.40 blocks/tick (8 blocks/s). This boost raises that to about 0.51 (10 blocks/s).
            // It must stay below 1 / 0.9, or the boat would keep speeding up after you let go.
            Vec3 motion = getDeltaMovement();
            setDeltaMovement(motion.x * SPEED_BOOST, motion.y, motion.z * SPEED_BOOST);
        }
        if (level().isClientSide()) {
            tickAnimation();
        }
    }

    private boolean isOnWater() {
        return level().getFluidState(BlockPos.containing(getX(), getY() - 0.1, getZ())).is(Fluids.WATER);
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
