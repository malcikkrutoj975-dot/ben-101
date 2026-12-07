package com.ben10;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

public class OmnitrixItem extends Item {
    public OmnitrixItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity sp) {
            if (user.isSneaking()) {
                AlienManager.cycle(sp, 1);
            } else {
                AlienManager.toggle(sp);
            }
        }
        return TypedActionResult.success(stack);
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.ben10.omnitrix.tooltip1").formatted(Formatting.GREEN));
        tooltip.add(Text.translatable("item.ben10.omnitrix.tooltip2").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("item.ben10.omnitrix.tooltip3").formatted(Formatting.GRAY));
    }
}
