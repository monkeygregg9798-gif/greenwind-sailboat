package greenwind_sailboat;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Blocks that only exist to hold the boat's models. Generated from the model files. */
public final class ModelParts {
    public enum Group { HULL, SAIL, RUDDER }

    public record Part(Group group, Block block, int x, int y) {}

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
        Block block = Registry.register(BuiltInRegistries.BLOCK, GreenwindSailboat.id(name),
                new Block(BlockBehaviour.Properties.of().noCollission().noOcclusion()));
        return new Part(group, block, x, y);
    }

    /** Loading this class registers the blocks. */
    static void register() {}

    private ModelParts() {}
}
