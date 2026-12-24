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
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** The glider's two small words to its owner: how to open it, and the slap of cloth when it is too torn to. */
public final class Hint {
    private static boolean wanted;
    private static int received;

    private Hint() {}

    /** How often the server has asked for the hint; for the tests. */
    public static int received() {
        return received;
    }

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(GlideHint.TYPE, (msg, ctx) -> ctx.client().execute(() -> show(ctx.client())));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            LocalPlayer p = mc.player;
            if (p == null || !Glide.of(p).open()) return;
            wanted = false;
            // whatever was being eaten or drawn is let be: the hands are on the bar
            if (p.isUsingItem()) p.stopUsingItem();
        });
    }

    /** A torn glider only slaps: false, so an elytra worn with it still opens. */
    static boolean torn(LocalPlayer p) {
        float volume = (float) Config.get().view.sound;
        if (volume > 0) p.playSound(SoundEvents.WOOL_PLACE, 0.9F * volume, 0.6F);
        return false;
    }

    private static void show(Minecraft mc) {
        received++;
        if (!Config.get().view.hint) return;
        wanted = true;
        mc.gui.toastManager().addToast(new HowToOpen(mc.font));
    }

    /** Looks like the game's own tutorial toasts, with the glider for a picture. */
    private static final class HowToOpen implements Toast {
        private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("toast/tutorial");
        /** The tutorial toasts' own title colour. */
        private static final int TITLE = 0xFF500050, TEXT = 0xFF000000;
        private static final long SHOWN_MS = 8000;

        private final List<FormattedCharSequence> title, message;
        private final ItemStack icon = new ItemStack(WingingIt.GLIDER);
        private Visibility visibility = Visibility.SHOW;

        HowToOpen(Font font) {
            title = font.split(Component.translatable("hint.wingingit.title"), 126);
            message = font.split(Component.translatable("hint.wingingit.message",
                Component.keybind("key.jump").withStyle(ChatFormatting.BOLD)), 126);
        }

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
    }
}
