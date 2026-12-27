package com.solarkatana.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.solarkatana.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.*;

@Mod.EventBusSubscriber(modid = SolarKatana.ID, value = Dist.CLIENT)
public final class ClientFx {
    private static final class Effect {
        final Net.Fx fx;
        final long start = ticks;
        Effect(Net.Fx fx) { this.fx = fx; }
        float age(float partial) { return ticks - start + partial; }
        int life() {
            return fx.type() == Net.WAVE ? Timeline.WAVE_LIFE : fx.type() == Net.SUN ? Timeline.SUN_TOTAL : Timeline.CUT_END;
        }
    }

    private static final List<Effect> EFFECTS = new ArrayList<>();
    private static long ticks, lastWave;
    private static ArmorStand camera;
    private static CameraType savedView;
    private static Vec3 smoothPos, smoothLook;
    private static int lastShot = -1;
    private static float lastT, roll;

    public static void receive(Net.Fx fx) {
        if (fx.type() == Net.STOP) EFFECTS.removeIf(e -> e.fx.type() == Net.CUT && e.fx.caster() == fx.caster());
        else EFFECTS.add(new Effect(fx));
        while (EFFECTS.size() > 40) EFFECTS.remove(0);
    }

    /** ฉากคัตซีนที่ผู้เล่นคนนี้เป็นคนใช้ */
    private static Effect mine(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        for (Effect e : EFFECTS) {
            if (e.fx.caster() != mc.player.getId() || e.fx.type() == Net.WAVE) continue;
            if (e.age(partial) < (e.fx.type() == Net.SUN ? Timeline.SUN_END : Timeline.CUT_END)) return e;
        }
        return null;
    }

    @Mod.EventBusSubscriber(modid = SolarKatana.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Keys {
        static final KeyMapping SUN = key("sun", GLFW.GLFW_KEY_C), CUT = key("cut", GLFW.GLFW_KEY_V);

        private static KeyMapping key(String n, int code) {
            return new KeyMapping("key.solarkatana." + n, InputConstants.Type.KEYSYM, code, "key.categories.solarkatana");
        }

        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent e) { e.register(SUN); e.register(CUT); }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END) return;
        if (mc.level == null) { EFFECTS.clear(); restore(); return; }
        if (mc.isPaused()) return;
        ticks++;
        EFFECTS.removeIf(x -> x.age(0) > x.life());
        while (Keys.SUN.consumeClick()) Net.send(Net.SUN);
        while (Keys.CUT.consumeClick()) Net.send(Net.CUT);
        if (mine(0) == null) restore();
    }

    private static void restore() {
        if (camera == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.setCameraEntity(mc.player);
        if (savedView != null) mc.options.setCameraType(savedView);
        camera = null;
    }

    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.START || mc.level == null || mc.player == null) return;
        Effect x = mine(e.renderTickTime);
        if (x == null) return;
        float t = x.age(e.renderTickTime);
        Vec3 pos, look;
        Vec3 o = x.fx.pos(), dir = x.fx.dir();
        if (x.fx.type() == Net.SUN) {
            double rise = Math.pow(Math.min(1, t / Timeline.SUN_SPACE), 3);
            Vec3 back = new Vec3(-dir.x, 0.1, -dir.z + 0.3).normalize();
            pos = o.add(back.scale(8 + rise * 40)).add(0, 3 + rise * 90, 0);
            look = pos.add(dir.scale(100));
        } else {
            long seed = x.fx.seed();
            Vec3 c = o.add(0, Timeline.LIFT_HEIGHT, 0), hp = Scenes.hero(o, dir, seed, t).add(0, 1.4, 0);
            Vec3 vel = Scenes.hero(o, dir, seed, t + 0.5f).subtract(Scenes.hero(o, dir, seed, t - 0.5f));
            vel = vel.lengthSqr() < 0.01 ? c.subtract(hp).normalize() : vel.normalize();
            Vec3 side = vel.cross(new Vec3(0, 1, 0)).normalize();
            double base = Math.atan2(-dir.z, -dir.x);
            int shot;
            roll = 0;
            if (t < 40) { // ถอยกล้องออกจากตัวเรา
                double k = Scenes.smooth(t / 40.0), a = base + k * 1.6;
                shot = 0;
                look = o.add(0, 1.5 + 6 * k, 0);
                pos = o.add(Math.cos(a) * (5 + 30 * k), 2 + 10 * k, Math.sin(a) * (5 + 30 * k));
            } else if (t < 75) { // แหงนตามเครื่องบิน
                shot = 1;
                look = Scenes.planePos(c, dir, t);
                pos = o.add(-dir.z * 30, 4, dir.x * 30);
                roll = 6;
            } else if (t < Timeline.LIFT) { // มุมกว้างดูดาบร่วง
                double a = base + 1 + (t - 75) * 0.015;
                shot = 2;
                look = c;
                pos = c.add(Math.cos(a) * 165, 55 - (t - 75) * 0.8, Math.sin(a) * 165);
            } else if (t < Timeline.SLASH) {
                shot = 3;
                look = hp;
                pos = hp.add(Math.cos(base + t * 0.07) * 11, -3, Math.sin(base + t * 0.07) * 11);
                roll = -8;
            } else if (t < Timeline.DIVE) {
                float slowEnd = Timeline.hitStart(Timeline.SLOW_HITS);
                int kind, seg;
                if (t < slowEnd) {
                    seg = (int) ((t - Timeline.SLASH) / 28);
                    kind = new int[]{0, 4, 6, 2}[seg % 4];
                } else {
                    seg = 10 + (int) ((t - slowEnd) / 32);
                    kind = new int[]{1, 2, 3, 5}[seg % 4];
                }
                shot = 10 + seg;
                double a = base + t * 0.025;
                switch (kind) {
                    case 0 -> { pos = hp.subtract(vel.scale(12)).add(0, 3.5, 0); look = hp.add(vel.scale(8)); roll = 5; }
                    case 1 -> { pos = c.add(Math.cos(a) * 175, 45, Math.sin(a) * 175); look = c; }
                    case 2 -> { pos = c.add(Math.cos(a * 2) * 17, 3, Math.sin(a * 2) * 17); look = c.lerp(hp, 0.25); roll = -10; }
                    case 3 -> { pos = c.add(Math.cos(a) * 12, 170, Math.sin(a) * 12); look = c; roll = (t * 1.5f) % 360; }
                    case 4 -> { pos = hp.add(side.scale(16)).add(0, 1, 0); look = hp; roll = -6; }
                    case 5 -> { pos = c.add(Math.cos(a) * 55, -34, Math.sin(a) * 55); look = c.lerp(hp, 0.15); roll = 14; }
                    default -> { pos = hp.add(vel.scale(13)).add(side.scale(3)); look = hp; roll = 10; }
                }
            } else if (t < Timeline.DIVE + 24) {
                shot = 100;
                look = hp;
                pos = hp.add(Math.cos(base + t * 0.12) * 9, -4, Math.sin(base + t * 0.12) * 9);
                roll = 12;
            } else if (t < Timeline.LAND + 12) { // ซูมเข้าฟันสุดท้าย
                shot = 101;
                look = hp;
                double z = 14 - 7 * Scenes.smooth((t - Timeline.LAND + 8) / 12.0);
                pos = hp.add(Math.cos(base + 1.3) * z, 1.5, Math.sin(base + 1.3) * z);
                roll = -7;
            } else {
                double k = Scenes.smooth((t - Timeline.LAND - 12) / 55.0), a = base + 1.3 + (t - Timeline.LAND) * 0.01;
                shot = 102;
                double rad = 8 + 190 * k;
                pos = o.add(Math.cos(a) * rad, 3 + 100 * k, Math.sin(a) * rad);
                look = o.add(0, 12 * k, 0);
            }
            // กล้องหน่วงนุ่มในช็อตเดียวกัน ตัดฉับเมื่อเปลี่ยนช็อต
            double ease = 1 - Math.exp(-Math.max(0, t - lastT) * 0.55);
            if (shot != lastShot || camera == null) { smoothPos = pos; smoothLook = look; }
            else { smoothPos = smoothPos.lerp(pos, ease); smoothLook = smoothLook.lerp(look, Math.min(1, ease * 1.8)); }
            pos = smoothPos;
            look = smoothLook;
            lastShot = shot;
            lastT = t;
        }
        if (camera == null) {
            camera = new ArmorStand(mc.level, pos.x, pos.y, pos.z);
            savedView = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
        Vec3 d = look.subtract(pos);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        double y = pos.y - camera.getEyeHeight();
        camera.setPos(pos.x, y, pos.z);
        camera.xo = camera.xOld = pos.x;
        camera.yo = camera.yOld = y;
        camera.zo = camera.zOld = pos.z;
        camera.setYRot(yaw); camera.setXRot(pitch);
        camera.yRotO = camera.yHeadRot = camera.yHeadRotO = yaw;
        camera.xRotO = pitch;
        if (mc.getCameraEntity() != camera) mc.setCameraEntity(camera);
    }

    @SubscribeEvent
    public static void shake(ViewportEvent.ComputeCameraAngles e) {
        for (Effect x : EFFECTS) {
            float t = x.age((float) e.getPartialTick());
            if (x.fx.type() == Net.CUT && camera != null && x == mine((float) e.getPartialTick())) e.setRoll(e.getRoll() + roll);
            float since = x.fx.type() == Net.CUT ? t - Timeline.LAND : x.fx.type() == Net.SUN ? t - Timeline.SUN_END : -1;
            if (since >= 0 && since < 45) {
                float a = (45 - since) / 45 * 3.5f;
                e.setRoll(e.getRoll() + a * (float) Math.sin(since * 3.1));
                e.setPitch(e.getPitch() + a * (float) Math.sin(since * 4.3));
            }
        }
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        Effect x = mine((float) e.getPartialTick());
        if (x == null || x.fx.type() != Net.CUT) return;
        float t = x.age((float) e.getPartialTick());
        if (t < Timeline.SLASH || t > Timeline.DIVE) return;
        int i = Timeline.hitAt(t);
        double d = Scenes.progress(i, t) - 0.5;
        e.setFOV(e.getFOV() * (1 - 0.14 * Math.exp(-d * d * 40))); // ซูมกระแทกจังหวะฟัน
    }

    @SubscribeEvent
    public static void world(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || mc.level == null || EFFECTS.isEmpty()) return;
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        Vec3 eye = e.getCamera().getPosition();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        for (Effect x : EFFECTS) {
            float t = x.age(e.getPartialTick());
            Vec3 o = x.fx.pos(), dir = x.fx.dir();
            long seed = x.fx.seed();
            if (x.fx.type() == Net.WAVE) {
                Scenes.wave(buf, pose, o, dir, seed, t);
            } else if (x.fx.type() == Net.SUN) {
                if (t < Timeline.SUN_SPACE) { // รอยฟันแหลมพุ่งขึ้นหาดวงอาทิตย์
                    var g = buf.getBuffer(Types.GLOW);
                    var m = pose.last().pose();
                    Vec3 a = o.add(0, 2, 0), s = dir.cross(new Vec3(0, 0, 1)).normalize();
                    for (int i = 0; i < 3; i++) {
                        double front = Math.max(0, t - i * 3) * 9;
                        Vec3 tip = a.add(dir.scale(front));
                        Geo.streak(g, m, a.add(dir.scale(Math.max(0, front - 60))), tip, 0.35, 0xffffff, 1);
                        for (int k = -1; k <= 1; k += 2) // เสี้ยวจันทร์ปลายแหลม
                            Geo.streak(g, m, tip, tip.subtract(dir.scale(7)).add(s.scale(k * (7 - i))), 0.3, i == 0 ? 0xfff0c0 : 0xff7a18, 0.95f);
                    }
                }
                Scenes.explosion(buf, pose, o, t - Timeline.SUN_END, Timeline.SUN_TOTAL - Timeline.SUN_END, 200, seed);
            } else {
                Vec3 center = o.add(0, Timeline.LIFT_HEIGHT, 0);
                if (t > 5 && t < 170) Scenes.plane(buf, pose, Scenes.planePos(center, dir, t), dir, t);
                if (t < Timeline.LAND) Scenes.swords(buf, pose, center, dir, seed, t);
                if (mc.level.getEntity(x.fx.caster()) instanceof AbstractClientPlayer p)
                    Scenes.character(p, buf, pose, o, dir, seed, t);
                if (t > Timeline.SLASH) Scenes.slashes(buf, pose, o, seed, t);
                Scenes.explosion(buf, pose, o, t - Timeline.LAND, Timeline.CUT_END - Timeline.LAND, Timeline.BLAST, seed);
            }
        }
        pose.popPose();
        buf.endBatch();
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post e) {
        Effect x = mine(e.getPartialTick());
        if (x == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float t = x.age(e.getPartialTick());
        if (x.fx.type() == Net.SUN) {
            if (t >= Timeline.SUN_SPACE) Space.draw(g, w, h, t, x.fx.seed());
        } else {
            if (t > Timeline.SLASH && t < Timeline.DIVE + 14) { // เปลี่ยนสีจอตอนสโลโมชั่น
                g.fill(0, 0, w, h, 0x48180A60);
                g.fillGradient(0, 0, w, h / 3, 0x9000A0FF, 0x0000A0FF);
                g.fillGradient(0, h * 2 / 3, w, h, 0x00FF00C8, 0x90FF00C8);
                int hits = 0;
                while (hits < Timeline.HITS && t >= (Timeline.hitStart(hits) + Timeline.hitStart(hits + 1)) / 2) hits++;
                g.drawString(Minecraft.getInstance().font, "SLOW MOTION  " + hits + " HITS", 12, h / 8 + 6, 0xFFEFFFFF);
            }
            float since = t - Timeline.LAND;
            if (since >= 0 && since < 10) g.fill(0, 0, w, h, (int) (230 * (1 - since / 10)) << 24 | 0xFFFFFF);
        }
        int bar = h / 9;
        if (x.fx.type() == Net.CUT) {
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
    }

    @SubscribeEvent
    public static void overlays(RenderGuiOverlayEvent.Pre e) { if (mine(0) != null) e.setCanceled(true); }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) { if (mine(0) != null) e.setCanceled(true); }

    @SubscribeEvent
    public static void hideReal(RenderPlayerEvent.Pre e) {
        for (Effect x : EFFECTS)
            if (x.fx.type() == Net.CUT && x.fx.caster() == e.getEntity().getId()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void move(MovementInputUpdateEvent e) {
        if (mine(0) == null) return;
        var in = e.getInput();
        in.forwardImpulse = in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = in.jumping = in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (mine(0) != null) { e.setSwingHand(false); e.setCanceled(true); return; }
        if (mc.player != null && e.isAttack() && mc.player.getMainHandItem().is(SolarKatana.KATANA.get())) {
            if (ticks - lastWave >= 3) { // กันการยิงรัวทุก tick ตอนกดค้างใส่บล็อก
                lastWave = ticks;
                Net.send(Net.WAVE);
                e.setSwingHand(true);
            } else e.setSwingHand(false);
            e.setCanceled(true);
        }
    }
}
