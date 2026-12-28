package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.flight.GlidePhysics;
//? if >=26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.GuiGraphics;
*///?}
import net.minecraft.client.Minecraft;

/** The charge skimming has built, a small bar under the crosshair: white while it fills, gold once looking up can spend it. */
public final class ChargeBar {
    private static final int WIDE = 30, BELOW = 11;

    private ChargeBar() {}

    static void init() {
        //? if >=26.1 {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HELD_ITEM_TOOLTIP, WingingIt.id("charge"), ChargeBar::draw);
        //?} else {
        /*HudRenderCallback.EVENT.register((graphics, delta) -> {
            if (!Minecraft.getInstance().options.hideGui) bar(graphics);
        });
        *///?}
    }

    //? if >=26.4 {
    /*private static void draw(GuiGraphicsExtractor graphics) {
        bar(graphics);
    }
    *///?} else if >=26.1 {
    private static void draw(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker delta) {
        bar(graphics);
    }
    //?}

    //? if >=26.1 {
    private static void bar(GuiGraphicsExtractor graphics) {
    //?} else {
    /*private static void bar(GuiGraphics graphics) {
    *///?}
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        GlidePhysics f = Glide.of(mc.player).flight;
        if (f == null || f.charge < 0.04) return;
        // the bar itself shrinks as soaring wears off
        int wide = Math.max(4, (int) Math.round(WIDE * f.vigour));
        int x = (graphics.guiWidth() - wide) / 2, y = graphics.guiHeight() / 2 + BELOW;
        graphics.fill(x - 1, y - 1, x + wide + 1, y + 3, 0x80000000);
        graphics.fill(x, y, x + (int) Math.round(wide * f.charge), y + 2, f.charge >= GlidePhysics.READY ? 0xFFFFD24A : 0xFFE8F4FF);
    }
}
