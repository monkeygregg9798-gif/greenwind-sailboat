package greenwind_sailboat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

public final class SailboatRenderer extends EntityRenderer<SailboatEntity> {
    // Pivot points, in blocks, in the same space the parts are placed in.
    private static final float MAST_X = 41.1F / 16.0F;
    private static final float RUDDER_X = 11.0F / 16.0F;
    private static final float CENTRE_Z = 2.5F;

    private final BlockRenderDispatcher blocks;

    public SailboatRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blocks = Minecraft.getInstance().getBlockRenderer();
    }

    @Override
    public void render(SailboatEntity boat, float yaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        float time = (boat.tickCount + partialTick) * 0.075F;
        float yRot = boat.getViewYRot(partialTick);
        float steer = boat.steerAmount(partialTick);
        float speed = boat.speedAmount(partialTick);
        float windSide = Mth.sin((Wind.yaw(boat.level()) - yRot) * Mth.DEG_TO_RAD);

        poseStack.pushPose();
        // The models run along +X, so this points the bow the way the boat travels.
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F - yRot));
        // Rocking, leaning into turns, bow lifting with speed and dipping when slowing.
        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.sin(time * 0.83F) * 1.6F + steer * speed * 7.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(
                Mth.sin(time) * 1.4F + speed * 2.5F + boat.surgeAmount(partialTick) * 3.0F));
        poseStack.translate(-2.5, Mth.sin(time * 1.3F) * 0.035 + Mth.sin(time * 6.0F) * speed * 0.025, -2.5);

        // Sails swing away from the wind and in turns, and flutter less as they fill with speed.
        float sailAngle = -windSide * 25.0F + steer * 8.0F + Mth.sin(time * 1.7F) * (2.5F - speed * 1.5F)
                + Mth.sin(time * 9.0F) * speed * 0.7F;
        float rudderAngle = steer * 28.0F;

        VertexConsumer buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());
        for (ModelParts.Part part : ModelParts.ALL) {
            poseStack.pushPose();
            if (part.group() == ModelParts.Group.SAIL) {
                swing(poseStack, MAST_X, sailAngle);
            } else if (part.group() == ModelParts.Group.RUDDER) {
                swing(poseStack, RUDDER_X, rudderAngle);
            }
            poseStack.translate(part.x(), part.y(), 2.0F);
            BlockState state = part.block().defaultBlockState();
            blocks.getModelRenderer().renderModel(poseStack.last(), buffer, state, blocks.getBlockModel(state),
                    1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
            poseStack.popPose();
        }
        poseStack.popPose();
        super.render(boat, yaw, partialTick, poseStack, buffers, light);
    }

    private static void swing(PoseStack poseStack, float pivotX, float degrees) {
        poseStack.translate(pivotX, 0.0F, CENTRE_Z);
        poseStack.mulPose(Axis.YP.rotationDegrees(degrees));
        poseStack.translate(-pivotX, 0.0F, -CENTRE_Z);
    }

    @Override
    public ResourceLocation getTextureLocation(SailboatEntity boat) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
