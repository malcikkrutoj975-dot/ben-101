package com.ben10;

import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

/** Способности пришельцев. slot 0 = основная (клавиша X), slot 1 = ультимейт (клавиша C). */
public final class Abilities {
    private Abilities() {
    }

    public static void use(ServerPlayerEntity p, AlienManager.State s, int slot) {
        Alien a = s.active;
        if (a == null || s.abilityCd[slot] > 0 || !p.isAlive()) {
            return;
        }
        ServerWorld w = (ServerWorld) p.getWorld();
        boolean used = switch (a) {
            case HEATBLAST -> slot == 0 ? flamethrower(w, p) : inferno(w, p);
            case FOURARMS -> slot == 0 ? groundSlam(w, p) : superPunch(w, p);
            case XLR8 -> slot == 0 ? dash(w, p) : timeWarp(w, p);
            case DIAMONDHEAD -> slot == 0 ? crystalShards(w, p) : crystallize(w, p);
            case STINKFLY -> slot == 0 ? slimeShot(w, p) : sludgeBurst(w, p);
        };
        if (used) {
            s.abilityCd[slot] = slot == 0 ? a.cooldown1 : a.cooldown2;
        }
    }

    // ================================================================= helpers
    private record Hit(Vec3d pos, LivingEntity entity, BlockHitResult block) {
    }

    private static Hit ray(ServerWorld w, ServerPlayerEntity p, Vec3d start, Vec3d dir, double range, double radius) {
        Vec3d end = start.add(dir.multiply(range));
        BlockHitResult bhr = w.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, p));
        boolean blockHit = bhr.getType() == HitResult.Type.BLOCK;
        double maxDist = blockHit ? bhr.getPos().distanceTo(start) : range;
        Box search = new Box(start, start.add(dir.multiply(maxDist))).expand(radius + 1.0);
        LivingEntity best = null;
        double bestDist = maxDist;
        Vec3d bestPos = null;
        List<LivingEntity> list = w.getEntitiesByClass(LivingEntity.class, search,
                e -> e != p && e.isAlive() && !e.isSpectator());
        for (LivingEntity e : list) {
            Box eb = e.getBoundingBox().expand(radius + e.getTargetingMargin());
            Optional<Vec3d> hit = eb.raycast(start, end);
            if (hit.isPresent()) {
                double d = start.distanceTo(hit.get());
                if (d < bestDist) {
                    bestDist = d;
                    best = e;
                    bestPos = hit.get();
                }
            }
        }
        if (best != null) {
            return new Hit(bestPos, best, null);
        }
        if (blockHit) {
            return new Hit(bhr.getPos(), null, bhr);
        }
        return new Hit(end, null, null);
    }

    private static void line(ServerWorld w, ParticleEffect eff, Vec3d from, Vec3d to, double step) {
        Vec3d d = to.subtract(from);
        double len = d.length();
        if (len < 0.01) {
            return;
        }
        Vec3d n = d.multiply(1.0 / len);
        for (double t = 0; t < len; t += step) {
            Vec3d q = from.add(n.multiply(t));
            w.spawnParticles(eff, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    private static void hurt(ServerPlayerEntity p, LivingEntity target, float amount) {
        target.damage(p.getDamageSources().playerAttack(p), amount);
    }

    private static void push(Entity e, Vec3d v) {
        e.setVelocity(e.getVelocity().add(v));
        e.velocityModified = true;
    }

    private static List<LivingEntity> around(ServerWorld w, ServerPlayerEntity p, double radius) {
        Vec3d c = p.getPos().add(0, p.getHeight() / 2.0, 0);
        return w.getEntitiesByClass(LivingEntity.class, new Box(c, c).expand(radius),
                e -> e != p && e.isAlive() && !e.isSpectator() && e.squaredDistanceTo(p) <= radius * radius);
    }

    private static Vec3d horizontal(Vec3d v) {
        Vec3d h = new Vec3d(v.x, 0, v.z);
        return h.lengthSquared() < 1.0E-4 ? new Vec3d(0, 0, 1) : h.normalize();
    }

    private static Vec3d jitterDir(Vec3d dir, Random r, double amount) {
        return dir.add((r.nextDouble() - 0.5) * amount, (r.nextDouble() - 0.5) * amount, (r.nextDouble() - 0.5) * amount).normalize();
    }

    // ================================================================= HEATBLAST
    private static boolean flamethrower(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = p.getRotationVec(1.0F);
        Vec3d eye = p.getEyePos();
        Vec3d origin = eye.add(dir.multiply(0.7)).add(0, -0.25, 0);
        Random r = p.getRandom();

        for (int i = 0; i < 6; i++) {
            double sp = 0.45 + r.nextDouble() * 0.35;
            Vec3d d = jitterDir(dir, r, 0.22);
            w.spawnParticles(ParticleTypes.FLAME, origin.x, origin.y, origin.z, 0, d.x, d.y, d.z, sp);
        }
        for (int i = 0; i < 2; i++) {
            Vec3d d = jitterDir(dir, r, 0.3);
            w.spawnParticles(ParticleTypes.SMALL_FLAME, origin.x, origin.y, origin.z, 0, d.x, d.y, d.z, 0.5);
        }
        if (p.age % 3 == 0) {
            Vec3d d = jitterDir(dir, r, 0.3);
            w.spawnParticles(ParticleTypes.LARGE_SMOKE, origin.x, origin.y, origin.z, 0, d.x, d.y, d.z, 0.35);
        }
        if (p.age % 5 == 0) {
            Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.FLAME, 0.5F, 0.7F + r.nextFloat() * 0.3F);
        }
        if (p.age % 8 == 0) {
            for (LivingEntity e : around(w, p, 8.0)) {
                Vec3d to = e.getEyePos().subtract(eye);
                double dist = to.length();
                if (dist < 0.1 || dist > 7.5 || to.normalize().dotProduct(dir) < 0.88) {
                    continue;
                }
                e.setOnFireFor(5);
                hurt(p, e, 3.0F);
            }
            // иногда поджигаем блок, на который смотрим
            Hit h = ray(w, p, eye, dir, 6.0, 0.0);
            if (h.block() != null && r.nextInt(5) == 0 && w.getGameRules().getBoolean(GameRules.DO_FIRE_TICK)) {
                BlockPos fp = h.block().getBlockPos().offset(h.block().getSide());
                if (w.getBlockState(fp).isAir() && w.canPlayerModifyAt(p, fp)) {
                    BlockState fire = AbstractFireBlock.getState(w, fp);
                    if (fire.canPlaceAt(w, fp)) {
                        w.setBlockState(fp, fire);
                    }
                }
            }
        }
        return true;
    }

    private static boolean inferno(ServerWorld w, ServerPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 8.0)) {
            Vec3d away = horizontal(e.getPos().subtract(p.getPos())).multiply(1.3).add(0, 0.5, 0);
            e.setOnFireFor(8);
            hurt(p, e, 8.0F);
            push(e, away);
        }
        for (int i = 0; i < 48; i++) {
            double ang = i * Math.PI / 24.0;
            double c = Math.cos(ang), s = Math.sin(ang);
            w.spawnParticles(ParticleTypes.FLAME, x + c, y + 0.3, z + s, 0, c, 0.04, s, 0.9);
            w.spawnParticles(ParticleTypes.FLAME, x + c, y + 0.3, z + s, 0, c, 0.08, s, 0.55);
            w.spawnParticles(ParticleTypes.SMALL_FLAME, x + c, y + 0.6, z + s, 0, c, 0.1, s, 0.7);
            if (i % 3 == 0) {
                w.spawnParticles(ParticleTypes.LAVA, x + c * 2, y + 0.5, z + s * 2, 1, 0.2, 0.2, 0.2, 0.0);
                w.spawnParticles(ParticleTypes.LARGE_SMOKE, x + c, y + 0.5, z + s, 0, c, 0.1, s, 0.4);
            }
        }
        w.spawnParticles(ParticleTypes.EXPLOSION, x, y + 1.0, z, 3, 0.8, 0.5, 0.8, 0.0);
        w.spawnParticles(ParticleTypes.FLASH, x, y + 1.0, z, 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.FLAME, x, y + 1.0, z, 80, 0.5, 1.0, 0.5, 0.25);
        Sfx.play(w, x, y, z, Sfx.FIRE_BLAST, 1.6F, 0.6F);
        Sfx.play(w, x, y, z, Sfx.FLAME, 1.2F, 0.5F);
        return true;
    }

    // ================================================================= FOUR ARMS
    private static boolean groundSlam(ServerWorld w, ServerPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        BlockState below = w.getBlockState(p.getBlockPos().down());
        if (below.isAir()) {
            below = Blocks.STONE.getDefaultState();
        }
        for (LivingEntity e : around(w, p, 6.0)) {
            Vec3d out = horizontal(e.getPos().subtract(p.getPos())).multiply(0.9).add(0, 0.7, 0);
            hurt(p, e, 7.0F);
            push(e, out);
        }
        BlockStateParticleEffect chunk = new BlockStateParticleEffect(ParticleTypes.BLOCK, below);
        for (int ring = 1; ring <= 4; ring++) {
            for (int i = 0; i < 24; i++) {
                double ang = i * Math.PI / 12.0;
                w.spawnParticles(chunk, x + Math.cos(ang) * ring * 1.3, y + 0.15, z + Math.sin(ang) * ring * 1.3, 4, 0.2, 0.1, 0.2, 0.15);
            }
        }
        for (int i = 0; i < 36; i++) {
            double ang = i * Math.PI / 18.0;
            w.spawnParticles(ParticleTypes.CLOUD, x, y + 0.2, z, 0, Math.cos(ang), 0.04, Math.sin(ang), 0.6);
        }
        w.spawnParticles(ParticleTypes.EXPLOSION, x, y + 0.5, z, 3, 1.0, 0.1, 1.0, 0.0);
        Sfx.play(w, x, y, z, Sfx.SLAM, 1.4F, 0.6F);
        Sfx.play(w, x, y, z, Sfx.GOLEM, 1.2F, 0.5F);
        return true;
    }

    private static boolean superPunch(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = p.getRotationVec(1.0F);
        double reach = 4.5 * p.getScale();
        Hit h = ray(w, p, p.getEyePos(), dir, reach, 0.4);
        Vec3d at = h.pos();
        if (h.entity() != null) {
            hurt(p, h.entity(), 16.0F);
            push(h.entity(), dir.multiply(2.2).add(0, 0.45, 0));
            w.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0.0);
            w.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 30, 0.4, 0.4, 0.4, 0.5);
            Sfx.play(w, at.x, at.y, at.z, Sfx.PUNCH, 1.6F, 0.7F);
            Sfx.play(w, at.x, at.y, at.z, Sfx.SLAM, 1.0F, 1.0F);
        } else {
            if (h.block() != null) {
                BlockPos bp = h.block().getBlockPos();
                BlockState st = w.getBlockState(bp);
                float hard = st.getHardness(w, bp);
                if (hard >= 0.0F && hard <= 2.0F && w.canPlayerModifyAt(p, bp)) {
                    w.breakBlock(bp, true, p);
                }
                w.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.0);
            }
            w.spawnParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.05);
            Sfx.play(w, at.x, at.y, at.z, Sfx.PUNCH, 1.0F, 0.9F);
        }
        w.spawnParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + dir.x * 1.5, p.getEyeY() + dir.y * 1.5, p.getZ() + dir.z * 1.5, 1, 0, 0, 0, 0);
        return true;
    }

    // ================================================================= XLR8
    private static boolean dash(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = horizontal(p.getRotationVec(1.0F));
        Vec3d start = p.getPos();
        Box path = p.getBoundingBox().stretch(dir.multiply(6.0)).expand(0.8);
        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, path, en -> en != p && en.isAlive() && !en.isSpectator())) {
            hurt(p, e, 6.0F);
            push(e, dir.multiply(1.1).add(0, 0.35, 0));
        }
        p.setVelocity(dir.x * 2.4, 0.15, dir.z * 2.4);
        p.velocityModified = true;
        p.fallDistance = 0.0F;
        DustParticleEffect blue = new DustParticleEffect(new Vector3f(0.25F, 0.65F, 1.0F), 1.5F);
        for (int k = 0; k < 14; k++) {
            Vec3d q = start.add(dir.multiply(k * 0.5));
            w.spawnParticles(blue, q.x, q.y + 0.9, q.z, 4, 0.2, 0.5, 0.2, 0.0);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y + 0.9, q.z, 3, 0.25, 0.5, 0.25, 0.05);
            w.spawnParticles(ParticleTypes.CLOUD, q.x, q.y + 0.2, q.z, 1, 0.1, 0.05, 0.1, 0.01);
        }
        Sfx.play(w, start.x, start.y, start.z, Sfx.WHOOSH, 1.3F, 1.6F);
        Sfx.play(w, start.x, start.y, start.z, Sfx.ROCKET, 0.8F, 1.8F);
        return true;
    }

    private static boolean timeWarp(ServerWorld w, ServerPlayerEntity p) {
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 160, 2, false, false, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 160, 2, false, false, true));
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 8.0)) {
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 3));
            w.spawnParticles(ParticleTypes.GLOW, e.getX(), e.getY() + 1.0, e.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
        }
        DustParticleEffect blue = new DustParticleEffect(new Vector3f(0.3F, 0.7F, 1.0F), 1.5F);
        for (int ring = 1; ring <= 4; ring++) {
            for (int i = 0; i < 30; i++) {
                double ang = i * Math.PI / 15.0;
                w.spawnParticles(blue, x + Math.cos(ang) * ring * 2, y + 0.2 + ring * 0.15, z + Math.sin(ang) * ring * 2, 0, Math.cos(ang), 0.0, Math.sin(ang), 0.15);
            }
        }
        w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 1.0, z, 60, 0.5, 1.0, 0.5, 0.5);
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_C, 1.2F, 2.0F);
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_A, 1.0F, 1.8F);
        return true;
    }

    // ================================================================= DIAMONDHEAD
    private static boolean crystalShards(ServerWorld w, ServerPlayerEntity p) {
        Vec3d look = p.getRotationVec(1.0F);
        Vec3d start = p.getEyePos().add(look.multiply(0.5)).add(0, -0.2, 0);
        Random r = p.getRandom();
        DustParticleEffect cyan = new DustParticleEffect(new Vector3f(0.3F, 1.0F, 0.85F), 1.1F);
        ItemStackParticleEffect gem = new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.DIAMOND));
        for (int k = 0; k < 3; k++) {
            Vec3d dir = k == 0 ? look : jitterDir(look, r, 0.12);
            Hit h = ray(w, p, start, dir, 26.0, 0.25);
            line(w, ParticleTypes.END_ROD, start, h.pos(), 0.7);
            line(w, cyan, start, h.pos(), 0.35);
            if (h.entity() != null) {
                hurt(p, h.entity(), 5.0F);
                push(h.entity(), dir.multiply(0.3));
            }
            if (h.entity() != null || h.block() != null) {
                w.spawnParticles(gem, h.pos().x, h.pos().y, h.pos().z, 10, 0.2, 0.2, 0.2, 0.15);
                w.spawnParticles(ParticleTypes.ENCHANTED_HIT, h.pos().x, h.pos().y, h.pos().z, 6, 0.2, 0.2, 0.2, 0.2);
            }
        }
        Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.SHARD, 1.0F, 1.5F + r.nextFloat() * 0.4F);
        Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.CHIME, 0.6F, 1.8F);
        return true;
    }

    private static boolean crystallize(ServerWorld w, ServerPlayerEntity p) {
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, 2, false, false, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 120, 2, false, false, true));
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 4.5)) {
            hurt(p, e, 5.0F);
            push(e, horizontal(e.getPos().subtract(p.getPos())).multiply(1.0).add(0, 0.4, 0));
        }
        ItemStackParticleEffect gem = new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(Items.EMERALD));
        DustParticleEffect cyan = new DustParticleEffect(new Vector3f(0.3F, 1.0F, 0.85F), 1.6F);
        for (int ring = 1; ring <= 3; ring++) {
            for (int i = 0; i < 20; i++) {
                double ang = i * Math.PI / 10.0;
                double px = x + Math.cos(ang) * ring * 1.4, pz = z + Math.sin(ang) * ring * 1.4;
                w.spawnParticles(gem, px, y + 0.3, pz, 3, 0.1, 0.3, 0.1, 0.25);
                w.spawnParticles(ParticleTypes.END_ROD, px, y + 0.2, pz, 0, 0, 1, 0, 0.25);
            }
        }
        w.spawnParticles(cyan, x, y + 1.0, z, 60, 0.6, 1.0, 0.6, 0.0);
        w.spawnParticles(ParticleTypes.FLASH, x, y + 1.0, z, 1, 0, 0, 0, 0);
        Sfx.play(w, x, y, z, Sfx.CHIME, 1.6F, 0.7F);
        Sfx.play(w, x, y, z, Sfx.SHARD, 1.4F, 0.6F);
        return true;
    }

    // ================================================================= STINKFLY
    private static boolean slimeShot(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = p.getRotationVec(1.0F);
        Vec3d start = p.getEyePos().add(dir.multiply(0.6)).add(0, -0.25, 0);
        Hit h = ray(w, p, start, dir, 22.0, 0.3);
        DustParticleEffect green = new DustParticleEffect(new Vector3f(0.55F, 0.95F, 0.2F), 1.4F);
        line(w, green, start, h.pos(), 0.3);
        line(w, ParticleTypes.ITEM_SLIME, start, h.pos(), 0.9);
        if (h.entity() != null) {
            LivingEntity t = h.entity();
            hurt(p, t, 3.0F);
            t.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 100, 1));
            t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 1));
        }
        w.spawnParticles(ParticleTypes.ITEM_SLIME, h.pos().x, h.pos().y, h.pos().z, 20, 0.3, 0.3, 0.3, 0.1);
        w.spawnParticles(green, h.pos().x, h.pos().y, h.pos().z, 12, 0.4, 0.4, 0.4, 0.0);
        Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.SLIME, 1.0F, 1.3F);
        Sfx.play(w, h.pos().x, h.pos().y, h.pos().z, Sfx.SPLAT, 0.9F, 1.0F);
        return true;
    }

    private static boolean sludgeBurst(ServerWorld w, ServerPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 7.0)) {
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 120, 1));
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 40, 0));
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 1));
        }
        DustParticleEffect green = new DustParticleEffect(new Vector3f(0.5F, 0.9F, 0.15F), 1.8F);
        for (int ring = 1; ring <= 4; ring++) {
            for (int i = 0; i < 28; i++) {
                double ang = i * Math.PI / 14.0;
                w.spawnParticles(green, x + Math.cos(ang) * ring * 1.6, y + 0.6, z + Math.sin(ang) * ring * 1.6, 0, Math.cos(ang), 0.02, Math.sin(ang), 0.12);
            }
        }
        w.spawnParticles(ParticleTypes.ITEM_SLIME, x, y + 1.0, z, 70, 1.5, 0.8, 1.5, 0.1);
        w.spawnParticles(ParticleTypes.SNEEZE, x, y + 0.8, z, 40, 1.8, 0.6, 1.8, 0.05);
        Sfx.play(w, x, y, z, Sfx.SLIME, 1.4F, 0.6F);
        Sfx.play(w, x, y, z, Sfx.SPLAT, 1.4F, 0.5F);
        return true;
    }
}
