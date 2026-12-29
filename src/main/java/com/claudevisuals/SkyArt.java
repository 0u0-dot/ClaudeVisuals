package com.claudevisuals;

import java.util.Random;

/** Математика неба без зависимостей от игры: цвет по направлению взгляда и набор четырёхугольников. */
public final class SkyArt {
    public static final String[] STYLES = {"Галактика", "Туманность", "Сияние", "Чёрная дыра",
            "Звездопад", "Затмение", "Неон", "Градиент"};

    /** Принимает четырёхугольник: 4 точки на единичной сфере (x, y, z) * radius и их цвета. */
    public interface Sink {
        void quad(float radius, float[] points, int[] colors);
    }

    private static final int LON = 128, LAT = 72, PATCH = 80;
    private static final float[][][] GRID = grid();
    private static final float[][] STARS = stars(900);
    private static int[][] cache;
    private static float[][] patchPoints;
    private static int[] patchUnder;
    private static int cachedStyle = -1, cachedTop, cachedHorizon;

    private static float[][][] grid() {
        float[][][] g = new float[LAT + 1][LON + 1][];
        for (int i = 0; i <= LAT; i++) {
            double lat = Math.PI / 2 - Math.PI * i / LAT;
            for (int j = 0; j <= LON; j++) {
                double lon = Math.PI * 2 * j / LON;
                g[i][j] = new float[]{(float) (Math.cos(lat) * Math.cos(lon)), (float) Math.sin(lat),
                        (float) (Math.cos(lat) * Math.sin(lon))};
            }
        }
        return g;
    }

    private static float[][] stars(int count) {
        Random random = new Random(7);
        float[][] s = new float[count][];
        for (int i = 0; i < count; i++) {
            float y = random.nextFloat() * 2 - 1, a = random.nextFloat() * 6.2832f;
            float r = (float) Math.sqrt(1 - y * y);
            float size = 0.0017f + (float) Math.pow(random.nextFloat(), 6) * 0.0055f;
            s[i] = new float[]{r * (float) Math.cos(a), y, r * (float) Math.sin(a), size, random.nextFloat() * 6.28f};
        }
        return s;
    }

    public static int horizon(int style, int gradientHorizon) {
        return switch (style) {
            case 0 -> 0x141033;
            case 1 -> 0x2A1240;
            case 2 -> 0x06202A;
            case 3 -> 0x0B0810;
            case 4 -> 0x0D1B3A;
            case 5 -> 0x2B0B0A;
            case 6 -> 0x3A0D4F;
            default -> gradientHorizon;
        };
    }

    // ---------- шум и цвета ----------

    private static float hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1442695041;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
    }

    private static float noise(float x, float y, float z) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        float fx = x - ix, fy = y - iy, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        fz = fz * fz * (3 - 2 * fz);
        float a = lerp(lerp(hash(ix, iy, iz), hash(ix + 1, iy, iz), fx),
                lerp(hash(ix, iy + 1, iz), hash(ix + 1, iy + 1, iz), fx), fy);
        float b = lerp(lerp(hash(ix, iy, iz + 1), hash(ix + 1, iy, iz + 1), fx),
                lerp(hash(ix, iy + 1, iz + 1), hash(ix + 1, iy + 1, iz + 1), fx), fy);
        return lerp(a, b, fz);
    }

    private static float fbm(float x, float y, float z) {
        float sum = 0, amp = 0.53f;
        for (int i = 0; i < 4; i++) {
            sum += noise(x, y, z) * amp;
            x = x * 2.03f + 7.1f;
            y = y * 2.03f + 3.7f;
            z = z * 2.03f + 1.9f;
            amp *= 0.5f;
        }
        return sum;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float smooth(float from, float to, float x) {
        float t = Math.max(0, Math.min(1, (x - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) lerp(a >> 16 & 255, b >> 16 & 255, t);
        int g = (int) lerp(a >> 8 & 255, b >> 8 & 255, t);
        int bl = (int) lerp(a & 255, b & 255, t);
        return r << 16 | g << 8 | bl;
    }

    private static int add(int a, int b, float t) {
        int r = Math.min(255, (a >> 16 & 255) + (int) ((b >> 16 & 255) * t));
        int g = Math.min(255, (a >> 8 & 255) + (int) ((b >> 8 & 255) * t));
        int bl = Math.min(255, (a & 255) + (int) ((b & 255) * t));
        return r << 16 | g << 8 | bl;
    }

    // ---------- неподвижный фон ----------

    private static int base(int style, float x, float y, float z, int top, int horizon) {
        float up = smooth(0f, 0.75f, Math.abs(y));
        int h = horizon(style, horizon);
        switch (style) {
            case 0 -> {
                int c = mix(h, 0x03030C, up);
                float d = x * 0.54f + y * 0.62f - z * 0.57f;
                float band = (float) Math.exp(-d * d * 11);
                float n = fbm(x * 4, y * 4, z * 4);
                c = add(c, 0x6A4CC8, band * smooth(0.3f, 0.8f, n));
                c = add(c, 0xE8B9A0, band * band * band * smooth(0.45f, 0.85f, fbm(x * 9, y * 9, z * 9)));
                c = mix(c, 0x07040F, band * smooth(0.52f, 0.75f, fbm(x * 7 + 11, y * 7, z * 7)) * 0.8f);
                return add(c, 0x1C5A8A, smooth(0.55f, 0.9f, fbm(x * 2 + 30, y * 2, z * 2)) * 0.6f);
            }
            case 1 -> {
                int c = mix(h, 0x0A0620, up);
                float w = fbm(x * 2, y * 2, z * 2) * 2.2f;
                c = mix(c, 0xD4368F, smooth(0.42f, 0.78f, fbm(x * 2.6f + w, y * 2.6f + w, z * 2.6f)));
                c = mix(c, 0x1FB5B0, smooth(0.5f, 0.8f, fbm(x * 3.1f - w, y * 3.1f + 9, z * 3.1f)) * 0.85f);
                return add(c, 0xFFB86B, smooth(0.62f, 0.85f, fbm(x * 5 + w, y * 5, z * 5 + 4)) * 0.55f);
            }
            case 2 -> {
                return add(mix(h, 0x02060F, up), 0x0E3040, smooth(0.45f, 0.8f, fbm(x * 3, y * 3, z * 3)));
            }
            case 4 -> {
                int c = mix(h, 0x030614, up);
                return add(c, 0x1B2F66, smooth(0.45f, 0.85f, fbm(x * 2.5f, y * 4, z * 2.5f)) * 0.8f);
            }
            case 6 -> {
                int c = y > 0 ? mix(h, 0x0B0426, smooth(0, 0.6f, y)) : mix(0x2A0A3A, 0x05010F, -y * 2);
                c = add(c, 0xFF2E88, (float) Math.exp(-y * y * 260) * 0.8f);
                return c;
            }
            case 7 -> {
                return mix(horizon, top, smooth(-0.02f, 0.6f, y));
            }
            case 5 -> {
                return add(mix(h, 0x07030A, up), 0x3A1008, smooth(0.45f, 0.85f, fbm(x * 3, y * 3, z * 3)));
            }
            default -> {
                int c = mix(h, 0x020205, up);
                return add(c, 0x241B3A, smooth(0.45f, 0.85f, fbm(x * 3, y * 3, z * 3)));
            }
        }
    }

    // направление на чёрную дыру и затмение
    private static final float[] CENTER = norm(0.15f, 0.5f, -0.85f);
    private static final float[] SIDE = norm(0.985f, 0f, 0.174f);
    private static final float[] UP = cross(SIDE, CENTER);

    private static float[] norm(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }

    private static float[] cross(float[] a, float[] b) {
        float[] c = norm(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
        if (c[1] < 0) return new float[]{-c[0], -c[1], -c[2]};
        return c;
    }

    // солнце неонового неба
    private static final float[] SUN = norm(0f, 0.22f, -1f);
    private static final float[] SUN_SIDE = {1f, 0f, 0f};
    private static final float[] SUN_UP = cross(SUN_SIDE, SUN);

    private static int sun(int background, float u, float v) {
        float r = (float) Math.sqrt(u * u + v * v);
        int c = add(background, 0xFF4FA0, (float) Math.exp(-Math.max(0, r - 0.27f) * 14) * 0.3f * (1 - smooth(0.36f, 0.46f, r)));
        // полосы в нижней половине
        float stripe = ((v + 1) * 22) % 1;
        float gap = v < 0.05f ? smooth(0.30f, 0.38f, stripe) * (1 - smooth(0.62f, 0.70f, stripe)) : 0;
        int fill = mix(0xFF2E88, 0xFFE45C, smooth(-0.2f, 0.26f, v));
        return mix(c, fill, smooth(0.278f, 0.265f, r) * (1 - gap));
    }

    /** Цвет чёрной дыры (3) или затмения (5) в локальных координатах u, v вокруг центра. */
    private static int object(int style, int background, float u, float v, float time) {
        float r = (float) Math.sqrt(u * u + v * v);
        float a = (float) Math.atan2(v, u);
        float edge = 1 - smooth(0.42f, 0.55f, r);
        int c = background;
        if (style == 3) {
            c = add(c, 0xFF7A2A, (float) Math.exp(-Math.abs(r - 0.13f) * 16) * 0.45f * edge);
            // дуга света, огибающая дыру сверху и снизу
            float halo = (float) Math.exp(-Math.pow((r - 0.15f) * 38, 2));
            float swirl = 0.7f + 0.6f * noise((float) Math.cos(a - time * 0.6f) * 4, (float) Math.sin(a - time * 0.6f) * 4, r * 20);
            c = add(c, 0xFFB45A, halo * swirl);
            if (r < 0.125f) c = mix(c, 0x000000, smooth(0.125f, 0.11f, r));
            c = add(c, 0xFFF2D8, (float) Math.exp(-Math.pow((r - 0.127f) * 120, 2)));
            // аккреционный диск спереди
            float e = (float) Math.sqrt(u * u * 0.14f + v * v * 3.6f);
            float disk = (float) (Math.exp(-Math.pow((e - 0.12f) * 24, 2)));
            if (v < 0.012f || r > 0.125f) {
                float flow = 0.55f + 0.9f * noise(e * 70, (float) Math.cos(a - time) * 3, (float) Math.sin(a - time) * 3);
                c = add(c, mix(0xFFE2B0, 0xFF5A14, smooth(0.08f, 0.17f, e)), disk * flow * edge * 1.2f);
            }
        } else {
            float ray = noise((float) Math.cos(a) * 5 + time * 0.15f, (float) Math.sin(a) * 5, time * 0.1f);
            float outside = Math.max(0, r - 0.13f);
            c = add(c, 0xFF5A1E, (float) Math.exp(-outside * (22 - ray * 16)) * 0.85f * edge);
            c = add(c, 0xFFD9A0, (float) Math.exp(-outside * 60));
            if (r < 0.13f) c = mix(c, 0x050103, smooth(0.13f, 0.12f, r));
        }
        return c;
    }

    private static int aurora(int c, float x, float y, float z, float time) {
        if (y < 0.03f) return c;
        float lon = (float) Math.atan2(z, x);
        for (int k = 0; k < 3; k++) {
            float wave = (float) (Math.sin(lon * (2 + k) + time * 0.25f + k * 2) * 0.09
                    + Math.sin(lon * (5 + k * 2) - time * 0.4f) * 0.04);
            float d = y - (0.2f + k * 0.14f + wave);
            float shape = d > 0 ? (float) Math.exp(-d * 9) : (float) Math.exp(d * 55);
            // целые частоты, чтобы не было шва
            float ray = 0.55f + 0.45f * (float) Math.sin(lon * (37 + k * 8) + time * (0.8f + k * 0.3f) + Math.sin(lon * 11) * 2);
            float patch = smooth(-0.6f, 0.8f, (float) Math.sin(lon * (1 + k) + k * 1.7f + time * 0.12f));
            int color = mix(k == 1 ? 0x22E6C0 : 0x3BFF7A, 0x9A45FF, smooth(0, 0.16f, d));
            c = add(c, color, shape * ray * patch * 0.75f);
        }
        return c;
    }

    // ---------- сборка кадра ----------

    public static void emit(Sink sink, int style, int top, int horizon, float time, float spin) {
        if (style != cachedStyle || top != cachedTop || horizon != cachedHorizon) {
            cache = new int[LAT + 1][LON + 1];
            for (int i = 0; i <= LAT; i++) {
                for (int j = 0; j <= LON; j++) {
                    float[] p = GRID[i][j];
                    cache[i][j] = base(style, p[0], p[1], p[2], top, horizon);
                }
            }
            patchPoints = null;
            cachedStyle = style;
            cachedTop = top;
            cachedHorizon = horizon;
        }

        // чёрная дыра, затмение, солнце и сияние стоят на месте, вращаются только звёздные фоны
        boolean rotates = style == 0 || style == 1 || style == 4;
        float angle = rotates ? spin : 0;
        float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        float[] points = new float[12];
        int[] colors = new int[4];

        int[][] frame = cache;
        if (style == 2) {
            frame = new int[LAT + 1][LON + 1];
            for (int i = 0; i <= LAT; i++) {
                for (int j = 0; j <= LON; j++) {
                    float[] p = GRID[i][j];
                    frame[i][j] = aurora(cache[i][j], p[0], p[1], p[2], time);
                }
            }
        }
        for (int i = 0; i < LAT; i++) {
            for (int j = 0; j < LON; j++) {
                put(points, 0, GRID[i][j], cos, sin);
                put(points, 1, GRID[i + 1][j], cos, sin);
                put(points, 2, GRID[i + 1][j + 1], cos, sin);
                put(points, 3, GRID[i][j + 1], cos, sin);
                colors[0] = frame[i][j];
                colors[1] = frame[i + 1][j];
                colors[2] = frame[i + 1][j + 1];
                colors[3] = frame[i][j + 1];
                sink.quad(1f, points, colors);
            }
        }

        if (style != 7) stars(sink, style, time, cos, sin);
        if (style == 3 || style == 5) patch(sink, style, time, CENTER, SIDE, UP, 0.58f);
        if (style == 6) patch(sink, style, time, SUN, SUN_SIDE, SUN_UP, 0.48f);
        if (style == 4) meteors(sink, time);
        if (style == 6) neonGrid(sink, time);
    }

    private static void put(float[] points, int index, float[] p, float cos, float sin) {
        points[index * 3] = p[0] * cos - p[2] * sin;
        points[index * 3 + 1] = p[1];
        points[index * 3 + 2] = p[0] * sin + p[2] * cos;
    }

    private static void stars(Sink sink, int style, float time, float cos, float sin) {
        float[] points = new float[12];
        int[] colors = new int[4];
        for (int n = 0; n < STARS.length; n++) {
            float[] s = STARS[n];
            if (style == 6 && (s[1] < 0.12f || n % 3 != 0)) continue;
            float x = s[0] * cos - s[2] * sin, y = s[1], z = s[0] * sin + s[2] * cos;
            float[] right = Math.abs(y) > 0.99f ? new float[]{1, 0, 0} : norm(z, 0, -x);
            float ux = y * right[2] - z * right[1], uy = z * right[0] - x * right[2], uz = x * right[1] - y * right[0];
            float size = s[3];
            // не рисуем звёзды поверх дыры и затмения
            if ((style == 3 || style == 5) && s[0] * CENTER[0] + s[1] * CENTER[1] + s[2] * CENTER[2] > 0.85f) continue;
            if (style == 6 && s[0] * SUN[0] + s[1] * SUN[1] + s[2] * SUN[2] > 0.93f) continue;
            float twinkle = 0.75f + 0.25f * (float) Math.sin(time * 2 + s[4]);
            int color = mix(base(style == 2 ? 2 : style, s[0], s[1], s[2], 0, 0),
                    n % 9 == 0 ? 0xFFD2A0 : n % 7 == 0 ? 0xA8C8FF : 0xFFFFFF, twinkle);
            for (int k = 0; k < 4; k++) {
                float a = k == 0 ? -size : k == 2 ? size : 0, b = k == 1 ? -size : k == 3 ? size : 0;
                points[k * 3] = x + right[0] * a + ux * b;
                points[k * 3 + 1] = y + right[1] * a + uy * b;
                points[k * 3 + 2] = z + right[2] * a + uz * b;
                colors[k] = color;
            }
            sink.quad(0.985f, points, colors);
        }
    }

    private static void patch(Sink sink, int style, float time, float[] center, float[] side, float[] up, float half) {
        int n = PATCH;
        if (patchPoints == null) {
            patchPoints = new float[(n + 1) * (n + 1)][];
            patchUnder = new int[patchPoints.length];
            for (int i = 0; i <= n; i++) {
                for (int j = 0; j <= n; j++) {
                    float u = -half + 2 * half * j / n, v = -half + 2 * half * i / n;
                    float[] d = norm(center[0] + side[0] * u + up[0] * v, center[1] + side[1] * u + up[1] * v,
                            center[2] + side[2] * u + up[2] * v);
                    patchPoints[i * (n + 1) + j] = d;
                    patchUnder[i * (n + 1) + j] = base(style, d[0], d[1], d[2], 0, 0);
                }
            }
        }
        float[][] p = patchPoints;
        int[] c = new int[p.length];
        for (int i = 0; i <= n; i++) {
            for (int j = 0; j <= n; j++) {
                float u = -half + 2 * half * j / n, v = -half + 2 * half * i / n;
                int under = patchUnder[i * (n + 1) + j];
                c[i * (n + 1) + j] = style == 6 ? sun(under, u, v) : object(style, under, u, v, time);
            }
        }
        float[] points = new float[12];
        int[] colors = new int[4];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int[] index = {i * (n + 1) + j, (i + 1) * (n + 1) + j, (i + 1) * (n + 1) + j + 1, i * (n + 1) + j + 1};
                for (int k = 0; k < 4; k++) {
                    System.arraycopy(p[index[k]], 0, points, k * 3, 3);
                    colors[k] = c[index[k]];
                }
                sink.quad(0.97f, points, colors);
            }
        }
    }

    /** Тонкая полоса от a к b с плавным переходом цвета. */
    private static void streak(Sink sink, float[] a, float[] b, float width, int colorA, int colorB) {
        float[] side = norm(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
        float[] points = {
                a[0] + side[0] * width, a[1] + side[1] * width, a[2] + side[2] * width,
                a[0] - side[0] * width, a[1] - side[1] * width, a[2] - side[2] * width,
                b[0] - side[0] * width, b[1] - side[1] * width, b[2] - side[2] * width,
                b[0] + side[0] * width, b[1] + side[1] * width, b[2] + side[2] * width};
        sink.quad(0.96f, points, new int[]{colorA, colorA, colorB, colorB});
    }

    private static void meteors(Sink sink, float time) {
        for (int k = 0; k < 14; k++) {
            float period = 2.2f + k * 0.37f;
            float t = (time + k * 1.3f) % period / 1.1f;
            if (t < 0.02f || t > 1) continue; // при t = 0 у метеора нет длины
            int cycle = (int) ((time + k * 1.3f) / period);
            float lon = hash(cycle, k, 1) * 6.2832f, y = 0.35f + hash(cycle, k, 2) * 0.55f;
            float r = (float) Math.sqrt(1 - y * y);
            float[] start = {r * (float) Math.cos(lon), y, r * (float) Math.sin(lon)};
            float[] fall = norm(-start[2] * 0.7f, -0.6f, start[0] * 0.7f);
            float head = t * 0.55f, tail = Math.max(0, head - 0.22f * (1 - t * 0.4f));
            float[] a = norm(start[0] + fall[0] * head, start[1] + fall[1] * head, start[2] + fall[2] * head);
            float[] b = norm(start[0] + fall[0] * tail, start[1] + fall[1] * tail, start[2] + fall[2] * tail);
            int under = base(4, b[0], b[1], b[2], 0, 0);
            streak(sink, a, b, 0.0045f, mix(under, 0xEAF4FF, 1 - t * t), under);
        }
    }

    private static void neonGrid(Sink sink, float time) {
        float height = 0.14f;
        for (int i = -12; i <= 12; i++) {
            float x = i * 0.12f;
            for (int k = 0; k < 14; k++) {
                float from = 0.05f + k * k * 0.016f, to = 0.05f + (k + 1) * (k + 1) * 0.016f;
                streak(sink, norm(x, -height, -from), norm(x, -height, -to), 0.0022f,
                        mix(0xFF3CAC, 0x3A0D4F, from / 3f), mix(0xFF3CAC, 0x3A0D4F, to / 3f));
            }
        }
        for (int i = 0; i < 16; i++) {
            float d = 0.08f + (float) Math.pow((i + 1 - time * 0.6f % 1) / 16f, 2) * 3f;
            int color = mix(0x35E7FF, 0x431050, d / 3f);
            for (int j = -12; j < 12; j++) {
                streak(sink, norm(j * 0.12f, -height, -d), norm((j + 1) * 0.12f, -height, -d), 0.0018f, color, color);
            }
        }
    }
}
