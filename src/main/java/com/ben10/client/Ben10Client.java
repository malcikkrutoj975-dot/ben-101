package com.ben10.client;

import com.ben10.net.ActionPayload;
import com.ben10.net.StatePayload;
import com.ben10.net.StatusPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class Ben10Client implements ClientModInitializer {
    public static KeyBinding TRANSFORM;
    public static KeyBinding NEXT;
    public static KeyBinding PREV;
    public static KeyBinding ABILITY1;
    public static KeyBinding ABILITY2;

    @Override
    public void onInitializeClient() {
        TRANSFORM = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.ben10.transform", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.ben10"));
        NEXT = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.ben10.next", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.ben10"));
        PREV = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.ben10.prev", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.ben10"));
        ABILITY1 = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.ben10.ability1", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, "category.ben10"));
        ABILITY2 = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.ben10.ability2", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.ben10"));

        ClientPlayNetworking.registerGlobalReceiver(StatePayload.ID, (payload, context) -> ClientAlienState.onState(payload));
        ClientPlayNetworking.registerGlobalReceiver(StatusPayload.ID, (payload, context) -> ClientAlienState.onStatus(payload));

        ClientTickEvents.END_CLIENT_TICK.register(Ben10Client::tick);
        HudRenderCallback.EVENT.register(OmnitrixHud::render);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientAlienState.clear());
    }

    private static void tick(MinecraftClient client) {
        if (client.player == null) {
            return;
        }
        if (ClientAlienState.flash > 0.0F) {
            ClientAlienState.flash = Math.max(0.0F, ClientAlienState.flash - 0.045F);
        }
        while (TRANSFORM.wasPressed()) {
            ClientPlayNetworking.send(new ActionPayload(ActionPayload.TOGGLE, 0));
        }
        while (NEXT.wasPressed()) {
            ClientPlayNetworking.send(new ActionPayload(ActionPayload.CYCLE, 1));
            ClientAlienState.selectShownAt = System.currentTimeMillis();
        }
        while (PREV.wasPressed()) {
            ClientPlayNetworking.send(new ActionPayload(ActionPayload.CYCLE, -1));
            ClientAlienState.selectShownAt = System.currentTimeMillis();
        }
        if (client.currentScreen == null && ClientAlienState.active >= 0) {
            if (ABILITY1.isPressed()) {
                ClientPlayNetworking.send(new ActionPayload(ActionPayload.ABILITY1, 0));
            }
            if (ABILITY2.isPressed()) {
                ClientPlayNetworking.send(new ActionPayload(ActionPayload.ABILITY2, 0));
            }
        }
    }
}
