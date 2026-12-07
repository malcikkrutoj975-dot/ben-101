package com.ben10;

import com.ben10.command.Ben10Command;
import com.ben10.net.ModNetworking;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.util.Identifier;

public class Ben10Mod implements ModInitializer {
    public static final String MOD_ID = "ben10";

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModItems.register();
        ModNetworking.registerCommon();
        AlienManager.registerEvents();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> Ben10Command.register(dispatcher));
    }
}
