package com.ben10;

import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/** Ванильные звуки по id (если id ошибочный - просто тишина, без падения). */
public final class Sfx {
    private static SoundEvent v(String id) {
        return SoundEvent.of(Identifier.ofVanilla(id));
    }

    public static final SoundEvent TRANSFORM_A = v("block.beacon.power_select");
    public static final SoundEvent TRANSFORM_B = v("entity.evoker.cast_spell");
    public static final SoundEvent TRANSFORM_C = v("block.beacon.activate");
    public static final SoundEvent THUNDER = v("entity.lightning_bolt.thunder");
    public static final SoundEvent REVERT = v("block.beacon.deactivate");
    public static final SoundEvent TIMEOUT = v("entity.elder_guardian.curse");
    public static final SoundEvent BEEP = v("block.note_block.bit");
    public static final SoundEvent CLICK = v("block.note_block.hat");
    public static final SoundEvent DENY = v("block.note_block.bass");
    public static final SoundEvent FLAME = v("entity.blaze.shoot");
    public static final SoundEvent FIRE_BLAST = v("entity.ghast.shoot");
    public static final SoundEvent SLAM = v("block.anvil.land");
    public static final SoundEvent GOLEM = v("entity.iron_golem.attack");
    public static final SoundEvent PUNCH = v("entity.player.attack.knockback");
    public static final SoundEvent WHOOSH = v("entity.phantom.swoop");
    public static final SoundEvent ROCKET = v("entity.firework_rocket.launch");
    public static final SoundEvent SHARD = v("block.amethyst_block.break");
    public static final SoundEvent CHIME = v("block.amethyst_block.chime");
    public static final SoundEvent SLIME = v("entity.slime.squish");
    public static final SoundEvent SPLAT = v("entity.slime.attack");
    public static final SoundEvent BEE = v("entity.bee.sting");

    private Sfx() {
    }

    public static void play(World w, double x, double y, double z, SoundEvent s, float vol, float pitch) {
        w.playSound(null, x, y, z, s, SoundCategory.PLAYERS, vol, pitch);
    }
}
