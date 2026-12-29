package io.github.profetgit.wingingit.client.settings;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import io.github.profetgit.wingingit.WingingIt;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * A film out of {@code assets/wingingit/film}: a thread of its own unpacks a few pictures ahead, the one that is due is
 * shown as a texture. A film nobody has asked for in a while is let go. Everything but {@link #work} runs on the
 * render thread.
 */
final class Film {
    static final int FPS = 60;
    private static final int AHEAD = 4, SKIP = 3;
    private static final long KEEP = 3_000_000_000L;
    private static final Map<String, Film> OPEN = new HashMap<>();

    private final String name;
    /** The film's lower half says how solid the upper half is. */
    private final boolean masked;
    private Canvas canvas;
    private int shown = -1;

    private record Picture(int at, NativeImage image) {}

    // shared with the thread, under this film's lock
    private final ArrayDeque<Picture> ready = new ArrayDeque<>();
    private final ArrayDeque<NativeImage> free = new ArrayDeque<>();
    private int frames, width, height, want, jumps;
    private long asked = System.nanoTime();
    private boolean closed;

    private Film(String name, boolean masked) {
        this.name = name;
        this.masked = masked;
        Thread t = new Thread(this::work, "Winging It film " + name);
        t.setDaemon(true);
        t.start();
    }

    static Film of(String name, boolean masked) {
        return OPEN.computeIfAbsent(name, n -> new Film(n, masked));
    }

    /** Pictures in the film; 0 until it is open. */
    synchronized int frames() {
        return frames;
    }

    int width() {
        return width;
    }

    int height() {
        return height;
    }

    Identifier texture() {
        return canvas.id;
    }

    /** Asks for a picture and returns the one on show: the same, a slightly earlier one while the thread catches up, or -1. */
    int show(int at) {
        Picture due = null;
        synchronized (this) {
            asked = System.nanoTime();
            if (frames == 0) return -1;
            if (Math.floorMod(at - want, frames) > frames / 2) {
                // back to an earlier moment: what lies ready is of no use
                jumps++;
                while (!ready.isEmpty()) free.add(ready.poll().image);
            }
            want = at;
            // nothing lies more than AHEAD pictures ahead, so all the rest is due or past
            while (!ready.isEmpty() && Math.floorMod(ready.peek().at - want - 1, frames) >= AHEAD) {
                if (due != null) free.add(due.image);
                due = ready.poll();
            }
            notifyAll();
        }
        if (due != null) {
            if (canvas == null) canvas = new Canvas(name, width, height);
            canvas.put(due.image);
            shown = due.at;
            synchronized (this) {
                free.add(due.image);
                notifyAll();
            }
        }
        return shown;
    }

    /** Tests: every film that was asked for lately shows the picture it was asked for. */
    static boolean settled() {
        for (Film f : OPEN.values()) if (System.nanoTime() - f.asked < 200_000_000L && f.shown != f.want) return false;
        return true;
    }

    private void close() {
        OPEN.remove(name, this);
        if (canvas != null) canvas.close();
        synchronized (this) {
            closed = true;
            for (Picture p : ready) p.image.close();
            for (NativeImage i : free) i.close();
            ready.clear();
            free.clear();
            notifyAll();
        }
    }

    // ---- the thread ----------------------------------------------------------------------------------------------------

    private void work() {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(WingingIt.id("film/" + name + ".h264"))) {
            play(new H264(in.readAllBytes()));
        } catch (Exception e) {
            // the preview stays empty, the settings work
            WingingIt.LOG.warn("The preview film {} can't be shown", name, e);
        }
    }

    private void play(H264 film) throws InterruptedException {
        int n = film.frames(), w = film.width, h = masked ? film.height / 2 : film.height;
        int[] rgba = new int[w * h];
        synchronized (this) {
            for (int i = 0; i <= AHEAD; i++) free.add(new NativeImage(w, h, false));
            width = w;
            height = h;
            frames = n;
        }
        int next = 0, jump = 0, skipped = 0;
        boolean seeking = false;
        while (true) {
            NativeImage into;
            synchronized (this) {
                while (true) {
                    if (closed) return;
                    if (System.nanoTime() - asked > KEEP) {
                        Minecraft.getInstance().execute(this::close);
                        return;
                    }
                    int lead = Math.floorMod(next - want, n);
                    if (jump != jumps || lead > AHEAD) seeking = true;
                    if (!free.isEmpty() && (seeking || lead < AHEAD)) break;
                    wait(500);
                }
                if (seeking) {
                    if (want < Math.floorMod(want - next, n)) {
                        film.rewind();
                        next = 0;
                    }
                    if (next == want) seeking = false;
                }
                jump = jumps;
                into = free.poll();
            }
            film.next();
            // on the way to a moment further on, or on a slow computer, only every few pictures are painted
            boolean paint = !seeking || ++skipped > SKIP;
            if (paint) {
                skipped = 0;
                film.colours(rgba, masked);
                fill(into, rgba, w, h);
            }
            synchronized (this) {
                if (closed) into.close();
                else if (paint && jump == jumps) ready.add(new Picture(next, into));
                else free.add(into);
            }
            next = (next + 1) % n;
        }
    }

    private static void fill(NativeImage image, int[] rgba, int w, int h) {
        for (int y = 0, i = 0; y < h; y++)
            for (int x = 0; x < w; x++, i++) {
                //? if >=1.21.2 {
                image.setPixelABGR(x, y, rgba[i]);
                //?} else {
                /*image.setPixelRGBA(x, y, rgba[i]);
                *///?}
            }
    }

    /** The texture a film is shown on, smooth at every size. */
    private static final class Canvas {
        final Identifier id;
        //? if >=26.4 {
        /*private final net.minecraft.client.renderer.texture.TextureResources gpu;

        Canvas(String name, int w, int h) {
            id = WingingIt.id("film/" + name);
            var device = RenderSystem.getDevice();
            var texture = device.createTexture(() -> "Winging It film", 5, com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, w, h, 1, 1);
            gpu = new net.minecraft.client.renderer.texture.TextureResources(texture, device.createTextureView(texture),
                RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR));
            Minecraft.getInstance().getTextureManager().registerProvider(id, new net.minecraft.client.renderer.texture.ExternalTextureProvider(gpu));
        }

        void put(NativeImage image) {
            image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), gpu.texture());
        }

        void close() {
            Minecraft.getInstance().getTextureManager().release(id);
            gpu.close();
        }
        *///?} else {
        private final Smooth gpu;

        Canvas(String name, int w, int h) {
            id = WingingIt.id("film/" + name);
            gpu = new Smooth(w, h);
            Minecraft.getInstance().getTextureManager().register(id, gpu);
        }

        void put(NativeImage image) {
            gpu.put(image);
        }

        void close() {
            Minecraft.getInstance().getTextureManager().release(id);
        }
        //?}
    }

    //? if <26.4 {
    private static final class Smooth extends net.minecraft.client.renderer.texture.DynamicTexture {
        Smooth(int w, int h) {
            //? if >=26.1 {
            super("Winging It film", w, h, false);
            sampler = RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR);
            //?} else {
            /*super(w, h, false);
            *///?}
        }

        void put(NativeImage image) {
            //? if >=26.1 {
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(getTexture(), image);
            //?} else {
            /*bind();
            image.upload(0, 0, 0, 0, 0, image.getWidth(), image.getHeight(), true, true, false, false);
            *///?}
        }
    }
    //?}
}
