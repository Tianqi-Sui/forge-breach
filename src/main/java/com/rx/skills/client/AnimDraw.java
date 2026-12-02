package com.rx.skills.client;

import com.rx.skills.RxSkillsMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Small, dependency-free drawing kit shared by both cinematics. */
public final class AnimDraw {

    public static final float W = 960.0F;
    public static final float H = 540.0F;

    public static final ResourceLocation CI_EMBLEM = tex("ci_emblem");
    public static final ResourceLocation GOC_EMBLEM = tex("goc_emblem");
    public static final ResourceLocation GLOW = tex("fx_glow");
    public static final ResourceLocation RING = tex("fx_ring");
    public static final ResourceLocation RING_TICKS = tex("fx_ring_ticks");
    public static final ResourceLocation RADAR = tex("fx_radar");
    public static final ResourceLocation GRID = tex("fx_grid");
    public static final ResourceLocation NOISE = tex("fx_noise");
    public static final ResourceLocation HAZARD = tex("fx_hazard");
    public static final ResourceLocation VIGNETTE = tex("fx_vignette");

    private AnimDraw() {
    }

    private static ResourceLocation tex(String name) {
        return new ResourceLocation(RxSkillsMod.MOD_ID, "textures/gui/" + name + ".png");
    }

    // ---------------------------------------------------------------- colours

    public static int rgba(int r, int g, int b, float alpha) {
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int color, float alpha) {
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    // ----------------------------------------------------------------- curves

    public static float clamp01(float value) {
        return Mth.clamp(value, 0.0F, 1.0F);
    }

    public static float smooth(float edge0, float edge1, float value) {
        float t = clamp01((value - edge0) / (edge1 - edge0));
        return t * t * (3.0F - 2.0F * t);
    }

    public static float easeOutCubic(float value) {
        float t = clamp01(value);
        float inv = 1.0F - t;
        return 1.0F - inv * inv * inv;
    }

    public static float easeOutQuint(float value) {
        float t = clamp01(value);
        float inv = 1.0F - t;
        return 1.0F - inv * inv * inv * inv * inv;
    }

    public static float pulse(float time, float period, float phase) {
        return 0.5F + 0.5F * Mth.sin((time / period + phase) * Mth.TWO_PI);
    }

    /** Deterministic 0..1 noise, stable for a given integer seed. */
    public static float hash(int seed) {
        int x = seed * 0x9E3779B9;
        x ^= x >>> 16;
        x *= 0x85EBCA6B;
        x ^= x >>> 13;
        x *= 0xC2B2AE35;
        x ^= x >>> 16;
        return (x & 0x00FFFFFF) / 16777215.0F;
    }

    public static float window(float time, float start, float end) {
        return smooth(start, start + 0.18F, time) * (1.0F - smooth(end - 0.18F, end, time));
    }

    // ------------------------------------------------------------------ fills

    public static void fill(GuiGraphics g, float x, float y, float w, float h, int color) {
        g.fill((int) Math.floor(x), (int) Math.floor(y),
                (int) Math.ceil(x + w), (int) Math.ceil(y + h), color);
    }

    public static void fillGradient(GuiGraphics g, float x, float y, float w, float h, int top, int bottom) {
        g.fillGradient((int) Math.floor(x), (int) Math.floor(y),
                (int) Math.ceil(x + w), (int) Math.ceil(y + h), top, bottom);
    }

    public static void line(GuiGraphics g, float x1, float y1, float x2, float y2, float thickness, int color) {
        if (Math.abs(y2 - y1) < 0.01F) {
            fill(g, Math.min(x1, x2), y1 - thickness * 0.5F, Math.abs(x2 - x1), thickness, color);
            return;
        }
        if (Math.abs(x2 - x1) < 0.01F) {
            fill(g, x1 - thickness * 0.5F, Math.min(y1, y2), thickness, Math.abs(y2 - y1), color);
        }
    }

    public static void brackets(GuiGraphics g, float x, float y, float w, float h,
                                float length, float thickness, int color) {
        fill(g, x, y, length, thickness, color);
        fill(g, x, y, thickness, length, color);
        fill(g, x + w - length, y, length, thickness, color);
        fill(g, x + w - thickness, y, thickness, length, color);
        fill(g, x, y + h - thickness, length, thickness, color);
        fill(g, x, y + h - length, thickness, length, color);
        fill(g, x + w - length, y + h - thickness, length, thickness, color);
        fill(g, x + w - thickness, y + h - length, thickness, length, color);
    }

    public static void scanlines(GuiGraphics g, int color, int gap) {
        for (int y = 0; y < (int) H; y += gap) {
            fill(g, 0, y, W, 1, color);
        }
    }

    // ------------------------------------------------------------------- text

    public static void text(GuiGraphics g, Font font, String value, float x, float y,
                            float scale, int color, boolean shadow) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, value, 0, 0, color, shadow);
        g.pose().popPose();
    }

    public static void textCentered(GuiGraphics g, Font font, String value, float centerX, float y,
                                    float scale, int color, boolean shadow) {
        g.pose().pushPose();
        g.pose().translate(centerX, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, value, -Math.round(font.width(value) / 2.0F), 0, color, shadow);
        g.pose().popPose();
    }

    public static void textRight(GuiGraphics g, Font font, String value, float rightX, float y,
                                 float scale, int color, boolean shadow) {
        text(g, font, value, rightX - font.width(value) * scale, y, scale, color, shadow);
    }

    public static float trackedWidth(Font font, String value, float scale, float spacing) {
        float width = 0.0F;
        for (int i = 0; i < value.length(); i++) {
            width += font.width(String.valueOf(value.charAt(i))) * scale;
            if (i + 1 < value.length()) {
                width += spacing;
            }
        }
        return width;
    }

    public static void tracked(GuiGraphics g, Font font, String value, float centerX, float y,
                               float scale, float spacing, int color, int visibleChars, boolean shadow) {
        float total = trackedWidth(font, value, scale, spacing);
        trackedLeft(g, font, value, centerX - total * 0.5F, y, scale, spacing, color, visibleChars, shadow);
    }

    public static void trackedLeft(GuiGraphics g, Font font, String value, float startX, float y,
                                   float scale, float spacing, int color, int visibleChars, boolean shadow) {
        float x = startX;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (i < visibleChars && c != ' ') {
                g.pose().pushPose();
                g.pose().translate(x, y, 0.0F);
                g.pose().scale(scale, scale, 1.0F);
                g.drawString(font, String.valueOf(c), 0, 0, color, shadow);
                g.pose().popPose();
            }
            x += font.width(String.valueOf(c)) * scale + spacing;
        }
    }

    public static int revealCount(String value, float time, float start, float duration) {
        return (int) Math.ceil(clamp01((time - start) / duration) * value.length());
    }

    // --------------------------------------------------------------- textures

    public static void tex(GuiGraphics g, ResourceLocation texture, float x, float y, float w, float h,
                           int texWidth, int texHeight, float red, float green, float blue, float alpha) {
        texPart(g, texture, x, y, w, h, 0, 0, texWidth, texHeight, texWidth, texHeight,
                red, green, blue, alpha);
    }

    public static void texPart(GuiGraphics g, ResourceLocation texture, float x, float y, float w, float h,
                               int u, int v, int uWidth, int vHeight, int texWidth, int texHeight,
                               float red, float green, float blue, float alpha) {
        if (alpha <= 0.004F || w <= 0.0F || h <= 0.0F) {
            return;
        }
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(red, green, blue, alpha);
        g.blit(texture, (int) Math.round(x), (int) Math.round(y),
                (int) Math.round(w), (int) Math.round(h),
                (float) u, (float) v, uWidth, vHeight, texWidth, texHeight);
        g.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void texCentered(GuiGraphics g, ResourceLocation texture, float cx, float cy,
                                   float size, int texWidth, int texHeight, float angle,
                                   float red, float green, float blue, float alpha) {
        if (alpha <= 0.004F) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0.0F);
        g.pose().mulPose(Axis.ZP.rotationDegrees(angle));
        tex(g, texture, -size * 0.5F, -size * 0.5F, size, size, texWidth, texHeight,
                red, green, blue, alpha);
        g.pose().popPose();
    }

    public static void glow(GuiGraphics g, float cx, float cy, float size,
                            float red, float green, float blue, float alpha) {
        tex(g, GLOW, cx - size * 0.5F, cy - size * 0.5F, size, size, 512, 512,
                red, green, blue, alpha);
    }

    public static void ring(GuiGraphics g, float cx, float cy, float diameter, float angle,
                            float red, float green, float blue, float alpha) {
        texCentered(g, RING, cx, cy, diameter, 1024, 1024, angle, red, green, blue, alpha);
    }

    public static void ringTicks(GuiGraphics g, float cx, float cy, float diameter, float angle,
                                 float red, float green, float blue, float alpha) {
        texCentered(g, RING_TICKS, cx, cy, diameter, 1024, 1024, angle, red, green, blue, alpha);
    }

    public static void radar(GuiGraphics g, float cx, float cy, float diameter,
                             float red, float green, float blue, float alpha) {
        tex(g, RADAR, cx - diameter * 0.5F, cy - diameter * 0.5F, diameter, diameter,
                1024, 1024, red, green, blue, alpha);
    }

    public static void grid(GuiGraphics g, float alpha, float red, float green, float blue) {
        if (alpha <= 0.004F) {
            return;
        }
        int tile = 256;
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(red, green, blue, alpha);
        for (int y = 0; y < (int) H; y += tile) {
            for (int x = 0; x < (int) W; x += tile) {
                g.blit(GRID, x, y, tile, tile, 0.0F, 0.0F, 256, 256, 256, 256);
            }
        }
        g.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void noise(GuiGraphics g, float alpha, float scrollX, float scrollY,
                             float red, float green, float blue) {
        if (alpha <= 0.004F) {
            return;
        }
        int tile = 256;
        int ox = -(int) ((scrollX % tile + tile) % tile);
        int oy = -(int) ((scrollY % tile + tile) % tile);
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(red, green, blue, alpha);
        for (int y = oy - tile; y < (int) H + tile; y += tile) {
            for (int x = ox - tile; x < (int) W + tile; x += tile) {
                g.blit(NOISE, x, y, tile, tile, 0.0F, 0.0F, 512, 512, 512, 512);
            }
        }
        g.flush();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void vignette(GuiGraphics g, float alpha) {
        tex(g, VIGNETTE, 0.0F, 0.0F, W, H, 960, 540, 1.0F, 1.0F, 1.0F, alpha);
    }

    public static void flash(GuiGraphics g, float time, float start, float duration, int color, float strength) {
        float progress = (time - start) / duration;
        if (progress < 0.0F || progress >= 1.0F) {
            return;
        }
        float alpha = strength * (1.0F - progress) * (1.0F - progress);
        fill(g, 0.0F, 0.0F, W, H, withAlpha(color, alpha));
    }

    public static String clock(float seconds) {
        int minutes = (int) (seconds / 60.0F);
        float rest = seconds - minutes * 60.0F;
        return String.format(java.util.Locale.ROOT, "%02d:%05.2f", minutes, rest);
    }
}
