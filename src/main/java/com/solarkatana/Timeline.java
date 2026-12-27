package com.solarkatana;

import net.minecraft.world.phys.Vec3;
import java.util.Random;

/** เวลาและตำแหน่งที่เซิร์ฟเวอร์กับไคลเอนต์ใช้ร่วมกัน (หน่วย: tick) */
public final class Timeline {
    public static final int WAVE_LIFE = 24;
    public static final double WAVE_SPEED = 2.2, WAVE_HALF = 6;

    public static final int SUN_SPACE = 30, SUN_SLASH = 55, SUN_EARTH = 110, SUN_HIT = 145, SUN_END = 220, SUN_TOTAL = 300;

    public static final int LIFT = 110, SLASH = 150, SLOW_HITS = 8, HITS = 100, DIVE = 520, LAND = 556, CUT_END = 666;
    public static final double LIFT_HEIGHT = 40, BLAST = 150;

    /** เวลาเริ่มของการฟันครั้งที่ i: 8 ครั้งแรกสโลว์ ที่เหลือรัว */
    public static float hitStart(int i) {
        return i <= SLOW_HITS ? SLASH + i * 14f : SLASH + SLOW_HITS * 14f + (i - SLOW_HITS) * 2.8f;
    }

    public static int hitAt(float t) {
        int i = 0;
        while (i < HITS - 1 && t >= hitStart(i + 1)) i++;
        return i;
    }

    /** จุดเหยียบ/จุดลอยของดาบ ห่างจากเป้าหมายราว 85-105 บล็อก */
    public static Vec3 node(long seed, int i) {
        i %= 100;
        Random r = new Random(seed * 31 + i * 7919L);
        r.nextDouble();
        double a = Math.toRadians(i * 163.0 + r.nextDouble() * 20);
        double rad = 85 + r.nextDouble() * 20;
        return new Vec3(Math.cos(a) * rad, -25 + r.nextDouble() * 55, Math.sin(a) * rad);
    }
}
