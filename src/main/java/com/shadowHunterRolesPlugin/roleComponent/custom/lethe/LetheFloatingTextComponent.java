package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;

import java.util.List;

/** 冷识的悬浮文本台词库，按祷词、施刑与救赎语境区分亮蓝、深紫与青白配色。 */
public class LetheFloatingTextComponent extends FloatingTextComponent {

    public static final String ID = "lethe_floating_text";

    // ===== 台词时刻 =====

    public static final String MOMENT_WEAPON_HIT = "lethe_weapon_hit";

    public static final String MOMENT_RING_SPAWN = "lethe_ring_spawn";

    public static final String MOMENT_RING_HIT = "lethe_ring_hit";

    public static final String MOMENT_FORGET_MARK = "lethe_forget_mark";

    public static final String MOMENT_FORGET_RETURN = "lethe_forget_return";

    public static final String MOMENT_SUMMON_LIFT = "lethe_summon_lift";

    public static final String MOMENT_SUMMON_RECALL = "lethe_summon_recall";

    public static final String MOMENT_SUMMON_DETONATE = "lethe_summon_detonate";

    public static final String MOMENT_RESHAPE_CHANNEL = "lethe_reshape_channel";

    public static final String MOMENT_RESHAPE_IMPACT = "lethe_reshape_impact";

    public static final String MOMENT_EVOLVE = "lethe_evolve";

    public static final String MOMENT_QUIVER_BLOOD = "lethe_quiver_blood";

    public static final String MOMENT_QUIVER_ARROW = "lethe_quiver_arrow";

    public static final String MOMENT_SANTE_OUT = "lethe_sante_out";

    public static final String MOMENT_EQUIP_FORGE = "lethe_equip_forge";

    // ===== 配色与样式 =====

    private static final int BLUE = 0x5AB4FF;

    private static final int PURPLE = 0x965AFF;

    private static final int CYAN_WHITE = 0xC8EBFF;

    public LetheFloatingTextComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    @Override
    protected TextUtil.Lexicon lexicon() {
        return LEXICON;
    }

    @Override
    protected TextUtil.Style styleFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_WEAPON_HIT -> TextUtil.Style.POP_SCALE;
            case MOMENT_RING_SPAWN -> TextUtil.Style.CENTER_IN_CENTER_OUT;
            case MOMENT_RING_HIT -> TextUtil.Style.PULSE_Y_IN;
            case MOMENT_FORGET_MARK -> TextUtil.Style.DECODE_IN;
            case MOMENT_FORGET_RETURN -> TextUtil.Style.SPIN_LEFT_IN;
            case MOMENT_SUMMON_LIFT -> TextUtil.Style.FLOAT_UP_IN;
            case MOMENT_SUMMON_RECALL -> TextUtil.Style.SLIDE_LEFT_IN;
            case MOMENT_SUMMON_DETONATE -> TextUtil.Style.POP_STRETCH_X;
            case MOMENT_RESHAPE_CHANNEL -> TextUtil.Style.TYPEWRITER_FADE;
            case MOMENT_RESHAPE_IMPACT -> TextUtil.Style.GROW_SLOW;
            case MOMENT_EVOLVE -> TextUtil.Style.CENTER_FADE_IN_CENTER_OUT;
            case MOMENT_QUIVER_BLOOD -> TextUtil.Style.FLIP_RANDOM_Y_IN;
            case MOMENT_QUIVER_ARROW -> TextUtil.Style.POP_STRETCH_Y;
            case MOMENT_SANTE_OUT -> TextUtil.Style.OBFUSCATE_OUT;
            case MOMENT_EQUIP_FORGE -> TextUtil.Style.SHRINK_IN;
            default -> TextUtil.Style.PLAIN_FADE;
        };
    }

    @Override
    protected TextUtil.Look lookFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_WEAPON_HIT, MOMENT_QUIVER_ARROW -> TextUtil.Look.colored(BLUE).withBold();
            case MOMENT_RING_SPAWN, MOMENT_EVOLVE, MOMENT_SUMMON_LIFT ->
                    TextUtil.Look.glowOf(CYAN_WHITE).withBold();
            case MOMENT_RING_HIT -> TextUtil.Look.colored(BLUE).withBold();
            case MOMENT_FORGET_MARK, MOMENT_SUMMON_RECALL, MOMENT_FORGET_RETURN ->
                    TextUtil.Look.colored(PURPLE).withBold();
            case MOMENT_SUMMON_DETONATE, MOMENT_QUIVER_BLOOD ->
                    TextUtil.Look.gradientOf(PURPLE).withTremble().withBold();
            case MOMENT_RESHAPE_CHANNEL, MOMENT_RESHAPE_IMPACT ->
                    TextUtil.Look.glowOf(CYAN_WHITE).withBold();
            case MOMENT_SANTE_OUT -> TextUtil.Look.gradientOf(PURPLE).withTremble().withBold();
            case MOMENT_EQUIP_FORGE -> TextUtil.Look.gradientOf(BLUE).withBold();
            default -> TextUtil.Look.colored(CYAN_WHITE).withBold();
        };
    }

    @Override
    protected float scaleFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_WEAPON_HIT, MOMENT_QUIVER_ARROW -> 1.30f;
            case MOMENT_RING_HIT, MOMENT_FORGET_RETURN -> 1.35f;
            case MOMENT_FORGET_MARK, MOMENT_SUMMON_RECALL, MOMENT_RESHAPE_CHANNEL -> 1.40f;
            case MOMENT_SUMMON_LIFT, MOMENT_QUIVER_BLOOD -> 1.45f;
            case MOMENT_RING_SPAWN, MOMENT_RESHAPE_IMPACT, MOMENT_SANTE_OUT, MOMENT_EQUIP_FORGE -> 1.50f;
            case MOMENT_EVOLVE, MOMENT_SUMMON_DETONATE -> 1.55f;
            default -> 1.30f;
        };
    }

    @Override
    protected int speedFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_EQUIP_FORGE, MOMENT_SANTE_OUT -> 90;
            case MOMENT_RESHAPE_CHANNEL -> 100;
            case MOMENT_FORGET_MARK, MOMENT_SUMMON_LIFT -> 120;
            case MOMENT_QUIVER_ARROW, MOMENT_RING_SPAWN -> 130;
            case MOMENT_WEAPON_HIT, MOMENT_RING_HIT, MOMENT_FORGET_RETURN -> 140;
            case MOMENT_SUMMON_RECALL, MOMENT_RESHAPE_IMPACT, MOMENT_EVOLVE -> 150;
            default -> 155;
        };
    }

    // ===== 词库 =====

    private static final String[] WEAPON_HIT_LINES = {
            "神在看。",
            "痛，是恩典。",
            "我会救你，再吃了你。"
    };

    private static final String[] RING_SPAWN_LINES = {
            "圈内皆罪人。",
            "钟声已响。",
            "都站进来。"
    };

    private static final String[] RING_HIT_LINES = {
            "赎你的罪。",
            "听见了吗？",
            "这是慈悲。"
    };

    private static final String[] FORGET_MARK_LINES = {
            "忘了吧。",
            "我替你记着。",
            "忘记，是仁慈。"
    };

    private static final String[] FORGET_RETURN_LINES = {
            "都还给你。",
            "记忆归位。",
            "拿好你的过去。"
    };

    private static final String[] SUMMON_LIFT_LINES = {
            "升起来。",
            "圣座在上。",
            "起来吧，孩子。"
    };

    private static final String[] SUMMON_RECALL_LINES = {
            "回来。",
            "它们都属于我。",
            "回到我身边。"
    };

    private static final String[] SUMMON_DETONATE_LINES = {
            "献祭。",
            "烧尽吧。",
            "主啊，收下他们。"
    };

    private static final String[] RESHAPE_CHANNEL_LINES = {
            "重塑的钟声。",
            "让我想想你的形状。",
            "神说，要有光。"
    };

    private static final String[] RESHAPE_IMPACT_LINES = {
            "新生了。",
            "看，多美。",
            "这是你的救赎。"
    };

    private static final String[] EVOLVE_LINES = {
            "我听见祂了。",
            "更近一步。",
            "这是恩典。"
    };

    private static final String[] QUIVER_BLOOD_LINES = {
            "血是圣餐。",
            "饮下它。",
            "红色的祷词。"
    };

    private static final String[] QUIVER_ARROW_LINES = {
            "箭上有名字。",
            "每一支都算过。",
            "搭箭，祈祷。"
    };

    private static final String[] SANTE_OUT_LINES = {
            "我的理智……见底了。",
            "别怕，我仍是祂的。",
            "黑，正在烧。"
    };

    private static final String[] EQUIP_FORGE_LINES = {
            "甲壳合身吗？",
            "枷锁也是恩赐。",
            "穿上它，成为圣物。"
    };

    private static final String[] IDLE_LINES = {
            "神还在听吗。",
            "我数过自己的骨头。",
            "圣餐是热的。",
            "祂答应过，会记得我的名字。",
            "钟摆停了。我还在。",
            "这具身体里，住过一个人。"
    };

    private static final String[] SPAWN_LINES = {
            "以圣名问安。",
            "罪人们，祷告开始了。"
    };

    private static final String[] HURT_LINES = {
            "疼是恩典。",
            "别碰圣痕。"
    };

    private static final String[] KILL_LINES = {
            "主收下了。",
            "又一个名字。",
            "安息吧。"
    };

    private static final String[] LOW_HP_LINES = {
            "我仍是祂的。",
            "别关灯，祂会看不见我。"
    };

    private static final TextUtil.Lexicon LEXICON = lexiconOf(
            MOMENT_IDLE, IDLE_LINES,
            MOMENT_SPAWN, SPAWN_LINES,
            MOMENT_HURT, HURT_LINES,
            MOMENT_KILL, KILL_LINES,
            MOMENT_LOW_HP, LOW_HP_LINES,
            MOMENT_WEAPON_HIT, WEAPON_HIT_LINES,
            MOMENT_RING_SPAWN, RING_SPAWN_LINES,
            MOMENT_RING_HIT, RING_HIT_LINES,
            MOMENT_FORGET_MARK, FORGET_MARK_LINES,
            MOMENT_FORGET_RETURN, FORGET_RETURN_LINES,
            MOMENT_SUMMON_LIFT, SUMMON_LIFT_LINES,
            MOMENT_SUMMON_RECALL, SUMMON_RECALL_LINES,
            MOMENT_SUMMON_DETONATE, SUMMON_DETONATE_LINES,
            MOMENT_RESHAPE_CHANNEL, RESHAPE_CHANNEL_LINES,
            MOMENT_RESHAPE_IMPACT, RESHAPE_IMPACT_LINES,
            MOMENT_EVOLVE, EVOLVE_LINES,
            MOMENT_QUIVER_BLOOD, QUIVER_BLOOD_LINES,
            MOMENT_QUIVER_ARROW, QUIVER_ARROW_LINES,
            MOMENT_SANTE_OUT, SANTE_OUT_LINES,
            MOMENT_EQUIP_FORGE, EQUIP_FORGE_LINES
    );

    static final List<String> ALL_MOMENTS = List.of(
            MOMENT_WEAPON_HIT, MOMENT_RING_SPAWN, MOMENT_RING_HIT,
            MOMENT_FORGET_MARK, MOMENT_FORGET_RETURN,
            MOMENT_SUMMON_LIFT, MOMENT_SUMMON_RECALL, MOMENT_SUMMON_DETONATE,
            MOMENT_RESHAPE_CHANNEL, MOMENT_RESHAPE_IMPACT, MOMENT_EVOLVE,
            MOMENT_QUIVER_BLOOD, MOMENT_QUIVER_ARROW, MOMENT_SANTE_OUT, MOMENT_EQUIP_FORGE);

    static List<String> allLines() {
        List<String> out = new java.util.ArrayList<>();
        for (String[] group : List.of(WEAPON_HIT_LINES, RING_SPAWN_LINES, RING_HIT_LINES,
                FORGET_MARK_LINES, FORGET_RETURN_LINES, SUMMON_LIFT_LINES, SUMMON_RECALL_LINES,
                SUMMON_DETONATE_LINES, RESHAPE_CHANNEL_LINES, RESHAPE_IMPACT_LINES, EVOLVE_LINES,
                QUIVER_BLOOD_LINES, QUIVER_ARROW_LINES, SANTE_OUT_LINES, EQUIP_FORGE_LINES)) {
            out.addAll(List.of(group));
        }
        return List.copyOf(out);
    }

    // ===== 描述符 =====

    public static final class Specification
            extends FloatingTextComponent.Specification<LetheFloatingTextComponent> {

        public Specification() {
            super(Component.text("冷识语音"),
                    List.of(
                            Component.text("主武器命中 / 共鸣圈生成与命中"),
                            Component.text("遗忘：标记与归还；召圣：抬升 / 召回 / 引爆"),
                            Component.text("重塑：引导与冲击；进化、箭袋（血泪 / 箭矢）"),
                            Component.text("特殊值见底、装备锻成；每时刻 2~3 句轮换"),
                            Component.text("疯狂主教的祷词：短句、仪式感，邪恶与慈悲并存"),
                            Component.text("亮蓝 / 紫 / 青白三色主题，全部加粗")
                    ));
            requires(VitalsComponent.class);
        }

        @Override
        public LetheFloatingTextComponent create(String id, ComponentServicesPort services) {
            return new LetheFloatingTextComponent(id, services, this);
        }
    }
}
