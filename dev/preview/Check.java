package io.github.profetgit.wingingit.client.settings;

import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Unpacks a film with the mod's own reader. Check <film.h264> <out.yuv> [rounds]: the planes, for comparing with ffmpeg's. */
public final class Check {
    public static void main(String[] a) throws Exception {
        H264 film = new H264(Files.readAllBytes(Path.of(a[0])));
        int rounds = a.length > 2 ? Integer.parseInt(a[2]) : 1, n = film.frames();
        int[] rgba = new int[film.width * film.height];
        long t = 0;
        try (var out = new BufferedOutputStream(new FileOutputStream(a[1]))) {
            for (int r = 0; r < rounds; r++)
                for (int i = 0; i < n; i++) {
                    long s = System.nanoTime();
                    film.next();
                    film.colours(rgba, false);
                    if (r == rounds - 1) t += System.nanoTime() - s;
                    if (r == rounds - 1) out.write(film.planes());
                }
        }
        System.out.printf("%d x %d, %d pictures, %.2f ms each%n", film.width, film.height, n, t / 1e6 / n);
    }
}
