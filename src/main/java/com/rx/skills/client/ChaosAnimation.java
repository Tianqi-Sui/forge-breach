package com.rx.skills.client;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * Chaos Insurgency raid team — 12 second CRT/tactical uplink title card.
 * Virtual canvas is 960 x 540 (the usual GUI space at 1080p / GUI scale 2).
 */
public final class ChaosAnimation {

    private static final int GREEN = 0xFF5BFF8C;
    private static final int GREEN_DEEP = 0xFF2C9F55;
    private static final int RED = 0xFFFF3B30;
    private static final int WHITE = 0xFFE9FFF1;
    private static final int INK = 0xFF020504;

    private ChaosAnimation() {
    }

    public static void render(GuiGraphics g, float t) {
        Font font = Minecraft.getInstance().font;
        float boot = AnimDraw.smooth(0.65F, 1.55F, t);

        AnimDraw.fillGradient(g, 0.0F, 0.0F, AnimDraw.W, AnimDraw.H,
                AnimDraw.rgba(7, 17, 10, 1.0F), AnimDraw.rgba(1, 3, 2, 1.0F));
        AnimDraw.grid(g, 0.05F * boot, 0.32F, 1.0F, 0.48F);
        AnimDraw.glow(g, 480.0F, 460.0F, 760.0F, 0.18F, 0.62F, 0.26F, 0.07F * boot);

        float shakeAge = t - 7.62F;
        float shake = shakeAge >= 0.0F && shakeAge < 0.9F
                ? 8.0F * (1.0F - shakeAge / 0.9F) * (1.0F - shakeAge / 0.9F) : 0.0F;
        int shakeX = (int) ((AnimDraw.hash((int) (t * 70.0F) + 11) - 0.5F) * 2.0F * shake);
        int shakeY = (int) ((AnimDraw.hash((int) (t * 70.0F) + 37) - 0.5F) * 2.0F * shake);

        g.pose().pushPose();
        g.pose().translate(shakeX, shakeY, 0.0F);

        header(g, font, t);
        emblem(g, t);
        titles(g, font, t);
        warning(g, font, t);
        panels(g, font, t);
        radar(g, t);
        footer(g, font, t);

        g.pose().popPose();

        post(g, t);
    }

    // ------------------------------------------------------------------ header

    private static void header(GuiGraphics g, Font font, float t) {
        float a = AnimDraw.smooth(0.55F, 1.0F, t) * (1.0F - AnimDraw.smooth(11.2F, 11.5F, t));
        if (a <= 0.001F) {
            return;
        }
        boolean blink = ((int) (t * 2.4F)) % 2 == 0;
        AnimDraw.fill(g, 32.0F, 23.0F, 3.4F, 3.4F,
                AnimDraw.withAlpha(blink ? RED : GREEN, 0.95F * a));
        AnimDraw.text(g, font, "CI // TACTICAL UPLINK", 40.0F, 20.0F, 0.72F,
                AnimDraw.withAlpha(GREEN, 0.92F * a), false);
        AnimDraw.text(g, font, "DELTA-9  //  ENCRYPTED CHANNEL", 32.0F, 33.0F, 0.55F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.8F * a), false);

        float live = 0.5F + 0.5F * AnimDraw.hash((int) (t * 3.0F) + 5);
        AnimDraw.fill(g, 899.0F, 23.5F, 3.2F, 3.2F,
                AnimDraw.withAlpha(RED, (0.35F + 0.6F * live) * a));
        AnimDraw.textRight(g, font, "LIVE", 893.0F, 20.0F, 0.72F,
                AnimDraw.withAlpha(RED, 0.9F * a), false);
        AnimDraw.textRight(g, font, "T+ " + AnimDraw.clock(t), 928.0F, 33.0F, 0.55F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.85F * a), false);

        float lineWidth = 896.0F * AnimDraw.easeOutCubic(AnimDraw.clamp01((t - 0.8F) / 1.1F));
        AnimDraw.fill(g, 32.0F, 43.0F, lineWidth, 0.7F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.55F * a));
        if (lineWidth > 2.0F) {
            AnimDraw.fill(g, 32.0F + lineWidth - 10.0F, 42.4F, 10.0F, 1.6F,
                    AnimDraw.withAlpha(GREEN, 0.9F * a));
        }

        AnimDraw.brackets(g, 18.0F, 18.0F, 924.0F, 504.0F, 34.0F, 1.2F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.55F * a));
    }

    // ----------------------------------------------------------------- emblem

    private static void emblem(GuiGraphics g, float t) {
        float in = AnimDraw.smooth(1.05F, 1.75F, t);
        float flicker = t < 2.1F ? 0.4F + 0.6F * AnimDraw.hash((int) (t * 17.0F) + 3) : 1.0F;
        float a = in * Math.max(0.3F, flicker);
        if (a <= 0.001F) {
            return;
        }

        float breathe = 0.5F + 0.5F * AnimDraw.pulse(t, 3.0F, 0.0F);
        AnimDraw.glow(g, 480.0F, 200.0F, 390.0F + 26.0F * breathe,
                0.18F, 1.0F, 0.42F, (0.16F + 0.06F * breathe) * a);
        AnimDraw.glow(g, 480.0F, 200.0F, 150.0F, 1.0F, 0.2F, 0.18F, 0.08F * a);

        if (t > 1.9F) {
            AnimDraw.ringTicks(g, 480.0F, 200.0F, 234.0F, t * 2.6F,
                    0.35F, 1.0F, 0.55F, 0.24F * a);
            AnimDraw.ring(g, 480.0F, 200.0F, 300.0F, -t * 1.4F,
                    0.3F, 1.0F, 0.45F, 0.1F * a);
        }

        // opening ping
        float ping = (t - 0.95F) / 1.2F;
        if (ping >= 0.0F && ping < 1.0F) {
            float ease = AnimDraw.easeOutCubic(ping);
            AnimDraw.ring(g, 480.0F, 200.0F, 120.0F + ease * 310.0F, 0.0F,
                    0.4F, 1.0F, 0.5F, (1.0F - ease) * 0.28F);
        }

        // impact shockwaves
        for (int i = 0; i < 3; i++) {
            float start = 7.58F + i * 0.18F;
            float p = (t - start) / 1.15F;
            if (p >= 0.0F && p < 1.0F) {
                float ease = AnimDraw.easeOutCubic(p);
                AnimDraw.ring(g, 480.0F, 200.0F, 210.0F + ease * 440.0F, 0.0F,
                        1.0F, 0.32F, 0.25F, (1.0F - ease) * 0.55F);
            }
        }

        float hitAge = t - 7.62F;
        float hit = hitAge >= 0.0F && hitAge < 0.5F ? 1.0F - hitAge / 0.5F : 0.0F;
        float size = 198.0F * (1.0F + 0.05F * hit)
                * (1.0F + 0.006F * AnimDraw.pulse(t, 2.8F, 0.1F));

        AnimDraw.tex(g, AnimDraw.CI_EMBLEM, 480.0F - size * 0.5F + 2.6F, 200.0F - size * 0.5F,
                size, size, 512, 512, 0.12F, 1.0F, 0.35F, 0.3F * a);
        AnimDraw.tex(g, AnimDraw.CI_EMBLEM, 480.0F - size * 0.5F - 2.6F, 200.0F - size * 0.5F,
                size, size, 512, 512, 1.0F, 0.28F, 0.24F, 0.22F * a);
        AnimDraw.tex(g, AnimDraw.CI_EMBLEM, 480.0F - size * 0.5F, 200.0F - size * 0.5F,
                size, size, 512, 512, 1.0F, 1.0F, 1.0F, a);
        AnimDraw.glow(g, 480.0F, 200.0F, 64.0F, 1.0F, 0.2F, 0.18F, 0.12F * a);
    }

    // ----------------------------------------------------------------- titles

    private static void titles(GuiGraphics g, Font font, float t) {
        float out = 1.0F - AnimDraw.smooth(11.25F, 11.5F, t);
        String name = "CHAOS INSURGENCY";
        float nameAlpha = AnimDraw.smooth(1.5F, 1.8F, t) * out;
        int chars = AnimDraw.revealCount(name, t, 1.6F, 1.0F);
        if (nameAlpha > 0.001F) {
            float glitch = glitchAmount(t);
            if (glitch > 0.0F && chars >= name.length()) {
                g.pose().pushPose();
                g.pose().translate(2.4F * glitch, 0.0F, 0.0F);
                AnimDraw.tracked(g, font, name, 480.0F, 312.0F, 1.32F, 3.0F,
                        AnimDraw.withAlpha(RED, 0.4F * nameAlpha), chars, false);
                g.pose().popPose();
                g.pose().pushPose();
                g.pose().translate(-2.4F * glitch, 0.0F, 0.0F);
                AnimDraw.tracked(g, font, name, 480.0F, 312.0F, 1.32F, 3.0F,
                        AnimDraw.withAlpha(GREEN, 0.4F * nameAlpha), chars, false);
                g.pose().popPose();
            }
            AnimDraw.tracked(g, font, name, 480.0F, 312.0F, 1.32F, 3.0F,
                    AnimDraw.withAlpha(WHITE, nameAlpha), chars, false);

            if (chars < name.length()) {
                float width = AnimDraw.trackedWidth(font, name, 1.32F, 3.0F);
                float progress = AnimDraw.clamp01((t - 1.6F) / 1.0F);
                float x = 480.0F - width * 0.5F + progress * width;
                AnimDraw.fill(g, x, 309.0F, 1.2F, 17.0F,
                        AnimDraw.withAlpha(GREEN, 0.9F * nameAlpha));
                AnimDraw.glow(g, x, 317.0F, 22.0F, 0.35F, 1.0F, 0.5F, 0.25F * nameAlpha);
            }
        }

        float cnAlpha = AnimDraw.smooth(5.25F, 5.5F, t) * out;
        String cn = "突袭小组";
        int cnChars = AnimDraw.revealCount(cn, t, 5.35F, 1.2F);
        if (cnAlpha > 0.001F) {
            AnimDraw.tracked(g, font, cn, 480.0F, 336.0F, 3.0F, 5.0F,
                    AnimDraw.withAlpha(WHITE, cnAlpha), cnChars, true);

            float progress = AnimDraw.clamp01((t - 5.35F) / 1.2F);
            if (progress < 1.0F) {
                float width = AnimDraw.trackedWidth(font, cn, 3.0F, 5.0F);
                float x = 480.0F - width * 0.5F + progress * width;
                AnimDraw.fill(g, x, 331.0F, 2.0F, 39.0F,
                        AnimDraw.withAlpha(RED, 0.85F * cnAlpha));
                AnimDraw.glow(g, x, 350.0F, 50.0F, 1.0F, 0.2F, 0.15F, 0.28F * cnAlpha);
            }
        }

        float underline = AnimDraw.easeOutCubic(AnimDraw.clamp01((t - 5.6F) / 0.65F)) * out;
        AnimDraw.fill(g, 480.0F - 78.0F * underline, 372.0F, 156.0F * underline, 1.3F,
                AnimDraw.withAlpha(RED, 0.85F * cnAlpha));
        AnimDraw.fill(g, 480.0F - 78.0F * underline, 370.6F, 6.0F, 3.8F,
                AnimDraw.withAlpha(RED, 0.9F * cnAlpha));
        AnimDraw.fill(g, 480.0F + 72.0F * underline, 370.6F, 6.0F, 3.8F,
                AnimDraw.withAlpha(RED, 0.9F * cnAlpha));

        float subAlpha = AnimDraw.smooth(6.4F, 6.65F, t) * out;
        int subChars = AnimDraw.revealCount("RAID TEAM  //  CI-Δ9", t, 6.4F, 0.8F);
        if (subAlpha > 0.001F) {
            AnimDraw.tracked(g, font, "RAID TEAM  //  CI-Δ9", 480.0F, 384.0F, 0.85F, 3.2F,
                    AnimDraw.withAlpha(GREEN_DEEP, 0.95F * subAlpha), subChars, false);
        }
    }

    // ---------------------------------------------------------------- warning

    private static void warning(GuiGraphics g, Font font, float t) {
        float a = AnimDraw.smooth(3.0F, 3.45F, t) * (1.0F - AnimDraw.smooth(7.35F, 7.9F, t));
        if (a <= 0.001F) {
            return;
        }
        float y = 70.0F;
        float w = 740.0F;
        float h = 25.0F;
        // v1.6.4：警告条始终以画面中心为基准，不再从左侧滑入造成偏移。
        float x = (AnimDraw.W - w) * 0.5F;

        AnimDraw.fill(g, x, y, w, h, AnimDraw.rgba(3, 7, 5, 0.93F * a));
        // v1.6.7：警示条纹只在警告条内部滚动。按可见宽度裁切左右两端，
        // 避免第一块/最后一块纹理画到框外，造成整条警告条在水平方向漂移的错觉。
        int offset = (int) (-t * 34.0F) % 128;
        if (offset > 0) {
            offset -= 128;
        }
        for (int hx = offset; hx < (int) w; hx += 128) {
            int left = Math.max(0, hx);
            int right = Math.min((int) w, hx + 128);
            int visible = right - left;
            if (visible <= 0) {
                continue;
            }
            AnimDraw.texPart(g, AnimDraw.HAZARD, x + left, y, visible, h,
                    left - hx, 0, visible, 25, 128, 128, 1.0F, 0.14F, 0.11F, 0.9F * a);
        }
        AnimDraw.fill(g, x, y, w, 1.0F, AnimDraw.withAlpha(RED, 0.9F * a));
        AnimDraw.fill(g, x, y + h - 1.0F, w, 1.0F, AnimDraw.withAlpha(RED, 0.55F * a));

        String text = "WARNING  //  HOSTILE ELEMENT INBOUND";
        float scale = 0.8F;
        float textWidth = font.width(text) * scale;
        AnimDraw.fill(g, x + w * 0.5F - textWidth * 0.5F - 8.0F, y + 5.0F,
                textWidth + 16.0F, h - 10.0F, AnimDraw.rgba(0, 0, 0, 0.9F * a));
        AnimDraw.textCentered(g, font, text, x + w * 0.5F, y + 8.0F, scale,
                AnimDraw.withAlpha(WHITE, 0.97F * a), false);

        boolean on = ((int) (t * 4.0F)) % 2 == 0;
        AnimDraw.fill(g, x + 6.0F, y + 9.0F, 7.0F, 7.0F,
                AnimDraw.withAlpha(on ? RED : 0xFF4A0D0A, 0.9F * a));
        AnimDraw.fill(g, x + w - 13.0F, y + 9.0F, 7.0F, 7.0F,
                AnimDraw.withAlpha(on ? RED : 0xFF4A0D0A, 0.9F * a));
    }

    // ----------------------------------------------------------------- panels

    private static void panels(GuiGraphics g, Font font, float t) {
        float a = AnimDraw.smooth(3.5F, 3.9F, t) * (1.0F - AnimDraw.smooth(11.2F, 11.5F, t));
        if (a <= 0.001F) {
            return;
        }
        float slide = AnimDraw.easeOutCubic(AnimDraw.clamp01((t - 3.5F) / 0.6F));
        float lx = 26.0F - (1.0F - slide) * 46.0F;
        float rx = 722.0F + (1.0F - slide) * 46.0F;

        panel(g, lx, 252.0F, 212.0F, 102.0F, a);
        AnimDraw.text(g, font, "// UNIT TELEMETRY", lx + 10.0F, 259.0F, 0.56F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.9F * a), false);

        String[][] rows = {
                {"UNIT", "CI-Δ9"},
                {"STRENGTH", "08"},
                {"INSERTION", "AIRBORNE"},
                {"STATUS", "ACTIVE"}
        };
        for (int i = 0; i < rows.length; i++) {
            float lineY = 275.0F + i * 15.0F;
            AnimDraw.text(g, font, rows[i][0], lx + 10.0F, lineY, 0.66F,
                    AnimDraw.withAlpha(GREEN_DEEP, 0.85F * a), false);
            int shown = (int) Math.ceil(AnimDraw.clamp01((t - 3.8F - i * 0.16F) / 0.3F)
                    * rows[i][1].length());
            if (shown > 0) {
                AnimDraw.text(g, font, rows[i][1].substring(0, shown), lx + 100.0F, lineY, 0.66F,
                        AnimDraw.withAlpha(WHITE, 0.95F * a), false);
            }
        }
        AnimDraw.fill(g, lx + 10.0F, 343.0F, 192.0F, 1.0F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.25F * a));

        panel(g, rx, 252.0F, 212.0F, 102.0F, a);
        AnimDraw.text(g, font, "// THREAT ASSESSMENT", rx + 10.0F, 259.0F, 0.56F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.9F * a), false);
        AnimDraw.text(g, font, "THREAT INDEX", rx + 10.0F, 275.0F, 0.66F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.85F * a), false);
        AnimDraw.textRight(g, font, "9.4 / 10", rx + 202.0F, 275.0F, 0.72F,
                AnimDraw.withAlpha(RED, 0.95F * a), false);

        int lit = (int) Math.ceil(AnimDraw.clamp01((t - 4.15F) / 0.75F) * 10.0F);
        for (int i = 0; i < 10; i++) {
            float bx = rx + 10.0F + i * 18.6F;
            boolean on = i < lit;
            boolean flick = i == lit - 1 && ((int) (t * 9.0F)) % 3 == 0;
            AnimDraw.fill(g, bx, 292.0F, 15.0F, 6.0F,
                    AnimDraw.withAlpha(on ? (flick ? WHITE : RED) : 0xFF1C3A24, on ? 0.9F * a : 0.55F * a));
        }

        boolean blink = ((int) (t * 2.6F)) % 2 == 0;
        AnimDraw.text(g, font, "RAID ELEMENT", rx + 10.0F, 316.0F, 0.66F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.85F * a), false);
        AnimDraw.text(g, font, "CONFIRMED", rx + 104.0F, 316.0F, 0.72F,
                AnimDraw.withAlpha(blink ? RED : WHITE, 0.9F * a), false);
        AnimDraw.fill(g, rx + 10.0F, 343.0F, 192.0F, 1.0F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.25F * a));
    }

    private static void panel(GuiGraphics g, float x, float y, float w, float h, float a) {
        AnimDraw.fill(g, x, y, w, h, AnimDraw.rgba(3, 10, 6, 0.62F * a));
        AnimDraw.fillGradient(g, x, y, w, h, AnimDraw.rgba(12, 34, 21, 0.18F * a),
                AnimDraw.rgba(2, 8, 4, 0.34F * a));
        AnimDraw.fill(g, x, y, w, 1.0F, AnimDraw.withAlpha(GREEN_DEEP, 0.6F * a));
        AnimDraw.fill(g, x, y + h - 1.0F, w, 1.0F, AnimDraw.withAlpha(GREEN_DEEP, 0.35F * a));
        AnimDraw.fill(g, x, y, 2.2F, h, AnimDraw.withAlpha(GREEN, 0.85F * a));
        AnimDraw.fill(g, x + w - 1.0F, y, 1.0F, h, AnimDraw.withAlpha(GREEN_DEEP, 0.25F * a));
    }

    // ------------------------------------------------------------------ radar

    private static void radar(GuiGraphics g, float t) {
        float a = AnimDraw.smooth(4.3F, 4.9F, t) * (1.0F - AnimDraw.smooth(11.2F, 11.5F, t));
        if (a <= 0.001F) {
            return;
        }
        float cx = 826.0F;
        float cy = 446.0F;
        AnimDraw.radar(g, cx, cy, 112.0F, 0.25F, 1.0F, 0.5F, 0.55F * a);

        float angle = t * 52.0F;
        for (int i = 0; i < 8; i++) {
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0.0F);
            g.pose().mulPose(Axis.ZP.rotationDegrees(angle - i * 2.0F));
            AnimDraw.fill(g, 0.0F, -0.7F, 52.0F, 1.4F,
                    AnimDraw.withAlpha(GREEN, 0.26F * (1.0F - i / 8.0F) * a));
            g.pose().popPose();
        }

        blip(g, cx, cy, 26.0F, 128.0F, 4.0F + 4.0F * AnimDraw.pulse(t, 1.4F, 0.3F), a, GREEN);
        blip(g, cx, cy, 35.0F, 232.0F, 3.8F + 4.2F * AnimDraw.pulse(t, 1.9F, 0.7F), a, GREEN);
        blip(g, cx, cy, 41.0F, 318.0F, 3.6F + 3.4F * AnimDraw.pulse(t, 1.6F, 0.1F), a, RED);

        AnimDraw.textCentered(g, Minecraft.getInstance().font, "SCAN 360°", cx, 504.0F, 0.5F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.75F * a), false);
    }

    private static void blip(GuiGraphics g, float cx, float cy, float radius, float angle,
                             float size, float a, int color) {
        float rad = (float) Math.toRadians(angle);
        float x = cx + (float) Math.cos(rad) * radius;
        float y = cy + (float) Math.sin(rad) * radius;
        AnimDraw.fill(g, x - size * 0.5F, y - size * 0.5F, size, size,
                AnimDraw.withAlpha(color, 0.85F * a));
        AnimDraw.glow(g, x, y, size * 4.0F, (color >> 16 & 255) / 255.0F,
                (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, 0.35F * a);
    }

    // ----------------------------------------------------------------- footer

    private static void footer(GuiGraphics g, Font font, float t) {
        float out = 1.0F - AnimDraw.smooth(11.2F, 11.5F, t);
        strip(g, font, t, out);
        float a = AnimDraw.smooth(8.45F, 8.9F, t) * out;
        if (a > 0.001F) {
            AnimDraw.textCentered(g, font, "“以混乱之名，重写秩序。”", 480.0F, 490.0F, 0.86F,
                    AnimDraw.withAlpha(WHITE, 0.86F * a), false);
            AnimDraw.textCentered(g, font, "CHAOS  IS  ORDER  —  ORDER  IS  CHAOS", 480.0F, 505.0F,
                    0.5F, AnimDraw.withAlpha(GREEN_DEEP, 0.8F * a), false);
        }

        float tag = AnimDraw.smooth(1.1F, 1.5F, t) * out;
        if (tag > 0.001F) {
            AnimDraw.text(g, font, "CI // RAID CELL", 32.0F, 510.0F, 0.55F,
                    AnimDraw.withAlpha(GREEN_DEEP, 0.8F * tag), false);
            AnimDraw.textRight(g, font, "UPLINK 87%", 928.0F, 510.0F, 0.55F,
                    AnimDraw.withAlpha(GREEN_DEEP, 0.8F * tag), false);

            float progress = AnimDraw.clamp01(t / 12.0F);
            AnimDraw.fill(g, 32.0F, 527.0F, 896.0F, 1.2F,
                    AnimDraw.withAlpha(GREEN_DEEP, 0.18F * tag));
            AnimDraw.fill(g, 32.0F, 527.0F, 896.0F * progress, 1.2F,
                    AnimDraw.withAlpha(GREEN, 0.7F * tag));
        }
    }

    private static void strip(GuiGraphics g, Font font, float t, float out) {
        float a = AnimDraw.smooth(8.15F, 8.55F, t) * out;
        if (a <= 0.001F) {
            return;
        }
        float x = 220.0F;
        float y = 430.0F;
        float w = 520.0F;
        float h = 44.0F;
        AnimDraw.fill(g, x, y, w, 0.8F, AnimDraw.withAlpha(GREEN_DEEP, 0.4F * a));
        AnimDraw.fill(g, x, y + h, w, 0.8F, AnimDraw.withAlpha(GREEN_DEEP, 0.4F * a));
        AnimDraw.fill(g, x + w / 3.0F, y + 8.0F, 0.7F, h - 16.0F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.22F * a));
        AnimDraw.fill(g, x + w * 2.0F / 3.0F, y + 8.0F, 0.7F, h - 16.0F,
                AnimDraw.withAlpha(GREEN_DEEP, 0.22F * a));

        String[][] cells = {
                {"INSERTION", "00:06.40"},
                {"BREACH", "00:02.15"},
                {"EXFIL", "--:--"}
        };
        for (int i = 0; i < cells.length; i++) {
            float cx = x + w * (i + 0.5F) / 3.0F;
            AnimDraw.textCentered(g, font, cells[i][0], cx, y + 7.0F, 0.55F,
                    AnimDraw.withAlpha(GREEN_DEEP, 0.85F * a), false);
            AnimDraw.textCentered(g, font, cells[i][1], cx, y + 20.0F, 0.75F,
                    AnimDraw.withAlpha(i == 2 ? GREEN_DEEP : WHITE, (i == 2 ? 0.55F : 0.9F) * a), true);
        }
    }

    // ------------------------------------------------------------------- post

    private static void post(GuiGraphics g, float t) {
        AnimDraw.vignette(g, 0.82F);
        AnimDraw.scanlines(g, 0x0D000000, 4);

        // CRT power-on: black shutters retract, revealing the card.
        float open = AnimDraw.easeOutQuint(AnimDraw.clamp01((t - 0.85F) / 0.55F));
        if (open < 1.0F) {
            float bar = 270.0F * (1.0F - open);
            AnimDraw.fill(g, 0.0F, 0.0F, AnimDraw.W, bar, INK);
            AnimDraw.fill(g, 0.0F, AnimDraw.H - bar, AnimDraw.W, bar, INK);
        }

        float noise = 0.035F;
        if (t < 0.58F) {
            noise = Math.max(noise, 0.62F * (1.0F - AnimDraw.smooth(0.26F, 0.58F, t)));
        }
        noise = Math.max(noise, 0.5F * burst(t, 11.18F, 11.42F));
        AnimDraw.noise(g, noise, t * 120.0F, t * 66.0F, 0.35F, 1.0F, 0.5F);

        if (t < 0.55F) {
            int frame = (int) (t * 50.0F);
            for (int i = 0; i < 7; i++) {
                float y = AnimDraw.hash(frame * 17 + i) * 540.0F;
                float x = AnimDraw.hash(frame * 31 + i * 7) * 800.0F;
                float w = 60.0F + AnimDraw.hash(frame * 47 + i) * 300.0F;
                AnimDraw.fill(g, x, y, w, 1.0F,
                        AnimDraw.withAlpha(WHITE, 0.25F + 0.4F * AnimDraw.hash(frame + i)));
            }
        }

        glitchBars(g, t);

        AnimDraw.flash(g, t, 0.0F, 0.16F, 0xFFDFFFE6, 0.85F);
        AnimDraw.flash(g, t, 7.6F, 0.3F, 0xFFFFFFFF, 0.9F);
        AnimDraw.flash(g, t, 9.9F, 0.18F, 0xFF7CFF9E, 0.18F);

        float fade = AnimDraw.smooth(11.4F, 11.95F, t);
        if (fade > 0.001F) {
            AnimDraw.fill(g, 0.0F, 0.0F, AnimDraw.W, AnimDraw.H,
                    AnimDraw.rgba(1, 3, 2, fade));
            float line = 1.0F - AnimDraw.smooth(11.4F, 11.7F, t);
            AnimDraw.fill(g, 0.0F, 269.0F, AnimDraw.W, 2.0F,
                    AnimDraw.withAlpha(GREEN, 0.7F * line));
        }
    }

    private static void glitchBars(GuiGraphics g, float t) {
        float k = Math.max(burst(t, 2.05F, 2.4F),
                Math.max(burst(t, 7.55F, 7.9F), burst(t, 10.94F, 11.16F)));
        if (k <= 0.0F) {
            return;
        }
        int frame = (int) (t * 24.0F);
        for (int i = 0; i < 4; i++) {
            float y = AnimDraw.hash(frame * 19 + i * 3) * 520.0F;
            float h = 1.5F + AnimDraw.hash(frame * 23 + i) * 7.0F;
            float x = AnimDraw.hash(frame * 29 + i * 5) * 640.0F;
            float w = 80.0F + AnimDraw.hash(frame * 37 + i) * 280.0F;
            AnimDraw.fill(g, x, y, w, h, AnimDraw.rgba(0, 0, 0, 0.55F * k));
            AnimDraw.fill(g, x, y, w, 1.0F, AnimDraw.withAlpha(GREEN, 0.5F * k));
            AnimDraw.fill(g, x + 12.0F, y + h - 1.0F, w - 12.0F, 1.0F,
                    AnimDraw.withAlpha(RED, 0.4F * k));
        }
    }

    private static float glitchAmount(float t) {
        return Math.max(burst(t, 2.05F, 2.4F),
                Math.max(burst(t, 7.55F, 7.95F), burst(t, 10.9F, 11.2F)));
    }

    private static float burst(float t, float start, float end) {
        if (t < start || t >= end) {
            return 0.0F;
        }
        return 0.55F + 0.45F * AnimDraw.hash((int) (t * 24.0F) + 7);
    }
}
