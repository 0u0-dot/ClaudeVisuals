package com.claudevisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;

public final class Sky {
    // День, закат, ночь
    private static final float[] SUN = {0f, 82f, 180f};
    private static final float[] STARS = {0f, 0.15f, 0.6f};
    private static final float[] LIGHT = {1f, 0.7f, 0.24f};
    private static final int[] SKY = {0x78A7FF, 0x6F7FC4, 0x05060D};
    private static final int[] FOG = {0xC0D8FF, 0xD89A70, 0x0C1019};
    private static final int[] SUNSET = {0x00000000, 0xCCFF7A33, 0x00000000};

    public static Object override(EnvironmentAttribute<?> attribute, Object original) {
        boolean custom = Modules.SKY.enabled, time = Modules.TIME.enabled;
        Minecraft mc = Minecraft.getInstance();
        if ((!custom && !time) || mc.level == null) return original;
        // не по ключу обычного мира: в лобби и на серверах миры часто называются по-своему
        boolean overworldLike = mc.level.dimension() != Level.NETHER && mc.level.dimension() != Level.END;
        if (!custom && !overworldLike) return original;
        time &= overworldLike;

        Identifier id = BuiltInRegistries.ENVIRONMENT_ATTRIBUTE.getKey(attribute);
        if (id == null) return original;
        String name = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
        int t = (int) Modules.TIME.s(0).value;

        switch (name) {
            case "sky_color":
            case "fog_color":
                if (custom) {
                    // туман в цвет горизонта, чтобы дальние блоки плавно уходили в небо
                    int style = (int) Modules.SKY.s(0).value;
                    return color(SkyArt.horizon(style, Modules.SKY.s(2).rgb()), original);
                }
                return color(name.equals("sky_color") ? SKY[t] : FOG[t], original);
            default:
                break;
        }
        if (!time) return original;
        if (original instanceof Float) {
            if (name.equals("sun_angle") || name.equals("star_angle")) return SUN[t];
            if (name.equals("moon_angle")) return (SUN[t] + 180f) % 360f;
            if (name.equals("star_brightness")) return STARS[t];
            if (name.equals("sky_light_factor")) return LIGHT[t];
        } else if (name.equals("sunrise_sunset_color") || name.equals("sunset_color")) {
            return color(SUNSET[t], original);
        }
        return original;
    }

    /** Возвращает цвет в том же типе, в каком его отдала игра. */
    private static Object color(int argb, Object original) {
        float a = (argb >>> 24) / 255f, r = (argb >> 16 & 255) / 255f,
                g = (argb >> 8 & 255) / 255f, b = (argb & 255) / 255f;
        if (original instanceof Vector3fc) return new Vector3f(r, g, b);
        if (original instanceof Vector4fc) return new Vector4f(r, g, b, a);
        if (original instanceof Integer old) return (old & 0xFF000000) | (argb & 0xFFFFFF);
        return original;
    }
}
