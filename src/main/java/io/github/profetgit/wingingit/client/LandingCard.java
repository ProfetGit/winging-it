package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.net.Landed;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
//?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
*///?}
import net.minecraft.ChatFormatting;
//? if >=1.21 {
import net.minecraft.client.DeltaTracker;
//?}
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** After a long flight: how far and how high, once, small, where the held item's name would be read. */
public final class LandingCard {
    private static final int LIFE = 60, FADE_IN = 5, FADE_OUT = 12;

    private static Component text = Component.empty();
    private static int left;

    private LandingCard() {}

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Landed.TYPE, (msg, ctx) -> ctx.client().execute(() -> show(msg)));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (left > 0 && !mc.isPaused()) left--;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> left = 0);
        //? if >=26.1 {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HELD_ITEM_TOOLTIP, WingingIt.id("landing_card"), LandingCard::draw);
        //?} else {
        /*HudRenderCallback.EVENT.register(LandingCard::draw);
        *///?}
    }

    private static void show(Landed msg) {
        if (!Config.get().view.landing) return;
        var line = Component.translatable("card.wingingit.distance", String.format("%,d", msg.distance()));
        if (msg.high() > 0) line.append("  ").append(Component.translatable("card.wingingit.high", msg.high()).withStyle(ChatFormatting.GRAY));
        if (msg.best()) line.append("  ").append(Component.translatable("card.wingingit.best").withStyle(ChatFormatting.GOLD));
        text = line;
        left = LIFE;
    }

    /** Ticks the card still has; for the tests. */
    public static int showing() {
        return left;
    }

    public static String text() {
        return text.getString();
    }

    //? if >=26.4 {
    /*private static void draw(GuiGraphicsExtractor graphics) {
        DeltaTracker delta = graphics.deltaTracker();
        Minecraft mc = Minecraft.getInstance();
        if (left <= 0 || mc.player == null) return;
        float t = left - delta.getGameTimeDeltaPartialTick(false);
    *///?} else if >=1.21 {
    private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (left <= 0 || mc.player == null) return;
        float t = left - delta.getGameTimeDeltaPartialTick(false);
    //?} else {
    /*private static void draw(GuiGraphicsExtractor graphics, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (left <= 0 || mc.player == null) return;
        float t = left - partial;
    *///?}
        float shown = Math.min((LIFE - t) / FADE_IN, t / FADE_OUT);
        int alpha = (int) (Math.clamp(shown, 0, 1) * 255);
        // the game draws text this faint as solid
        if (alpha < 8) return;
        int width = mc.font.width(text);
        int x = (graphics.guiWidth() - width) / 2, y = graphics.guiHeight() - height(mc);
        //? if >=26.1 {
        graphics.textWithBackdrop(mc.font, text, x, y, width, ARGB.white(alpha));
        //?} else if >=1.21 {
        /*graphics.drawStringWithBackdrop(mc.font, text, x, y, width, ARGB.white(alpha));
        *///?} else {
        /*int back = mc.options.getBackgroundColor(0.0F);
        if (back != 0) graphics.fill(x - 2, y - 2, x + width + 2, y + 9 + 2, net.minecraft.util.FastColor.ARGB32.multiply(back, ARGB.white(alpha)));
        graphics.drawString(mc.font, text, x, y, ARGB.white(alpha), true);
        *///?}
    }

    /** Above the item name and the action bar, and higher still when the hearts stack up. */
    private static int height(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (!mc.gameMode.canHurtPlayer()) return 59;
        double health = Math.max(p.getAttributeValue(Attributes.MAX_HEALTH), p.getHealth()) + p.getAbsorptionAmount();
        int rows = (int) Math.ceil(health / 20);
        int bars = 39 + (rows - 1) * Math.max(10 - (rows - 2), 3) + (p.getArmorValue() > 0 ? 10 : 0);
        return Math.max(73, bars + 24);
    }
}
