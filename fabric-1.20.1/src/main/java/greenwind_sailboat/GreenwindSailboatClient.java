package greenwind_sailboat;

import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Everything that draws or plays sound. A dedicated server never loads this. */
public final class GreenwindSailboatClient implements ClientModInitializer {
    private static SailboatAmbienceSound ambience;
    private static int ticksAboard;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(GreenwindSailboat.SAILBOAT, SailboatRenderer::new);
        ClientTickEvents.END_CLIENT_TICK.register(GreenwindSailboatClient::tick);
    }

    private static void showWind(Minecraft client) {
        if (client.player == null || !(client.player.getVehicle() instanceof SailboatEntity boat)) {
            ticksAboard = 0;
            return;
        }
        // Wait a few seconds so the game's "press to dismount" hint can be read first.
        if (++ticksAboard < 60 || ticksAboard % 5 != 0) {
            return;
        }
        float wind = Wind.yaw(boat.level());
        double alignment = Wind.alignment(boat.getYRot(), wind);
        String point = alignment > 0.5 ? "wind behind you" : alignment < -0.5 ? "into the wind" : "crosswind";
        double speed = Math.hypot(boat.getX() - boat.xo, boat.getZ() - boat.zo) * 20.0;
        client.player.displayClientMessage(Component.literal(String.format(Locale.ROOT,
                "Wind from %s  |  %s  |  %.1f blocks/s", Wind.from(wind), point, speed)), true);
    }

    private static void tick(Minecraft client) {
        showWind(client);
        if (client.player != null && client.player.getVehicle() instanceof SailboatEntity boat) {
            if (ambience == null || ambience.isStopped() || !ambience.follows(boat)) {
                if (ambience != null) {
                    ambience.stopSoon();
                }
                ambience = new SailboatAmbienceSound(boat);
                client.getSoundManager().play(ambience);
            }
        } else if (ambience != null) {
            ambience.stopSoon();
            if (ambience.isStopped()) {
                ambience = null;
            }
        }
    }
}
