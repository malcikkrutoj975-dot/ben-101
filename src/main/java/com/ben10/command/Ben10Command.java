package com.ben10.command;

import com.ben10.Alien;
import com.ben10.AlienManager;
import com.ben10.ModItems;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.command.CommandSource;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Arrays;

/** /ben10 give | transform <alien> | revert | reset  (нужны права оператора, уровень 2) */
public final class Ben10Command {
    private Ben10Command() {
    }

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("ben10")
                .requires(src -> src.hasPermissionLevel(2))
                .then(CommandManager.literal("give").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    p.getInventory().offerOrDrop(new ItemStack(ModItems.OMNITRIX));
                    ctx.getSource().sendFeedback(() -> Text.literal("Omnitrix выдан"), false);
                    return 1;
                }))
                .then(CommandManager.literal("revert").executes(ctx -> {
                    AlienManager.revert(ctx.getSource().getPlayerOrThrow(), false);
                    return 1;
                }))
                .then(CommandManager.literal("reset").executes(ctx -> {
                    AlienManager.resetCooldowns(ctx.getSource().getPlayerOrThrow());
                    ctx.getSource().sendFeedback(() -> Text.literal("Перезарядки сброшены"), false);
                    return 1;
                }))
                .then(CommandManager.literal("transform")
                        .then(CommandManager.argument("alien", StringArgumentType.word())
                                .suggests((c, b) -> CommandSource.suggestMatching(
                                        Arrays.stream(Alien.values()).map(a -> a.id), b))
                                .executes(ctx -> {
                                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                    Alien alien = Alien.byId(StringArgumentType.getString(ctx, "alien"));
                                    if (alien == null) {
                                        ctx.getSource().sendError(Text.literal("Неизвестный пришелец"));
                                        return 0;
                                    }
                                    if (AlienManager.active(p) != null) {
                                        AlienManager.revert(p, false);
                                    }
                                    AlienManager.resetCooldowns(p);
                                    AlienManager.transform(p, alien, true);
                                    return 1;
                                })))
        );
    }
}
