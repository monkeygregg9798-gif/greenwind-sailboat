package greenwind_sailboat_un3tmril;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

public final class SailboatAmbienceSound extends AbstractTickableSoundInstance {
    private final SailboatEntity boat;
    private boolean stopRequested;

    public SailboatAmbienceSound(SailboatEntity boat) {
        super(GreenwindSailboat.LIGHT_WIND_OCEAN.get(), SoundSource.AMBIENT, RandomSource.create());
        this.boat = boat;
        this.looping = true;
        this.volume = 0.32F;
        this.pitch = 1.0F;
        followBoat();
    }

    public void stopSoon() {
        stopRequested = true;
    }

    public boolean follows(SailboatEntity other) {
        return boat == other;
    }

    @Override
    public void tick() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.player.getVehicle() != boat || boat.isRemoved()) {
            stopRequested = true;
        }
        if (stopRequested) {
            volume = Math.max(0.0F, volume - 0.06F);
            if (volume <= 0.0F) {
                looping = false;
            }
        } else {
            followBoat();
        }
    }

    @Override
    public boolean isStopped() {
        return stopRequested && volume <= 0.0F;
    }

    private void followBoat() {
        x = boat.getX();
        y = boat.getY() + 0.6;
        z = boat.getZ();
    }
}
