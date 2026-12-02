package com.rx.skills.client;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The Global Occult Coalition strike team — 12 second holographic mandate card.
 * Same 960 x 540 virtual canvas as the Chaos cinematic.
 */
public final class GocAnimation {

    private static final int CYAN = 0xFF8FD8FF;
    private static final int CYAN_DEEP = 0xFF3F7FA8;
    private static final int WHITE = 0xFFEDF8FF;
    private static final int BLUE = 0xFF54A6D8;
    private static final int INK = 0xFF02060B;

    private GocAnimation() {
    }

    public static void render(GuiGraphics g, float t) {
        Font font = Minecraft.getInstance().font;
        float boot = AnimDraw.smooth(0.35F, 1.3F, t);

        AnimDraw.fillGradient(g, 0.0F, 0.0F, AnimDraw.W, AnimDraw.H,
                AnimDraw.rgba(6, 17, 28, 1.0F), AnimDraw.rgba(1, 4, 8, 1.0F));
        AnimDraw.grid(g, 0.055F * boot, 0.45F, 0.75F, 1.0F);
        AnimDraw.glow(g, 480.0F, 430.0F, 780.0F, 0.25F, 0.6F, 0.9F, 0.06F * boot);

        particles(g, t);

        float shakeAge = t - 7.56F;
        float shake = shakeAge >= 0.0F && shakeAge < 0.75F
                ? 5.0F * (1.0F - shakeAge / 0.75F) * (1.0F - shakeAge / 0.75F) : 0.0F;
        int shakeX = (int) ((AnimDraw.hash((int) (t * 70.0F) + 17) - 0.5F) * 2.0F * shake);
        int shakeY = (int) ((AnimDraw.hash((int) (t * 70.0F) + 41) - 0.5F) * 2.0F * shake);

        g.pose().pushPose();
        g.pose().translate(shakeX, shakeY, 0.0F);

        header(g, font, t);
        emblem(g, t);
        titles(g, font, t);
        panels(g, font, t);
        footer(g, font, t);

        g.pose().popPose();

        post(g, t);
    }

    // ------------------------------------------------------------------ header

    private static void header(GuiGraphics g, Font font, float t) {
        float a = AnimDraw.smooth(0.5F, 0.95F, t) * (1.0F - AnimDraw.smooth(11.2F, 11.5F, t));
        if (a <= 0.001F) {
            return;
        }
        AnimDraw.fill(g, 32.0F, 23.0F, 3.2F, 3.2F, AnimDraw.withAlpha(CYAN, 0.9F * a));
        AnimDraw.text(g, font, "G.O.C. // OCCULT OPERATIONS", 40.0F, 20.0F, 0.68F,
                AnimDraw.withAlpha(CYAN, 0.85F * a), false);
        AnimDraw.textRight(g, font, "CLEARANCE Ω-4", 928.0F, 20.0F, 0.68F,
                AnimDraw.withAlpha(CYAN_DEEP, 0.9F * a), false);

        String name = "THE GLOBAL OCCULT COALITION";
        float nameAlpha = AnimDraw.smooth(1.15F, 1.55F, t) * (1.0F - AnimDraw.smooth(11.2F, 11.5F, t));
        int chars = AnimDraw.revealCount(name, t, 1.2F, 1.3F);
        if (nameAlpha > 0.001F) {
            AnimDraw.tracked(g, font, name, 480.0F, 33.0F, 1.0F, 3.2F,
                    AnimDraw.withAlpha(WHITE, nameAlpha), chars, false);
            if (chars < name.length()) {
                float width = AnimDraw.trackedWidth(font, name, 1.0F, 3.2F);
                float progress = AnimDraw.clamp01((t - 1.2F) / 1.3F);
                float x = 480.0F - width * 0.5F + progress * width;
                AnimDraw.fill(g, x, 30.0F, 1.1F, 14.0F,
                        AnimDraw.withAlpha(CYAN, 0.9F * nameAlpha));
            }
        }

        float subAlpha = AnimDraw.smooth(2.2F, 2.6F, t) * (1.0F - AnimDraw.smooth(11.2F, 11.5F, t));
        if (subAlpha > 0.001F) {
            AnimDraw.tracked(g, font, "STRIKE DIRECTORATE  //  12TH TASK FORCE", 480.0F, 48.0F,
                    0.55F, 2.2F, AnimDraw.withAlpha(CYAN_DEEP, 0.95F * subAlpha), 999, false);
        }

        float lineWidth = 896.0F * AnimDraw.easeOutCubic(AnimDraw.clamp01((t - 0.85F) / 1.2F));
        AnimDraw.fill(g, 32.0F, 62.0F, lineWidth, 0.7F,
                AnimDraw.withAlpha(CYAN_DEEP, 0.5F * a));
        if (lineWidth > 2.0F) {
            AnimDraw.fill(g, 32.0F + lineWidth - 10.0F, 61.4F, 10.0F, 1.6F,
                    AnimDraw.withAlpha(CYAN, 0.85F * a));
        }

        AnimDraw.brackets(g, 18.0F, 18.0F, 924.0F, 504.0F, 34.0F, 1.1F,
                AnimDraw.withAlpha(CYAN_DEEP, 0.42F * a));
    }

    // ----------------------------------------------------------------- emblem

    private static void emblem(GuiGraphics g, float t) {
        float in = AnimDraw.smooth(1.0F, 2.05F, t);
        float flicker = t < 2.3F ? 0.55F + 0.45F * AnimDraw.hash((int) (t * 14.0F) + 9) : 1.0F;
        float a = in * Math.max(0.4F, flicker);
        if (a <= 0.001F) {
            return;
        }

        float breathe = 0.5F + 0.5F * AnimDraw.pulse(t, 3.4F, 0.0F);
        AnimDraw.glow(g, 480.0F, 208.0F, 360.0F + 24.0F * breathe,
                0.35F, 0.75F, 1.0F, (0.14F + 0.05F * breathe) * a);
        AnimDraw.glow(g, 480.0F, 208.0F, 190.0F, 0.55F, 0.85F, 1.0F, 0.07F * a);

        if (t > 1.2F) {
            AnimDraw.ringTicks(g, 480.0F, 208.0F, 322.0F, t * 3.2F,
                    0.45F, 0.8F, 1.0F, 0.24F * a);
            AnimDraw.ring(g, 480.0F, 208.0F, 284.0F, -t * 1.9F,
                    0.45F, 0.8F, 1.0F, 0.22F * a);
            AnimDraw.ring(g, 480.0F, 208.0F, 248.0F, t * 0.9F,
                    0.5F, 0.85F, 1.0F, 0.1F * a);
        }

        // targeting frame closes in
        float close = AnimDraw.easeOutCubic(AnimDraw.clamp01((t - 3.7F) / 1.5F));
        float half = 164.0F - 46.0F * close;
        AnimDraw.brackets(g, 480.0F - half, 208.0F - half, half * 2.0F, half * 2.0F,
                22.0F, 1.0F, AnimDraw.withAlpha(CYAN, 0.55F * a));

        // lock squares
        if (t > 5.0F) {
            float lock = AnimDraw.easeOutCubic(AnimDraw.clamp01((t - 5.0F) / 0.9F));
            float radius = 152.0F - 30.0F * lock;
            float blink = 0.5F + 0.5F * AnimDraw.pulse(t, 0.9F, 0.0F);
            for (int i = 0; i < 4; i++) {
                double angle = Math.toRadians(45.0 + i * 90.0);
                float x = 480.0F + (float) Math.cos(angle) * radius;
                float y = 208.0F + (float) Math.sin(angle) * radius;
                AnimDraw.fill(g, x - 2.6F, y - 2.6F, 5.2F, 5.2F,
                        AnimDraw.withAlpha(CYAN, (0.45F + 0.45F * blink) * a));
            }
        }

        // scan line across the emblem
        float scan = (t - 5.0F) / 1.45F;
        if (scan >= 0.0F && scan < 1.0F) {
            float y = 118.0F + scan * 186.0F;
            AnimDraw.fill(g, 392.0F, y, 176.0F, 1.2F,
                    AnimDraw.withAlpha(WHITE, 0.85F * (1.0F - scan * 0.35F)));
            AnimDraw.glow(g, 480.0F, y, 240.0F, 0.5F, 0.85F, 1.0F, 0.2F * (1.0F - scan));
        }

        // impact shockwaves
        for (int i = 0; i < 3; i++) {
            float start = 7.54F + i * 0.17F;
            float p = (t - start) / 1.1F;
            if (p >= 0.0F && p < 1.0F) {
                float ease = AnimDraw.easeOutCubic(p);
                AnimDraw.ring(g, 480.0F, 208.0F, 206.0F + ease * 430.0F, 0.0F,
                        0.45F, 0.8F, 1.0F, (1.0F - ease) * 0.5F);
            }
        }

        float hitAge = t - 7.56F;
        float hit = hitAge >= 0.0F && hitAge < 0.5F ? 1.0F - hitAge / 0.5F : 0.0F;
        float size = 192.0F * (1.0F + 0.045F * hit)
                * (1.0F + 0.005F * AnimDraw.pulse(t, 3.1F, 0.2F));

        AnimDraw.tex(g, AnimDraw.GOC_EMBLEM, 480.0F - size * 0.5F + 2.2F,
                208.0F - size * 0.5F, size, size, 512, 512,
                0.45F, 0.8F, 1.0F, 0.22F * a);
        AnimDraw.tex(g, AnimDraw.GOC_EMBLEM, 480.0F - size * 0.5F - 2.2F,
                208.0F - size * 0.5F, size, size, 512, 512,
                1.0F, 0.55F, 0.45F, 0.12F * a);
        AnimDraw.tex(g, AnimDraw.GOC_EMBLEM, 480.0F - size * 0.5F, 208.0F - size * 0.5F,
                size, size, 512, 512, 1.0F, 1.0F, 1.0F, a);
    }

    // ----------------------------------------------------------------- titles

    private static void titles(GuiGraphics g, Font font, float t) {
        float out = 1.0F - AnimDraw.smooth(11.2F, 11.5F, t);
        float tagAlpha = AnimDraw.smooth(4.9F, 5.2F, t) * out;
        if (tagAlpha > 0.001F) {
            AnimDraw.tracked(g, font, "AUTHORIZED  HOSTILE  ACTION", 480.0F, 322.0F,
                    0.55F, 2.6F, AnimDraw.withAlpha(CYAN_DEEP, 0.9F * tagAlpha), 999, false);
        }

        float cnAlpha = AnimDraw.smooth(5.15F, 5.45F, t) * out;
        String cn = "攻击小组";
        int cnChars = AnimDraw.revealCount(cn, t, 5.2F, 1.2F);
        if (cnAlpha > 0.001F) {
            AnimDraw.tracked(g, font, cn, 480.0F, 336.0F, 3.0F, 5.0F,
                    AnimDraw.withAlpha(WHITE, cnAlpha), cnChars, true);

            float progress = AnimDraw.clamp01((t - 5.2F) / 1.2F);
            if (progress < 1.0F) {
                float width = AnimDraw.trackedWidth(font, cn, 3.0F, 5.0F);
                float x = 480.0F - width * 0.5F + progress * width;
                AnimDraw.fill(g, x, 331.0F, 1.6F, 39.0F,
                        AnimDraw.withAlpha(CYAN, 0.9F * cnAlpha));
                AnimDraw.glow(g, x, 350.0F, 46.0F, 0.5F, 0.85F, 1.0F, 0.3F * cnAlpha);
            }
        }

        float underline = AnimDraw.easeOutCubic(AnimDraw.clamp01((t - 5.5F) / 0.7F)) * out;
        AnimDraw.fill(g, 480.0F - 80.0F * underline, 373.0F, 160.0F * underline, 1.2F,
                AnimDraw.withAlpha(CYAN, 0.8F * cnAlpha));
        AnimDraw.fill(g, 480.0F - 80.0F * underline, 371.2F, 5.0F, 4.0F,
                AnimDraw.withAlpha(CYAN, 0.9F * cnAlpha));
        AnimDraw.fill(g, 480.0F + 75.0F * underline, 371.2F, 5.0F, 4.0F,
                AnimDraw.withAlpha(CYAN, 0.9F * cnAlpha));

        float subAlpha = AnimDraw.smooth(6.3F, 6.6F, t) * out;
        int subChars = AnimDraw.revealCount("STRIKE TEAM  //  G.O.C.", t, 6.3F, 0.85F);
        if (subAlpha > 0.001F) {
            AnimDraw.tracked(g, font, "STRIKE TEAM  //  G.O.C.", 480.0F, 384.0F, 0.85F, 3.2F,
                    AnimDraw.withAlpha(CYAN_DEEP, 0.95F * subAlpha), subChars, false);
        }
    }

    // ----------------------------------------------------------------- panels

    private static void panels(GuiGraphics g, Font font, float t) {
        float a = AnimDraw.smooth(3.0F, 3.45F, t) * (1.0F - AnimDraw.smooth(11.2F, 11.5F, t));
        if (a <= 0.001F) {
            return;
        }
        float slide = AnimDraw.easeOutCubic(AnimDraw.clamp01((t - 3.0F) / 0.65F));
        float lx = 26.0F - (1.0F - slide) * 46.0F;
        float rx = 722.0F + (1.0F - slide) * 46.0F;

        panel(g, lx, 252.0F, 212.0F, 102.0F, a);
        AnimDraw.text(g, font, "// OPERATIONS", lx + 10.0F, 259.0F, 0.56F,
                AnimDraw.withAlpha(CYAN_DEEP, 0.95F * a), false);

        String[][] rows = {
                {"DIRECTORATE", "IV / PHYSICS"},
                {"ASSET", "06 OPERATIVES"},
                {"MANDATE", "PROTECT HUMANITY"}
        };
        for (int i = 0; i < rows.length; i++) {
            float lineY = 277.0F + i * 18.0F;
            AnimDraw.text(g, font, rows[i][0], lx + 10.0F, lineY, 0.66F,
                    AnimDraw.withAlpha(CYAN_DEEP, 0.9F * a), false);
            int shown = (int) Math.ceil(AnimDraw.clamp01((t - 3.3F - i * 0.17F) / 0.32F)
                    * rows[i][1].length());
            if (shown > 0) {
                AnimDraw.text(g, font, rows[i][1].substring(0, shown), lx + 108.0F, lineY, 0.66F,
                        AnimDraw.withAlpha(WHITE, 0.95F * a), false);
            }
        }
        AnimDraw.fill(g, lx + 10.0F, 343.0F, 192.0F, 1.0F,
                AnimDraw.withAlpha(CYAN_DEEP, 0.25F * a));

        panel(g, rx, 252.0F, 212.0F, 102.0F, a);
        AnimDraw.text(g, font, "// TARGET DOSSIER", rx + 10.0F, 259.0F, 0.56F,
                AnimDraw.withAlpha(CYAN_DEEP, 0.95F * a), false);

        String[][] target = {
                {"THREAT CLASS", "IV"},
                {"DESIGNATION", "12-A"},
                {"CONTAINMENT", "ARMED"}
        };
        for (int i = 0; i < target.length; i++) {
            float lineY = 277.0F + i * 18.0F;
            AnimDraw.text(g, font, target[i][0], rx + 10.0F, lineY, 0.66F,
                    AnimDraw.withAlpha(CYAN_DEEP, 0.9F * a), false);
            int shown = (int) Math.ceil(AnimDraw.clamp01((t - 3.45F - i * 0.17F) / 0.3F)
                    * target[i][1].length());
            if (shown > 0) {
                boolean alarm = i == 2 && ((int) (t * 3.0F)) % 2 == 0;
                AnimDraw.text(g, font, target[i][1].substring(0, shown), rx + 108.0F, lineY, 0.66F,
                        AnimDraw.withAlpha(alarm ? CYAN : WHITE, 0.95F * a), false);
            }
        }
        AnimDraw.fill(g, rx + 10.0F, 343.0F, 192.0F, 1.0F,
                AnimDraw.withAlpha(CYAN_DEEP, 0.25F * a));
    }

    private static void panel(GuiGraphics g, float x, float y, float w, float h, float a) {
        AnimDraw.fill(g, x, y, w, h, AnimDraw.rgba(4, 12, 20, 0.6F * a));
        AnimDraw.fillGradient(g, x, y, w, h, AnimDraw.rgba(18, 44, 66, 0.2F * a),
                AnimDraw.rgba(2, 7, 12, 0.32F * a));
        AnimDraw.fill(g, x, y, w, 1.0F, AnimDraw.withAlpha(CYAN_DEEP, 0.55F * a));
        AnimDraw.fill(g, x, y + h - 1.0F, w, 1.0F, AnimDraw.withAlpha(CYAN_DEEP, 0.3F * a));
        AnimDraw.fill(g, x, y, 2.2F, h, AnimDraw.withAlpha(CYAN, 0.8F * a));
        AnimDraw.fill(g, x + w - 1.0F, y, 1.0F, h, AnimDraw.withAlpha(CYAN_DEEP, 0.22F * a));
    }

    // --------------------------------------------------------------- particles

    private static void particles(GuiGraphics g, float t) {
        float a = AnimDraw.smooth(2.2F, 3.0F, t) * (1.0F - AnimDraw.smooth(11.2F, 11.5F, t));
        if (a <= 0.001F) {
            return;
        }
        for (int i = 0; i < 30; i++) {
            float seed = AnimDraw.hash(i * 13 + 1);
            float x = seed * 960.0F;
            float speed = 7.0F + AnimDraw.hash(i * 7 + 3) * 22.0F;
            float y = 540.0F - ((t * speed + seed * 540.0F + AnimDraw.hash(i * 5) * 220.0F) % 540.0F);
            float twinkle = 0.35F + 0.65F * AnimDraw.pulse(t, 1.1F + seed * 2.0F, seed * 3.0F);
            float size = 1.2F + seed * 1.8F;
            AnimDraw.fill(g, x, y, size, size,
                    AnimDraw.withAlpha(CYAN, (0.12F + 0.26F * twinkle) * a));
        }
    }

    // ----------------------------------------------------------------- footer

    private static void footer(GuiGraphics g, Font font, float t) {
        float out = 1.0F - AnimDraw.smooth(11.2F, 11.5F, t);
        strip(g, font, t, out);
        float a = AnimDraw.smooth(8.6F, 9.0F, t) * out;
        if (a > 0.001F) {
            AnimDraw.textCentered(g, font, "PROTECT  ·  CONTAIN  ·  LIQUIDATE", 480.0F, 490.0F,
                    0.78F, AnimDraw.withAlpha(WHITE, 0.86F * a), false);
            AnimDraw.textCentered(g, font, "HUMANITY  FIRST  —  THE  VEIL  HOLDS", 480.0F, 505.0F,
                    0.5F, AnimDraw.withAlpha(CYAN_DEEP, 0.8F * a), false);
        }

        float tag = AnimDraw.smooth(1.0F, 1.45F, t) * out;
        if (tag > 0.001F) {
            AnimDraw.text(g, font, "G.O.C. // STRIKE TEAM", 32.0F, 510.0F, 0.55F,
                    AnimDraw.withAlpha(CYAN_DEEP, 0.8F * tag), false);
            AnimDraw.textRight(g, font, "MANDATE Ω-4", 928.0F, 510.0F, 0.55F,
                    AnimDraw.withAlpha(CYAN_DEEP, 0.8F * tag), false);

            float progress = AnimDraw.clamp01(t / 12.0F);
            AnimDraw.fill(g, 32.0F, 527.0F, 896.0F, 1.2F,
                    AnimDraw.withAlpha(CYAN_DEEP, 0.16F * tag));
            AnimDraw.fill(g, 32.0F, 527.0F, 896.0F * progress, 1.2F,
                    AnimDraw.withAlpha(CYAN, 0.65F * tag));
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
        AnimDraw.fill(g, x, y, w, 0.8F, AnimDraw.withAlpha(CYAN_DEEP, 0.4F * a));
        AnimDraw.fill(g, x, y + h, w, 0.8F, AnimDraw.withAlpha(CYAN_DEEP, 0.4F * a));
        AnimDraw.fill(g, x + w / 3.0F, y + 8.0F, 0.7F, h - 16.0F,
                AnimDraw.withAlpha(CYAN_DEEP, 0.22F * a));
        AnimDraw.fill(g, x + w * 2.0F / 3.0F, y + 8.0F, 0.7F, h - 16.0F,
                AnimDraw.withAlpha(CYAN_DEEP, 0.22F * a));

        String[][] cells = {
                {"MANDATE", "Ω-4"},
                {"CONTAINMENT", "ARMED"},
                {"EXTRACTION", "STANDBY"}
        };
        for (int i = 0; i < cells.length; i++) {
            float cx = x + w * (i + 0.5F) / 3.0F;
            AnimDraw.textCentered(g, font, cells[i][0], cx, y + 7.0F, 0.55F,
                    AnimDraw.withAlpha(CYAN_DEEP, 0.85F * a), false);
            AnimDraw.textCentered(g, font, cells[i][1], cx, y + 20.0F, 0.75F,
                    AnimDraw.withAlpha(WHITE, 0.9F * a), true);
        }
    }

    // ------------------------------------------------------------------- post

    private static void post(GuiGraphics g, float t) {
        AnimDraw.vignette(g, 0.72F);
        AnimDraw.scanlines(g, 0x08000000, 4);

        // holographic boot sweep
        float sweep = (t - 0.2F) / 0.75F;
        if (sweep >= 0.0F && sweep < 1.0F) {
            float y = AnimDraw.easeOutCubic(sweep) * 540.0F;
            AnimDraw.fill(g, 0.0F, y, AnimDraw.W, 1.4F,
                    AnimDraw.withAlpha(CYAN, 0.55F * (1.0F - sweep)));
            AnimDraw.glow(g, 480.0F, y, 900.0F, 0.4F, 0.8F, 1.0F, 0.12F * (1.0F - sweep));
        }

        AnimDraw.noise(g, 0.025F, t * 60.0F, t * 32.0F, 0.5F, 0.8F, 1.0F);

        AnimDraw.flash(g, t, 0.0F, 0.22F, 0xFFDCEEFF, 0.65F);
        AnimDraw.flash(g, t, 7.55F, 0.3F, 0xFFD8F0FF, 0.82F);
        AnimDraw.flash(g, t, 11.18F, 0.2F, 0xFFBFE8FF, 0.22F);

        float fade = AnimDraw.smooth(11.35F, 11.95F, t);
        if (fade > 0.001F) {
            AnimDraw.fill(g, 0.0F, 0.0F, AnimDraw.W, AnimDraw.H,
                    AnimDraw.rgba(1, 4, 8, fade));
            float line = 1.0F - AnimDraw.smooth(11.35F, 11.65F, t);
            AnimDraw.fill(g, 0.0F, 269.0F, AnimDraw.W, 1.6F,
                    AnimDraw.withAlpha(CYAN, 0.65F * line));
        }
    }
}
