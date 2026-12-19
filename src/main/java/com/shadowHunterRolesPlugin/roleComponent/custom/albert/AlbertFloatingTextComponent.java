package com.shadowHunterRolesPlugin.roleComponent.custom.albert;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.List;

/** 艾尔伯特的悬浮文本台词库，按场合切换砸地或淡入淡出样式与紫黑白红主题配色。 */
public class AlbertFloatingTextComponent extends FloatingTextComponent {

    public static final String ID = "albert_floating_text";

    public static final String MOMENT_MELEE_HIT = "melee_hit";
    public static final String MOMENT_SHOT_HIT = "shot_hit";
    public static final String MOMENT_LOCK = "lock";
    public static final String MOMENT_SKILL_1 = "skill_assemble";
    public static final String MOMENT_SKILL_2 = "skill_hunt_order";
    public static final String MOMENT_SKILL_3 = "skill_thrust";
    public static final String MOMENT_SKILL_4 = "skill_overload";
    public static final String MOMENT_KILL_MARKED = "kill_marked";
    public static final String MOMENT_KILL_DRONE = "kill_drone";
    public static final String MOMENT_FULL = "drones_full";
    public static final String MOMENT_NO_DRONE = "drones_none";
    public static final String MOMENT_CLOAK = "cloak";
    public static final String MOMENT_SENTRY = "sentry_alarm";
    public static final String MOMENT_SHIELD = "shield_trigger";
    public static final String MOMENT_CONTROLLED = "controlled";
    public static final String MOMENT_OVERLOAD = "overload_after";

    private static final int COLD_GRAY_PURPLE = 0x9E9AB8;

    private static final int COLD_WHITE = 0xF2F6FF;

    private static final int DULL_RED = 0xC03A34;

    private static final int KILL_PALE = 0xE6E2F5;

    private static final int DRONE_WHITE = 0xFFFFFF;

    private static final int ALERT_AMBER = 0xFF8A28;

    private static final int CLOAK_VIOLET = 0xC9B8FF;

    private static final int OVERLOAD_RED = 0xDE2A2C;

    private static final double CAST_FALL_HEIGHT = 6.0d;

    private static final double EMPHASIS_FALL_HEIGHT = 4.0d;

    private static final double LIGHT_FALL_HEIGHT = 3.0d;

    private final TextUtil.Lexicon lexicon = buildLexicon();

    private static final int COMBAT_LINE_GAP_TICKS = 25;

    private int lastCombatLineTick = -1000;

    public AlbertFloatingTextComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    // ===== 外部触发入口 =====

    /** 按技能时刻排队播放 1 到 2 句台词。 */
    public int saySkill(Player who, String moment) {
        return sayBurst(who, moment, 1, 2, castBurstGapTicks());
    }

    /** 播放单句状态台词，高频命中类自带内部节流。 */
    public boolean saySpecial(Player who, String moment) {
        if (moment == null) {
            return false;
        }
        boolean combat = MOMENT_MELEE_HIT.equals(moment) || MOMENT_SHOT_HIT.equals(moment);
        if (combat) {
            int now = org.bukkit.Bukkit.getCurrentTick();
            if (now - lastCombatLineTick < COMBAT_LINE_GAP_TICKS) {
                return false;
            }
            lastCombatLineTick = now;
        }
        return say(who, moment, null);
    }

    // ===== 样式与外观 =====

    @Override
    public void start() {
        super.start();
    }

    @Override
    protected TextUtil.Lexicon lexicon() {
        return lexicon;
    }

    @Override
    protected TextUtil.Style styleFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE, MOMENT_HURT, MOMENT_LOW_HP, MOMENT_CLOAK -> TextUtil.Style.PLAIN_FADE;
            default -> TextUtil.Style.GROUND_SMASH;
        };
    }

    @Override
    protected TextUtil.Look lookFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_CAST, MOMENT_SKILL_1, MOMENT_SKILL_2, MOMENT_SKILL_3 ->
                    TextUtil.Look.glowOf(COLD_WHITE).withBold();
            case MOMENT_SKILL_4, MOMENT_OVERLOAD ->
                    TextUtil.Look.gradientOf(OVERLOAD_RED).withTremble().withBold();
            case MOMENT_HURT, MOMENT_LOW_HP ->
                    TextUtil.Look.colored(DULL_RED).withTremble().withBold();
            case MOMENT_KILL, MOMENT_KILL_MARKED ->
                    TextUtil.Look.glowOf(KILL_PALE).withBold();
            case MOMENT_KILL_DRONE, MOMENT_FULL, MOMENT_NO_DRONE ->
                    TextUtil.Look.glowOf(DRONE_WHITE).withBold();
            case MOMENT_LOCK, MOMENT_SHOT_HIT, MOMENT_SENTRY ->
                    TextUtil.Look.colored(ALERT_AMBER).withBold();
            case MOMENT_SHIELD ->
                    TextUtil.Look.glowOf(DRONE_WHITE).withTremble().withBold();
            case MOMENT_CLOAK ->
                    TextUtil.Look.colored(CLOAK_VIOLET).withBold();
            case MOMENT_CONTROLLED ->
                    TextUtil.Look.colored(DULL_RED).withTremble().withBold();
            case MOMENT_SPAWN ->
                    TextUtil.Look.glowOf(COLD_WHITE).withBold();
            case MOMENT_MELEE_HIT ->
                    TextUtil.Look.colored(COLD_WHITE).withBold();
            default ->
                    TextUtil.Look.colored(COLD_GRAY_PURPLE).withBold();
        };
    }

    @Override
    protected double groundOffsetFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_CAST, MOMENT_SKILL_1, MOMENT_SKILL_2, MOMENT_SKILL_3, MOMENT_SKILL_4 ->
                    CAST_FALL_HEIGHT;
            case MOMENT_KILL, MOMENT_KILL_MARKED, MOMENT_KILL_DRONE, MOMENT_OVERLOAD,
                 MOMENT_FULL, MOMENT_NO_DRONE, MOMENT_SPAWN ->
                    EMPHASIS_FALL_HEIGHT;
            default -> LIGHT_FALL_HEIGHT;
        };
    }

    @Override
    protected int speedFor(String moment) {
        String key = moment == null ? "" : moment;
        return switch (key) {
            case MOMENT_IDLE -> 95;
            case MOMENT_HURT, MOMENT_LOW_HP -> 110;
            default -> 125;
        };
    }

    @Override
    protected int castBurstMin() {
        return 1;
    }

    @Override
    protected int castBurstMax() {
        return 2;
    }

    @Override
    protected int castBurstGapTicks() {
        return 6;
    }

    @Override
    protected boolean idleEnabled() {
        return true;
    }

    @Override
    protected boolean lowHpEnabled() {
        return true;
    }

    // ===== 词库 =====

    private static TextUtil.Lexicon buildLexicon() {
        return lexiconOf(
                MOMENT_IDLE, new String[]{
                        "未来像雾……可我已经学会在雾里装填。",
                        "他们叫它秩序。我只闻到铁锈和灰。",
                        "无人机没有信仰，它们只听从坐标。真羡慕。",
                        "如果这条路注定烧尽，那就让它照亮一点什么。",
                        "我不确定明天会不会来，但今天得有人扣下扳机。",
                        "有什么东西在响……是在催我。",
                        "我只负责今天。",
                        "我犯下的错，只能我来弥补。"
                },
                MOMENT_SPAWN, new String[]{
                        "构筑者铳剑——升空。",
                        "零件够用，坐标清晰。",
                        "路已经选好了。剩下的交给今天。"
                },
                MOMENT_MELEE_HIT, new String[]{
                        "过来。", "命中。", "你被写进猎杀名单了。",
                        "让开，或者倒下。", "以你们的方式，暴力。",
                        "零件入膛，无人机升空。"
                },
                MOMENT_SHOT_HIT, new String[]{
                        "亚音速穿甲——穿透。", "标记完成。慢慢毒发吧。",
                        "猎杀目标，确认。", "别躲。", "标记……你完了。",
                        "六发，够写一段墓志铭。"
                },
                MOMENT_SKILL_1, new String[]{
                        "高斯装配——升空。", "零件够了，展开无人机。",
                        "哨戒就位。谁越线，谁留下。", "编队刷新，全部开火。",
                        "看住这片区域。", "天空归我。"
                },
                MOMENT_SKILL_2, new String[]{
                        "猎杀指令：集火。", "信号已发，那片区域不要留活口。",
                        "无人机，锁定猎杀目标。", "五秒集火。够撕碎他们。",
                        "标记他们，一个都别漏。", "目标区域锁定——开火。"
                },
                MOMENT_SKILL_3, new String[]{
                        "全功率推进——穿过去。", "墙挡不住我。", "诱饵留下，我们走。",
                        "别被追上。", "只是换条路。", "两次储备，够我绕到他们背后。"
                },
                MOMENT_SKILL_4, new String[]{
                        "过载协议——全部引爆。", "无人机，最后一道命令：清场。",
                        "用你们换一条路。", "看看谁能活下来吧。", "这也许是天罚吧。",
                        "继续烧起来吧。", "点火。"
                },
                MOMENT_KILL, new String[]{
                        "又少一颗钉子。", "浪费时间。", "渣滓。",
                        "无人机记下了。", "下一个。", "别挡路。", "出局。"
                },
                MOMENT_KILL_MARKED, new String[]{
                        "目标清除。补充一架无人机。", "猎杀完成。你跑不掉的。",
                        "标记解除——以死亡的方式。"
                },
                MOMENT_KILL_DRONE, new String[]{
                        "它替我开了枪。", "看，天空也会审判。", "无人机，干得漂亮。"
                },
                MOMENT_FULL, new String[]{
                        "编队满员。天空是我们的。", "四架就位。该清场了。",
                        "你们永远是我的王牌。"
                },
                MOMENT_NO_DRONE, new String[]{
                        "啧。", "还有机会。", "这算什么。"
                },
                MOMENT_LOW_HP, new String[]{
                        "还能走。还能开枪。", "别急着庆祝，我还没倒。",
                        "还没输。", "即便如此……", "别停……继续走……", "不甘心。"
                },
                MOMENT_CLOAK, new String[]{
                        "以逸代劳。", "安静点……猎杀刚刚开始。"
                },
                MOMENT_SENTRY, new String[]{
                        "哨戒报警——有人进来了。", "有人踩线了。准备集火。"
                },
                MOMENT_SHIELD, new String[]{
                        "主动防御触发。", "又挡下一发……"
                },
                MOMENT_LOCK, new String[]{
                        "猎杀目标确认。别让他跑。", "找到你了。"
                },
                MOMENT_CONTROLLED, new String[]{
                        "控制不了我……。", "想让我跪下？你不够格。"
                },
                MOMENT_OVERLOAD, new String[]{
                        "过载结束。", "让火焰烧的大一些吧。"
                },
                MOMENT_HURT, new String[]{
                        "……", "记下了。", "不疼。", "继续。",
                        "这点代价，算轻的。"
                }
        );
    }

    public static final class Specification extends FloatingTextComponent.Specification<AlbertFloatingTextComponent> {

        public Specification() {
            super(Component.text("独白").color(NamedTextColor.LIGHT_PURPLE),
                    List.of(Component.text("状态改变时，周身浮现风格化文本"),
                            Component.text("空闲 / 施法 / 受击 / 击杀 / 濒死 / 登场各有一组台词"),
                            Component.text("另有无人机、哨戒、隐形、主动防御、过载等专属台词")));
            requires(VitalsComponent.class);
        }

        @Override
        protected FloatingTextComponent createComponent(String id, ComponentServicesPort services) {
            return new AlbertFloatingTextComponent(id, services, this);
        }
    }
}
