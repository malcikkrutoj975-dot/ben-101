package com.ben10;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

public final class ModItems {
    public static final Item OMNITRIX = Registry.register(Registries.ITEM, Ben10Mod.id("omnitrix"),
            new OmnitrixItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC).fireproof()));

    public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, Ben10Mod.id("main"),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(OMNITRIX))
                    .displayName(Text.translatable("itemGroup.ben10.main"))
                    .entries((ctx, entries) -> entries.add(OMNITRIX))
                    .build());

    private ModItems() {
    }

    /** Вызов нужен, чтобы статические поля инициализировались. */
    public static void register() {
    }
}
