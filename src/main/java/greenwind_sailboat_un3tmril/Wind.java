package greenwind_sailboat_un3tmril;

import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * The wind is worked out from the world's game time, so the server and every player agree on it
 * without sending anything extra. It goes once around the compass about every 20 minutes.
 */
public final class Wind {
    private static final String[] COMPASS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    /** The direction the wind blows towards, as a Minecraft yaw in degrees. */
    public static float yaw(Level level) {
        long time = level.getGameTime();
        double turn = (time % 24000L) / 24000.0 * 360.0;
        return Mth.wrapDegrees((float) (turn + Math.sin(time / 2900.0) * 40.0));
    }

    /** 1 with the wind behind the boat, 0 across it, -1 straight into it. */
    public static double alignment(float boatYaw, float windYaw) {
        return Math.cos((boatYaw - windYaw) * Mth.DEG_TO_RAD);
    }

    /** Compass point the wind comes from. */
    public static String from(float windYaw) {
        return COMPASS[Math.floorMod(Math.round((windYaw + 180.0F) / 45.0F), 8)];
    }

    private Wind() {}
}
