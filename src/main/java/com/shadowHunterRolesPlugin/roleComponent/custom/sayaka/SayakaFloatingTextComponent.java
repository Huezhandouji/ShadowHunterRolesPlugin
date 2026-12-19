package com.shadowHunterRolesPlugin.roleComponent.custom.sayaka;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 「芹泽沙耶香」的悬浮文本台词库，以黑红配色、加粗与不低于 {@value #MIN_SCALE} 的字号呈现疲惫而温和的语气。
 * <p>能量耗尽由各组件在耗能被拒时直接触发，防御居合不播主武器命中台词以避免与受击台词争抢节流。
 */
public class SayakaFloatingTextComponent extends FloatingTextComponent {

    public static final String ID = "sayaka_floating_text";

    // ===== 台词时刻 =====

    public static final String MOMENT_WEAPON_HIT = "sayaka_weapon_hit";

    public static final String MOMENT_GRENADE_CAST = "sayaka_grenade_cast";

    public static final String MOMENT_GRENADE_FIELD = "sayaka_grenade_field";

    public static final String MOMENT_CHAIN_FIRST = "sayaka_chain_first";

    public static final String MOMENT_CHAIN_REFRESH = "sayaka_chain_refresh";

    public static final String MOMENT_CHAIN_FINAL = "sayaka_chain_final";

    public static final String MOMENT_STORM_START = "sayaka_storm_start";

    public static final String MOMENT_STORM_STAGE_1 = "sayaka_storm_stage1";

    public static final String MOMENT_STORM_STAGE_2 = "sayaka_storm_stage2";

    public static final String MOMENT_STORM_STAGE_3 = "sayaka_storm_stage3";

    public static final String MOMENT_STORM_END = "sayaka_storm_end";

    public static final String MOMENT_BURST = "sayaka_burst";

    public static final String MOMENT_ENERGY_OUT = "sayaka_energy_out";

    public static final String MOMENT_CHARGE_GAIN = "sayaka_charge_gain";

    public static final String MOMENT_CONTROLLED = "sayaka_controlled";

    public static final String MOMENT_DEATH = "sayaka_death";

    // ===== 节奏与配色 =====

    public static final float MIN_SCALE = 1.25f;

    public static final int COMBAT_LINE_GAP_TICKS = 20;

    private static final int CRIMSON = 0xD0162A;

    private static final int DEEP_RED = 0x8C0F1E;

    private static final int BLACK_RED = 0x52070F;

    private static final int ASH = 0x9C8E90;

    private static final int PALE = 0xF3E8E9;

    // ===== 运行期状态 =====

    private int lastCombatLineTick = -1000;

    private boolean castReadyLastTick;

    private boolean controlSeenClosed;

    private boolean deathSaid;

    public SayakaFloatingTextComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    // ===== 触发入口 =====

    /** 播放技能台词，一次连说 1 到 2 句并与命中台词共用节流。 */
    public int saySkill(Player who, String moment) {
        if (moment == null) {
            return 0;
        }
        int now = org.bukkit.Bukkit.getCurrentTick();
        if (now - lastCombatLineTick < COMBAT_LINE_GAP_TICKS) {
            return 0;       
        }
        lastCombatLineTick = now;
        return sayBurst(who, moment, 1, 2, castBurstGapTicks());
    }

    /** 播放单句状态或命中台词，自带内部节流。 */
    public boolean saySpecial(Player who, String moment) {
        if (moment == null) {
            return false;
        }
        int now = org.bukkit.Bukkit.getCurrentTick();
        if (now - lastCombatLineTick < COMBAT_LINE_GAP_TICKS) {
            return false;
        }
        lastCombatLineTick = now;
        return say(who, moment, null);
    }

    // ===== 每刻观察 =====

    /** 每刻观察技能闸门由关变开的解控边沿，随后委托基类处理空闲台词。 */
    @Override
    public void update() {
        Player me = me();
        if (me != null && me.isOnline()) {
            observeControlReleased(me);
        }
        super.update();
    }

    private void observeControlReleased(Player me) {
        BuffComponent buff = findComponent(BuffComponent.class);
        boolean ready = buff == null || buff.canCastSkill();
        if (ready && !castReadyLastTick && controlSeenClosed) {
            say(me, MOMENT_CONTROLLED, null);
        }
        if (!ready) {
            controlSeenClosed = true;
        }
        castReadyLastTick = ready;
    }

    // ===== 受伤与表现钩子 =====

    /** 监听受伤通知，若本次伤害使血量归零则在角色清理前同步触发死亡台词。 */
    @Override
    public void onDamaged(Player source, double amount) {
        Player me = me();
        if (me != null && me.getHealth() <= 0d && !deathSaid) {
            deathSaid = true;
            say(me, MOMENT_DEATH, null);
            return;     
        }
        super.onDamaged(source, amount);
    }

    @Override
    public void start() {
        deathSaid = false;
        castReadyLastTick = true;
        controlSeenClosed = false;
        lastCombatLineTick = -1000;
        super.start();
    }

    @Override
    protected TextUtil.Lexicon lexicon() {
        return LEXICON;
    }

    /** 为各台词时刻分配对应的 {@link TextUtil.Style} 动画风格。 */
    @Override
    protected TextUtil.Style styleFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE -> TextUtil.Style.PLAIN_FADE;                       
            case MOMENT_SPAWN -> TextUtil.Style.GROW_SLOW;                       
            case MOMENT_WEAPON_HIT -> TextUtil.Style.POP_SCALE;                  
            case MOMENT_GRENADE_CAST -> TextUtil.Style.SLIDE_LEFT_IN;            
            case MOMENT_GRENADE_FIELD -> TextUtil.Style.CENTER_FADE_IN_RANDOM_OUT;   
            case MOMENT_CHAIN_FIRST -> TextUtil.Style.SPIN_RIGHT_IN;             
            case MOMENT_CHAIN_REFRESH -> TextUtil.Style.POP_STRETCH_Y;           
            case MOMENT_CHAIN_FINAL -> TextUtil.Style.POP_STRETCH_X;             
            case MOMENT_STORM_START -> TextUtil.Style.CENTER_IN_CENTER_OUT;      
            case MOMENT_STORM_STAGE_1, MOMENT_STORM_STAGE_2, MOMENT_STORM_STAGE_3 ->
                    TextUtil.Style.PULSE_Y_IN;                                   
            case MOMENT_STORM_END -> TextUtil.Style.RANDOM_FADE_IN_RANDOM_OUT;   
            case MOMENT_BURST -> TextUtil.Style.DECODE_IN;                       
            case MOMENT_ENERGY_OUT -> TextUtil.Style.TYPEWRITER_FADE;            
            case MOMENT_CHARGE_GAIN -> TextUtil.Style.SHRINK_IN;                 
            case MOMENT_CONTROLLED -> TextUtil.Style.TYPEWRITER_BACKSPACE_BOTH;  
            case MOMENT_HURT -> TextUtil.Style.FLIP_RANDOM_Y_IN;                 
            case MOMENT_LOW_HP -> TextUtil.Style.TYPEWRITER_BACKSPACE;           
            case MOMENT_KILL -> TextUtil.Style.FLOAT_UP_IN;                      
            case MOMENT_DEATH -> TextUtil.Style.OBFUSCATE_OUT;                   
            default -> TextUtil.Style.PLAIN_FADE;
        };
    }

    /** 为全组台词统一启用加粗并按语气分配黑红配色与颤抖效果。 */
    @Override
    protected TextUtil.Look lookFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE -> TextUtil.Look.colored(ASH).withBold();
            case MOMENT_SPAWN -> TextUtil.Look.glowOf(CRIMSON).withBold();
            case MOMENT_WEAPON_HIT -> TextUtil.Look.colored(CRIMSON).withBold();
            case MOMENT_GRENADE_CAST -> TextUtil.Look.colored(DEEP_RED).withBold();
            case MOMENT_GRENADE_FIELD -> TextUtil.Look.gradientOf(CRIMSON).withBold();
            case MOMENT_CHAIN_FIRST -> TextUtil.Look.glowOf(CRIMSON).withBold();
            case MOMENT_CHAIN_REFRESH -> TextUtil.Look.colored(CRIMSON).withBold();
            case MOMENT_CHAIN_FINAL -> TextUtil.Look.gradientOf(CRIMSON).withTremble().withBold();
            case MOMENT_STORM_START -> TextUtil.Look.glowOf(CRIMSON).withBold();
            case MOMENT_STORM_STAGE_1, MOMENT_STORM_STAGE_2, MOMENT_STORM_STAGE_3 ->
                    TextUtil.Look.colored(PALE).withBold();
            case MOMENT_STORM_END -> TextUtil.Look.gradientOf(DEEP_RED).withBold();
            case MOMENT_BURST -> TextUtil.Look.glowOf(CRIMSON).withTremble().withBold();
            case MOMENT_ENERGY_OUT -> TextUtil.Look.colored(ASH).withBold();
            case MOMENT_CHARGE_GAIN -> TextUtil.Look.colored(CRIMSON).withBold();
            case MOMENT_CONTROLLED -> TextUtil.Look.colored(BLACK_RED).withTremble().withBold();
            case MOMENT_HURT -> TextUtil.Look.colored(DEEP_RED).withBold();
            case MOMENT_LOW_HP -> TextUtil.Look.colored(DEEP_RED).withTremble().withBold();
            case MOMENT_KILL -> TextUtil.Look.gradientOf(CRIMSON).withBold();
            case MOMENT_DEATH -> TextUtil.Look.gradientOf(DEEP_RED).withBold();
            default -> TextUtil.Look.colored(ASH).withBold();
        };
    }

    @Override
    protected float scaleFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE -> 1.25f;
            case MOMENT_ENERGY_OUT, MOMENT_CHARGE_GAIN -> 1.30f;
            case MOMENT_GRENADE_FIELD -> 1.35f;
            case MOMENT_HURT -> 1.35f;
            case MOMENT_WEAPON_HIT, MOMENT_LOW_HP, MOMENT_CONTROLLED -> 1.40f;
            case MOMENT_SPAWN, MOMENT_DEATH -> 1.45f;
            case MOMENT_GRENADE_CAST, MOMENT_CHAIN_REFRESH, MOMENT_CHAIN_FINAL,
                 MOMENT_STORM_END, MOMENT_KILL -> 1.50f;
            case MOMENT_CHAIN_FIRST, MOMENT_BURST -> 1.55f;
            case MOMENT_STORM_START, MOMENT_STORM_STAGE_1, MOMENT_STORM_STAGE_2,
                 MOMENT_STORM_STAGE_3 -> 1.60f;
            default -> MIN_SCALE;
        };
    }

    @Override
    protected int speedFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE -> 95;
            case MOMENT_DEATH -> 70;
            case MOMENT_STORM_STAGE_1, MOMENT_STORM_STAGE_2, MOMENT_STORM_STAGE_3 -> 160;
            case MOMENT_WEAPON_HIT, MOMENT_CHAIN_REFRESH, MOMENT_CHAIN_FINAL -> 140;
            case MOMENT_GRENADE_CAST, MOMENT_CHAIN_FIRST, MOMENT_STORM_START,
                 MOMENT_STORM_END, MOMENT_BURST -> 150;
            default -> 115;
        };
    }

    @Override
    protected boolean idleEnabled() {
        return true;
    }

    @Override
    protected boolean lowHpEnabled() {
        return true;
    }

    // ===== 内部工具 =====

    private Player me() {
        try {
            return svc().self() == null ? null : svc().self().player();
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ===== 词库 =====

    private static final String[] IDLE_LINES = {
            "今天天气不错。",
            "诶，到我上场了吗？",
            "肚子有点饿了。",
            "一定要平安无事啊，一定会的。",
            "（哼歌）……啊，忘了叫什么名字了，这首。",
            "笼手好用是好用，就是脑子里会嗡嗡响。习惯了。",
            "活着真好。虽然累，但真好。",
            "刚才走神了。几秒？不知道。别告诉别人。",
            "有人需要帮忙吗？说一声。",
            "影尘的味道……像铁锈，又像雨。挺奇怪的。",
            "今天也活下来了。",
            "明天再说吧。",
            "好累。但还行。",
            "……再等等。快好了。"
    };

    private static final String[] SPAWN_LINES = {
            "芹泽沙耶香，到场。",
            "影切就位，开始吧。",
            "这边交给我。"
    };

    private static final String[] WEAPON_HIT_LINES = {
            "中！",
            "别动。",
            "一次不够，再来。",
            "失衡了。稳住。",
            "你挡不住我的。",
            "退后。",
            "如何。",
            "嗯，打得不错。",
            "再来一刀。",
            "站稳了。"
    };

    private static final String[] GRENADE_CAST_LINES = {
            "撑住这片区域。",
            "落点确认。",
            "别往那边去了。",
            "我这里安全，过来。",
            "站稳，我来压制。"
    };

    private static final String[] GRENADE_FIELD_LINES = {
            "失衡了。趁现在。",
            "别让它爬起来。",
            "压制住了。继续。",
            "好，就这样。"
    };

    private static final String[] CHAIN_FIRST_LINES = {
            "让开！",
            "借过。",
            "对不起，借你身体用一下。",
            "我很快的。"
    };

    private static final String[] CHAIN_REFRESH_LINES = {
            "还没完。",
            "再来！",
            "别急，还没到最后。",
            "还有呢。"
    };

    private static final String[] CHAIN_FINAL_LINES = {
            "最后一下。",
            "够你受了。",
            "收尾。"
    };

    private static final String[] STORM_START_LINES = {
            "全部让开。",
            "喝啊！！！",
            "别站在我前面。",
            "别小瞧我啊。"
    };

    private static final String[] STORM_1_LINES = {
            "一。",
            "别倒。"
    };

    private static final String[] STORM_2_LINES = {
            "二。",
            "还站着？"
    };

    private static final String[] STORM_3_LINES = {
            "三。",
            "结束了。"
    };

    private static final String[] STORM_END_LINES = {
            "搞定。下一个。",
            "都倒了？那走吧。",
            "累死了。"
    };

    private static final String[] BURST_LINES = {
            "就是现在！",
            "时机到了。",
            "快上！",
            "全部——动起来！"
    };

    private static final String[] ENERGY_OUT_LINES = {
            "笼手……没转起来。",
            "等我一下。缓一缓就好。",
            "能量空了。靠你们了。",
            "给我几秒。"
    };

    private static final String[] CHARGE_GAIN_LINES = {
            "好了。",
            "回来了。",
            "还能打。",
            "继续。"
    };

    private static final String[] CONTROLLED_LINES = {
            "……啊。",
            "等等。我没事。",
            "刚才怎么了？",
            "咕，我的头。",
            "我还在。"
    };

    private static final String[] HURT_LINES = {
            "嘶——没事。",
            "擦到了。继续。",
            "小伤。别慌。",
            "别管我，稳住你自己。"
    };

    private static final String[] LOW_HP_LINES = {
            "还行……死不了。",
            "小伤。别管我。",
            "我还能打。",
            "别过来！我自己的事。",
            "……有点疼。没事。"
    };

    private static final String[] KILL_LINES = {
            "对不起。",
            "走好。",
            "我会记住你的。",
            "又一个……没事。我扛得住。",
            "不疼了。睡吧。",
            "你尽力了。",
            "别怕。已经结束了。",
            "我送你回去。",
            "（轻声）……安息。"
    };

    private static final String[] DEATH_LINES = {
            "……这次，真的站不起来了。",
            "对不起……剩下的交给你们。",
            "终于……能歇会儿了。"
    };

    private static final TextUtil.Lexicon LEXICON = lexiconOf(
            MOMENT_IDLE, IDLE_LINES,
            MOMENT_SPAWN, SPAWN_LINES,
            MOMENT_WEAPON_HIT, WEAPON_HIT_LINES,
            MOMENT_GRENADE_CAST, GRENADE_CAST_LINES,
            MOMENT_GRENADE_FIELD, GRENADE_FIELD_LINES,
            MOMENT_CHAIN_FIRST, CHAIN_FIRST_LINES,
            MOMENT_CHAIN_REFRESH, CHAIN_REFRESH_LINES,
            MOMENT_CHAIN_FINAL, CHAIN_FINAL_LINES,
            MOMENT_STORM_START, STORM_START_LINES,
            MOMENT_STORM_STAGE_1, STORM_1_LINES,
            MOMENT_STORM_STAGE_2, STORM_2_LINES,
            MOMENT_STORM_STAGE_3, STORM_3_LINES,
            MOMENT_STORM_END, STORM_END_LINES,
            MOMENT_BURST, BURST_LINES,
            MOMENT_ENERGY_OUT, ENERGY_OUT_LINES,
            MOMENT_CHARGE_GAIN, CHARGE_GAIN_LINES,
            MOMENT_CONTROLLED, CONTROLLED_LINES,
            MOMENT_HURT, HURT_LINES,
            MOMENT_LOW_HP, LOW_HP_LINES,
            MOMENT_KILL, KILL_LINES,
            MOMENT_DEATH, DEATH_LINES
    );

    // ===== 测试与描述符 =====

    static final List<String> ALL_MOMENTS = List.of(
            MOMENT_IDLE, MOMENT_SPAWN, MOMENT_WEAPON_HIT,
            MOMENT_GRENADE_CAST, MOMENT_GRENADE_FIELD,
            MOMENT_CHAIN_FIRST, MOMENT_CHAIN_REFRESH, MOMENT_CHAIN_FINAL,
            MOMENT_STORM_START, MOMENT_STORM_STAGE_1, MOMENT_STORM_STAGE_2, MOMENT_STORM_STAGE_3,
            MOMENT_STORM_END, MOMENT_BURST, MOMENT_ENERGY_OUT, MOMENT_CHARGE_GAIN,
            MOMENT_CONTROLLED, MOMENT_HURT, MOMENT_LOW_HP, MOMENT_KILL, MOMENT_DEATH);

    static List<String> allLines() {
        List<String> out = new java.util.ArrayList<>();
        for (String[] group : List.of(IDLE_LINES, SPAWN_LINES, WEAPON_HIT_LINES,
                GRENADE_CAST_LINES, GRENADE_FIELD_LINES, CHAIN_FIRST_LINES, CHAIN_REFRESH_LINES,
                CHAIN_FINAL_LINES, STORM_START_LINES, STORM_1_LINES, STORM_2_LINES, STORM_3_LINES,
                STORM_END_LINES, BURST_LINES, ENERGY_OUT_LINES, CHARGE_GAIN_LINES,
                CONTROLLED_LINES, HURT_LINES, LOW_HP_LINES, KILL_LINES, DEATH_LINES)) {
            out.addAll(List.of(group));
        }
        return List.copyOf(out);
    }

    /** 组件描述符，保留自类型以确保其它组件可按本类查找。 */
    public static final class Specification
            extends FloatingTextComponent.Specification<SayakaFloatingTextComponent> {

        public Specification() {
            super(Component.text("芹泽沙耶香语音"),
                    List.of(
                            Component.text("空闲与自言自语：14 句（疲惫但温吞的独白）"),
                            Component.text("主武器命中：10 句；受击 4 句 / 濒死 5 句 / 失神恢复 5 句"),
                            Component.text("榴弹：释放 5 句 / 场压制 4 句；连斩：首斩 4 / 刷新 4 / 收尾 3 句"),
                            Component.text("大招：起手 4 句 + 数拍「一/二/三」各 2 句 + 收尾 3 句"),
                            Component.text("状态：失衡爆发 4 句 / 能量耗尽 4 句 / 充能到账 4 句 / 死亡 3 句"),
                            Component.text("击杀：9 句（「对不起。走好。」的送别口吻）"),
                            Component.text("全部台词加粗、按语义选用 19 种浮现风格；黑红主题配色")
                    ));
            requires(VitalsComponent.class);
        }

        @Override
        protected FloatingTextComponent createComponent(String id, ComponentServicesPort services) {
            return new SayakaFloatingTextComponent(id, services, this);
        }
    }
}
