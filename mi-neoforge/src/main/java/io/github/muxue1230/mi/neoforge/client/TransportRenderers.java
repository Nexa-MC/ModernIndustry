package io.github.muxue1230.mi.neoforge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.machines.transport.ConveyorBlock;
import io.github.muxue1230.mi.machines.transport.RoboticArmBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.data.ModelData;

/** 传送带上移动的物品、机械臂的挥臂动画。 */
public final class TransportRenderers {
    public static final ModelResourceLocation ARM_HEAD = ModelResourceLocation.standalone(MiConstants.id("block/robotic_arm_head"));

    private TransportRenderers() {}

    /** 方块朝向对应的绕 Y 轴角度（模型朝北制作，逆时针为正）。 */
    static float yaw(Direction facing) {
        return switch (facing) {
            case EAST -> -90;
            case SOUTH -> 180;
            case WEST -> 90;
            default -> 0;
        };
    }

    /** 传送带：物品从后边缘沿带面走到前边缘；分拣器分出去的物品在中间拐弯。 */
    public static final class Conveyor implements BlockEntityRenderer<ConveyorBlock.ConveyorBlockEntity> {
        @Override
        public void render(ConveyorBlock.ConveyorBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            ItemStack stack = be.stack();
            if (stack.isEmpty()) return;
            float t = Math.min(1, (be.progress() + (be.progress() < ConveyorBlock.TICKS_PER_BLOCK ? partial : 0)) / ConveyorBlock.TICKS_PER_BLOCK);
            Direction in = be.facing();
            Direction out = be.outletFor(stack);
            float x, z;
            if (t < 0.5f || out == in) {
                float d = t - 0.5f;
                x = in.getStepX() * d;
                z = in.getStepZ() * d;
            } else {
                float d = t - 0.5f;
                x = out.getStepX() * d;
                z = out.getStepZ() * d;
            }
            int copies = stack.getCount() > 8 ? 3 : stack.getCount() > 1 ? 2 : 1;
            pose.pushPose();
            pose.translate(0.5 + x, 4.5 / 16, 0.5 + z);
            pose.mulPose(Axis.YP.rotationDegrees(yaw(out)));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(0.45f, 0.45f, 0.45f);
            for (int i = 0; i < copies; i++) {
                pose.pushPose();
                pose.translate(i * 0.06, i * 0.06, -i * 0.07);
                Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers,
                        be.getLevel(), (int) be.getBlockPos().asLong() + i);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    /**
     * 机械臂：每次搬运挥一次臂（{@link RoboticArmBlock#PERIOD} tick）：先转向背后取件、俯身夹取，再带着物品转回正面放下。
     * 平时朝正面待命。
     */
    public static final class Arm implements BlockEntityRenderer<RoboticArmBlock.ArmBlockEntity> {
        @Override
        public void render(RoboticArmBlock.ArmBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (be.getLevel() == null) return;
            float t = be.animTick() >= RoboticArmBlock.PERIOD ? 1 : (be.animTick() + partial) / RoboticArmBlock.PERIOD;
            float swing = 0;
            float dip = 0;
            boolean carrying = false;
            if (t >= 0 && t < 1) {
                if (t < 0.4f) swing = ease(t / 0.4f);
                else if (t < 0.6f) {
                    swing = 1;
                    dip = Mth.sin((t - 0.4f) / 0.2f * Mth.PI);
                } else {
                    swing = 1 - ease((t - 0.6f) / 0.4f);
                    carrying = true;
                }
            }
            Direction facing = be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(yaw(facing) + 180 * swing));
            pose.translate(0, -dip * 2 / 16f, 0);
            pose.translate(-0.5, 0, -0.5);
            BakedModel model = Minecraft.getInstance().getModelManager().getModel(ARM_HEAD);
            Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()),
                    be.getBlockState(), model, 1, 1, 1, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
            if (carrying && !be.held().isEmpty()) {
                pose.translate(0.5, 9.5 / 16, 1.5 / 16);
                pose.scale(0.35f, 0.35f, 0.35f);
                Minecraft.getInstance().getItemRenderer().renderStatic(be.held(), ItemDisplayContext.FIXED, light, overlay, pose, buffers,
                        be.getLevel(), (int) be.getBlockPos().asLong());
            }
            pose.popPose();
        }

        private static float ease(float x) {
            return x * x * (3 - 2 * x);
        }
    }
}
