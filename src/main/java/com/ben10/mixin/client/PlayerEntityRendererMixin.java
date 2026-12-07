package com.ben10.mixin.client;

import com.ben10.Alien;
import com.ben10.client.AlienRenderer;
import com.ben10.client.ClientAlienState;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Подменяет модель игрока на модель пришельца, пока игрок превращён. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {

    @Inject(method = "render(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("HEAD"), cancellable = true)
    private void ben10$renderAlien(AbstractClientPlayerEntity player, float yaw, float tickDelta, MatrixStack matrices,
                                   VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        Alien alien = ClientAlienState.get(player);
        if (alien != null) {
            AlienRenderer.render(player, alien, tickDelta, matrices, vertexConsumers, light);
            ci.cancel();
        }
    }

    @Inject(method = "renderRightArm", at = @At("HEAD"), cancellable = true)
    private void ben10$rightArm(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                                AbstractClientPlayerEntity player, CallbackInfo ci) {
        Alien alien = ClientAlienState.get(player);
        if (alien != null) {
            AlienRenderer.renderFirstPersonArm(alien, true, matrices, vertexConsumers, light);
            ci.cancel();
        }
    }

    @Inject(method = "renderLeftArm", at = @At("HEAD"), cancellable = true)
    private void ben10$leftArm(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                               AbstractClientPlayerEntity player, CallbackInfo ci) {
        Alien alien = ClientAlienState.get(player);
        if (alien != null) {
            AlienRenderer.renderFirstPersonArm(alien, false, matrices, vertexConsumers, light);
            ci.cancel();
        }
    }
}
