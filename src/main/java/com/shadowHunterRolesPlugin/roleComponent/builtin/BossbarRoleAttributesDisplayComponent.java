package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.List;

/**
 * 角色属性 BOSS 条显示组件，按阵营渲染 TE 或 SAN、能量与流动箭头动画。
 * <p>影都阵营显示紫色流动箭头与 TE，归零时切换为金黄色乱码惩罚态。猎影人阵营显示随 SAN 数量递减的金色箭头与能量值。
 */
public class BossbarRoleAttributesDisplayComponent extends PassiveSkill {

    public final static String ID = "bossbarRoleAttributesDisplayPassive";

    static final int ANIM_INTERVAL_TICKS = 4;

    static final int ARROW_LENGTH = 6;

    static final int HUNTER_ARROW_LENGTH = 5;

    static final int GARBLE_LENGTH = 12;

    static final String GARBLE_POOL = "░▒▓█▚▞▙▟◤◥◣◢⌁";

    /** 返回指定阵营是否启用增强标题样式。 */
    static boolean enhancedFor(Faction faction) {
        return faction == Faction.SHADOW || faction == Faction.HUNTER;
    }

    private EnergyComponent energy;
    private SanTEComponent sante;

    private Faction faction;

    private BossBar bossbar;

    private boolean enhanced;

    private int animTicks;

    private int frame;

    public BossbarRoleAttributesDisplayComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<BossbarRoleAttributesDisplayComponent> {

        public Specification() {
            super(Component.text("bossbar角色属性数值显示"),
                    List.of(Component.text("ccb")));
            requires(FactionComponent.class);
        }

        @Override
        public BossbarRoleAttributesDisplayComponent create(String id, ComponentServicesPort services) {
            return new BossbarRoleAttributesDisplayComponent(id, services, this);
        }
    }

    @Override
    public void start(){
        energy = svc().components().get(EnergyComponent.class);
        sante = svc().components().get(SanTEComponent.class);

        if(energy == null && sante == null){
            svc().components().remove(getClass());
        }

        faction = svc().components().get(FactionComponent.class).faction();
        if(faction == Faction.SHADOW){
            energy = null;
        }

        enhanced = enhancedFor(faction);
        animTicks = 0;
        frame = 0;

        bossbar = BossBar.bossBar(
                Component.empty(),
                0f,
                BossBar.Color.BLUE,
                BossBar.Overlay.PROGRESS
        );

        svc().self().player().showBossBar(bossbar);
    }

    @Override
    public void update(){
        if (enhanced) {
            updateEnhanced();
            return;
        }
        Component newName = Component.empty();
        if(sante != null){
            switch (svc().components().get(FactionComponent.class).faction()){
                case Faction.SHADOW -> {
                    newName = newName.append(Component.text("TE " + sante.current() + "/" + sante.max()).color(NamedTextColor.LIGHT_PURPLE).decorate(TextDecoration.BOLD));
                }
                case Faction.HUNTER -> {
                    newName = newName.append(Component.text("SAN " + sante.current() + "/" + sante.max()).color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD));
                }
            }
        }
        if(energy != null){
            newName = newName.append(Component.text(" || ").color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD));
            newName = newName.append(Component.text("ENERGY " + energy.current() + "/" + energy.max()).color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD));
        }

        bossbar.name(newName);
    }

    /** 刷新增强样式下的进度条与流动箭头标题。 */
    private void updateEnhanced() {
        if (bossbar == null || sante == null) {
            return;
        }
        int current = sante.current();
        int max = sante.max();
        boolean hunter = faction == Faction.HUNTER;
        boolean punishing = !hunter && current <= 0;

        bossbar.progress(punishing ? 0f : ratio(current, max));
        bossbar.color(punishing ? BossBar.Color.YELLOW : BossBar.Color.PURPLE);

        if (animTicks % ANIM_INTERVAL_TICKS == 0) {
            if (hunter) {
                int energyCurrent = energy == null ? 0 : energy.current();
                int energyMax = energy == null ? 0 : energy.max();
                bossbar.name(hunterEnhancedTitle(current, max, energyCurrent, energyMax, frame));
            } else {
                bossbar.name(enhancedTitle(current, max, frame, faction));
            }
            frame++;
        }
        animTicks++;
    }

    static float ratio(int current, int max) {
        if (max <= 0) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, current / (float) max));
    }

    /** 构建影都增强标题，TE 归零时切换为乱码惩罚态标题。 */
    static Component enhancedTitle(int current, int max, int frame, Faction faction) {
        float teRatio = ratio(current, max);
        TextColor attributeColor = attributeTitleColor(faction);
        String attributeLabel = attributeLabel(faction);
        Component title = Component.empty();
        title = title.append(flowingArrows(true, frame, teRatio));
        if (current <= 0) {
            title = title.append(Component.text(" ")).append(punishmentTitle(frame));
        } else {
            title = title.append(Component.text(" " + attributeLabel + " ")
                    .color(attributeColor).decorate(TextDecoration.BOLD));
            title = title.append(Component.text(current + "/" + max)
                    .color(attributeColor).decorate(TextDecoration.BOLD));
        }
        title = title.append(Component.text(" "));
        title = title.append(flowingArrows(false, frame, teRatio));
        return title;
    }

    /** 按 SAN 比例计算猎影人两侧箭头数量，范围 0 到 {@value #HUNTER_ARROW_LENGTH}。 */
    static int hunterArrowCount(float sanRatio) {
        float clamped = Math.max(0f, Math.min(1f, sanRatio));
        int count = Math.round(clamped * HUNTER_ARROW_LENGTH);
        return Math.max(0, Math.min(HUNTER_ARROW_LENGTH, count));
    }

    /** 构建猎影人单侧金色流动箭头组件。 */
    static Component hunterFlowingArrows(boolean left, int frame, int count) {
        Component block = Component.empty();
        if (count <= 0) {
            return block;
        }
        int phase = Math.floorMod(frame, count);
        for (int i = 0; i < count; i++) {
            int index = left ? i : (count - 1 - i);
            boolean lit = index == phase;
            block = block.append(Component.text(left ? ">" : "<")
                    .color(lit ? NamedTextColor.WHITE : NamedTextColor.GOLD)
                    .decorate(TextDecoration.BOLD));
        }
        return block;
    }

    /** 构建猎影人增强标题，包含金色流动箭头、SAN 数值与能量值，SAN 归零时不进入乱码态。 */
    static Component hunterEnhancedTitle(int sanCurrent, int sanMax,
                                         int energyCurrent, int energyMax, int frame) {
        int arrows = hunterArrowCount(ratio(sanCurrent, sanMax));
        Component title = Component.empty();
        title = title.append(hunterFlowingArrows(true, frame, arrows));
        if (arrows > 0) {
            title = title.append(Component.text(" "));
        }
        title = title.append(Component.text("SAN ").color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD));
        title = title.append(Component.text(sanCurrent + "/" + sanMax)
                .color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD));
        if (energyMax > 0) {
            title = title.append(Component.text(" || ").color(NamedTextColor.WHITE).decorate(TextDecoration.BOLD));
            title = title.append(Component.text("ENERGY " + energyCurrent + "/" + energyMax)
                    .color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD));
        }
        if (arrows > 0) {
            title = title.append(Component.text(" "));
        }
        title = title.append(hunterFlowingArrows(false, frame, arrows));
        return title;
    }

    /** 返回标题属性文字颜色。 */
    static TextColor attributeTitleColor(Faction faction) {
        return NamedTextColor.YELLOW;
    }

    /** 返回标题属性标签名。 */
    static String attributeLabel(Faction faction) {
        return faction == Faction.HUNTER ? "SAN" : "TE";
    }

    /** 按 TE 比例在亮紫与深灰之间线性插值箭头底色。 */
    static TextColor teArrowColor(float teRatio) {
        float t = Math.max(0f, Math.min(1f, teRatio));
        int red = Math.round(85f + (255f - 85f) * t);
        int green = 85;
        int blue = Math.round(85f + (255f - 85f) * t);
        return TextColor.color(red, green, blue);
    }

    /** 构建影都单侧流动箭头组件，高亮格随帧号向中心移动。 */
    static Component flowingArrows(boolean left, int frame, float teRatio) {
        TextColor baseColor = teArrowColor(teRatio);
        Component block = Component.empty();
        int phase = Math.floorMod(frame, ARROW_LENGTH);
        for (int i = 0; i < ARROW_LENGTH; i++) {
            int index = left ? i : (ARROW_LENGTH - 1 - i);
            boolean lit = index == phase;
            Component arrow = Component.text(left ? ">" : "<")
                    .color(lit ? NamedTextColor.WHITE : baseColor)
                    .decorate(TextDecoration.BOLD);
            block = block.append(arrow);
        }
        return block;
    }

    /** 构建惩罚态乱码标题，内含随帧号右移的 TE 字样。 */
    static Component punishmentTitle(int frame) {
        Component out = Component.empty();
        int tePosition = Math.floorMod(frame, GARBLE_LENGTH);
        for (int i = 0; i < GARBLE_LENGTH; i++) {
            if (i == tePosition) {
                out = out.append(Component.text("TE").color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD));
                continue;
            }
            char glyph = GARBLE_POOL.charAt(Math.floorMod(i * 31 + frame * 17, GARBLE_POOL.length()));
            NamedTextColor color = (i % 3 == 0) ? NamedTextColor.YELLOW : NamedTextColor.GOLD;
            out = out.append(Component.text(String.valueOf(glyph)).color(color));
        }
        return out;
    }

    @Override
    public void stop(){
        svc().self().player().hideBossBar(bossbar);
        bossbar = null;
        energy = null;
        sante = null;
        enhanced = false;
        animTicks = 0;
        frame = 0;
    }
}
