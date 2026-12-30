package greenwind_sailboat_un3tmril;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;

public final class SailboatRenderer extends EntityRenderer<SailboatEntity, SailboatRenderState> {
    // Pivot points, in blocks, in the same space the parts are placed in.
    private static final float MAST_X = 41.1F / 16.0F;
    private static final float RUDDER_X = 11.0F / 16.0F;
    private static final float CENTRE_Z = 2.5F;

    private final BlockStateModelSet modelSet;

    public SailboatRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.modelSet = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
    }

    @Override
    public SailboatRenderState createRenderState() {
        return new SailboatRenderState();
    }

    @Override
    public void extractRenderState(SailboatEntity boat, SailboatRenderState state, float partialTick) {
        super.extractRenderState(boat, state, partialTick);
        state.yRot = boat.getViewYRot(partialTick);
        state.ageInTicks = boat.tickCount + partialTick;
        state.steer = boat.steerAmount(partialTick);
        state.speed = boat.speedAmount(partialTick);
        state.surge = boat.surgeAmount(partialTick);
        state.windSide = Mth.sin((Wind.yaw(boat.level()) - state.yRot) * Mth.DEG_TO_RAD);
    }

    @Override
    public void submit(SailboatRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
            CameraRenderState camera) {
        float time = state.ageInTicks * 0.075F;
        float steer = state.steer;
        float speed = state.speed;

        poseStack.pushPose();
        // The models run along +X, so this points the bow the way the boat travels.
        poseStack.rotateDegrees(Axis.YP, -90.0F - state.yRot);
        // Rocking, leaning into turns, bow lifting with speed and dipping when slowing.
        poseStack.rotateDegrees(Axis.XP, Mth.sin(time * 0.83F) * 1.6F + steer * speed * 7.0F);
        poseStack.rotateDegrees(Axis.ZP, Mth.sin(time) * 1.4F + speed * 2.5F + state.surge * 3.0F);
        poseStack.translate(-2.5, Mth.sin(time * 1.3F) * 0.035 + Mth.sin(time * 6.0F) * speed * 0.025, -2.5);

        // Sails swing away from the wind and in turns, and flutter less as they fill with speed.
        float sailAngle = -state.windSide * 25.0F + steer * 8.0F + Mth.sin(time * 1.7F) * (2.5F - speed * 1.5F)
                + Mth.sin(time * 9.0F) * speed * 0.7F;
        float rudderAngle = steer * 28.0F;

        for (ModelParts.Part part : ModelParts.ALL) {
            poseStack.pushPose();
            if (part.group() == ModelParts.Group.SAIL) {
                swing(poseStack, MAST_X, sailAngle);
            } else if (part.group() == ModelParts.Group.RUDDER) {
                swing(poseStack, RUDDER_X, rudderAngle);
            }
            poseStack.translate(part.x(), part.y(), 2.0F);
            List<BlockStateModelPart> quads = new ArrayList<>();
            modelSet.get(part.block().get().defaultBlockState()).collectParts(RandomSource.create(42L), quads);
            collector.submitBlockModel(poseStack, Sheets.cutoutBlockItemSheet(), quads,
                    BlockModelRenderState.EMPTY_TINTS, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void swing(PoseStack poseStack, float pivotX, float degrees) {
        poseStack.translate(pivotX, 0.0F, CENTRE_Z);
        poseStack.rotateDegrees(Axis.YP, degrees);
        poseStack.translate(-pivotX, 0.0F, -CENTRE_Z);
    }

    @Override
    protected AABB getBoundingBoxForCulling(SailboatEntity boat, float partialTick) {
        return boat.getBoundingBox().inflate(2.5, 4.2, 2.5);
    }
}
