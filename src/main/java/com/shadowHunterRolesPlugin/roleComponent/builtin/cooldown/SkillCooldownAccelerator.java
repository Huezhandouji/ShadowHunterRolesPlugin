package com.shadowHunterRolesPlugin.roleComponent.builtin.cooldown;

import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * **跨角色实例的技能冷却加速账本**（2026-11-11 震颤角色「哭嚎」需求）。
 *
 * <p>「哭嚎」每 0.5 秒尝试给范围内的友军技能 CD 减 0.2 秒；友军装的是别的角色实例，
 * 组件查找面够不到对方。本类让每个 {@link Skill} 在 {@code awake()} 时登记一个弱引用，
 * 支援技能据此按玩家 UUID 找到对方的技能并调用既有公开口
 * {@link ActiveComponent#refundCooldownTicks(int)}。
 *
 * <h2>口径</h2>
 * <ul>
 *   <li>只登记 {@link Skill}（不含主武器 —— 需求说的是"技能 CD"）；</li>
 *   <li>只对<b>正在冷却</b>的技能生效（{@code isCoolingDown()}）；</li>
 *   <li>每次调用对每个正在冷却的技能各退 {@code ticks} 刻（多个技能同时冷却时都受益）；</li>
 *   <li>弱引用 + 迭代时清理 ⇒ 角色清除/离线后不会留下硬引用；本类不注册任务。</li>
 * </ul>
 */
public final class SkillCooldownAccelerator {

    private static final Map<UUID, List<WeakReference<ActiveComponent>>> SKILLS = new ConcurrentHashMap<>();

    private SkillCooldownAccelerator() {
    }

    /** 由 {@link ActiveComponent#awake()} 对每个技能调用一次（弱引用登记，可重复调用）。 */
    public static void register(ActiveComponent component) {
        if (!(component instanceof Skill)) {
            return;
        }
        UUID owner = component.ownerId();
        if (owner == null) {
            return;
        }
        List<WeakReference<ActiveComponent>> refs =
                SKILLS.computeIfAbsent(owner, ignored -> new ArrayList<>());
        synchronized (refs) {
            for (WeakReference<ActiveComponent> ref : refs) {
                if (ref.get() == component) {
                    return;
                }
            }
            refs.add(new WeakReference<>(component));
        }
    }

    /**
     * 给某玩家的**所有正在冷却的技能**各退 {@code ticks} 刻。
     *
     * @return 实际受益的技能数
     */
    public static int accelerateSkills(UUID owner, int ticks) {
        if (owner == null || ticks <= 0) {
            return 0;
        }
        List<WeakReference<ActiveComponent>> refs = SKILLS.get(owner);
        if (refs == null) {
            return 0;
        }
        int affected = 0;
        synchronized (refs) {
            Iterator<WeakReference<ActiveComponent>> iterator = refs.iterator();
            while (iterator.hasNext()) {
                ActiveComponent component = iterator.next().get();
                if (component == null) {
                    iterator.remove();
                    continue;
                }
                if (component instanceof Skill skill && skill.isCoolingDown()) {
                    skill.refundCooldownTicks(ticks);
                    affected++;
                }
            }
            if (refs.isEmpty()) {
                SKILLS.remove(owner, refs);
            }
        }
        return affected;
    }

    /** 测试/诊断用：某玩家已登记的技能数（顺带清理失效弱引用）。 */
    public static int trackedSkillCount(UUID owner) {
        List<WeakReference<ActiveComponent>> refs = owner == null ? null : SKILLS.get(owner);
        if (refs == null) {
            return 0;
        }
        synchronized (refs) {
            refs.removeIf(ref -> ref.get() == null);
            return refs.size();
        }
    }

    /** 测试用：清空登记表。 */
    public static void clearForTests() {
        SKILLS.clear();
    }
}
