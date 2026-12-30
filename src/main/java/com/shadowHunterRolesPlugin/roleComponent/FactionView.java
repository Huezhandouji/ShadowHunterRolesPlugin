package com.shadowHunterRolesPlugin.roleComponent;

import com.shadowHunterRolesPlugin.core.Faction;

/**
 * 组件侧的只读阵营视图。
 *
 * <p>存在的理由：技能基类（{@code roleComponent/base/Skill}）需要按阵营给 CD 文本着色
 * （HUNTER 绿 / SHADOW 亮黄），但项目纪律禁止框架 import 具体组件。本接口把"我能给出阵营"
 * 这一件事抽象成组件层接口，由 {@code roleComponent/builtin/FactionComponent} 实现；
 * 基类只认本接口、不认任何具体组件类。
 *
 * <p>实现者必须返回"当前真实阵营"（{@code FactionComponent#faction()} 的语义），
 * 不是模板声明值。
 */
public interface FactionView {

    /** 当前阵营（不得返回 {@code null}；未知用 {@link Faction#UNKNOWN}）。 */
    Faction faction();
}
