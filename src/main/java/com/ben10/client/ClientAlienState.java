package com.ben10.client;

import com.ben10.Alien;
import com.ben10.net.StatePayload;
import com.ben10.net.StatusPayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/** Клиентское состояние: кто в каком пришельце + данные HUD. */
public final class ClientAlienState {
    private static final Map<Integer, Integer> ALIEN = new HashMap<>();

    public static int selected = 0;
    public static int active = -1;
    public static int ticksLeft = 0;
    public static int cooldown = 0;
    public static int ability1 = 0;
    public static int ability2 = 0;
    public static boolean hasOmnitrix = false;

    public static float flash = 0.0F;
    public static int flashColor = 0x40FF50;
    public static long selectShownAt = 0L;

    private ClientAlienState() {
    }

    public static Alien get(Entity e) {
        Integer i = ALIEN.get(e.getId());
        return i == null ? null : Alien.byIndex(i);
    }

    public static void onState(StatePayload p) {
        boolean wasActive = ALIEN.containsKey(p.entityId());
        if (p.alienIndex() < 0) {
            ALIEN.remove(p.entityId());
        } else {
            ALIEN.put(p.entityId(), p.alienIndex());
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && mc.player.getId() == p.entityId()) {
            if (p.alienIndex() >= 0 && !wasActive) {
                Alien a = Alien.byIndex(p.alienIndex());
                flash = 1.0F;
                flashColor = 0x40FF50;
                if (a != null) {
                    selected = a.ordinal();
                }
            } else if (p.alienIndex() < 0 && wasActive) {
                flash = 0.7F;
                flashColor = 0x40FF50;
            }
        }
    }

    public static void onStatus(StatusPayload p) {
        selected = p.selected();
        active = p.active();
        ticksLeft = p.ticksLeft();
        cooldown = p.cooldown();
        ability1 = p.ability1();
        ability2 = p.ability2();
        hasOmnitrix = p.hasOmnitrix();
    }

    public static void clear() {
        ALIEN.clear();
        active = -1;
        ticksLeft = 0;
        cooldown = 0;
        hasOmnitrix = false;
        flash = 0.0F;
    }
}
