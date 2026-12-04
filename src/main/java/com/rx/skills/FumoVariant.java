package com.rx.skills;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Fumo 摆件变体（v1.7.6 新增）。
 * <p>
 * 七个变体来自 Steam 创意工坊 2242232335「Fumos」的 Source 模型，反编译为
 * Bedrock 1.16 {@code poly_mesh} 自由网格（1:1 三角面，未减面），由本模组
 * 自带的 poly_mesh 渲染器直接绘制。每个变体注册为独立方块 + 方块实体，
 * 放置后是一个类似箱子的可交互摆件（右键有交互响应，暂不产生实际效果）。
 * <p>
 * 尺寸单位沿用源模型：1 单位 = 1/16 格；{@link #SCALE} 为整体缩放，
 * 0.46 时最高的 yuyu 也只有 0.95 格，全部收在单格方块内。
 */
public enum FumoVariant {
    REIMU("reimu", "灵梦", 12.837D, 10.335D, 27.510D),
    CIRNO("cirno", "琪露诺", 11.157D, 9.631D, 28.625D),
    FLANDERE("flandere", "芙兰", 13.036D, 12.208D, 28.038D),
    INU("inu", "犬走椛", 14.726D, 13.122D, 30.638D),
    REMILIA("remilia", "蕾米莉亚", 11.778D, 8.352D, 29.374D),
    YUUKA("yuuka", "幽香", 9.503D, 9.417D, 26.351D),
    YUYU("yuyu", "幽幽子", 12.472D, 12.045D, 33.017D);

    /** 源模型单位 -> 方块的整体缩放（1 单位 = 1/16 格）。 */
    public static final float SCALE = 0.46F;

    private final String id;
    private final String cnName;
    private final double halfX;
    private final double halfZ;
    private final double height;

    FumoVariant(String id, String cnName, double halfX, double halfZ, double height) {
        this.id = id;
        this.cnName = cnName;
        this.halfX = halfX;
        this.halfZ = halfZ;
        this.height = height;
    }

    /** 资源/注册名后缀（fumo_reimu、fumomesh/reimu.json ...）。 */
    public String id() {
        return this.id;
    }

    public String cnName() {
        return this.cnName;
    }

    /** 方块注册名。 */
    public String blockId() {
        return "fumo_" + this.id;
    }

    /** 方块显示名（中英由 lang 文件提供）。 */
    public Component displayName() {
        return Component.translatable("block." + RxSkillsMod.MOD_ID + "." + blockId());
    }

    /** 源模型单位转方块长度。 */
    public static double toBlocks(double units) {
        return units * SCALE / 16.0D;
    }

    /** 模型在 X 方向的半宽（格）。 */
    public double halfWidthX() {
        return toBlocks(this.halfX);
    }

    /** 模型在 Z 方向的半深（格）。 */
    public double halfWidthZ() {
        return toBlocks(this.halfZ);
    }

    /** 模型高度（格）。 */
    public double heightInBlocks() {
        return toBlocks(this.height);
    }

    /** 几何文件位置（放在 fumomesh/ 而不是 geo/，避免 GeckoLib 的资源扫描去解析 poly_mesh）。 */
    public ResourceLocation geoLocation() {
        return new ResourceLocation(RxSkillsMod.MOD_ID, "fumomesh/" + this.id + ".json");
    }

    /** 贴图位置（1024×1024，由 2048 原图降采样）。 */
    public ResourceLocation textureLocation() {
        return new ResourceLocation(RxSkillsMod.MOD_ID, "textures/block/fumo/" + this.id + ".png");
    }
}
