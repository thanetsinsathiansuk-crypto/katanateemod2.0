package com.solarkatana.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.solarkatana.Timeline;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.Random;

import static com.solarkatana.client.Geo.*;

/** ฉากอวกาศ 3D พร้อมเท็กซ์เจอร์ที่สร้างจาก noise */
final class Space {
    private static final int TW = 768, TH = 384, LA = 128, LO = 216;
    private static final int[] SUN = new int[TW * TH], EARTH = new int[TW * TH], BURNT = new int[TW * TH];
    private static final float[] CLOUD = new float[TW * TH];
    private static boolean baked;
    private static Vec3 cam;
    private static double cx, cy, focal;

    private static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1440662683;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xffff) / 65535.0;
    }

    private static double lerp(double a, double b, double k) { return a + (b - a) * k; }

    private static double noise(double x, double y, double z) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z);
        double u = x - i, v = y - j, w = z - k;
        u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v); w = w * w * (3 - 2 * w);
        return lerp(lerp(lerp(hash(i, j, k), hash(i + 1, j, k), u), lerp(hash(i, j + 1, k), hash(i + 1, j + 1, k), u), v),
                lerp(lerp(hash(i, j, k + 1), hash(i + 1, j, k + 1), u), lerp(hash(i, j + 1, k + 1), hash(i + 1, j + 1, k + 1), u), v), w);
    }

    private static double fbm(Vec3 p, double freq) {
        double sum = 0, amp = 0.5;
        for (int o = 0; o < 6; o++, freq *= 2.1, amp *= 0.5) sum += amp * noise(p.x * freq + 17, p.y * freq + 31, p.z * freq + 47);
        return sum;
    }

    private static int mix(int a, int b, double k) {
        k = Math.max(0, Math.min(1, k));
        int r = (int) ((a >> 16 & 255) * (1 - k) + (b >> 16 & 255) * k);
        int g = (int) ((a >> 8 & 255) * (1 - k) + (b >> 8 & 255) * k);
        return r << 16 | g << 8 | (int) ((a & 255) * (1 - k) + (b & 255) * k);
    }

    private static void bake() {
        for (int y = 0; y < TH; y++)
            for (int x = 0; x < TW; x++) {
                Vec3 p = sph(Vec3.ZERO, 1, -Math.PI / 2 + Math.PI * y / (TH - 1), Math.PI * 2 * x / TW);
                int i = y * TW + x;
                // ดวงอาทิตย์: เม็ดแกรนูล เส้นพลาสมา และจุดดับ
                double gran = noise(p.x * 38, p.y * 38, p.z * 38), flow = fbm(p, 3.5);
                double vein = 1 - Math.min(1, Math.abs(fbm(p.add(flow, flow, 0), 6) - 0.5) * 9);
                int sun = mix(0xc62f00, 0xff9a10, (flow - 0.25) * 2.4);
                sun = mix(sun, 0xffe36a, (gran - 0.45) * 1.6);
                sun = mix(sun, 0xfffbe0, vein * 0.75);
                double spot = fbm(p.add(5, 2, 9), 2.4);
                if (spot > 0.66) sun = mix(sun, 0x3a0a00, (spot - 0.66) * 14);
                SUN[i] = sun;
                // โลก: มหาสมุทร ชายฝั่ง ป่า ทะเลทราย ภูเขา น้ำแข็ง
                double h = fbm(p, 1.7), dry = fbm(p.add(9, 9, 9), 2.6), detail = noise(p.x * 45, p.y * 45, p.z * 45);
                int col;
                if (h < 0.5) col = mix(mix(0x04123a, 0x0e4a9e, (h - 0.3) * 5), 0x2fb8c8, (h - 0.47) * 33);
                else {
                    col = mix(0x1f6a2a, 0xc9a866, (dry - 0.47) * 7);
                    col = mix(col, 0x6b5340, (h - 0.6) * 12);
                    col = mix(col, 0xf4f7fb, (h - 0.68) * 18);
                    if (h < 0.508) col = 0xd8c690;
                }
                col = mix(col, 0x000000, (detail - 0.5) * 0.35);
                double ice = Math.abs(p.y) + fbm(p, 6) * 0.2;
                EARTH[i] = mix(col, 0xeef6ff, (ice - 0.94) * 14);
                CLOUD[i] = (float) Math.max(0, Math.min(1, (fbm(p.add(fbm(p, 3) * 0.9, 0, 3), 3.2) - 0.5) * 4.5));
                double crack = Math.abs(fbm(p.add(3, 1, 4), 5) - 0.5);
                int burnt = mix(0x0b0706, 0x3a241a, (h - 0.35) * 2.5 + (detail - 0.5) * 0.5);
                BURNT[i] = crack < 0.018 ? mix(0xffd04a, 0xff3c00, crack * 55) : mix(burnt, 0x7a1800, (0.05 - crack) * 25);
            }
        baked = true;
    }

    private static int tex(Vec3 n, double spin) {
        double lon = Math.atan2(n.z, n.x) + spin, lat = Math.asin(Math.max(-1, Math.min(1, n.y)));
        int x = Math.floorMod((int) (lon / (Math.PI * 2) * TW), TW), y = (int) ((lat / Math.PI + 0.5) * (TH - 1));
        return y * TW + x;
    }

    private static void vert(VertexConsumer vc, Matrix4f m, Vec3 p, int rgb, int a) {
        Vec3 r = p.subtract(cam);
        double z = Math.max(1, r.z);
        vc.vertex(m, (float) (cx + r.x / z * focal), (float) (cy - r.y / z * focal), 0).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a).endVertex();
    }

    private static void quad3(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, float al) {
        if (a.z - cam.z < 1 || c.z - cam.z < 1) return;
        int alpha = (int) (Math.max(0, Math.min(1, al)) * 255);
        vert(vc, m, a, rgb, alpha); vert(vc, m, b, rgb, alpha); vert(vc, m, c, rgb, alpha); vert(vc, m, d, rgb, alpha);
    }

    private static Vec3 rotX(Vec3 r, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return new Vec3(r.x, r.y * cos - r.z * sin, r.y * sin + r.z * cos);
    }

    private enum Kind { SUN, EARTH, CLOUD }

    /** ทรงกลมสีต่อ vertex; half 0 = เต็ม, ±1 = ครึ่งลูก (ตัดด้านหลังทิ้ง) */
    private static void body(VertexConsumer vc, Matrix4f m, Vec3 c, double r, Kind kind, double burn, int half, double tilt, float t) {
        int from = half > 0 ? LA / 2 : 0, to = half < 0 ? LA / 2 : LA;
        Vec3[][] pos = new Vec3[LA + 1][LO + 1], nor = new Vec3[LA + 1][LO + 1];
        int[][] col = new int[LA + 1][LO + 1], al = new int[LA + 1][LO + 1];
        Vec3 sunSide = v(-0.8, 0.2, -0.56).normalize(), light = v(-0.5, 0.3, -0.8).normalize();
        for (int i = from; i <= to; i++)
            for (int j = 0; j <= LO; j++) {
                Vec3 n = sph(Vec3.ZERO, 1, -Math.PI / 2 + Math.PI * i / LA, Math.PI * 2 * j / LO);
                Vec3 w = rotX(n, tilt);
                nor[i][j] = w;
                pos[i][j] = c.add(w.scale(r));
                Vec3 view = cam.subtract(pos[i][j]).normalize();
                double facing = Math.max(0, w.dot(view));
                int color, alpha = 255;
                if (kind == Kind.SUN) {
                    int a = SUN[tex(n, t * 0.004)], b = SUN[tex(rotX(n, 1.3), -t * 0.007)];
                    color = mix(a, b, 0.35);
                    color = mix(0xff4a00, color, 0.35 + 0.65 * Math.sqrt(facing)); // ขอบดวงเข้มลง
                } else {
                    double lit = Math.max(0, w.dot(light)), front = burn * 2.6 - (1 - w.dot(sunSide));
                    if (kind == Kind.CLOUD) {
                        color = mix(0x10141f, 0xffffff, 0.2 + 0.8 * lit);
                        if (front > -0.2) color = mix(color, 0x3a1a10, (front + 0.2) * 3);
                        alpha = (int) (CLOUD[tex(n, t * 0.006)] * 210 * (1 - Math.min(1, Math.max(0, front * 2))));
                    } else {
                        int id = tex(n, t * 0.003);
                        color = mix(0x000000, EARTH[id], 0.12 + 0.88 * lit);
                        if (lit < 0.2 && ((EARTH[id] >> 8 & 255) > (EARTH[id] & 255)) && hash(id % TW, id / TW, 3) > 0.8) color = 0xffc766;
                        if (front > 0) color = front < 0.2 ? mix(0xfff6b0, 0xff4a00, front * 5) : mix(0xff4a00, BURNT[id], (front - 0.2) * 3);
                        color = mix(color, front > 0 ? 0xff5a10 : 0x6fc3ff, Math.pow(1 - facing, 3) * 0.85); // ขอบบรรยากาศ
                    }
                }
                col[i][j] = color;
                al[i][j] = alpha;
            }
        for (int i = from; i < to; i++)
            for (int j = 0; j < LO; j++) {
                if (nor[i][j].add(nor[i + 1][j + 1]).dot(cam.subtract(pos[i][j])) <= 0) continue;
                vert(vc, m, pos[i][j], col[i][j], al[i][j]);
                vert(vc, m, pos[i][j + 1], col[i][j + 1], al[i][j + 1]);
                vert(vc, m, pos[i + 1][j + 1], col[i + 1][j + 1], al[i + 1][j + 1]);
                vert(vc, m, pos[i + 1][j], col[i + 1][j], al[i + 1][j]);
            }
        Vec3 capN = rotX(v(0, -half, 0), tilt);
        if (half != 0 && capN.dot(cam.subtract(c)) > 0) { // หน้าตัดแกนกลางเป็นชั้นๆ
            for (int k = 0; k < 16; k++)
                for (int j = 0; j < 72; j++) {
                    double r0 = r * k / 16, r1 = r * (k + 1) / 16, p0 = Math.PI * j / 36, p1 = Math.PI * (j + 1) / 36;
                    int color = mix(mix(0xffffff, 0xffd23a, k / 5.0), 0xd92600, (k - 6) / 8.0);
                    color = mix(color, 0x7a1000, noise(j * 0.45, k * 0.9, t * 0.08) - 0.4);
                    quad3(vc, m, c.add(rotX(sph(Vec3.ZERO, r0, 0, p0), tilt)), c.add(rotX(sph(Vec3.ZERO, r0, 0, p1), tilt)),
                            c.add(rotX(sph(Vec3.ZERO, r1, 0, p1), tilt)), c.add(rotX(sph(Vec3.ZERO, r1, 0, p0), tilt)), color, 1);
                }
        }
    }

    private static void halo(VertexConsumer g, Matrix4f m, Vec3 c, double r0, double r1, int rgb, float al) {
        for (int i = 0; i < 96; i++) { // ไล่จางออกด้านนอก
            double p0 = Math.PI * i / 48, p1 = Math.PI * (i + 1) / 48;
            Vec3 d0 = v(Math.cos(p0), Math.sin(p0), 0), d1 = v(Math.cos(p1), Math.sin(p1), 0);
            int a = (int) (Math.max(0, Math.min(1, al)) * 255);
            vert(g, m, c.add(d0.scale(r0)), rgb, a); vert(g, m, c.add(d1.scale(r0)), rgb, a);
            vert(g, m, c.add(d1.scale(r1)), rgb, 0); vert(g, m, c.add(d0.scale(r1)), rgb, 0);
        }
    }

    /** เส้นแหลมหัวท้าย */
    private static void needle(VertexConsumer g, Matrix4f m, Vec3 a, Vec3 b, double w, int rgb, float al) {
        Vec3 d = b.subtract(a), s = v(-d.y, d.x, 0).normalize().scale(w), mid = a.add(d.scale(0.6));
        quad3(g, m, a, mid.add(s), b, mid.subtract(s), rgb, al);
    }

    static void draw(GuiGraphics gg, int w, int h, float t, long seed) {
        if (!baked) bake();
        gg.fill(0, 0, w, h, 0xFF01010A);
        cx = w / 2.0; cy = h / 2.0; focal = h * 1.2;
        Vec3 sun = v(0, 0, 0), earth = v(420, -30, 60);
        double pan = Scenes.smooth((t - Timeline.SUN_EARTH) / 34.0);
        double zoomIn = 1 - Scenes.smooth((t - Timeline.SUN_SPACE) / 24.0);
        float since = t - Timeline.SUN_SLASH;
        double shake = since > 0 && since < 25 ? Math.sin(t * 7) * (25 - since) / 6 : 0;
        cam = sun.add(0, 0, -300 + zoomIn * 180 - Math.max(0, since) * 0.6).lerp(earth.add(0, 0, -170 + Math.max(0, t - Timeline.SUN_HIT) * 0.25), pan).add(shake, shake * 0.6, 0);

        Matrix4f m = gg.pose().last().pose();
        VertexConsumer g = gg.bufferSource().getBuffer(Types.FLAT_GLOW);
        Random r = new Random(seed);
        for (int i = 0; i < 1400; i++) {
            Vec3 s = v(r.nextDouble() * 2600 - 1200, r.nextDouble() * 1800 - 900, 200 + r.nextDouble() * 900);
            double z = 0.3 + Math.pow(r.nextDouble(), 4) * 3;
            int color = i % 7 == 0 ? 0xffc9a0 : i % 5 == 0 ? 0x9fc0ff : 0xffffff;
            quad3(g, m, s.add(-z, 0, 0), s.add(0, z, 0), s.add(z, 0, 0), s.add(0, -z, 0), color, 0.5f + 0.5f * (float) Math.abs(Math.sin(t * 0.07 + i)));
        }

        double split = since < 0 ? 0 : 4 + 24 * (1 - Math.exp(-since / 20.0));
        double tilt = 0.65 * Scenes.smooth(since / 34.0);
        VertexConsumer solid = gg.bufferSource().getBuffer(Types.FLAT);
        if (since < 0) body(solid, m, sun, 70, Kind.SUN, 0, 0, 0, t);
        else {
            body(solid, m, sun.add(-split * 0.35, -split, 0), 70, Kind.SUN, 0, -1, -tilt, t);
            body(solid, m, sun.add(split * 0.35, split, 0), 70, Kind.SUN, 0, 1, tilt, t);
        }

        g = gg.bufferSource().getBuffer(Types.FLAT_GLOW);
        halo(g, m, sun, 69, 90, 0xff9a1a, 0.55f);
        halo(g, m, sun, 70, 150, 0xff3a00, 0.22f);
        Random flare = new Random(seed + 5);
        for (int i = 0; i < 150; i++) { // โคโรนาแหลม
            double a = flare.nextDouble() * Math.PI * 2, len = 8 + Math.pow(flare.nextDouble(), 2) * 45;
            len *= 0.75 + 0.25 * Math.sin(t * 0.15 + i);
            Vec3 d = v(Math.cos(a), Math.sin(a), 0);
            needle(g, m, sun.add(d.scale(69)), sun.add(d.scale(69 + len)), 0.9, 0xffb23a, 0.35f);
        }
        for (int i = 0; i < 6; i++) { // เปลวสุริยะเป็นวงโค้ง
            double base = flare.nextDouble() * Math.PI * 2, high = 14 + flare.nextDouble() * 20;
            Vec3 last = null;
            for (int k = 0; k <= 20; k++) {
                double a = base + k * 0.022, rr = 70 + Math.sin(Math.PI * k / 20) * (high + 3 * Math.sin(t * 0.1 + i));
                Vec3 p = sun.add(Math.cos(a) * rr, Math.sin(a) * rr, -4);
                if (last != null) needle(g, m, last, p, 1.1, i % 2 == 0 ? 0xff7a10 : 0xffd060, 0.6f);
                last = p;
            }
        }
        if (since > -8 && since < 18) { // รอยฟันคมกริบ
            Vec3 d = v(320, 40, 0).normalize(), a = v(-180, -23, -80);
            Vec3 b = a.add(d.scale(380 * Scenes.smooth((since + 8) / 8.0)));
            float al = (float) Math.min(1, (18 - since) / 10);
            needle(g, m, a, b, 3.5, 0x39a8ff, al * 0.8f);
            needle(g, m, a, b, 1.1, 0xffffff, al);
            needle(g, m, a.add(0, 9, 0), b.add(-30, 9, 0), 0.5, 0x9fe0ff, al * 0.7f);
            needle(g, m, a.add(0, -10, 0), b.add(-55, -10, 0), 0.4, 0x9fe0ff, al * 0.6f);
        }
        if (since > 3) {
            double grow = (since - 3) * 5;
            float al = (float) Math.max(0, 1 - grow / 450);
            halo(g, m, sun, grow, grow + 9, 0xffe6a0, al);
            halo(g, m, sun, grow * 0.65, grow * 0.65 + 22, 0xff3a10, al * 0.8f);
            for (int i = 0; i < 220; i++) {
                Vec3 d = v(r.nextGaussian(), r.nextGaussian() * 0.5, r.nextGaussian() * 0.5).normalize();
                double dist = 25 + (since - 3) * (1 + r.nextDouble() * 4.5);
                needle(g, m, sun.add(d.scale(dist)), sun.add(d.scale(dist + 12 + r.nextDouble() * 24)), 0.9, i % 3 == 0 ? 0xffffff : 0xff7a18, 0.8f);
            }
        }

        double burn = Math.max(0, Math.min(1, (t - Timeline.SUN_HIT) / 55.0));
        if (pan > 0) {
            solid = gg.bufferSource().getBuffer(Types.FLAT);
            body(solid, m, earth, 55, Kind.EARTH, burn, 0, 0.35, t);
            body(solid, m, earth, 56.2, Kind.CLOUD, burn, 0, 0.35, t);
            g = gg.bufferSource().getBuffer(Types.FLAT_GLOW);
            halo(g, m, earth, 55.5, 68, burn > 0.5 ? 0xff4a10 : 0x3a9bff, 0.55f);
            float wave = t - (Timeline.SUN_HIT - 20);
            if (wave > 0 && wave < 70) {
                for (int i = 0; i < 130; i++) {
                    Vec3 start = earth.add(-260 - r.nextDouble() * 90, r.nextDouble() * 140 - 50, -50 - r.nextDouble() * 40);
                    Vec3 end = earth.add(-40, r.nextDouble() * 70 - 35, -45);
                    double k = Math.min(1, wave / (22 + r.nextDouble() * 30));
                    if (k < 1) needle(g, m, start.lerp(end, Math.max(0, k - 0.2)), start.lerp(end, k), 1.3, i % 4 == 0 ? 0xffffff : 0xff8a20, 0.9f);
                }
            }
        }
        gg.flush();
        float flash = 0;
        if (since > 0 && since < 12) flash = 1 - since / 12;
        if (t > Timeline.SUN_END - 10) flash = (t - Timeline.SUN_END + 10) / 10f;
        if (t < Timeline.SUN_SPACE + 8) flash = 1 - (t - Timeline.SUN_SPACE) / 8f;
        if (flash > 0) gg.fill(0, 0, w, h, (int) (Math.min(1, flash) * 255) << 24 | 0xFFF4DC);
    }
}
