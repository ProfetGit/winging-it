package io.github.profetgit.wingingit.client.settings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Unpacks the previews' films: H.264 as {@code dev/preview/pack.py} makes it (baseline, one slice a picture, only the first
 * picture stands alone, the rest build on the ones before). Plain Java, no game classes; anything the packer never writes
 * is refused. {@code dev/preview/check.sh} compares it with ffmpeg, picture by picture.
 */
final class H264 {
    /** One picture: brightness, and two colour planes at half the size. */
    private static final class Picture {
        final byte[] y, u, v;

        Picture(int w, int h) {
            y = new byte[w * h];
            u = new byte[w * h / 4];
            v = new byte[w * h / 4];
        }
    }

    final int width, height;
    private final int mbw, mbh, w4, chroma;
    private final List<byte[]> slices = new ArrayList<>();
    private int at;

    // what the headers say
    private int frameBits, pocType, pocBits, maxRefs, refsDefault, qpInit, chromaOffset;
    private boolean pocExtra, filterControl;

    // the picture being made
    private Picture pic;
    private final List<Picture> refs = new ArrayList<>(), spare = new ArrayList<>();
    private int active, qp, qpc, alphaOffset, betaOffset;
    private final byte[] nzY, nzU, nzV, modes, ref;
    private final short[] mvx, mvy;
    private final boolean[] intra;
    private final byte[] qps;
    private final int[] coef = new int[24 * 16];
    private final boolean[] has = new boolean[24];

    H264(byte[] film) {
        int w = 0, h = 0;
        for (int i = 0, n = film.length; i + 3 < n; ) {
            if (film[i] != 0 || film[i + 1] != 0 || film[i + 2] != 1) {
                i++;
                continue;
            }
            int start = i + 3, end = start;
            while (end < n && !(end + 2 < n && film[end] == 0 && film[end + 1] == 0 && (film[end + 2] & 0xFF) <= 1)) end++;
            byte[] nal = plain(film, start, end);
            switch (nal[0] & 31) {
                case 1, 5 -> slices.add(nal);
                case 7 -> {
                    int[] size = sequence(nal);
                    w = size[0];
                    h = size[1];
                }
                case 8 -> picture(nal);
                default -> { }
            }
            i = end;
        }
        width = w;
        height = h;
        mbw = w / 16;
        mbh = h / 16;
        w4 = mbw * 4;
        chroma = w / 2;
        nzY = new byte[w4 * mbh * 4];
        nzU = new byte[mbw * mbh * 4];
        nzV = new byte[mbw * mbh * 4];
        modes = new byte[w4 * mbh * 4];
        ref = new byte[w4 * mbh * 4];
        mvx = new short[w4 * mbh * 4];
        mvy = new short[w4 * mbh * 4];
        intra = new boolean[mbw * mbh];
        qps = new byte[mbw * mbh];
    }

    int frames() {
        return slices.size();
    }

    /** Makes the next picture; after the last one comes the first again. */
    void next() {
        slice(slices.get(at));
        at = (at + 1) % slices.size();
    }

    /** The next picture is the first one. */
    void rewind() {
        at = 0;
    }

    // ---- bits ------------------------------------------------------------------------------------------------------------

    private byte[] buf;
    private int pos;

    /** A unit without the bytes that keep start marks out of it, and some air behind for the reader. */
    private static byte[] plain(byte[] b, int start, int end) {
        byte[] out = new byte[end - start + 8];
        int n = 0, zeros = 0;
        for (int i = start; i < end; i++) {
            if (zeros >= 2 && b[i] == 3) {
                zeros = 0;
                continue;
            }
            zeros = b[i] == 0 ? zeros + 1 : 0;
            out[n++] = b[i];
        }
        return out;
    }

    /** The next n bits (up to 25), without taking them. */
    private int peek(int n) {
        int i = pos >> 3;
        int v = (buf[i] & 0xFF) << 24 | (buf[i + 1] & 0xFF) << 16 | (buf[i + 2] & 0xFF) << 8 | buf[i + 3] & 0xFF;
        return v << (pos & 7) >>> 32 - n;
    }

    private int bits(int n) {
        if (n == 0) return 0;
        int v = peek(n);
        pos += n;
        return v;
    }

    private boolean flag() {
        return bits(1) != 0;
    }

    private int ue() {
        int zeros = 0;
        while (peek(1) == 0) {
            pos++;
            zeros++;
        }
        pos++;
        return (1 << zeros) - 1 + bits(zeros);
    }

    private int se() {
        int k = ue();
        return (k & 1) != 0 ? k + 1 >> 1 : -(k >> 1);
    }

    private static void only(boolean fine, String what) {
        if (!fine) throw new IllegalStateException("film: " + what);
    }

    // ---- headers -----------------------------------------------------------------------------------------------------------

    private int[] sequence(byte[] nal) {
        buf = nal;
        pos = 8;
        only(bits(8) == 66, "profile");
        bits(16);
        ue();
        frameBits = ue() + 4;
        pocType = ue();
        only(pocType != 1, "order of pictures");
        if (pocType == 0) pocBits = ue() + 4;
        maxRefs = ue();
        flag();
        int w = ue() + 1, h = ue() + 1;
        only(flag(), "interlaced");
        flag();
        only(!flag(), "cropped");
        return new int[]{w * 16, h * 16};
    }

    private void picture(byte[] nal) {
        buf = nal;
        pos = 8;
        ue();
        ue();
        only(!flag(), "arithmetic coding");
        pocExtra = flag();
        only(ue() == 0, "slice groups");
        refsDefault = ue() + 1;
        ue();
        only(!flag() && bits(2) == 0, "weighted prediction");
        qpInit = se() + 26;
        se();
        chromaOffset = se();
        filterControl = flag();
        only(!flag(), "constrained intra");
        only(!flag(), "redundant pictures");
    }

    private void slice(byte[] nal) {
        buf = nal;
        pos = 8;
        boolean idr = (nal[0] & 31) == 5, kept = (nal[0] & 0x60) != 0;
        only(ue() == 0, "more than one slice");
        int type = ue() % 5;
        only(type == 0 || type == 2, "kind of slice");
        ue();
        bits(frameBits);
        if (idr) {
            ue();
            spare.addAll(refs);
            refs.clear();
        }
        if (pocType == 0) {
            bits(pocBits);
            if (pocExtra) se();
        }
        active = refsDefault;
        if (type == 0) {
            if (flag()) active = ue() + 1;
            only(!flag(), "reordered pictures");
        }
        if (kept) {
            if (idr) bits(2);
            else only(!flag(), "picture marking");
        }
        qp = qpInit + se();
        setChroma();
        int filter = 0;
        alphaOffset = betaOffset = 0;
        if (filterControl) {
            filter = ue();
            if (filter != 1) {
                alphaOffset = se() * 2;
                betaOffset = se() * 2;
            }
        }

        pic = spare.isEmpty() ? new Picture(width, height) : spare.remove(spare.size() - 1);
        Arrays.fill(ref, (byte) -2);
        int skip = -1;
        for (int mb = 0, all = mbw * mbh; mb < all; mb++) {
            if (type == 0) {
                if (skip < 0) skip = ue();
                if (skip-- > 0) {
                    skipped(mb);
                    continue;
                }
            }
            block(mb, type == 0);
        }
        if (filter != 1) smooth();
        if (kept) {
            refs.add(0, pic);
            if (refs.size() > Math.max(1, maxRefs)) spare.add(refs.remove(refs.size() - 1));
        } else spare.add(pic);
    }

    private void setChroma() {
        qpc = CHROMA_QP[clamp(qp + chromaOffset, 0, 51)];
    }

    // ---- one square of 16 x 16 pixels ----------------------------------------------------------------------------------------

    private void skipped(int mb) {
        int mx = mb % mbw, my = mb / mbw;
        clear(mb);
        neighbours(mx * 4, my * 4, 4);
        int x = 0, y = 0;
        if (refA != -2 && refB != -2 && !(refA == 0 && ax == 0 && ay == 0) && !(refB == 0 && bx == 0 && by == 0)) {
            median(0);
            x = px;
            y = py;
        }
        part(mx * 4, my * 4, 4, 4, 0, x, y);
        fill(modes, mx * 4, my * 4, 4, 4, (byte) 2);
        intra[mb] = false;
        qps[mb] = (byte) qp;
    }

    /** No picture detail left over from the square's last use. */
    private void clear(int mb) {
        int mx = mb % mbw, my = mb / mbw;
        fill(nzY, mx * 4, my * 4, 4, 4, (byte) 0);
        for (int i = 0; i < 2; i++) {
            int c = (my * 2 + i) * mbw * 2 + mx * 2;
            nzU[c] = nzU[c + 1] = nzV[c] = nzV[c + 1] = 0;
        }
    }

    private void fill(byte[] a, int x, int y, int w, int h, byte v) {
        for (int j = 0; j < h; j++) {
            int o = (y + j) * w4 + x;
            for (int i = 0; i < w; i++) a[o + i] = v;
        }
    }

    private final int[] four = new int[16], subType = new int[4], subRef = new int[4];

    private void block(int mb, boolean forward) {
        int mx = mb % mbw, my = mb / mbw, bx4 = mx * 4, by4 = my * 4;
        clear(mb);
        int type = ue();
        boolean moves = forward && type < 5;
        if (forward && !moves) type -= 5;
        intra[mb] = !moves;
        int cbp, whole = -1, colour = 0;
        boolean small = false;
        if (moves) {
            fill(modes, bx4, by4, 4, 4, (byte) 2);
            motion(type, bx4, by4);
            cbp = CBP_INTER[ue()];
        } else {
            fill(ref, bx4, by4, 4, 4, (byte) -1);
            for (int j = 0; j < 4; j++) {
                int o = (by4 + j) * w4 + bx4;
                for (int i = 0; i < 4; i++) mvx[o + i] = mvy[o + i] = 0;
            }
            only(type < 25, "raw pixels");
            small = type == 0;
            if (small) {
                for (int b = 0; b < 16; b++) {
                    int x = bx4 + BX[b], y = by4 + BY[b];
                    int guess = x == 0 || y == 0 ? 2 : Math.min(modes[y * w4 + x - 1], modes[(y - 1) * w4 + x]);
                    if (!flag()) {
                        int r = bits(3);
                        guess = r < guess ? r : r + 1;
                    }
                    four[b] = guess;
                    modes[y * w4 + x] = (byte) guess;
                }
                colour = ue();
                cbp = CBP_INTRA[ue()];
            } else {
                fill(modes, bx4, by4, 4, 4, (byte) 2);
                whole = (type - 1) % 4;
                cbp = (type - 1) / 4 % 3 << 4 | (type > 12 ? 15 : 0);
                colour = ue();
            }
        }
        if (cbp != 0 || whole >= 0) {
            qp = (qp + se() + 52) % 52;
            setChroma();
            detail(bx4, by4, mx * 2, my * 2, cbp, whole >= 0);
        }
        qps[mb] = (byte) qp;

        int at = my * 16 * width + mx * 16;
        if (whole >= 0) whole(pic.y, at, width, whole, mx > 0, my > 0, 16);
        for (int b = 0; b < 16; b++) {
            int o = at + BY[b] * 4 * width + BX[b] * 4;
            if (small) small(o, bx4 + BX[b], by4 + BY[b], b, four[b]);
            if (has[b]) turn(b, pic.y, o, width);
        }
        int c = my * 8 * chroma + mx * 8;
        if (!moves) {
            int mode = colour == 0 ? 2 : colour == 2 ? 0 : colour;
            whole(pic.u, c, chroma, mode, mx > 0, my > 0, 8);
            whole(pic.v, c, chroma, mode, mx > 0, my > 0, 8);
        }
        for (int b = 16; b < 24; b++) if (has[b]) turn(b, b < 20 ? pic.u : pic.v, c + (b >> 1 & 1) * 4 * chroma + (b & 1) * 4, chroma);
    }

    // ---- detail: what is added to the guess ------------------------------------------------------------------------------------

    private void detail(int bx4, int by4, int cx, int cy, int cbp, boolean whole) {
        int[] scale = SCALE[qp % 6];
        int up = qp / 6;
        if (whole) {
            Arrays.fill(dc, 0);
            coefs(count(nzY, w4, bx4, by4), DC, 0, 16, null, 0);
            hadamard(scale[0], up);
        }
        for (int b = 0; b < 16; b++) {
            if ((cbp >> (b >> 2) & 1) == 0) continue;
            int x = bx4 + BX[b], y = by4 + BY[b];
            int n = coefs(count(nzY, w4, x, y), b * 16, whole ? 1 : 0, whole ? 15 : 16, scale, up);
            nzY[y * w4 + x] = (byte) n;
            if (n > 0) has[b] = true;
        }
        if (cbp >> 4 == 0) return;
        scale = SCALE[qpc % 6];
        up = qpc / 6;
        for (int p = 0; p < 2; p++) {
            Arrays.fill(dc, 0, 4, 0);
            if (coefs(-1, DC, 0, 4, null, 0) == 0) continue;
            int a = dc[0], b = dc[1], c = dc[2], d = dc[3], k = scale[0] * 16;
            int[] f = {a + b + c + d, a - b + c - d, a + b - c - d, a - b - c + d};
            for (int i = 0; i < 4; i++) {
                int v = (f[i] * k << up) >> 5;
                coef[(16 + p * 4 + i) * 16] = v;
                if (v != 0) has[16 + p * 4 + i] = true;
            }
        }
        if (cbp >> 4 != 2) return;
        for (int b = 0; b < 8; b++) {
            byte[] nz = b < 4 ? nzU : nzV;
            int x = cx + (b & 1), y = cy + (b >> 1 & 1);
            int n = coefs(count(nz, mbw * 2, x, y), (16 + b) * 16, 1, 15, scale, up);
            nz[y * mbw * 2 + x] = (byte) n;
            if (n > 0) has[16 + b] = true;
        }
    }

    /** How busy the pieces to the left and above are: that picks the code table. */
    private static int count(byte[] nz, int w, int x, int y) {
        int i = y * w + x;
        if (x > 0 && y > 0) return nz[i - 1] + nz[i - w] + 1 >> 1;
        return x > 0 ? nz[i - 1] : y > 0 ? nz[i - w] : 0;
    }

    private static final int DC = -1;
    private final int[] dc = new int[16], level = new int[16];

    /** Reads one run of numbers. to: where in {@link #coef} they go, or DC for {@link #dc}. Returns how many are not 0. */
    private int coefs(int near, int to, int first, int max, int[] scale, int up) {
        int total, ones;
        if (near >= 8) {
            int c = bits(6);
            total = c == 3 ? 0 : (c >> 2) + 1;
            ones = c == 3 ? 0 : c & 3;
        } else {
            short[] t = near < 0 ? TOKEN_C : near < 2 ? TOKEN_0 : near < 4 ? TOKEN_2 : TOKEN_4;
            int e = t[peek(near < 0 ? 8 : near < 2 ? 16 : near < 4 ? 14 : 10)];
            pos += e >> 8;
            total = (e & 0xFF) >> 2;
            ones = e & 3;
        }
        if (total == 0) return 0;
        int size = total > 10 && ones < 3 ? 1 : 0;
        for (int i = 0; i < total; i++) {
            if (i < ones) {
                level[i] = flag() ? -1 : 1;
                continue;
            }
            int prefix = 0;
            while (peek(1) == 0) {
                pos++;
                prefix++;
            }
            pos++;
            int code = Math.min(15, prefix) << size;
            code += bits(prefix == 14 && size == 0 ? 4 : prefix >= 15 ? prefix - 3 : size);
            if (prefix >= 15 && size == 0) code += 15;
            if (prefix >= 16) code += (1 << prefix - 3) - 4096;
            if (i == ones && ones < 3) code += 2;
            int v = (code & 1) == 0 ? code + 2 >> 1 : -code - 1 >> 1;
            level[i] = v;
            if (size == 0) size = 1;
            if (Math.abs(v) > 3 << size - 1 && size < 6) size++;
        }
        int zeros = 0;
        if (total < max) {
            int e = max == 4 ? ZEROS_C[total - 1][peek(3)] : ZEROS[total - 1][peek(9)];
            pos += e >> 8;
            zeros = e & 0xFF;
        }
        int k = zeros + total - 1 + first;
        for (int i = 0; i < total; i++) {
            if (to == DC) dc[max == 4 ? k : ZIGZAG[k]] = level[i];
            else {
                int z = ZIGZAG[k];
                coef[to + z] = level[i] * scale[KIND[z]] << up;
            }
            if (i == total - 1) break;
            int run = 0;
            if (zeros > 0) {
                int e = zeros > 6 ? RUN[6][peek(11)] : RUN[zeros - 1][peek(3)];
                pos += e >> 8;
                run = e & 0xFF;
                zeros -= run;
            }
            k -= run + 1;
        }
        return total;
    }

    /** The sixteen averages of a square guessed as a whole. */
    private void hadamard(int scale, int up) {
        int[] m = dc;
        for (int i = 0; i < 4; i++) {
            int o = i * 4, a = m[o] + m[o + 1], b = m[o] - m[o + 1], c = m[o + 2] + m[o + 3], d = m[o + 2] - m[o + 3];
            m[o] = a + c;
            m[o + 1] = a - c;
            m[o + 2] = b - d;
            m[o + 3] = b + d;
        }
        for (int i = 0; i < 4; i++) {
            int a = m[i] + m[i + 4], b = m[i] - m[i + 4], c = m[i + 8] + m[i + 12], d = m[i + 8] - m[i + 12];
            m[i] = a + c;
            m[i + 4] = a - c;
            m[i + 8] = b - d;
            m[i + 12] = b + d;
        }
        int k = scale * 16;
        for (int b = 0; b < 16; b++) {
            int f = m[BY[b] * 4 + BX[b]] * k;
            int v = up >= 6 ? f << up - 6 : f + (1 << 5 - up) >> 6 - up;
            coef[b * 16] = v;
            if (v != 0) has[b] = true;
        }
    }

    /** Numbers back to pixels, added to what is there. */
    private void turn(int b, byte[] out, int o, int stride) {
        int[] c = coef;
        int s = b * 16;
        has[b] = false;
        for (int i = s; i < s + 16; i += 4) {
            int e = c[i] + c[i + 2], f = c[i] - c[i + 2], g = (c[i + 1] >> 1) - c[i + 3], h = c[i + 1] + (c[i + 3] >> 1);
            c[i] = e + h;
            c[i + 1] = f + g;
            c[i + 2] = f - g;
            c[i + 3] = e - h;
        }
        for (int i = 0; i < 4; i++) {
            int j = s + i;
            int e = c[j] + c[j + 8], f = c[j] - c[j + 8], g = (c[j + 4] >> 1) - c[j + 12], h = c[j + 4] + (c[j + 12] >> 1);
            int p = o + i;
            out[p] = clip((out[p] & 0xFF) + (e + h + 32 >> 6));
            out[p + stride] = clip((out[p + stride] & 0xFF) + (f + g + 32 >> 6));
            out[p + 2 * stride] = clip((out[p + 2 * stride] & 0xFF) + (f - g + 32 >> 6));
            out[p + 3 * stride] = clip((out[p + 3 * stride] & 0xFF) + (e - h + 32 >> 6));
        }
        Arrays.fill(c, s, s + 16, 0);
    }

    private static int clamp(int v, int least, int most) {
        return v < least ? least : Math.min(v, most);
    }

    private static byte clip(int v) {
        return (byte) ((v & ~255) == 0 ? v : v < 0 ? 0 : 255);
    }

    // ---- guesses from the pixels around ------------------------------------------------------------------------------------------

    /** A whole square. mode: 0 down, 1 across, 2 average, 3 slope. size: 16, or 8 for colour. */
    private static void whole(byte[] p, int at, int stride, int mode, boolean left, boolean top, int size) {
        if (mode == 0) {
            for (int j = 0; j < size; j++) System.arraycopy(p, at - stride, p, at + j * stride, size);
        } else if (mode == 1) {
            for (int j = 0; j < size; j++) Arrays.fill(p, at + j * stride, at + j * stride + size, p[at + j * stride - 1]);
        } else if (mode == 3) {
            int half = size / 2, h = 0, v = 0;
            for (int i = 1; i <= half; i++) {
                h += i * ((p[at - stride + half - 1 + i] & 0xFF) - (p[at - stride + half - 1 - i] & 0xFF));
                v += i * ((p[at + (half - 1 + i) * stride - 1] & 0xFF) - (p[at + (half - 1 - i) * stride - 1] & 0xFF));
            }
            int a = 16 * ((p[at + (size - 1) * stride - 1] & 0xFF) + (p[at - stride + size - 1] & 0xFF));
            int b = size == 16 ? 5 * h + 32 >> 6 : 34 * h + 32 >> 6, c = size == 16 ? 5 * v + 32 >> 6 : 34 * v + 32 >> 6;
            for (int j = 0; j < size; j++)
                for (int i = 0; i < size; i++) p[at + j * stride + i] = clip(a + b * (i - half + 1) + c * (j - half + 1) + 16 >> 5);
        } else if (size == 16) {
            int s = 0;
            if (top) for (int i = 0; i < 16; i++) s += p[at - stride + i] & 0xFF;
            if (left) for (int j = 0; j < 16; j++) s += p[at + j * stride - 1] & 0xFF;
            int d = top && left ? s + 16 >> 5 : top || left ? s + 8 >> 4 : 128;
            for (int j = 0; j < 16; j++) Arrays.fill(p, at + j * stride, at + j * stride + 16, (byte) d);
        } else {
            for (int k = 0; k < 4; k++) {
                int x = (k & 1) * 4, y = (k >> 1) * 4, t = 0, l = 0;
                if (top) for (int i = 0; i < 4; i++) t += p[at - stride + x + i] & 0xFF;
                if (left) for (int j = 0; j < 4; j++) l += p[at + (y + j) * stride - 1] & 0xFF;
                int d;
                if (!top && !left) d = 128;
                else if (k == 1 && top || !left) d = t + 2 >> 2;
                else if (k == 2 || !top) d = l + 2 >> 2;
                else d = t + l + 4 >> 3;
                for (int j = 0; j < 4; j++) Arrays.fill(p, at + (y + j) * stride + x, at + (y + j) * stride + x + 4, (byte) d);
            }
        }
    }

    /** The row above and the column to the left of a 4 x 4 piece, as one line round the corner: 0..3 up the left side, 4 the corner, 5..12 along the top. */
    private final int[] line = new int[13];

    private void small(int o, int x4, int y4, int b, int mode) {
        byte[] p = pic.y;
        int s = width;
        boolean left = x4 > 0, top = y4 > 0;
        int[] n = line;
        if (left) for (int j = 0; j < 4; j++) n[3 - j] = p[o + j * s - 1] & 0xFF;
        if (left && top) n[4] = p[o - s - 1] & 0xFF;
        if (top) {
            for (int i = 0; i < 4; i++) n[5 + i] = p[o - s + i] & 0xFF;
            boolean more = b == 5 ? x4 + 1 < w4 : (0xA888 >> b & 1) == 0;      // what lies above to the right is made already
            for (int i = 4; i < 8; i++) n[5 + i] = more ? p[o - s + i] & 0xFF : n[8];
        }
        if (mode == 2) {
            int d = 0;
            if (top) d += n[5] + n[6] + n[7] + n[8];
            if (left) d += n[0] + n[1] + n[2] + n[3];
            d = top && left ? d + 4 >> 3 : top || left ? d + 2 >> 2 : 128;
            for (int j = 0; j < 4; j++) for (int i = 0; i < 4; i++) p[o + j * s + i] = (byte) d;
            return;
        }
        for (int j = 0; j < 4; j++) {
            for (int i = 0; i < 4; i++) {
                int v;
                switch (mode) {
                    case 0 -> v = n[5 + i];
                    case 1 -> v = n[3 - j];
                    case 3 -> v = i + j == 6 ? n[11] + 3 * n[12] + 2 >> 2 : n[5 + i + j] + 2 * n[6 + i + j] + n[7 + i + j] + 2 >> 2;
                    case 4 -> v = n[3 + i - j] + 2 * n[4 + i - j] + n[5 + i - j] + 2 >> 2;
                    case 5 -> {
                        int z = 2 * i - j, k = i - (j >> 1);
                        if (z >= 0) v = (z & 1) == 0 ? n[4 + k] + n[5 + k] + 1 >> 1 : n[3 + k] + 2 * n[4 + k] + n[5 + k] + 2 >> 2;
                        else if (z == -1) v = n[3] + 2 * n[4] + n[5] + 2 >> 2;
                        else v = n[4 - j] + 2 * n[5 - j] + n[6 - j] + 2 >> 2;
                    }
                    case 6 -> {
                        int z = 2 * j - i, k = j - (i >> 1);
                        if (z >= 0) v = (z & 1) == 0 ? n[4 - k] + n[3 - k] + 1 >> 1 : n[5 - k] + 2 * n[4 - k] + n[3 - k] + 2 >> 2;
                        else if (z == -1) v = n[3] + 2 * n[4] + n[5] + 2 >> 2;
                        else v = n[4 + i] + 2 * n[3 + i] + n[2 + i] + 2 >> 2;
                    }
                    case 7 -> {
                        int k = 5 + i + (j >> 1);
                        v = (j & 1) == 0 ? n[k] + n[k + 1] + 1 >> 1 : n[k] + 2 * n[k + 1] + n[k + 2] + 2 >> 2;
                    }
                    default -> {
                        int z = i + 2 * j, k = j + (i >> 1);
                        if (z > 5) v = n[0];
                        else if (z == 5) v = n[1] + 3 * n[0] + 2 >> 2;
                        else if ((z & 1) == 0) v = n[3 - k] + n[2 - k] + 1 >> 1;
                        else v = n[3 - k] + 2 * n[2 - k] + n[1 - k] + 2 >> 2;
                    }
                }
                p[o + j * s + i] = (byte) v;
            }
        }
    }

    // ---- guesses from the pictures before ----------------------------------------------------------------------------------------

    private int refA, refB, refC, ax, ay, bx, by, cx, cy, px, py;

    private int refAt(int x, int y) {
        return x < 0 || y < 0 || x >= w4 ? -2 : ref[y * w4 + x];
    }

    /** What moved to the left (A), above (B) and above to the right (C, or else to the left). */
    private void neighbours(int x, int y, int w) {
        refA = refAt(x - 1, y);
        refB = refAt(x, y - 1);
        refC = refAt(x + w, y - 1);
        int c = (y - 1) * w4 + x + w;
        if (refC == -2) {
            refC = refAt(x - 1, y - 1);
            c = (y - 1) * w4 + x - 1;
        }
        int a = y * w4 + x - 1, b = (y - 1) * w4 + x;
        ax = refA < 0 ? 0 : mvx[a];
        ay = refA < 0 ? 0 : mvy[a];
        bx = refB < 0 ? 0 : mvx[b];
        by = refB < 0 ? 0 : mvy[b];
        cx = refC < 0 ? 0 : mvx[c];
        cy = refC < 0 ? 0 : mvy[c];
    }

    private void median(int r) {
        if (refB == -2 && refC == -2 && refA != -2) {
            px = ax;
            py = ay;
            return;
        }
        boolean a = refA == r, b = refB == r, c = refC == r;
        if (a && !b && !c) {
            px = ax;
            py = ay;
        } else if (b && !a && !c) {
            px = bx;
            py = by;
        } else if (c && !a && !b) {
            px = cx;
            py = cy;
        } else {
            px = Math.max(Math.min(ax, bx), Math.min(Math.max(ax, bx), cx));
            py = Math.max(Math.min(ay, by), Math.min(Math.max(ay, by), cy));
        }
    }

    private int refIndex() {
        return active == 1 ? 0 : active == 2 ? flag() ? 0 : 1 : ue();
    }

    private void motion(int type, int x, int y) {
        if (type == 0) {
            int r = refIndex();
            neighbours(x, y, 4);
            median(r);
            moved(x, y, 4, 4, r);
        } else if (type < 3) {
            boolean rows = type == 1;
            int r0 = refIndex(), r1 = refIndex();
            for (int i = 0; i < 2; i++) {
                int r = i == 0 ? r0 : r1, qx = rows ? x : x + i * 2, qy = rows ? y + i * 2 : y;
                neighbours(qx, qy, rows ? 4 : 2);
                if (rows && i == 0 && refB == r) {
                    px = bx;
                    py = by;
                } else if ((rows ? i == 1 : i == 0) && refA == r) {
                    px = ax;
                    py = ay;
                } else if (!rows && i == 1 && refC == r) {
                    px = cx;
                    py = cy;
                } else median(r);
                moved(qx, qy, rows ? 4 : 2, rows ? 2 : 4, r);
            }
        } else {
            for (int i = 0; i < 4; i++) subType[i] = ue();
            for (int i = 0; i < 4; i++) subRef[i] = type == 4 ? 0 : refIndex();
            for (int i = 0; i < 4; i++) {
                int w = subType[i] < 2 ? 2 : 1, h = (subType[i] & 1) == 0 ? 2 : 1;
                for (int j = 0; j < 2; j += h)
                    for (int k = 0; k < 2; k += w) {
                        int qx = x + (i & 1) * 2 + k, qy = y + (i >> 1) * 2 + j;
                        neighbours(qx, qy, w);
                        median(subRef[i]);
                        moved(qx, qy, w, h, subRef[i]);
                    }
            }
        }
    }

    private void moved(int x, int y, int w, int h, int r) {
        int dx = se(), dy = se();
        part(x, y, w, h, r, px + dx, py + dy);
    }

    /** Notes a piece's movement and fetches it from picture r. Places and sizes in units of 4 pixels, movement in quarters of one. */
    private void part(int x, int y, int w, int h, int r, int dx, int dy) {
        for (int j = 0; j < h; j++) {
            int o = (y + j) * w4 + x;
            for (int i = 0; i < w; i++) {
                ref[o + i] = (byte) r;
                mvx[o + i] = (short) dx;
                mvy[o + i] = (short) dy;
            }
        }
        Picture from = refs.get(r);
        luma(from.y, x * 4, y * 4, w * 4, h * 4, dx, dy);
        chroma(from.u, pic.u, x * 2, y * 2, w * 2, h * 2, dx, dy);
        chroma(from.v, pic.v, x * 2, y * 2, w * 2, h * 2, dx, dy);
    }

    private final byte[] patch = new byte[21 * 21];
    private final int[] half = new int[16 * 16], other = new int[16 * 16], raw = new int[16 * 21];

    /** Copies what reaches over the picture's edge, the edge drawn out. */
    private void reach(byte[] src, int stride, int rows, int x, int y, int w, int h) {
        for (int j = 0; j < h; j++) {
            int o = clamp(y + j, 0, rows - 1) * stride;
            for (int i = 0; i < w; i++) patch[j * 21 + i] = src[o + clamp(x + i, 0, stride - 1)];
        }
    }

    private void luma(byte[] src, int x, int y, int w, int h, int dx, int dy) {
        int fx = dx & 3, fy = dy & 3, sx = x + (dx >> 2), sy = y + (dy >> 2), stride = width, o = sy * stride + sx;
        byte[] out = pic.y;
        int to = y * width + x;
        if (sx < 2 || sy < 2 || sx + w + 3 > width || sy + h + 3 > height) {
            reach(src, width, height, sx - 2, sy - 2, w + 5, h + 5);
            src = patch;
            stride = 21;
            o = 2 * 21 + 2;
        }
        if (fx == 0 && fy == 0) {
            for (int j = 0; j < h; j++) System.arraycopy(src, o + j * stride, out, to + j * width, w);
            return;
        }
        int[] a = half, b = other;
        if (fy == 0) {
            taps(src, o, stride, 1, w, h, a);
            if (fx == 2) b = a;
            else plain(src, o + (fx >> 1), stride, w, h, b);
        } else if (fx == 0) {
            taps(src, o, stride, stride, w, h, a);
            if (fy == 2) b = a;
            else plain(src, o + (fy >> 1) * stride, stride, w, h, b);
        } else if (fx == 2 || fy == 2) {
            middle(src, o, stride, w, h, a);
            if (fx == 2 && fy == 2) b = a;
            else if (fx == 2) taps(src, o + (fy >> 1) * stride, stride, 1, w, h, b);
            else taps(src, o + (fx >> 1), stride, stride, w, h, b);
        } else {
            taps(src, o + (fy >> 1) * stride, stride, 1, w, h, a);
            taps(src, o + (fx >> 1), stride, stride, w, h, b);
        }
        for (int j = 0; j < h; j++)
            for (int i = 0, p = to + j * width, q = j * 16; i < w; i++, p++, q++) out[p] = (byte) (a[q] + b[q] + 1 >> 1);
    }

    private static void plain(byte[] s, int o, int stride, int w, int h, int[] out) {
        for (int j = 0; j < h; j++) for (int i = 0, p = o + j * stride, q = j * 16; i < w; i++) out[q++] = s[p++] & 0xFF;
    }

    /** Half-way pixels along one direction. */
    private static void taps(byte[] s, int o, int stride, int d, int w, int h, int[] out) {
        for (int j = 0; j < h; j++)
            for (int i = 0, p = o + j * stride, q = j * 16; i < w; i++, p++) {
                int v = (s[p - 2 * d] & 0xFF) + (s[p + 3 * d] & 0xFF) - 5 * ((s[p - d] & 0xFF) + (s[p + 2 * d] & 0xFF)) + 20 * ((s[p] & 0xFF) + (s[p + d] & 0xFF)) + 16 >> 5;
                out[q++] = v < 0 ? 0 : Math.min(v, 255);
            }
    }

    /** Half-way in both directions. */
    private void middle(byte[] s, int o, int stride, int w, int h, int[] out) {
        for (int j = 0; j < h + 5; j++)
            for (int i = 0, p = o + (j - 2) * stride, q = j * 16; i < w; i++, p++)
                raw[q++] = (s[p - 2] & 0xFF) + (s[p + 3] & 0xFF) - 5 * ((s[p - 1] & 0xFF) + (s[p + 2] & 0xFF)) + 20 * ((s[p] & 0xFF) + (s[p + 1] & 0xFF));
        for (int j = 0; j < h; j++)
            for (int i = 0, q = j * 16; i < w; i++, q++) {
                int v = raw[q] + raw[q + 80] - 5 * (raw[q + 16] + raw[q + 64]) + 20 * (raw[q + 32] + raw[q + 48]) + 512 >> 10;
                out[q] = v < 0 ? 0 : Math.min(v, 255);
            }
    }

    private void chroma(byte[] src, byte[] out, int x, int y, int w, int h, int dx, int dy) {
        int fx = dx & 7, fy = dy & 7, sx = x + (dx >> 3), sy = y + (dy >> 3), stride = chroma, o = sy * stride + sx;
        if (sx < 0 || sy < 0 || sx + w + 1 > chroma || sy + h + 1 > height / 2) {
            reach(src, chroma, height / 2, sx, sy, w + 1, h + 1);
            src = patch;
            stride = 21;
            o = 0;
        }
        int a = (8 - fx) * (8 - fy), b = fx * (8 - fy), c = (8 - fx) * fy, d = fx * fy;
        // the last row and column are only looked at when they count: a piece at the very corner has nothing after it
        int right = fx == 0 ? 0 : 1, down = fy == 0 ? 0 : stride;
        for (int j = 0; j < h; j++)
            for (int i = 0, p = o + j * stride, q = (y + j) * chroma + x; i < w; i++, p++, q++)
                out[q] = (byte) (a * (src[p] & 0xFF) + b * (src[p + right] & 0xFF) + c * (src[p + down] & 0xFF) + d * (src[p + down + right] & 0xFF) + 32 >> 6);
    }

    // ---- smoothing the seams between the pieces ------------------------------------------------------------------------------------

    private void smooth() {
        for (int mb = 0; mb < mbw * mbh; mb++) {
            int mx = mb % mbw, my = mb / mbw;
            for (int dir = 0; dir < 2; dir++) {
                boolean across = dir == 0;
                for (int e = 0; e < 4; e++) {
                    if (e == 0 && (across ? mx : my) == 0) continue;
                    int before = e > 0 ? mb : across ? mb - 1 : mb - mbw;
                    int q = qps[mb], p = qps[before], strong = intra[mb] || intra[before] ? e == 0 ? 4 : 3 : 0;
                    int luma = q + p + 1 >> 1, colour = CHROMA_QP[clamp(q + chromaOffset, 0, 51)] + CHROMA_QP[clamp(p + chromaOffset, 0, 51)] + 1 >> 1;
                    for (int k = 0; k < 4; k++) {
                        int x = mx * 4 + (across ? e : k), y = my * 4 + (across ? k : e), i = y * w4 + x, j = across ? i - 1 : i - w4;
                        int s = strong != 0 ? strong : nzY[i] != 0 || nzY[j] != 0 ? 2
                            : ref[i] != ref[j] || Math.abs(mvx[i] - mvx[j]) >= 4 || Math.abs(mvy[i] - mvy[j]) >= 4 ? 1 : 0;
                        if (s == 0) continue;
                        seam(pic.y, y * 4 * width + x * 4, across ? 1 : width, across ? width : 1, 4, s, luma, true);
                        if ((e & 1) == 0) {
                            int c = y * 2 * chroma + x * 2;
                            seam(pic.u, c, across ? 1 : chroma, across ? chroma : 1, 2, s, colour, false);
                            seam(pic.v, c, across ? 1 : chroma, across ? chroma : 1, 2, s, colour, false);
                        }
                    }
                }
            }
        }
    }

    /** d: step over the seam, along: step along it. */
    private void seam(byte[] s, int o, int d, int along, int n, int strength, int qp, boolean luma) {
        int ia = clamp(qp + alphaOffset, 0, 51), alpha = ALPHA[ia], beta = BETA[clamp(qp + betaOffset, 0, 51)];
        if (alpha == 0 || beta == 0) return;
        int tc0 = strength < 4 ? TC[ia][strength - 1] : 0;
        for (int i = 0; i < n; i++, o += along) {
            int p0 = s[o - d] & 0xFF, q0 = s[o] & 0xFF, p1 = s[o - 2 * d] & 0xFF, q1 = s[o + d] & 0xFF;
            if (Math.abs(p0 - q0) >= alpha || Math.abs(p1 - p0) >= beta || Math.abs(q1 - q0) >= beta) continue;
            if (!luma) {
                if (strength < 4) {
                    int t = clamp((q0 - p0 << 2) + p1 - q1 + 4 >> 3, -tc0 - 1, tc0 + 1);
                    s[o - d] = clip(p0 + t);
                    s[o] = clip(q0 - t);
                } else {
                    s[o - d] = (byte) (2 * p1 + p0 + q1 + 2 >> 2);
                    s[o] = (byte) (2 * q1 + q0 + p1 + 2 >> 2);
                }
                continue;
            }
            int p2 = s[o - 3 * d] & 0xFF, q2 = s[o + 2 * d] & 0xFF;
            boolean p = Math.abs(p2 - p0) < beta, q = Math.abs(q2 - q0) < beta;
            if (strength < 4) {
                int tc = tc0 + (p ? 1 : 0) + (q ? 1 : 0), t = clamp((q0 - p0 << 2) + p1 - q1 + 4 >> 3, -tc, tc);
                s[o - d] = clip(p0 + t);
                s[o] = clip(q0 - t);
                if (p) s[o - 2 * d] = (byte) (p1 + clamp(p2 + (p0 + q0 + 1 >> 1) - 2 * p1 >> 1, -tc0, tc0));
                if (q) s[o + d] = (byte) (q1 + clamp(q2 + (p0 + q0 + 1 >> 1) - 2 * q1 >> 1, -tc0, tc0));
            } else {
                boolean near = Math.abs(p0 - q0) < (alpha >> 2) + 2;
                if (p && near) {
                    int p3 = s[o - 4 * d] & 0xFF;
                    s[o - d] = (byte) (p2 + 2 * p1 + 2 * p0 + 2 * q0 + q1 + 4 >> 3);
                    s[o - 2 * d] = (byte) (p2 + p1 + p0 + q0 + 2 >> 2);
                    s[o - 3 * d] = (byte) (2 * p3 + 3 * p2 + p1 + p0 + q0 + 4 >> 3);
                } else s[o - d] = (byte) (2 * p1 + p0 + q1 + 2 >> 2);
                if (q && near) {
                    int q3 = s[o + 3 * d] & 0xFF;
                    s[o] = (byte) (p1 + 2 * p0 + 2 * q0 + 2 * q1 + q2 + 4 >> 3);
                    s[o + d] = (byte) (p0 + q0 + q1 + q2 + 2 >> 2);
                    s[o + 2 * d] = (byte) (2 * q3 + 3 * q2 + q1 + q0 + p0 + 4 >> 3);
                } else s[o] = (byte) (2 * q1 + q0 + p1 + 2 >> 2);
            }
        }
    }

    // ---- out ----------------------------------------------------------------------------------------------------------------------

    /** The picture as it is, planes one after the other; for the comparison with ffmpeg. */
    byte[] planes() {
        byte[] out = new byte[width * height * 3 / 2];
        System.arraycopy(pic.y, 0, out, 0, pic.y.length);
        System.arraycopy(pic.u, 0, out, pic.y.length, pic.u.length);
        System.arraycopy(pic.v, 0, out, pic.y.length + pic.u.length, pic.v.length);
        return out;
    }

    /**
     * The picture as red, green, blue and alpha from the lowest byte up. masked: the lower half of the film is how solid
     * the upper half is.
     */
    void colours(int[] out, boolean masked) {
        int h = masked ? height / 2 : height, last = chroma - 1, down = (masked ? h : height) / 2 - 1;
        byte[] ys = pic.y, us = pic.u, vs = pic.v;
        for (int y = 0; y < h; y++) {
            // colour planes are half the size: mixed from the four nearest, or edges get stairs of two pixels
            int c0 = (y >> 1) * chroma, c1 = clamp((y >> 1) + ((y & 1) == 0 ? -1 : 1), 0, down) * chroma;
            for (int x = 0, o = y * width; x < width; x++, o++) {
                int i = x >> 1, j = (x & 1) == 0 ? Math.max(0, i - 1) : Math.min(last, i + 1);
                int u = 9 * (us[c0 + i] & 0xFF) + 3 * (us[c0 + j] & 0xFF) + 3 * (us[c1 + i] & 0xFF) + (us[c1 + j] & 0xFF) - 2048;
                int v = 9 * (vs[c0 + i] & 0xFF) + 3 * (vs[c0 + j] & 0xFF) + 3 * (vs[c1 + i] & 0xFF) + (vs[c1 + j] & 0xFF) - 2048;
                int l = (ys[o] & 0xFF) << 16 | 0x8000;
                int r = l + 6450 * v >> 16, g = l - 767 * u - 1917 * v >> 16, b = l + 7601 * u >> 16;
                int a = masked ? ys[o + h * width] & 0xFF : 255;
                out[o] = a << 24 | (clip(b) & 0xFF) << 16 | (clip(g) & 0xFF) << 8 | clip(r) & 0xFF;
            }
        }
    }

    // ---- tables of the standard -----------------------------------------------------------------------------------------------------

    private static final int[] BX = {0, 1, 0, 1, 2, 3, 2, 3, 0, 1, 0, 1, 2, 3, 2, 3}, BY = {0, 0, 1, 1, 0, 0, 1, 1, 2, 2, 3, 3, 2, 2, 3, 3};
    private static final int[] ZIGZAG = {0, 1, 4, 8, 5, 2, 3, 6, 9, 12, 13, 10, 7, 11, 14, 15}, KIND = {0, 2, 0, 2, 2, 1, 2, 1, 0, 2, 0, 2, 2, 1, 2, 1};
    private static final int[][] SCALE = {{10, 16, 13}, {11, 18, 14}, {13, 20, 16}, {14, 23, 18}, {16, 25, 20}, {18, 29, 23}};
    private static final int[] CHROMA_QP = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29,
        29, 30, 31, 32, 32, 33, 34, 34, 35, 35, 36, 36, 37, 37, 37, 38, 38, 38, 39, 39, 39, 39};
    private static final int[] CBP_INTRA = {47, 31, 15, 0, 23, 27, 29, 30, 7, 11, 13, 14, 39, 43, 45, 46, 16, 3, 5, 10, 12, 19, 21, 26, 28, 35, 37, 42, 44, 1, 2, 4, 8,
        17, 18, 20, 24, 6, 9, 22, 25, 32, 33, 34, 36, 40, 38, 41};
    private static final int[] CBP_INTER = {0, 16, 1, 2, 4, 8, 32, 3, 5, 10, 12, 15, 47, 7, 11, 13, 14, 6, 9, 31, 35, 37, 42, 44, 33, 34, 36, 40, 39, 43, 45, 46, 17,
        18, 20, 24, 19, 21, 26, 28, 23, 27, 29, 30, 22, 25, 38, 41};
    private static final int[] ALPHA = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 4, 5, 6, 7, 8, 9, 10, 12, 13, 15, 17, 20, 22, 25, 28, 32, 36, 40, 45, 50, 56, 63,
        71, 80, 90, 101, 113, 127, 144, 162, 182, 203, 226, 255, 255};
    private static final int[] BETA = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13,
        14, 14, 15, 15, 16, 16, 17, 17, 18, 18};
    private static final int[][] TC = new int[52][];

    static {
        String tc = "000000000000000000000000000000000000000000000000000001001001001011011111111111111112112112112123123223224234234335346346457458469"
            + "57a68b68d7ae8bg9ciadkbfndhp";
        for (int i = 0; i < 52; i++) TC[i] = new int[]{Character.digit(tc.charAt(i * 3), 36), Character.digit(tc.charAt(i * 3 + 1), 36), Character.digit(tc.charAt(i * 3 + 2), 36)};
    }

    private static final int[][] TOKEN_LEN = {
        {1, 0, 0, 0, 6, 2, 0, 0, 8, 6, 3, 0, 9, 8, 7, 5, 10, 9, 8, 6, 11, 10, 9, 7, 13, 11, 10, 8, 13, 13, 11, 9, 13, 13, 13, 10, 14, 14, 13, 11, 14, 14, 14, 13,
            15, 15, 14, 14, 15, 15, 15, 14, 16, 15, 15, 15, 16, 16, 16, 15, 16, 16, 16, 16, 16, 16, 16, 16},
        {2, 0, 0, 0, 6, 2, 0, 0, 6, 5, 3, 0, 7, 6, 6, 4, 8, 6, 6, 4, 8, 7, 7, 5, 9, 8, 8, 6, 11, 9, 9, 6, 11, 11, 11, 7, 12, 11, 11, 9, 12, 12, 12, 11, 12, 12, 12, 11,
            13, 13, 13, 12, 13, 13, 13, 13, 13, 14, 13, 13, 14, 14, 14, 13, 14, 14, 14, 14},
        {4, 0, 0, 0, 6, 4, 0, 0, 6, 5, 4, 0, 6, 5, 5, 4, 7, 5, 5, 4, 7, 5, 5, 4, 7, 6, 6, 4, 7, 6, 6, 4, 8, 7, 7, 5, 8, 8, 7, 6, 9, 8, 8, 7, 9, 9, 8, 8, 9, 9, 9, 8,
            10, 9, 9, 9, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10, 10},
        {2, 0, 0, 0, 6, 1, 0, 0, 6, 6, 3, 0, 6, 7, 7, 6, 6, 8, 8, 7}};
    private static final int[][] TOKEN_BITS = {
        {1, 0, 0, 0, 5, 1, 0, 0, 7, 4, 1, 0, 7, 6, 5, 3, 7, 6, 5, 3, 7, 6, 5, 4, 15, 6, 5, 4, 11, 14, 5, 4, 8, 10, 13, 4, 15, 14, 9, 4, 11, 10, 13, 12, 15, 14, 9, 12,
            11, 10, 13, 8, 15, 1, 9, 12, 11, 14, 13, 8, 7, 10, 9, 12, 4, 6, 5, 8},
        {3, 0, 0, 0, 11, 2, 0, 0, 7, 7, 3, 0, 7, 10, 9, 5, 7, 6, 5, 4, 4, 6, 5, 6, 7, 6, 5, 8, 15, 6, 5, 4, 11, 14, 13, 4, 15, 10, 9, 4, 11, 14, 13, 12, 8, 10, 9, 8,
            15, 14, 13, 12, 11, 10, 9, 12, 7, 11, 6, 8, 9, 8, 10, 1, 7, 6, 5, 4},
        {15, 0, 0, 0, 15, 14, 0, 0, 11, 15, 13, 0, 8, 12, 14, 12, 15, 10, 11, 11, 11, 8, 9, 10, 9, 14, 13, 9, 8, 10, 9, 8, 15, 14, 13, 13, 11, 14, 10, 12, 15, 10, 13, 12,
            11, 14, 9, 12, 8, 10, 13, 8, 13, 7, 9, 12, 9, 12, 11, 10, 5, 8, 7, 6, 1, 4, 3, 2},
        {1, 0, 0, 0, 7, 1, 0, 0, 4, 6, 1, 0, 3, 3, 2, 5, 2, 3, 2, 0}};
    private static final int[][] ZEROS_LEN = {{1, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 9}, {3, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 6, 6, 6, 6}, {4, 3, 3, 3, 4, 4, 3, 3, 4, 5, 5, 6, 5, 6},
        {5, 3, 4, 4, 3, 3, 3, 4, 3, 4, 5, 5, 5}, {4, 4, 4, 3, 3, 3, 3, 3, 4, 5, 4, 5}, {6, 5, 3, 3, 3, 3, 3, 3, 4, 3, 6}, {6, 5, 3, 3, 3, 2, 3, 4, 3, 6}, {6, 4, 5, 3, 2, 2, 3, 3, 6},
        {6, 6, 4, 2, 2, 3, 2, 5}, {5, 5, 3, 2, 2, 2, 4}, {4, 4, 3, 3, 1, 3}, {4, 4, 2, 1, 3}, {3, 3, 1, 2}, {2, 2, 1}, {1, 1}};
    private static final int[][] ZEROS_BITS = {{1, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 1}, {7, 6, 5, 4, 3, 5, 4, 3, 2, 3, 2, 3, 2, 1, 0}, {5, 7, 6, 5, 4, 3, 4, 3, 2, 3, 2, 1, 1, 0},
        {3, 7, 5, 4, 6, 5, 4, 3, 3, 2, 2, 1, 0}, {5, 4, 3, 7, 6, 5, 4, 3, 2, 1, 1, 0}, {1, 1, 7, 6, 5, 4, 3, 2, 1, 1, 0}, {1, 1, 5, 4, 3, 3, 2, 1, 1, 0}, {1, 1, 1, 3, 3, 2, 2, 1, 0},
        {1, 0, 1, 3, 2, 1, 1, 1}, {1, 0, 1, 3, 2, 1, 1}, {0, 1, 1, 2, 1, 3}, {0, 1, 1, 1, 1}, {0, 1, 1, 1}, {0, 1, 1}, {0, 1}};
    private static final int[][] ZEROS_C_LEN = {{1, 2, 3, 3}, {1, 2, 2}, {1, 1}}, ZEROS_C_BITS = {{1, 1, 1, 0}, {1, 1, 0}, {1, 0}};
    private static final int[][] RUN_LEN = {{1, 1}, {1, 2, 2}, {2, 2, 2, 2}, {2, 2, 2, 3, 3}, {2, 2, 3, 3, 3, 3}, {2, 3, 3, 3, 3, 3, 3}, {3, 3, 3, 3, 3, 3, 3, 4, 5, 6, 7, 8, 9, 10, 11}};
    private static final int[][] RUN_BITS = {{1, 0}, {1, 1, 0}, {3, 2, 1, 0}, {3, 2, 1, 1, 0}, {3, 2, 3, 2, 1, 0}, {3, 0, 1, 3, 2, 5, 4}, {7, 6, 5, 4, 3, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1}};

    private static final short[] TOKEN_0 = table(TOKEN_LEN[0], TOKEN_BITS[0], 16), TOKEN_2 = table(TOKEN_LEN[1], TOKEN_BITS[1], 14),
        TOKEN_4 = table(TOKEN_LEN[2], TOKEN_BITS[2], 10), TOKEN_C = table(TOKEN_LEN[3], TOKEN_BITS[3], 8);
    private static final short[][] ZEROS = tables(ZEROS_LEN, ZEROS_BITS, 9), ZEROS_C = tables(ZEROS_C_LEN, ZEROS_C_BITS, 3), RUN = tables(RUN_LEN, RUN_BITS, 3);

    static {
        RUN[6] = table(RUN_LEN[6], RUN_BITS[6], 11);
    }

    /** From the next n bits straight to (length of the code) << 8 | which one it is. */
    private static short[] table(int[] length, int[] code, int n) {
        short[] t = new short[1 << n];
        for (int i = 0; i < length.length; i++) {
            if (length[i] == 0 || length[i] > n) continue;
            int from = code[i] << n - length[i];
            Arrays.fill(t, from, from + (1 << n - length[i]), (short) (length[i] << 8 | i));
        }
        return t;
    }

    private static short[][] tables(int[][] length, int[][] code, int n) {
        short[][] t = new short[length.length][];
        for (int i = 0; i < t.length; i++) t[i] = table(length[i], code[i], n);
        return t;
    }
}
