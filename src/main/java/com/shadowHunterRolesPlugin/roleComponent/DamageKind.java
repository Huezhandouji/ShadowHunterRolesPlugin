package com.shadowHunterRolesPlugin.roleComponent;

/** 伤害类型，决定伤害结算所走的原版伤害类型与护甲减伤规则。 */
public enum DamageKind {

    /** 物理伤害，走护甲与通用减伤。 */
    PHYSICAL,

    /** 真实伤害，无视护甲。 */
    TRUE,

    /** 爆炸伤害，受护甲与爆炸保护减免。 */
    EXPLOSION,

    /** 弹射物伤害，受护甲与弹射物保护减免。 */
    PROJECTILE
}
