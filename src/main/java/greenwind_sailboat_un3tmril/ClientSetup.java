package greenwind_sailboat_un3tmril;

import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

final class ClientSetup {
    private static SailboatAmbienceSound ambience;

    static void init(BusGroup modBus) {
        DeferredRegister<EntityRendererProvider<?>> renderers =
                DeferredRegister.create(ClientRegistries.ENTITY_RENDERER, GreenwindSailboat.MOD_ID);
        renderers.register("greenwind_sailboat", () -> (EntityRendererProvider<SailboatEntity>) SailboatRenderer::new);
        renderers.register(modBus);

        TickEvent.ClientTickEvent.Post.BUS.addListener((TickEvent.ClientTickEvent.Post event) -> tick());
    }

    private static void tick() {
        Minecraft client = Minecraft.getInstance();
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
