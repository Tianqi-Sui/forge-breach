package com.rx.skills;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * 技能注册表（全局单例）。
 * <p>
 * 一个角色最多可拥有 {@link #MAX_SKILLS}（10）个技能，槽位从左到右为 1~10，
 * 分别对应默认快捷键 R、G、Z、B、V、U、O、K、L、J（v1.2.7 由 9 扩至 10）。
 * <p>
 * 当前版本玩家默认拥有 1 号槽位的血怒技能；后续版本可扩展为按玩家实例管理。
 */
public final class SkillRegistry {
    /** 角色最大技能数（v1.3.1 由 10 扩至 11，同步诡雷技能占 11 号槽；v1.3.3 由 11 扩至 12，监控黑入占 12 号槽；v1.3.5 由 12 扩至 13，绝对抗性占 13 号槽；v1.5.0 由 13 扩至 14，隐身斗篷占 14 号槽） */
    public static final int MAX_SKILLS = 14;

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
