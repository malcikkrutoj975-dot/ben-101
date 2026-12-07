package com.ben10;

import com.ben10.net.StatePayload;
import com.ben10.net.StatusPayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerAbilities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.minecraft.entity.attribute.EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
import static net.minecraft.entity.attribute.EntityAttributeModifier.Operation.ADD_VALUE;

/** Серверная логика: превращение, таймеры, атрибуты, пассивки. */
public final class AlienManager {
    /** Нужен ли Омнитрикс в инвентаре, чтобы превращаться. */
    public static final boolean REQUIRE_OMNITRIX = true;
    public static final int REVERT_COOLDOWN = 100;   // 5 сек после ручного возврата
    public static final int TIMEOUT_COOLDOWN = 400;  // 20 сек после окончания времени

    private static final Identifier ATTR_ID = Ben10Mod.id("alien_form");
    private static final Map<UUID, State> STATES = new HashMap<>();

    private static final List<RegistryEntry<EntityAttribute>> ATTRS = List.of(
            EntityAttributes.GENERIC_MAX_HEALTH, EntityAttributes.GENERIC_MOVEMENT_SPEED,
            EntityAttributes.GENERIC_ATTACK_DAMAGE, EntityAttributes.GENERIC_ARMOR,
            EntityAttributes.GENERIC_ARMOR_TOUGHNESS, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,
            EntityAttributes.GENERIC_JUMP_STRENGTH, EntityAttributes.GENERIC_STEP_HEIGHT,
            EntityAttributes.GENERIC_SCALE, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE,
            EntityAttributes.PLAYER_ENTITY_INTERACTION_RANGE);

    public static final class State {
        public Alien selected = Alien.HEATBLAST;
        public Alien active;
        public int ticksLeft;
        public int cooldown;
        public final int[] abilityCd = new int[2];
        public boolean hasOmnitrix;
        public Vec3d lastPos;
    }

    private AlienManager() {
    }

    public static State state(PlayerEntity p) {
        return STATES.computeIfAbsent(p.getUuid(), u -> new State());
    }

    public static Alien active(PlayerEntity p) {
        State s = STATES.get(p.getUuid());
        return s == null ? null : s.active;
    }

    public static boolean hasOmnitrix(PlayerEntity p) {
        return p.getInventory().contains(stack -> stack.isOf(ModItems.OMNITRIX));
    }

    // ------------------------------------------------------------------ events
    public static void registerEvents() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                tick(p);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity joined = handler.getPlayer();
            for (ServerPlayerEntity o : server.getPlayerManager().getPlayerList()) {
                Alien a = active(o);
                if (a != null) {
                    ServerPlayNetworking.send(joined, new StatePayload(o.getId(), a.ordinal()));
                }
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayerEntity p = handler.getPlayer();
            State s = STATES.get(p.getUuid());
            if (s != null && s.active != null) {
                removeForm(p, s.active);
                s.active = null;
            }
            STATES.remove(p.getUuid());
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                State s = STATES.get(p.getUuid());
                if (s != null && s.active != null) {
                    removeForm(p, s.active);
                    s.active = null;
                }
            }
            STATES.clear();
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity p) {
                State s = STATES.get(p.getUuid());
                if (s != null && s.active != null) {
                    removeForm(p, s.active);
                    s.active = null;
                    s.cooldown = 0;
                    broadcastState(p, null);
                }
            }
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            State s = state(newPlayer);
            s.active = null;
            s.ticksLeft = 0;
            cleanup(newPlayer);
            broadcastState(newPlayer, null);
        });

        ServerLivingEntityEvents.ALLOW_DAMAGE.register(AlienManager::allowDamage);
    }

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (entity instanceof ServerPlayerEntity p) {
            Alien a = active(p);
            if (a == Alien.HEATBLAST && source.isIn(DamageTypeTags.IS_FIRE)) {
                return false;
            }
            if (a == Alien.DIAMONDHEAD && source.getAttacker() instanceof LivingEntity attacker
                    && attacker != p && !source.isOf(DamageTypes.THORNS)) {
                attacker.damage(p.getDamageSources().thorns(p), 2.0F);
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ actions
    public static void handleAction(ServerPlayerEntity p, int action, int arg) {
        State s = state(p);
        switch (action) {
            case com.ben10.net.ActionPayload.TOGGLE -> toggle(p);
            case com.ben10.net.ActionPayload.CYCLE -> cycle(p, arg);
            case com.ben10.net.ActionPayload.ABILITY1 -> {
                if (s.active != null) Abilities.use(p, s, 0);
            }
            case com.ben10.net.ActionPayload.ABILITY2 -> {
                if (s.active != null) Abilities.use(p, s, 1);
            }
            default -> {
            }
        }
    }

    public static void toggle(ServerPlayerEntity p) {
        State s = state(p);
        if (s.active != null) {
            revert(p, false);
        } else {
            transform(p, s.selected, false);
        }
    }

    public static void cycle(ServerPlayerEntity p, int dir) {
        State s = state(p);
        if (s.active != null) {
            return;
        }
        int n = Alien.values().length;
        int idx = Math.floorMod(s.selected.ordinal() + (dir >= 0 ? 1 : -1), n);
        s.selected = Alien.byIndex(idx);
        Sfx.play(p.getWorld(), p.getX(), p.getY(), p.getZ(), Sfx.CLICK, 0.8F, 1.0F + idx * 0.12F);
        p.sendMessage(Text.translatable("msg.ben10.selected", s.selected.displayName()).styled(st -> st.withColor(s.selected.color)), true);
        sendStatus(p, s);
    }

    public static void select(ServerPlayerEntity p, Alien alien) {
        state(p).selected = alien;
        sendStatus(p, state(p));
    }

    public static boolean transform(ServerPlayerEntity p, Alien alien, boolean force) {
        State s = state(p);
        if (s.active != null) {
            return false;
        }
        if (!force) {
            if (REQUIRE_OMNITRIX && !hasOmnitrix(p)) {
                p.sendMessage(Text.translatable("msg.ben10.need_omnitrix"), true);
                return false;
            }
            if (s.cooldown > 0) {
                p.sendMessage(Text.translatable("msg.ben10.recharging", (s.cooldown + 19) / 20), true);
                Sfx.play(p.getWorld(), p.getX(), p.getY(), p.getZ(), Sfx.DENY, 0.8F, 0.7F);
                return false;
            }
            if (p.isSpectator()) {
                return false;
            }
        }
        s.active = alien;
        s.selected = alien;
        s.ticksLeft = alien.durationTicks;
        s.cooldown = 0;
        s.abilityCd[0] = 0;
        s.abilityCd[1] = 0;
        applyForm(p, alien);
        FormEffects.transform((ServerWorld) p.getWorld(), p, alien);
        p.sendMessage(Text.translatable("msg.ben10.transformed", alien.displayName()).styled(st -> st.withColor(alien.color)), true);
        broadcastState(p, alien);
        sendStatus(p, s);
        return true;
    }

    public static void revert(ServerPlayerEntity p, boolean timeout) {
        State s = state(p);
        Alien a = s.active;
        if (a == null) {
            return;
        }
        removeForm(p, a);
        s.active = null;
        s.ticksLeft = 0;
        s.cooldown = timeout ? TIMEOUT_COOLDOWN : REVERT_COOLDOWN;
        FormEffects.revert((ServerWorld) p.getWorld(), p, a, timeout);
        p.sendMessage(Text.translatable(timeout ? "msg.ben10.timeout" : "msg.ben10.reverted"), true);
        broadcastState(p, null);
        sendStatus(p, s);
    }

    public static void resetCooldowns(ServerPlayerEntity p) {
        State s = state(p);
        s.cooldown = 0;
        s.abilityCd[0] = 0;
        s.abilityCd[1] = 0;
        sendStatus(p, s);
    }

    // ------------------------------------------------------------------ tick
    private static void tick(ServerPlayerEntity p) {
        State s = state(p);
        if (s.cooldown > 0) s.cooldown--;
        if (s.abilityCd[0] > 0) s.abilityCd[0]--;
        if (s.abilityCd[1] > 0) s.abilityCd[1]--;

        if (p.age % 20 == 0) {
            s.hasOmnitrix = hasOmnitrix(p);
        }

        if (s.active != null && p.isAlive()) {
            if (REQUIRE_OMNITRIX && !s.hasOmnitrix) {
                revert(p, false);
            } else if (p.isSpectator()) {
                revert(p, false);
            } else {
                s.ticksLeft--;
                passive(p, s);
                if (s.ticksLeft <= 100 && s.ticksLeft > 0 && s.ticksLeft % 20 == 0) {
                    Sfx.play(p.getWorld(), p.getX(), p.getY(), p.getZ(), Sfx.BEEP, 0.9F, 1.6F);
                }
                if (s.ticksLeft <= 0) {
                    revert(p, true);
                }
            }
        }
        s.lastPos = p.getPos();

        if (p.age % 4 == 0) {
            sendStatus(p, s);
        }
        if (s.active != null && p.age % 40 == 0) {
            broadcastState(p, s.active);
        }
    }

    private static void passive(ServerPlayerEntity p, State s) {
        ServerWorld w = (ServerWorld) p.getWorld();
        Alien a = s.active;
        int t = p.age;
        double x = p.getX(), y = p.getY(), z = p.getZ();
        float sc = p.getScale();
        Vec3d moved = s.lastPos == null ? Vec3d.ZERO : p.getPos().subtract(s.lastPos);
        double hSpeed = Math.sqrt(moved.x * moved.x + moved.z * moved.z);

        switch (a) {
            case HEATBLAST -> {
                p.setFireTicks(0);
                if (t % 2 == 0) {
                    w.spawnParticles(ParticleTypes.FLAME, x, y + 1.0 * sc, z, 2, 0.28, 0.6 * sc, 0.28, 0.012);
                }
                if (t % 5 == 0) {
                    w.spawnParticles(ParticleTypes.SMALL_FLAME, x, y + 2.1 * sc, z, 2, 0.15, 0.1, 0.15, 0.02);
                }
                if (t % 9 == 0) {
                    w.spawnParticles(ParticleTypes.LARGE_SMOKE, x, y + 2.3 * sc, z, 1, 0.1, 0.1, 0.1, 0.01);
                }
                if (p.isTouchingWater()) {
                    w.spawnParticles(ParticleTypes.CLOUD, x, y + 1.0, z, 4, 0.3, 0.5, 0.3, 0.03);
                    if (t % 20 == 0) {
                        p.damage(w.getDamageSources().magic(), 1.0F);
                    }
                }
            }
            case FOURARMS -> {
                if (hSpeed > 0.2 && t % 6 == 0) {
                    w.spawnParticles(ParticleTypes.CLOUD, x, y + 0.1, z, 1, 0.2, 0.02, 0.2, 0.01);
                }
            }
            case XLR8 -> {
                if (hSpeed > 0.12) {
                    DustParticleEffect blue = new DustParticleEffect(new Vector3f(0.25F, 0.65F, 1.0F), 1.3F);
                    w.spawnParticles(blue, x, y + 0.9, z, 3, 0.25, 0.5, 0.25, 0.0);
                    w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 0.9, z, 2, 0.3, 0.5, 0.3, 0.05);
                    if (hSpeed > 0.35) {
                        w.spawnParticles(ParticleTypes.CLOUD, x, y + 0.1, z, 1, 0.1, 0.02, 0.1, 0.0);
                    }
                }
            }
            case DIAMONDHEAD -> {
                if (t % 6 == 0) {
                    w.spawnParticles(ParticleTypes.END_ROD, x, y + 1.0 * sc, z, 1, 0.45, 0.8 * sc, 0.45, 0.0);
                }
            }
            case STINKFLY -> {
                PlayerAbilities ab = p.getAbilities();
                if (!ab.allowFlying) {
                    ab.allowFlying = true;
                    ab.setFlySpeed(0.06F);
                    p.sendAbilitiesUpdate();
                }
                if (t % 6 == 0) {
                    DustParticleEffect green = new DustParticleEffect(new Vector3f(0.55F, 0.9F, 0.2F), 1.0F);
                    w.spawnParticles(green, x, y + 0.2, z, 2, 0.25, 0.1, 0.25, 0.0);
                    if (ab.flying) {
                        w.spawnParticles(ParticleTypes.ITEM_SLIME, x, y + 0.1, z, 1, 0.2, 0.05, 0.2, 0.0);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ form (attributes / flight)
    private static void mod(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attr, double value,
                            EntityAttributeModifier.Operation op) {
        EntityAttributeInstance inst = p.getAttributeInstance(attr);
        if (inst == null) {
            return;
        }
        inst.removeModifier(ATTR_ID);
        inst.addTemporaryModifier(new EntityAttributeModifier(ATTR_ID, value, op));
    }

    private static void applyForm(ServerPlayerEntity p, Alien a) {
        double bonusHealth = 0;
        switch (a) {
            case HEATBLAST -> {
                bonusHealth = 4;
                mod(p, EntityAttributes.GENERIC_MAX_HEALTH, bonusHealth, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, 1.0, ADD_VALUE);
            }
            case FOURARMS -> {
                bonusHealth = 20;
                mod(p, EntityAttributes.GENERIC_MAX_HEALTH, bonusHealth, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, 6.0, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_ARMOR, 4.0, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.6, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_STEP_HEIGHT, 0.4, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_SCALE, 0.25, ADD_VALUE);
                mod(p, EntityAttributes.PLAYER_ENTITY_INTERACTION_RANGE, 1.5, ADD_VALUE);
            }
            case XLR8 -> {
                mod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, 1.0, ADD_MULTIPLIED_TOTAL);
                mod(p, EntityAttributes.GENERIC_JUMP_STRENGTH, 0.12, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_STEP_HEIGHT, 0.4, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, 100.0, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, 2.0, ADD_VALUE);
            }
            case DIAMONDHEAD -> {
                bonusHealth = 10;
                mod(p, EntityAttributes.GENERIC_MAX_HEALTH, bonusHealth, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_ARMOR, 12.0, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 4.0, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.8, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, 3.0, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, -0.12, ADD_MULTIPLIED_TOTAL);
                mod(p, EntityAttributes.GENERIC_SCALE, 0.1, ADD_VALUE);
            }
            case STINKFLY -> {
                mod(p, EntityAttributes.GENERIC_SCALE, -0.15, ADD_VALUE);
                mod(p, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, 100.0, ADD_VALUE);
                PlayerAbilities ab = p.getAbilities();
                ab.allowFlying = true;
                ab.setFlySpeed(0.06F);
                p.sendAbilitiesUpdate();
            }
        }
        p.calculateDimensions();
        if (bonusHealth > 0) {
            p.heal((float) bonusHealth);
        }
    }

    private static void removeForm(ServerPlayerEntity p, Alien a) {
        for (RegistryEntry<EntityAttribute> attr : ATTRS) {
            EntityAttributeInstance inst = p.getAttributeInstance(attr);
            if (inst != null) {
                inst.removeModifier(ATTR_ID);
            }
        }
        p.calculateDimensions();
        p.setHealth(MathHelper.clamp(p.getHealth(), 0.0F, p.getMaxHealth()));
        resetFlight(p);
    }

    private static void cleanup(ServerPlayerEntity p) {
        for (RegistryEntry<EntityAttribute> attr : ATTRS) {
            EntityAttributeInstance inst = p.getAttributeInstance(attr);
            if (inst != null) {
                inst.removeModifier(ATTR_ID);
            }
        }
        resetFlight(p);
    }

    private static void resetFlight(ServerPlayerEntity p) {
        PlayerAbilities ab = p.getAbilities();
        p.interactionManager.getGameMode().setAbilities(ab);
        ab.setFlySpeed(0.05F);
        p.sendAbilitiesUpdate();
    }

    // ------------------------------------------------------------------ sync
    private static void broadcastState(ServerPlayerEntity p, Alien alien) {
        StatePayload payload = new StatePayload(p.getId(), alien == null ? -1 : alien.ordinal());
        MinecraftServer server = p.getServer();
        if (server == null) {
            return;
        }
        for (ServerPlayerEntity other : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(other, payload);
        }
    }

    private static void sendStatus(ServerPlayerEntity p, State s) {
        ServerPlayNetworking.send(p, new StatusPayload(s.selected.ordinal(),
                s.active == null ? -1 : s.active.ordinal(), s.ticksLeft, s.cooldown,
                s.abilityCd[0], s.abilityCd[1], s.hasOmnitrix));
    }
}
