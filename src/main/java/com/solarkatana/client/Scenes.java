package com.solarkatana.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.solarkatana.Timeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.util.Random;

import static com.solarkatana.client.Geo.*;

/** ฉากในโลก: คลื่นดาบ เครื่องบิน ดาบ 100 เล่ม ตัวละคร และระเบิด */
final class Scenes {

    /** คลื่นฟันเสี้ยวจันทร์บาง ปลายแหลม */
    static void wave(MultiBufferSource buf, PoseStack pose, Vec3 origin, Vec3 f, long seed, float t) {
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Matrix4f m = pose.last().pose();
        Vec3 s = f.cross(Math.abs(f.y) > 0.98 ? v(1, 0, 0) : v(0, 1, 0)).normalize();
        Vec3 up = s.cross(f).normalize();
        double roll = new Random(seed).nextDouble() * 0.5 - 0.25; // เอียงเฉพาะภาพเล็กน้อย
        float fade = Math.min(1, (Timeline.WAVE_LIFE - t) / 7f);
        int[] colors = {0xffffff, 0xffb327, 0xff2d2d};
        for (int layer = 0; layer < 3; layer++) {
            double front = t * Timeline.WAVE_SPEED - layer * 0.55;
            Vec3 lastA = null, lastB = null;
            for (int i = 0; i <= 32; i++) {
                double u = -1 + i / 16.0, thick = (1.5 + layer * 0.2) * Math.pow(Math.max(0, 1 - u * u), 1.6);
                Vec3 a = origin.add(s.scale(u * Timeline.WAVE_HALF)).add(up.scale(u * Timeline.WAVE_HALF * roll))
                        .add(f.scale(front - 4.5 * u * u));
                Vec3 b = a.subtract(f.scale(thick));
                if (lastA != null) quad(g, m, lastA, a, b, lastB, colors[layer], fade * (0.95f - layer * 0.3f));
                lastA = a;
                lastB = b;
            }
        }
        for (int side = -1; side <= 1; side += 2) { // ปลายแหลมลากหาง
            Vec3 tip = origin.add(s.scale(side * Timeline.WAVE_HALF)).add(up.scale(side * Timeline.WAVE_HALF * roll))
                    .add(f.scale(t * Timeline.WAVE_SPEED - 4.5));
            streak(g, m, tip, tip.subtract(f.scale(7)), 0.07, 0xffd27a, fade);
        }
    }

    static Vec3 planePos(Vec3 center, Vec3 dir, float t) {
        return center.add(dir.scale(-260 + 520 * (t - 5) / 125.0)).add(0, 75, 0);
    }

    static void plane(MultiBufferSource buf, PoseStack pose, Vec3 pos, Vec3 f, float t) {
        VertexConsumer c = buf.getBuffer(Types.SOLID);
        pose.pushPose();
        pose.translate(pos.x, pos.y, pos.z);
        pose.scale(1.6f, 1.6f, 1.6f);
        pos = Vec3.ZERO;
        Matrix4f m = pose.last().pose();
        Vec3 s = v(-f.z, 0, f.x), up = v(0, 1, 0);
        double[][] hull = {{62, 0.3}, {55, 4}, {44, 6.5}, {20, 7.5}, {-20, 7}, {-45, 4}, {-60, 1}};
        for (int i = 0; i < hull.length - 1; i++)
            beam(c, m, pos.add(f.scale(hull[i][0])), pos.add(f.scale(hull[i + 1][0])), hull[i][1], hull[i][1], hull[i + 1][1], hull[i + 1][1], 0x39404f);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 sd = s.scale(side);
            Vec3 root = pos.add(f.scale(8)).add(sd.scale(5)), tip = pos.add(f.scale(-28)).add(sd.scale(66)).add(0, 4, 0);
            beam(c, m, root, tip, 14, 1.6, 4, 0.5, 0x4a5366);
            beam(c, m, tip, tip.add(f.scale(-4)).add(0, 9, 0), 2.5, 0.5, 1, 0.3, 0xb3122e);
            beam(c, m, pos.add(f.scale(-46)).add(sd.scale(3)), pos.add(f.scale(-60)).add(sd.scale(26)).add(0, 2, 0), 7, 0.8, 2.5, 0.3, 0x4a5366);
            beam(c, m, pos.add(f.scale(-44)).add(sd.scale(3)), pos.add(f.scale(-60)).add(sd.scale(10)).add(up.scale(22)), 0.6, 8, 0.4, 3, 0xb3122e);
            for (double off : new double[]{22, 40}) {
                Vec3 e = pos.add(sd.scale(off)).add(f.scale(6 - off * 0.55)).add(0, -3.5 + off * 0.05, 0);
                beam(c, m, e.add(f.scale(9)), e.add(f.scale(-9)), 3.2, 3.2, 2.2, 2.2, 0x20242e);
                beam(c, m, e.add(f.scale(9.2)), e.add(f.scale(8.6)), 2.4, 2.4, 2.4, 2.4, 0x0a0c10);
            }
            beam(c, m, pos.add(f.scale(40)).add(sd.scale(6.6)).add(0, 1, 0), pos.add(f.scale(-25)).add(sd.scale(7.2)).add(0, 1, 0), 0.25, 0.6, 0.25, 0.6, 0x7fe9ff);
        }
        beam(c, m, pos.add(f.scale(52)).add(0, 3.5, 0), pos.add(f.scale(42)).add(0, 6.6, 0), 2.6, 0.8, 4, 1, 0x7fe9ff);
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        for (int side = -1; side <= 1; side += 2)
            for (double off : new double[]{22, 40}) {
                Vec3 e = pos.add(s.scale(side * off)).add(f.scale(-3 - off * 0.55)).add(0, -3.5 + off * 0.05, 0);
                double len = 24 + 5 * Math.sin(t * 2 + off);
                streak(g, m, e.add(f.scale(3)), e.add(f.scale(-len)), 2.4, 0x2f8cff, 0.7f);
                streak(g, m, e.add(f.scale(2)), e.add(f.scale(-len * 0.6)), 1.0, 0xffffff, 0.9f);
                streak(g, m, e, e.add(f.scale(-130)), 0.6, 0xbfd8ff, 0.25f);
            }
        pose.popPose();
    }

    static void swords(MultiBufferSource buf, PoseStack pose, Vec3 center, Vec3 dir, long seed, float t) {
        for (int i = 0; i < 100; i++) {
            float drop = 30 + i * 0.8f;
            if (t < drop) continue;
            double k = Math.min(1, (t - drop) / 30.0), e = smooth(k);
            Vec3 from = planePos(center, dir, drop), to = center.add(Timeline.node(seed, i));
            Vec3 p = from.lerp(to, e).add(0, k >= 1 ? Math.sin(t * 0.08 + i) * 0.3 : 0, 0);
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.mulPose(Axis.YP.rotationDegrees(i * 47));
            pose.mulPose(Axis.XP.rotationDegrees((float) (180 + (1 - e) * 1080)));
            pose.scale(7, 7, 7);
            pose.translate(0, 0.395, 0); // ปลายด้ามอยู่ที่จุดเหยียบ
            Geo.katana(buf, pose, t + i);
            pose.popPose();
            if (k < 1) streak(buf.getBuffer(Types.GLOW), pose.last().pose(), p, p.lerp(from, 0.15), 0.35, 0xffa624, 0.7f);
        }
    }

    static double smooth(double k) {
        k = Math.max(0, Math.min(1, k));
        return k * k * k * (k * (k * 6 - 15) + 10);
    }

    /** ความคืบหน้าของการพุ่งครั้งที่ i (0..1) ช้าลงตอนผ่านเป้าในช่วงสโลว์ */
    static double progress(int i, float t) {
        float a = Timeline.hitStart(i), b = Timeline.hitStart(i + 1);
        double k = Math.max(0, Math.min(1, (t - a) / ((b - a) * 0.86)));
        return i < Timeline.SLOW_HITS ? k + 0.78 * Math.sin(2 * Math.PI * k) / (2 * Math.PI) : k;
    }

    static Vec3 hero(Vec3 ground, Vec3 dir, long seed, float t) {
        Vec3 center = ground.add(0, Timeline.LIFT_HEIGHT, 0), stand = ground.subtract(dir.scale(3));
        if (t < Timeline.LIFT) return stand;
        if (t < Timeline.SLASH) { // กระโดดตีโค้งขึ้นฟันเปิด
            double k = smooth((t - Timeline.LIFT) / (Timeline.SLASH - Timeline.LIFT));
            return bezier(stand, center, center.add(Timeline.node(seed, 0)), k);
        }
        if (t < Timeline.DIVE) {
            int i = Timeline.hitAt(t);
            return bezier(center.add(Timeline.node(seed, i)), center, center.add(Timeline.node(seed, i + 1)), progress(i, t));
        }
        Vec3 high = center.add(0, 60, 0), land = ground.subtract(dir.scale(4));
        if (t < Timeline.DIVE + 24)
            return center.add(Timeline.node(seed, Timeline.HITS)).lerp(high, smooth((t - Timeline.DIVE) / 24.0));
        double k = Math.max(0, Math.min(1, (t - Timeline.DIVE - 24) / (Timeline.LAND - Timeline.DIVE - 24)));
        return high.lerp(land, k * k * k);
    }

    /** โค้งที่ผ่านจุด mid ตอน k = 0.5 */
    private static Vec3 bezier(Vec3 a, Vec3 mid, Vec3 b, double k) {
        Vec3 ctrl = mid.scale(2).subtract(a.add(b).scale(0.5));
        return a.scale((1 - k) * (1 - k)).add(ctrl.scale(2 * k * (1 - k))).add(b.scale(k * k));
    }

    private static void pose(ModelPart part, double w, float[] from, float[] to) {
        part.setRotation((float) (from[0] + (to[0] - from[0]) * w), (float) (from[1] + (to[1] - from[1]) * w), (float) (from[2] + (to[2] - from[2]) * w));
    }

    private static float yawOf(Vec3 v) { return (float) Math.toDegrees(Math.atan2(-v.x, v.z)); }

    private static float[] f(float x, float y, float z) { return new float[]{x, y, z}; }

    static void character(AbstractClientPlayer p, MultiBufferSource buf, PoseStack pose, Vec3 ground, Vec3 dir, long seed, float t) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer r)) return;
        PlayerModel<AbstractClientPlayer> md = r.getModel();
        Vec3 pos = hero(ground, dir, seed, t), center = ground.add(0, Timeline.LIFT_HEIGHT, 0);
        float yaw = yawOf(ground.subtract(pos)), lean = 0;
        double w = 0, swing = 0, crouch = 0;
        if (t >= Timeline.SLASH && t < Timeline.DIVE) {
            int i = Timeline.hitAt(t);
            double k = progress(i, t);
            Vec3 a = center.add(Timeline.node(seed, i)), b = center.add(Timeline.node(seed, i + 1)), n = center.add(Timeline.node(seed, i + 2));
            double turn = smooth(((t - Timeline.hitStart(i)) / (Timeline.hitStart(i + 1) - Timeline.hitStart(i)) - 0.86) / 0.14);
            float y0 = yawOf(b.subtract(a)), y1 = yawOf(n.subtract(b));
            yaw = y0 + net.minecraft.util.Mth.wrapDegrees(y1 - y0) * (float) turn;
            w = smooth(k / 0.15) * (1 - smooth((k - 0.82) / 0.18));
            swing = smooth((k - 0.38) / 0.24);
            crouch = 1 - w;
            lean = (float) (-55 * w);
        } else if (t >= Timeline.LIFT && t < Timeline.SLASH) {
            w = Math.sin(Math.PI * Math.min(1, (t - Timeline.LIFT) / (double) (Timeline.SLASH - Timeline.LIFT)));
            swing = smooth((t - Timeline.LIFT - 16) / 10.0);
            lean = (float) (-30 * w);
        } else if (t >= Timeline.DIVE) {
            w = smooth((t - Timeline.DIVE) / 12.0);
            swing = smooth((t - Timeline.DIVE - 24) / 10.0);
            crouch = smooth((t - Timeline.LAND + 3) / 5.0);
            lean = (float) (-50 * swing * (1 - crouch));
        }

        md.young = false;
        md.setAllVisible(true);
        float[] slashArm = f((float) (-3.0 + 3.6 * swing), (float) (0.9 - 1.8 * swing), (float) (0.5 - 0.2 * swing));
        float[] stanceR = f(-0.5f - 0.5f * (float) crouch, -0.4f, 0.55f), stanceL = f(-0.6f, 0.45f, -0.25f);
        pose(md.rightArm, w, stanceR, slashArm);
        pose(md.leftArm, w, stanceL, f((float) (-1.2 + 2.2 * swing), 0, -0.6f));
        pose(md.rightLeg, w, f(-0.35f - 0.9f * (float) crouch, 0.2f, 0.1f), f(0.9f, 0, 0.05f));
        pose(md.leftLeg, w, f(0.35f + 0.5f * (float) crouch, -0.2f, -0.1f), f(-0.6f, 0, -0.05f));
        md.body.setRotation(0, (float) (w * (0.5 - swing)), 0);
        md.head.setRotation((float) (-0.5 * w + 0.25 * crouch), 0, 0);
        ModelPart[][] layers = {{md.hat, md.head}, {md.jacket, md.body}, {md.rightSleeve, md.rightArm}, {md.leftSleeve, md.leftArm}, {md.rightPants, md.rightLeg}, {md.leftPants, md.leftLeg}};
        for (ModelPart[] l : layers) l[0].copyFrom(l[1]);

        pose.pushPose();
        pose.translate(pos.x, pos.y, pos.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.translate(0, 0.9, 0);
        pose.mulPose(Axis.XP.rotationDegrees(lean));
        pose.translate(0, -0.9, 0);
        pose.scale(-1.5f, -1.5f, 1.5f);
        pose.translate(0, -1.501, 0);
        md.renderToBuffer(pose, buf.getBuffer(RenderType.entityTranslucent(p.getSkinTextureLocation())), 0xF000F0, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
        md.rightArm.translateAndRotate(pose);
        pose.translate(-1 / 16.0, 10 / 16.0, 0);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(-90)); // คมดาบหันลง
        pose.translate(0, 0.17, 0);
        pose.scale(1.3f, 1.3f, 1.3f);
        Geo.katana(buf, pose, t);
        pose.popPose();

        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Matrix4f m = pose.last().pose();
        for (int i = 0; i < 14; i++) { // หางแสงคมบางตามตัว
            Vec3 a = hero(ground, dir, seed, t - i * 0.2f).add(0, 1.4, 0), b = hero(ground, dir, seed, t - (i + 1) * 0.2f).add(0, 1.4, 0);
            if (a.distanceToSqr(b) > 0.01) {
                streak(g, m, a, b, 0.45 - i * 0.03, 0x45baff, 0.8f - i * 0.055f);
                streak(g, m, a, b, 0.09, 0xffffff, 1 - i * 0.07f);
            }
        }
    }

    static void slashes(MultiBufferSource buf, PoseStack pose, Vec3 ground, long seed, float t) {
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        Matrix4f m = pose.last().pose();
        Vec3 center = ground.add(0, Timeline.LIFT_HEIGHT + 1, 0);
        for (int i = 0; i < Timeline.HITS; i++) {
            float age = t - (Timeline.hitStart(i) + Timeline.hitStart(i + 1)) / 2;
            if (age < 0) break;
            Random r = new Random(seed + i);
            Vec3 d = v(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
            double len = 14 + r.nextDouble() * 20;
            if (age < 9) {
                float a = 1 - age / 9;
                streak(g, m, center.subtract(d.scale(len)), center.add(d.scale(len)), 0.4 * a, i % 2 == 0 ? 0x66d9ff : 0xff3df0, a);
                streak(g, m, center.subtract(d.scale(len * 0.8)), center.add(d.scale(len * 0.8)), 0.14, 0xffffff, a);
                ring(g, m, center, age * 0.8, 0.4, 0.3, 0xffffff, a * 0.5f);
            } else if (t < Timeline.DIVE + 14) { // รอยฟันค้างกลางอากาศ
                streak(g, m, center.subtract(d.scale(len * 0.5)), center.add(d.scale(len * 0.5)), 0.04, 0x9fdcff, 0.45f);
            }
        }
    }

    static void explosion(MultiBufferSource buf, PoseStack pose, Vec3 c, float age, float life, double radius, long seed) {
        if (age < 0 || age > life) return;
        double k = 1 - Math.pow(1 - age / life, 3);
        float a = 1 - age / life;
        Matrix4f m = pose.last().pose();
        VertexConsumer solid = buf.getBuffer(Types.SOLID);
        Random r = new Random(seed);
        for (int i = 0; i < 160; i++) { // เศษหินปลิว
            double ang = r.nextDouble() * Math.PI * 2, sp = 0.3 + r.nextDouble() * 1.4, vy = 0.4 + r.nextDouble() * 1.8;
            Vec3 p = c.add(Math.cos(ang) * sp * age, vy * age - 0.03 * age * age, Math.sin(ang) * sp * age);
            double size = 0.3 + r.nextDouble() * 1.2;
            if (p.y > c.y - 2) beam(solid, m, p, p.add(size * Math.cos(age * 0.4 + i), size, size * Math.sin(age * 0.4 + i)), size / 2, size / 2, size / 2, size / 2, i % 4 == 0 ? 0xff6a00 : 0x2b211d);
        }
        VertexConsumer g = buf.getBuffer(Types.GLOW);
        sphere(g, m, c, radius * k * 0.25, 0xffffff, a, 0);
        sphere(g, m, c, radius * k * 0.5, 0xffb020, a * 0.6f, 0);
        sphere(g, m, c, radius * k * 0.75, 0xff4a10, a * 0.4f, 0);
        sphere(g, m, c, radius * k, 0x8a1cff, a * 0.25f, 0);
        for (int i = 0; i < 4; i++)
            ring(g, m, c.add(0, 0.5 + i * 9 * k, 0), radius * Math.min(1, k * (1.15 - i * 0.18)), 7, 4 - i * 0.5, i % 2 == 0 ? 0xffe39a : 0xff5a1f, a);
        streak(g, m, c.add(0, -10, 0), c.add(0, 40 + 180 * k, 0), 12 * a + 0.5, 0xffd27a, a);
        streak(g, m, c.add(0, -10, 0), c.add(0, 40 + 220 * k, 0), 4 * a + 0.2, 0xffffff, a);
        for (int i = 0; i < 40; i++) {
            Vec3 d = v(r.nextGaussian(), Math.abs(r.nextGaussian()), r.nextGaussian()).normalize();
            streak(g, m, c.add(d.scale(radius * k * 0.2)), c.add(d.scale(radius * k * (0.6 + r.nextDouble() * 0.5))), 1.2 * a, 0xffc060, a * 0.8f);
        }
    }
}
