package io.github.profetgit.wingingit.client;

import io.github.profetgit.wingingit.Config;
import io.github.profetgit.wingingit.WingingIt;
import io.github.profetgit.wingingit.flight.Glide;
import io.github.profetgit.wingingit.net.GlideHint;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.player.LocalPlayer;
//? if >=26.1 {
import net.minecraft.client.renderer.RenderPipelines;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

/** The glider's two small words to its owner: how to open it, and the slap of cloth when it is too torn to. */
public final class Hint {
    /** How deep it must go down ahead to be worth a second word. */
    private static final int DEEP = 6;

    private static boolean wanted, rolling;
    private static int rolls;
    private static int received, shown;
    /** Ticks after the first word before the second one may come; short in the tests. */
    public static int later = 400;
    /** Game time from which the hint may come once more, at the first edge the new owner stands at; 0 when it is used up. */
    private static long again;

    private Hint() {}

    /** How often the hint came up; for the tests. */
    public static int shown() {
        return shown;
    }

    /** How often the word about the barrel roll came up; for the tests. */
    public static int rolls() {
        return rolls;
    }

    /** How often the server has asked for the hint; for the tests. */
    public static int received() {
        return received;
    }

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(GlideHint.TYPE, (msg, ctx) -> ctx.client().execute(() -> {
            if (!msg.roll()) show(ctx.client());
            else if (Config.get().view.hint && Glide.of(ctx.client().player).open()) roll(ctx.client());
        }));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            LocalPlayer p = mc.player;
            if (p == null) return;
            if (!Glide.of(p).open()) {
                if (again > 0 && p.tickCount % 10 == 0 && p.level().getGameTime() > again && edge(p)) {
                    again = 0;
                    toast(mc);
                }
                return;
            }
            if (!rolling) wanted = false;
            again = 0;
            // whatever was being eaten or drawn is let be: the hands are on the bar
            if (p.isUsingItem()) p.stopUsingItem();
        });
    }

    /** A torn glider only slaps: false, so an elytra worn with it still opens. */
    static boolean torn(LocalPlayer p) {
        GliderSounds.limp(p);
        //? if >=26.1 {
        p.sendOverlayMessage(Component.translatable("tooltip.wingingit.torn"));
        //?} else {
        /*p.displayClientMessage(Component.translatable("tooltip.wingingit.torn"), true);
        *///?}
        return false;
    }

    private static void show(Minecraft mc) {
        received++;
        if (mc.level != null) again = mc.level.getGameTime() + later;
        toast(mc);
    }

    /** Glider in hand, a few steps from a drop. */
    private static boolean edge(LocalPlayer p) {
        if (!p.onGround() || Glide.ready(p) == null) return false;
        double yaw = Math.toRadians(p.getYRot());
        for (double far = 1.5; far < 5; far += 1.5) {
            int x = Mth.floor(p.getX() - Math.sin(yaw) * far), z = Mth.floor(p.getZ() + Math.cos(yaw) * far);
            if (p.level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) < p.getY() - DEEP) return true;
        }
        return false;
    }

    private static void toast(Minecraft mc) {
        if (!Config.get().view.hint) return;
        wanted = true;
        rolling = false;
        shown++;
        //? if >=26.1 {
        mc.gui.toastManager().addToast(new Word(mc.font, "hint.wingingit.title", "hint.wingingit.message"));
        //?} else {
        /*mc.getToasts().addToast(new Word(mc.font, "hint.wingingit.title", "hint.wingingit.message"));
        *///?}
    }

    private static void roll(Minecraft mc) {
        wanted = true;
        rolling = true;
        rolls++;
        //? if >=26.1 {
        mc.gui.toastManager().addToast(new Word(mc.font, "hint.wingingit.roll.title", "hint.wingingit.roll.message"));
        //?} else {
        /*mc.getToasts().addToast(new Word(mc.font, "hint.wingingit.roll.title", "hint.wingingit.roll.message"));
        *///?}
    }

    /** Looks like the game's own tutorial toasts, with the glider for a picture. */
    private static final class Word implements Toast {
        private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("toast/tutorial");
        /** The tutorial toasts' own title colour. */
        private static final int TITLE = 0xFF500050, TEXT = 0xFF000000;
        private static final long SHOWN_MS = 8000;

        private final List<FormattedCharSequence> title, message;
        private final ItemStack icon = new ItemStack(WingingIt.GLIDER);
        private Visibility visibility = Visibility.SHOW;

        Word(Font font, String head, String body) {
            title = font.split(Component.translatable(head), 126);
            message = font.split(Component.translatable(body,
                Component.keybind("key.jump").withStyle(ChatFormatting.BOLD)), 126);
        }

        //? if >=26.1 {
        @Override
        public Visibility getWantedVisibility() {
            return visibility;
        }

        @Override
        public void update(ToastManager manager, long visibleMs) {
            if (!wanted || visibleMs > SHOWN_MS) visibility = Visibility.HIDE;
        }

        @Override
        public int height() {
            return 10 + (title.size() + message.size()) * 11;
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long visibleMs) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BACKGROUND, 0, 0, width(), height());
            graphics.fakeItem(icon, 8, 8);
            List<FormattedCharSequence> lines = new ArrayList<>(title);
            lines.addAll(message);
            for (int i = 0; i < lines.size(); i++) graphics.text(font, lines.get(i), 30, 7 + i * 11, i < title.size() ? TITLE : TEXT, false);
        }
        //?} else {
        /*@Override
        public Visibility render(GuiGraphics graphics, ToastManager manager, long visibleMs) {
            if (!wanted || visibleMs > SHOWN_MS) visibility = Visibility.HIDE;
            //? if >=1.21 {
            graphics.blitSprite(BACKGROUND, 0, 0, width(), height());
            //?} else {
            /^// the tutorial toast's strip of the toast sheet: its top, its middle as often as needed, its bottom
            graphics.blit(Toast.TEXTURE, 0, 0, 0, 96, width(), 16);
            for (int y = 16; y < height() - 16; y += 8) graphics.blit(Toast.TEXTURE, 0, y, 0, 108, width(), Math.min(8, height() - 16 - y));
            graphics.blit(Toast.TEXTURE, 0, height() - 16, 0, 112, width(), 16);
            ^///?}
            graphics.renderFakeItem(icon, 8, 8);
            List<FormattedCharSequence> lines = new ArrayList<>(title);
            lines.addAll(message);
            for (int i = 0; i < lines.size(); i++) graphics.drawString(manager.getMinecraft().font, lines.get(i), 30, 7 + i * 11, i < title.size() ? TITLE : TEXT, false);
            return visibility;
        }

        @Override
        public int height() {
            return 10 + (title.size() + message.size()) * 11;
        }
        *///?}
    }
}
