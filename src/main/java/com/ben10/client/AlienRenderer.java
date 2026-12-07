package com.ben10.client;

import com.ben10.Alien;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Рисует игрока-пришельца вместо ванильной модели игрока. */
public final class AlienRenderer {
    private static final float PI = (float) Math.PI;
    private static final float RAD = (float) (Math.PI / 180.0);

    private AlienRenderer() {
    }

    public static void render(AbstractClientPlayerEntity player, Alien alien, float tickDelta,
                              MatrixStack matrices, VertexConsumerProvider vcp, int light) {
        if (player.isInvisible()) {
            return;
        }
        AlienModel model = AlienModel.get(alien);

        float age = player.age + tickDelta;
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
        float headYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevHeadYaw, player.headYaw);
        float netHeadYaw = MathHelper.wrapDegrees(headYaw - bodyYaw);
        float pitch = MathHelper.lerp(tickDelta, player.prevPitch, player.getPitch());
        float limbSpeed = Math.min(1.0F, player.limbAnimator.getSpeed(tickDelta));
        float limbPos = player.limbAnimator.getPos(tickDelta);

        matrices.push();
        float scale = player.getScale();
        matrices.scale(scale, scale, scale);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - bodyYaw));
        if (player.deathTime > 0) {
            float f = (player.deathTime + tickDelta - 1.0F) / 20.0F * 1.6F;
            f = MathHelper.sqrt(f);
            if (f > 1.0F) {
                f = 1.0F;
            }
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * 90.0F));
        } else {
            float lean = player.getLeaningPitch(tickDelta);
            if (lean > 0.0F) {
                float k = player.isTouchingWater() ? -90.0F - player.getPitch() : -90.0F;
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.lerp(lean, 0.0F, k)));
                if (player.isInSwimmingPose()) {
                    matrices.translate(0.0F, -1.0F, 0.3F);
                }
            }
        }
        matrices.scale(-1.0F, -1.0F, 1.0F);
        matrices.scale(0.9375F, 0.9375F, 0.9375F);
        matrices.translate(0.0F, -1.501F, 0.0F);

        pose(model, alien, player, tickDelta, age, limbPos, limbSpeed, netHeadYaw, pitch);

        int overlay = OverlayTexture.packUv(OverlayTexture.getU(0.0F),
                OverlayTexture.getV(player.hurtTime > 0 || player.deathTime > 0));
        draw(model, alien, model.root, matrices, vcp, light, overlay);
        matrices.pop();
    }

    /** Рука от первого лица (вызывается из миксина вместо ванильной). */
    public static void renderFirstPersonArm(Alien alien, boolean right, MatrixStack matrices,
                                            VertexConsumerProvider vcp, int light) {
        AlienModel model = AlienModel.get(alien);
        model.reset();
        ModelPart arm = model.part(right ? "right_arm" : "left_arm");
        arm.pivotX = right ? -5.0F : 5.0F;
        arm.pivotY = 2.0F;
        arm.pivotZ = 0.0F;
        arm.pitch = 0.0F;
        arm.yaw = 0.0F;
        arm.roll = 0.0F;
        draw(model, alien, arm, matrices, vcp, light, OverlayTexture.DEFAULT_UV);
    }

    private static void draw(AlienModel model, Alien alien, ModelPart target, MatrixStack matrices,
                             VertexConsumerProvider vcp, int light, int overlay) {
        RenderLayer layer = alien.translucent
                ? RenderLayer.getEntityTranslucent(alien.texture())
                : RenderLayer.getEntityCutoutNoCull(alien.texture());
        target.render(matrices, vcp.getBuffer(layer), light, overlay);
        // светящийся слой (глаза, трещины лавы, пламя, эмблема Омнитрикса)
        target.render(matrices, vcp.getBuffer(RenderLayer.getEyes(alien.glowTexture())),
                LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
    }

    // ------------------------------------------------------------------ poses
    private static void swingArm(ModelPart arm, ModelPart body, ModelPart head, float swing, boolean mainRight) {
        float s = 1.0F - swing;
        s *= s;
        s *= s;
        s = 1.0F - s;
        float g = MathHelper.sin(s * PI);
        float h = MathHelper.sin(swing * PI) * -(head.pitch - 0.7F) * 0.75F;
        arm.pitch -= g * 1.2F + h;
        arm.yaw += body.yaw * 2.0F;
        arm.roll += MathHelper.sin(swing * PI) * -0.4F * (mainRight ? 1.0F : -1.0F);
    }

    private static void pose(AlienModel m, Alien alien, AbstractClientPlayerEntity player, float tickDelta,
                             float age, float limbPos, float limbSpeed, float netHeadYaw, float pitch) {
        m.reset();
        ModelPart head = m.part("head");
        ModelPart body = m.part("body");
        ModelPart rArm = m.part("right_arm");
        ModelPart lArm = m.part("left_arm");
        ModelPart rLeg = m.part("right_leg");
        ModelPart lLeg = m.part("left_leg");

        head.yaw = netHeadYaw * RAD;
        head.pitch = pitch * RAD;

        rArm.pitch = MathHelper.cos(limbPos * 0.6662F + PI) * 2.0F * limbSpeed * 0.5F;
        lArm.pitch = MathHelper.cos(limbPos * 0.6662F) * 2.0F * limbSpeed * 0.5F;
        rLeg.pitch = MathHelper.cos(limbPos * 0.6662F) * 1.4F * limbSpeed;
        lLeg.pitch = MathHelper.cos(limbPos * 0.6662F + PI) * 1.4F * limbSpeed;

        rArm.roll += MathHelper.cos(age * 0.09F) * 0.05F + 0.05F;
        lArm.roll -= MathHelper.cos(age * 0.09F) * 0.05F + 0.05F;
        rArm.pitch += MathHelper.sin(age * 0.067F) * 0.05F;
        lArm.pitch -= MathHelper.sin(age * 0.067F) * 0.05F;

        float swing = player.getHandSwingProgress(tickDelta);
        boolean mainRight = player.getMainArm() == Arm.RIGHT;
        if (swing > 0.0F) {
            body.yaw = MathHelper.sin(MathHelper.sqrt(swing) * PI * 2.0F) * 0.2F * (mainRight ? 1.0F : -1.0F);
            swingArm(mainRight ? rArm : lArm, body, head, swing, mainRight);
        }

        if (player.isInSneakingPose()) {
            body.pitch = 0.5F;
            rArm.pitch += 0.4F;
            lArm.pitch += 0.4F;
            rLeg.pivotZ += 4.0F;
            lLeg.pivotZ += 4.0F;
            head.pivotY += 4.2F;
            body.pivotY += 3.2F;
            rArm.pivotY += 3.2F;
            lArm.pivotY += 3.2F;
        }

        switch (alien) {
            case HEATBLAST -> {
                String[] flames = {"flame_c", "flame_f", "flame_b", "flame_l", "flame_r", "flame_fl", "flame_fr",
                        "fist_flame_r", "fist_flame_l", "sh_flame_r", "sh_flame_l", "boot_flame_r", "boot_flame_l"};
                for (int i = 0; i < flames.length; i++) {
                    ModelPart f = m.part(flames[i]);
                    float ph = age * 0.9F + i * 1.7F;
                    f.yScale = 1.0F + 0.3F * MathHelper.sin(ph);
                    f.xScale = 1.0F - 0.1F * MathHelper.sin(ph);
                    f.zScale = f.xScale;
                    f.pitch += 0.08F * MathHelper.sin(age * 0.5F + i);
                    f.roll += 0.08F * MathHelper.cos(age * 0.43F + i * 0.8F);
                }
            }
            case FOURARMS -> {
                ModelPart rArm2 = m.part("right_arm2");
                ModelPart lArm2 = m.part("left_arm2");
                rArm2.pitch = MathHelper.cos(limbPos * 0.6662F) * 2.0F * limbSpeed * 0.45F;
                lArm2.pitch = MathHelper.cos(limbPos * 0.6662F + PI) * 2.0F * limbSpeed * 0.45F;
                rArm2.roll += MathHelper.cos(age * 0.09F + 1.0F) * 0.05F + 0.07F;
                lArm2.roll -= MathHelper.cos(age * 0.09F + 1.0F) * 0.05F + 0.07F;
                if (swing > 0.0F) {
                    swingArm(mainRight ? lArm2 : rArm2, body, head, swing, !mainRight);
                    swingArm(mainRight ? rArm2 : lArm2, body, head, swing, mainRight);
                }
            }
            case XLR8 -> {
                float run = limbSpeed;
                body.pitch += 0.35F * run;
                rArm.pitch *= 1.0F + run * 0.8F;
                lArm.pitch *= 1.0F + run * 0.8F;
                m.part("tail1").pitch = 0.15F + run * 0.45F;
                m.part("tail2").pitch = run * 0.2F;
                m.part("tail3").pitch = run * 0.1F;
                String[] tails = {"tail1", "tail2", "tail3"};
                for (int k = 0; k < tails.length; k++) {
                    m.part(tails[k]).yaw = MathHelper.sin(age * 0.25F - k * 0.8F) * (0.18F + 0.2F * (1.0F - run));
                }
                m.part("crest_c").pitch += run * 0.25F;
                m.part("crest_l").yaw += run * 0.1F;
                m.part("crest_r").yaw -= run * 0.1F;
            }
            case DIAMONDHEAD -> {
                m.part("shoulder_r").roll += 0.03F * MathHelper.sin(age * 0.12F);
                m.part("shoulder_l").roll -= 0.03F * MathHelper.sin(age * 0.12F);
            }
            case STINKFLY -> {
                boolean air = !player.isOnGround();
                float flap = air ? MathHelper.sin(age * 1.7F) * 0.55F + 0.35F
                        : MathHelper.sin(age * 0.25F) * 0.1F + 0.55F;
                float flap2 = air ? MathHelper.sin(age * 1.7F + 0.7F) * 0.55F + 0.3F
                        : MathHelper.sin(age * 0.25F + 0.7F) * 0.1F + 0.5F;
                m.part("wing_r1").roll = flap;
                m.part("wing_l1").roll = -flap;
                m.part("wing_r2").roll = flap2;
                m.part("wing_l2").roll = -flap2;
                m.part("antenna_r").pitch += 0.1F * MathHelper.sin(age * 0.2F);
                m.part("antenna_l").pitch += 0.1F * MathHelper.sin(age * 0.2F + 1.0F);
                if (air) {
                    rLeg.pitch = 0.25F + MathHelper.sin(age * 0.3F) * 0.08F;
                    lLeg.pitch = 0.1F + MathHelper.sin(age * 0.3F + 1.0F) * 0.08F;
                }
            }
        }
    }
}
