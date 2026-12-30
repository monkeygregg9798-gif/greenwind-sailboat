package greenwind_sailboat_un3tmril;

import java.util.List;
import java.util.Locale;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Blocks that only exist to hold the boat's models. Generated from the model files. */
public final class ModelParts {
    public enum Group { HULL, SAIL, RUDDER }

    public record Part(Group group, RegistryObject<Block> block, int x, int y) {}

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, GreenwindSailboat.MOD_ID);

    public static final List<Part> ALL = List.of(
            part(Group.HULL, 0, 0),
            part(Group.HULL, 1, 0),
            part(Group.HULL, 2, 0),
            part(Group.HULL, 2, 1),
            part(Group.HULL, 2, 2),
            part(Group.HULL, 2, 3),
            part(Group.HULL, 2, 4),
            part(Group.HULL, 3, 0),
            part(Group.HULL, 3, 1),
            part(Group.HULL, 4, 0),
            part(Group.RUDDER, 0, 0),
            part(Group.RUDDER, 1, 0),
            part(Group.SAIL, 1, 1),
            part(Group.SAIL, 1, 2),
            part(Group.SAIL, 2, 1),
            part(Group.SAIL, 2, 2),
            part(Group.SAIL, 2, 3),
            part(Group.SAIL, 2, 4),
            part(Group.SAIL, 3, 1),
            part(Group.SAIL, 3, 2),
            part(Group.SAIL, 3, 3),
            part(Group.SAIL, 3, 4),
            part(Group.SAIL, 4, 1),
            part(Group.SAIL, 4, 2),
            part(Group.SAIL, 4, 3));

    private static Part part(Group group, int x, int y) {
        String name = group.name().toLowerCase(Locale.ROOT) + "_" + x + "_" + y;
        RegistryObject<Block> block = BLOCKS.register(name,
                () -> new Block(BlockBehaviour.Properties.of().setId(BLOCKS.key(name)).noLootTable()));
        return new Part(group, block, x, y);
    }

    private ModelParts() {}
}
