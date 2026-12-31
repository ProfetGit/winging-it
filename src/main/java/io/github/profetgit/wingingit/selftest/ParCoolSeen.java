package io.github.profetgit.wingingit.selftest;

import io.github.profetgit.wingingit.client.WingingItClient;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Says in the log which of ParCool's actions are running, whenever that changes. By name, so nothing is needed without it. */
final class ParCoolSeen {
    private static String last = "";

    private ParCoolSeen() {}

    /** A new player has learned none of its moves: for the test, all of them, as for someone who has played a while. */
    static void learnAll(Minecraft mc) {
        try {
            Object config = Class.forName("com.alrex.parcool.ParCool").getMethod("getConfig").invoke(null);
            Object server = config.getClass().getMethod("server").invoke(config);
            Object tree = server.getClass().getField("enableSkillTree").get(server);
            tree.getClass().getMethod("set", Object.class).invoke(tree, false);
        } catch (ClassNotFoundException e) {
            return;
        } catch (ReflectiveOperationException | RuntimeException e) {
            WingingItClient.LOG.info("[selftest] parcool moves not unlocked: {}", e.toString());
        }
    }

    /** Its key for diving in the air, held or let go; nothing without it. */
    static Consumer<Minecraft> dive(boolean down) {
        return mc -> {
            for (KeyMapping key : mc.options.keyMappings)
                if (key.getName().equals("key.parcool.crawl")) key.setDown(down);
        };
    }

    static void log(Minecraft mc) {
        String now;
        try {
            Class<?> type = Class.forName("com.alrex.parcool.common.Parkourability");
            Object all = type.getMethod("getActions").invoke(type.getMethod("get", Player.class).invoke(null, mc.player));
            var doing = new ArrayList<String>();
            for (Object action : (Iterable<?>) all)
                if (Boolean.TRUE.equals(doing(action))) doing.add(action.getClass().getSimpleName());
            now = doing.toString();
        } catch (ClassNotFoundException e) {
            return;
        } catch (ReflectiveOperationException | RuntimeException e) {
            now = "unreadable: " + e;
        }
        if (!now.equals(last)) WingingItClient.LOG.info("[selftest] parcool doing {}", last = now);
    }

    private static Object doing(Object action) throws ReflectiveOperationException {
        try {
            return action.getClass().getMethod("isDoing").invoke(action);
        } catch (NoSuchMethodException e) {
            return false;
        }
    }
}
