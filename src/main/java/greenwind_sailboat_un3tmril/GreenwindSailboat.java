package greenwind_sailboat_un3tmril;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(GreenwindSailboat.MOD_ID)
public final class GreenwindSailboat {
    public static final String MOD_ID = "greenwind_sailboat";

    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MOD_ID);

    public static final RegistryObject<EntityType<SailboatEntity>> SAILBOAT = ENTITIES.register("greenwind_sailboat",
            () -> EntityType.Builder.<SailboatEntity>of(SailboatEntity::new, MobCategory.MISC)
                    .sized(2.2F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build(ENTITIES.key("greenwind_sailboat")));

    public static final RegistryObject<Item> SAILBOAT_ITEM = ITEMS.register("greenwind_sailboat",
            () -> new SailboatItem(new Item.Properties().setId(ITEMS.key("greenwind_sailboat")).stacksTo(1)));

    public static final RegistryObject<SoundEvent> LIGHT_WIND_OCEAN = SOUNDS.register("light_wind_ocean",
            () -> SoundEvent.createVariableRangeEvent(id("light_wind_ocean")));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public GreenwindSailboat(FMLJavaModLoadingContext context) {
        var modBus = context.getModBusGroup();
        ModelParts.BLOCKS.register(modBus);
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        SOUNDS.register(modBus);

        BuildCreativeModeTabContentsEvent.BUS.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(SAILBOAT_ITEM);
            }
        });

        // Drawing and sound code must never load on a dedicated server.
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientSetup.init(modBus);
        }
    }
}
