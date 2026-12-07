package com.ben10.client;

import com.ben10.Alien;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** HUD Омнитрикса: циферблат, иконка, таймеры, способности, меню выбора, вспышка превращения. */
public final class OmnitrixHud {
    private static final Identifier DIAL = com.ben10.Ben10Mod.id("textures/gui/omnitrix_dial.png");

    private OmnitrixHud() {
    }

    private static int argb(int alpha, int rgb) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) {
            return;
        }
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        TextRenderer tr = mc.textRenderer;

        drawFlash(ctx, w, h);

        if (!ClientAlienState.hasOmnitrix && ClientAlienState.active < 0) {
            return;
        }
        Alien selected = Alien.byIndex(ClientAlienState.selected);
        Alien active = Alien.byIndex(ClientAlienState.active);
        Alien shown = active != null ? active : selected;
        if (shown == null) {
            return;
        }

        int x = 8;
        int y = h - 82;

        // фон панели
        ctx.fill(x - 3, y - 3, x + 184, y + 70, 0x88000000);
        ctx.fill(x - 3, y - 3, x - 1, y + 70, argb(255, shown.color));

        // циферблат
        float timeFrac = active != null ? ClientAlienState.ticksLeft / (float) active.durationTicks : 1.0F;
        float r = 0.2F, g = 1.0F, b = 0.35F;
        if (active != null) {
            if (ClientAlienState.ticksLeft < 200) {
                float blink = (System.currentTimeMillis() / 250 % 2 == 0) ? 1.0F : 0.4F;
                r = 1.0F;
                g = 0.15F * blink;
                b = 0.1F * blink;
            }
        } else if (ClientAlienState.cooldown > 0) {
            r = 1.0F;
            g = 0.45F;
            b = 0.1F;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(r, g, b, 1.0F);
        ctx.drawTexture(DIAL, x, y, 64, 64, 0.0F, 0.0F, 64, 64, 64, 64);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, active != null || ClientAlienState.cooldown <= 0 ? 1.0F : 0.5F);
        ctx.drawTexture(shown.icon(), x + 11, y + 11, 42, 42, 0.0F, 0.0F, 64, 64, 64, 64);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();

        // текст
        int tx = x + 72;
        ctx.drawTextWithShadow(tr, shown.displayName(), tx, y + 2, 0xFF000000 | shown.color);

        Text status;
        float barFrac;
        int barColor;
        if (active != null) {
            status = Text.translatable("hud.ben10.time", (ClientAlienState.ticksLeft + 19) / 20);
            barFrac = timeFrac;
            barColor = ClientAlienState.ticksLeft < 200 ? 0xFFFF3030 : 0xFF40FF60;
        } else if (ClientAlienState.cooldown > 0) {
            status = Text.translatable("hud.ben10.recharge", (ClientAlienState.cooldown + 19) / 20);
            barFrac = 1.0F - Math.min(1.0F, ClientAlienState.cooldown / 400.0F);
            barColor = 0xFFFF9020;
        } else {
            status = Text.translatable("hud.ben10.ready", Ben10Client.TRANSFORM.getBoundKeyLocalizedText());
            barFrac = 1.0F;
            barColor = 0xFF40FF60;
        }
        ctx.drawTextWithShadow(tr, status, tx, y + 14, 0xFFFFFFFF);
        ctx.fill(tx, y + 26, tx + 106, y + 31, 0xFF202020);
        ctx.fill(tx, y + 26, tx + (int) (106 * Math.max(0.0F, Math.min(1.0F, barFrac))), y + 31, barColor);

        // способности
        if (active != null) {
            drawAbility(ctx, tr, tx, y + 36, Ben10Client.ABILITY1.getBoundKeyLocalizedText(), active.abilityName(0),
                    ClientAlienState.ability1, active.cooldown1, active.color);
            drawAbility(ctx, tr, tx, y + 52, Ben10Client.ABILITY2.getBoundKeyLocalizedText(), active.abilityName(1),
                    ClientAlienState.ability2, active.cooldown2, active.color);
        } else {
            ctx.drawTextWithShadow(tr, Text.translatable("hud.ben10.hint", Ben10Client.NEXT.getBoundKeyLocalizedText()),
                    tx, y + 40, 0xFFAAAAAA);
        }

        // карусель выбора
        if (active == null && System.currentTimeMillis() - ClientAlienState.selectShownAt < 2500L) {
            drawCarousel(ctx, tr, w, h);
        }
    }

    private static void drawAbility(DrawContext ctx, TextRenderer tr, int x, int y, Text key, Text name,
                                    int cd, int maxCd, int color) {
        boolean ready = cd <= 0;
        Text label = Text.literal("[").append(key).append("] ").append(name);
        ctx.drawTextWithShadow(tr, label, x, y, ready ? 0xFFFFFFFF : 0xFF888888);
        if (!ready && maxCd > 0) {
            float f = Math.min(1.0F, cd / (float) maxCd);
            ctx.fill(x, y + 10, x + 106, y + 12, 0xFF202020);
            ctx.fill(x, y + 10, x + (int) (106 * (1.0F - f)), y + 12, argb(255, color));
        }
    }

    private static void drawCarousel(DrawContext ctx, TextRenderer tr, int w, int h) {
        Alien[] all = Alien.values();
        int slot = 44;
        int total = all.length * slot;
        int startX = (w - total) / 2;
        int y = h - 150;
        ctx.fill(startX - 6, y - 6, startX + total + 6, y + 58, 0x99000000);
        for (int i = 0; i < all.length; i++) {
            Alien a = all[i];
            int cx = startX + i * slot;
            boolean sel = i == ClientAlienState.selected;
            int size = sel ? 40 : 30;
            int ox = cx + (slot - size) / 2;
            int oy = y + (sel ? 0 : 6);
            if (sel) {
                ctx.fill(cx, y - 3, cx + slot - 2, y + 44, argb(110, a.color));
                ctx.drawBorder(cx, y - 3, slot - 2, 47, argb(255, a.color));
            }
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, sel ? 1.0F : 0.6F);
            ctx.drawTexture(a.icon(), ox, oy, size, size, 0.0F, 0.0F, 64, 64, 64, 64);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
        Alien s = Alien.byIndex(ClientAlienState.selected);
        if (s != null) {
            ctx.drawCenteredTextWithShadow(tr, s.displayName(), w / 2, y + 47, 0xFF000000 | s.color);
        }
    }

    private static void drawFlash(DrawContext ctx, int w, int h) {
        float f = ClientAlienState.flash;
        if (f <= 0.01F) {
            return;
        }
        int rgb = ClientAlienState.flashColor;
        int a = (int) (f * 150);
        // виньетка по краям
        int e = Math.min(w, h) / 2;
        ctx.fillGradient(0, 0, w, e, argb(a, rgb), argb(0, rgb));
        ctx.fillGradient(0, h - e, w, h, argb(0, rgb), argb(a, rgb));
        ctx.fillGradient(0, 0, e, h, argb(a / 2, rgb), argb(0, rgb));
        ctx.fillGradient(w - e, 0, w, h, argb(0, rgb), argb(a / 2, rgb));
        // яркая вспышка в первые кадры
        if (f > 0.75F) {
            ctx.fill(0, 0, w, h, argb((int) ((f - 0.75F) * 4.0F * 170), 0xDFFFE0));
        }
    }
}
