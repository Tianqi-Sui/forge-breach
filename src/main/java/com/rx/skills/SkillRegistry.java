package com.rx.skills;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * 技能注册表（全局单例）。
 * <p>
 * 玩家身上固定 4 个技能槽，槽位从左到右为 1~4，分别对应默认快捷键 R、G、Z、B；
 * 技能池里的技能总数不受限，但一个玩家最多同时装备 {@link #MAX_SKILLS}（4）个。
 * <p>
 * 当前版本玩家默认拥有 1 号槽位的血怒技能；后续版本可扩展为按玩家实例管理。
 */
public final class SkillRegistry {
    /** 玩家可装备的技能数量 = 技能槽数量（v1.7.9 由 14 收敛为 4，与 {@code SkillKeybinds.SLOT_COUNT} 一致） */
    public static final int MAX_SKILLS = 4;

    private static final SkillRegistry INSTANCE = new SkillRegistry();

    /** 已注册技能列表，按槽位升序排列 */
    private final List<Skill> skills = new ArrayList<>();

    private SkillRegistry() {
    }

    public static SkillRegistry getInstance() {
        return INSTANCE;
    }

    /**
     * 注册一个技能（技能池）。槽位重复时忽略；技能池不设数量上限，
     * 玩家实际拥有的技能数量由 {@link PlayerSkillManager} 按 MAX_SKILLS 控制。
     */
    public void register(Skill skill) {
        if (skill == null) {
            return;
        }
        if (getBySlot(skill.getSlot()).isPresent()) {
            RxSkillsMod.LOGGER.warn("[RxSkills] 技能槽位 {} 已被占用，忽略注册: {}", skill.getSlot(), skill.getId());
            return;
        }
        skills.add(skill);
        skills.sort((a, b) -> Integer.compare(a.getSlot(), b.getSlot()));
    }

    /**
     * 按槽位查找技能。
     */
    public Optional<Skill> getBySlot(int slot) {
        return skills.stream().filter(s -> s.getSlot() == slot).findFirst();
    }

    /**
     * 按技能 id 查找技能。
     */
    public Optional<Skill> getById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return skills.stream().filter(s -> s.getId().equals(id)).findFirst();
    }

    /**
     * 已注册的全部可用技能（技能池，按槽位升序）。
     */
    public List<Skill> getSkills() {
        return Collections.unmodifiableList(skills);
    }
}
