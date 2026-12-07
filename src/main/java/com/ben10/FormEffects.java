package com.ben10;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.joml.Vector3f;

/** Эффекты превращения и возврата. */
public final class FormEffects {
    private FormEffects() {
    }

    public static Vector3f colorOf(Alien a) {
        return new Vector3f(((a.color >> 16) & 255) / 255.0F, ((a.color >> 8) & 255) / 255.0F, (a.color & 255) / 255.0F);
    }

    public static void transform(ServerWorld w, ServerPlayerEntity p, Alien a) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        DustParticleEffect green = new DustParticleEffect(new Vector3f(0.25F, 1.0F, 0.3F), 1.7F);
        DustParticleEffect own = new DustParticleEffect(colorOf(a), 1.7F);

        // две спирали вокруг игрока: зелёная от Омнитрикса и цвета пришельца
        for (int i = 0; i < 70; i++) {
            double ang = i * 0.33;
            double r = 1.3 - i * 0.012;
            double h = i * 0.035;
            w.spawnParticles(green, x + Math.cos(ang) * r, y + h, z + Math.sin(ang) * r, 1, 0, 0, 0, 0);
            w.spawnParticles(own, x + Math.cos(ang + Math.PI) * r, y + h, z + Math.sin(ang + Math.PI) * r, 1, 0, 0, 0, 0);
        }
        // столб света
        for (int i = 0; i < 40; i++) {
            w.spawnParticles(green, x, y + i * 0.12, z, 2, 0.15, 0.0, 0.15, 0.0);
        }
        // вспышка и искры
        w.spawnParticles(ParticleTypes.FLASH, x, y + 1.0, z, 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.END_ROD, x, y + 1.0, z, 50, 0.3, 0.9, 0.3, 0.3);
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 1.0, z, 40, 0.4, 0.9, 0.4, 0.4);
        // расходящееся кольцо
        for (int i = 0; i < 36; i++) {
            double ang = i * Math.PI / 18.0;
            w.spawnParticles(green, x + Math.cos(ang) * 0.6, y + 0.15, z + Math.sin(ang) * 0.6, 0, Math.cos(ang), 0.02, Math.sin(ang), 0.5);
            w.spawnParticles(ParticleTypes.CLOUD, x, y + 0.2, z, 0, Math.cos(ang), 0.03, Math.sin(ang), 0.35);
        }
        // безобидная молния для зрелищности
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w);
        if (bolt != null) {
            bolt.refreshPositionAfterTeleport(x, y, z);
            bolt.setCosmetic(true);
            w.spawnEntity(bolt);
        }
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_A, 1.4F, 0.9F);
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_B, 1.0F, 1.2F);
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_C, 0.8F, 1.5F);
        switch (a) {
            case HEATBLAST -> Sfx.play(w, x, y, z, Sfx.FIRE_BLAST, 1.0F, 0.8F);
            case FOURARMS -> Sfx.play(w, x, y, z, Sfx.GOLEM, 1.2F, 0.6F);
            case XLR8 -> Sfx.play(w, x, y, z, Sfx.ROCKET, 1.0F, 1.4F);
            case DIAMONDHEAD -> Sfx.play(w, x, y, z, Sfx.CHIME, 1.4F, 0.8F);
            case STINKFLY -> Sfx.play(w, x, y, z, Sfx.BEE, 1.0F, 0.7F);
        }
    }

    public static void revert(ServerWorld w, ServerPlayerEntity p, Alien a, boolean timeout) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        DustParticleEffect c = timeout
                ? new DustParticleEffect(new Vector3f(1.0F, 0.15F, 0.1F), 1.6F)
                : new DustParticleEffect(new Vector3f(0.25F, 1.0F, 0.3F), 1.6F);
        for (int i = 0; i < 50; i++) {
            double ang = i * 0.4;
            double r = 0.3 + i * 0.02;
            w.spawnParticles(c, x + Math.cos(ang) * r, y + 2.0 - i * 0.04, z + Math.sin(ang) * r, 1, 0, 0, 0, 0);
        }
        w.spawnParticles(ParticleTypes.POOF, x, y + 1.0, z, 25, 0.4, 0.8, 0.4, 0.05);
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 1.0, z, 25, 0.4, 0.8, 0.4, 0.3);
        Sfx.play(w, x, y, z, timeout ? Sfx.TIMEOUT : Sfx.REVERT, 1.0F, timeout ? 1.0F : 0.9F);
    }
}
