package greenwind_sailboat_un3tmril;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

final class ClientSetup {
    private static SailboatAmbienceSound ambience;
    private static int ticksAboard;

    static void init(BusGroup modBus) {
        DeferredRegister<EntityRendererProvider<?>> renderers =
                DeferredRegister.create(ClientRegistries.ENTITY_RENDERER, GreenwindSailboat.MOD_ID);
        renderers.register("greenwind_sailboat", () -> (EntityRendererProvider<SailboatEntity>) SailboatRenderer::new);
        renderers.register(modBus);

        TickEvent.ClientTickEvent.Post.BUS.addListener((TickEvent.ClientTickEvent.Post event) -> tick());
    }

    /** Shows everyone aboard where the wind is coming from and how fast they are going. */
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
        client.player.sendOverlayMessage(Component.literal(String.format(Locale.ROOT,
                "Wind from %s  |  %s  |  %.1f blocks/s", Wind.from(wind), point, speed)));
    }

    private static void tick() {
        Minecraft client = Minecraft.getInstance();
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

    private ClientSetup() {}
}
