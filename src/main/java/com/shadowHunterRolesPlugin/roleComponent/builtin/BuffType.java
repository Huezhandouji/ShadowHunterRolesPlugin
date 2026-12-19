package com.shadowHunterRolesPlugin.roleComponent.builtin;

/** 插件侧状态效果类型，每个枚举值声明自身是否属于负面效果。 */
public enum BuffType {

    /** 沉默，禁止施放技能。 */
    SILENCE(true),

    /** 眩晕，禁止施放技能与使用主武器。 */
    STUN(true),

    /** 免疫，抵消负面 buff 与原版负面药水，不被负面清理移除。 */
    IMMUNE(false);

    private final boolean debuff;

    BuffType(boolean debuff) {
        this.debuff = debuff;
    }

    /** 返回是否属于负面效果。 */
    public boolean isDebuff() {
        return debuff;
    }
}
