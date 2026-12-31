package greenwind_sailboat;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class GreenwindSailboat implements ModInitializer {
    public static final String MOD_ID = "greenwind_sailboat";

    public static EntityType<SailboatEntity> SAILBOAT;
    public static Item SAILBOAT_ITEM;
    public static SoundEvent LIGHT_WIND_OCEAN;

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModelParts.register();
        SAILBOAT = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("greenwind_sailboat"),
                // Fabric's builder, so the server log doesn't report a missing "data fixer" for the boat.
                FabricEntityTypeBuilder.<SailboatEntity>create(MobCategory.MISC, SailboatEntity::new)
                        // A boat floats with 65% of this height under water; 0.6 keeps the deck dry.
                        .dimensions(EntityDimensions.scalable(2.2F, 0.6F))
                        .trackRangeChunks(10)
                        .trackedUpdateRate(2)
                        .build());
        SAILBOAT_ITEM = Registry.register(BuiltInRegistries.ITEM, id("greenwind_sailboat"),
                new SailboatItem(new Item.Properties().stacksTo(1)));
        LIGHT_WIND_OCEAN = Registry.register(BuiltInRegistries.SOUND_EVENT, id("light_wind_ocean"),
                SoundEvent.createVariableRangeEvent(id("light_wind_ocean")));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(SAILBOAT_ITEM));
    }
}
