package com.shadowHunterRolesPlugin.roleComponent.custom.matina.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.List;

/** 「马提娜」的悬浮文本台词库，按当前狂暴层数在平静、怨气与狂暴三档词库间切换，全时刻统一使用 {@link TextUtil.Style#MITA_SCROLL} 风格。 */
public class MatinaFloatingTextComponent extends FloatingTextComponent {

    public static final String ID = "matina_floating_text";

    private static final double CAST_FALL_HEIGHT = 7d;

    private static final double EMOTE_FALL_HEIGHT = 4.5d;

    private static final double IDLE_SMASH_FALL_HEIGHT = 3.5d;

    private static final double CALM_SMASH_FALL_HEIGHT = 2.5d;

    private static final int CALM_SMASH_SPEED = 90;

    // ===== 档位阈值与配色 =====

    public static final int TIER_CALM_MAX = 9;

    public static final int TIER_ANGRY_MIN = 30;

    private static final int ANGRY_RED = 0xFF3A20;

    private static final int HOLY_WHITE = 0xFFFFFF;

    private static final int MUTTER_RED = 0xC06050;

    private static final int CALM_PALE = 0xE8E4FF;

    private static final int FRENZY_RED = 0xFF2010;

    private MatinaKuangPassive kuang;

    private final TextUtil.Lexicon calmLexicon = buildCalmLexicon();
    private final TextUtil.Lexicon strainedLexicon = buildStrainedLexicon();
    private final TextUtil.Lexicon frenzyLexicon = buildFrenzyLexicon();

    public MatinaFloatingTextComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    // ===== 生命周期与档位查询 =====

    @Override
    public void start() {
        super.start();
        this.kuang = getComponent(MatinaKuangPassive.class);
    }

    public int kuang() {
        return kuang == null ? 0 : kuang.kuang();
    }

    /** 按狂暴层数返回对应的语气档位。 */
    public static Tier tierOf(int kuang) {
        if (kuang >= TIER_ANGRY_MIN) {
            return Tier.FRENZY;
        }
        if (kuang > TIER_CALM_MAX) {
            return Tier.STRAINED;
        }
        return Tier.CALM;
    }

    public Tier tier() {
        return tierOf(kuang());
    }

    /** 语气档位，层数越高攻击性越强。 */
    public enum Tier {
        CALM,
        STRAINED,
        FRENZY
    }

    // ===== 三档词库 =====

    /** 按当前档位返回词库，缺词时依次向相邻档位兜底。 */
    private TextUtil.Lexicon tierLexicon() {
        return switch (tier()) {
            case FRENZY -> frenzyLexicon.withFallbackFrom(
                    () -> strainedLexicon.withFallbackFrom(() -> calmLexicon));
            case STRAINED -> strainedLexicon.withFallbackFrom(
                    () -> frenzyLexicon.withFallbackFrom(() -> calmLexicon));
            case CALM -> calmLexicon.withFallbackFrom(
                    () -> strainedLexicon.withFallbackFrom(() -> frenzyLexicon));
        };
    }

    /** 每次发言实时按当前狂暴层数选取词库。 */
    @Override
    protected TextUtil.Lexicon lexiconNow() {
        return tierLexicon();
    }

    /** 返回三档合并的兜底词库供基类初始化缓存。 */
    @Override
    protected TextUtil.Lexicon lexicon() {
        return tierLexicon();
    }

    /** 平静档词库（狂暴层数不高于 {@value #TIER_CALM_MAX}）。 */
    private static TextUtil.Lexicon buildCalmLexicon() {
        return lexiconOf(
                MOMENT_SPAWN, new String[]{
                        "圣光与你同在", "愿神庇佑你", "牧师·马提娜，为您祈祷",
                        "赞颂归于上主", "愿此间安宁", "我来，是为了救人",
                        "神爱世人", "以圣名问安", "愿光驱散黑暗"
                },
                MOMENT_IDLE, new String[]{
                        "愿主垂听", "圣光长明", "祷词在心中", "愿世人安眠",
                        "今夜无梦", "神说，要有光", "我替你们守着",
                        "愿苦难止于今日", "念一段经，静一静心",
                        "圣坛前，无需多言", "愿风也温柔", "怜悯所有迷途者",
                        "合掌，默祷", "光会记得每一个人", "愿你们被善待",
                        "这杖，只用来扶人", "神在看着，不必害怕", "我会一直在"
                },
                MOMENT_CAST, new String[]{
                        "以圣光之名", "愿主赦免你", "光明降临", "接受洗礼吧",
                        "神的慈悲在此", "让我治愈你", "圣言成真", "愿光洗净罪业",
                        "以圣典之名", "平静下来", "愿你得救", "光，落下"
                },
                MOMENT_HURT, new String[]{
                        "……无妨", "我不恨你", "愿主原谅你", "这点痛，我受得住",
                        "圣光护佑", "不必如此", "神仍爱你", "我为你祈祷",
                        "愿你的心，得以安宁", "我还站得住"
                },
                MOMENT_LOW_HP, new String[]{
                        "圣光……请再借我一点力量", "我……还不能倒下", "愿神与我同在",
                        "光明未尽", "还有人在等我祈祷", "神不会弃我",
                        "让我……再撑一会", "愿这具身躯，支撑到最后", "还未到安息之时",
                        "我答应过，要救人"
                },
                MOMENT_KILL, new String[]{
                        "愿你安息", "尘归尘，土归土", "主已收下你的灵魂",
                        "愿你来世安宁", "睡吧", "苦难已经结束", "罪业已清",
                        "神接纳了你", "归于光中", "愿你得解脱"
                }
        );
    }

    /** 怨气档词库（狂暴层数居中）。 */
    private static TextUtil.Lexicon buildStrainedLexicon() {
        return lexiconOf(
                MOMENT_SPAWN, new String[]{
                        "又上班了", "值班开始", "圣女的排班表上，又有你的名字",
                        "打卡，然后去死", "神说，今天也要加班", "神说要有光，我说要有加班费"
                },
                MOMENT_IDLE, new String[]{
                        "又是加班的一天", "值班表上写着我的名字", "工资没发，杖先发",
                        "我是圣女，不是牛马", "圣光也要交电费", "神说要有光，我说要有加班费",
                        "排班，又是我", "累了", "再撑一会", "神不休息，我也不休息",
                        "这份工，真难做", "他们的罪，我记着呢", "怎么还没到点下班",
                        "KPI……谁定的", "别催了，在救", "五天假？梦里",
                        "圣坛的灯油，也没人报销", "医者，亦可为刽子手",
                        "下一位，请上前赎罪"
                },
                MOMENT_CAST, new String[]{
                        "加班费，用命结", "别浪费我的时间", "快点结束，我要下班",
                        "这是神的意思，也是排班的", "又是加急单", "打完好收工",
                        "这单，算你加班", "结束你的值班", "别怕，比加班快"
                },
                MOMENT_HURT, new String[]{
                        "加班还挨打……", "这份工，真难做", "你敢打我？我还在值班",
                        "工伤，算谁的", "啧……", "这月绩效还要不要了",
                        "谁给你的胆子", "好，很好，我记下了", "工资都扣没了还打我"
                },
                MOMENT_LOW_HP, new String[]{
                        "值班还没结束", "不能死在下班前", "我还……没加班完",
                        "这月工资……还没领", "累了……但班还得值", "别让我死在工位上",
                        "排班表上……还有我", "撑住，撑到交班"
                },
                MOMENT_KILL, new String[]{
                        "下班了", "解脱了", "又送走一个", "你的班，到此为止",
                        "愿你来世不加班", "总算清净了", "可以歇一位了"
                }
        );
    }

    /** 狂暴档词库（狂暴层数不低于 {@value #TIER_ANGRY_MIN}）。 */
    private static TextUtil.Lexicon buildFrenzyLexicon() {
        return lexiconOf(
                MOMENT_SPAWN, new String[]{
                        "都给我滚来上班", "审判开始，一个都别跑", "忏悔吧，杂碎",
                        "苦难将至", "狂躁牧师·马提娜", "排班表上，全是死人",
                        "全员加班，直到死", "神？神也拦不住我"
                },
                MOMENT_IDLE, new String[]{
                        "都该忏悔", "都该下地狱", "他们……都该去死",
                        "一个个，全是废物", "谁再摸鱼我就净化谁", "考核不达标？死",
                        "排班！排班！排班！", "烦死了，全杀了省事",
                        "圣光？不如加班费", "这世道，就没一个好东西",
                        "再吵一句，我送你上路", "都别睡，陪我加班",
                        "杀光了，就不用排班了", "我说要光，谁不服",
                        "都欠收拾", "这杖，比谁都不好说话",
                        "怎么还没死，气死我了", "全给我闭嘴"
                },
                MOMENT_CAST, new String[]{
                        "审判！", "神罚降临", "去死吧", "跪下", "裁决",
                        "聆听你的报应", "以苦怒之名", "净化你，用血",
                        "加班费，用命结", "别怕，很快的", "起来，别装死",
                        "这是你的最后一班", "死了就不用排班了", "我宣布，你被开除",
                        "把命留下再走", "受死", "神谕已下，无人可免"
                },
                MOMENT_HURT, new String[]{
                        "你敢打我？找死", "我记住你了，等着", "好，很好，你完了",
                        "疼？我更疼", "你敢碰我", "我就该先杀了你",
                        "这一下，你拿命来还", "别急，我会亲手碾碎你",
                        "狂躁……压不住了", "你也配动手？"
                },
                MOMENT_LOW_HP, new String[]{
                        "我……死也要拉着你", "别想，我还没杀够", "神不会抛弃我？放屁",
                        "苦怒……未尽", "我偏不倒下", "全都得陪葬",
                        "还……不能死，还有账要算", "那就一起死",
                        "这点伤，也要不了我的命", "我要把这地方烧干净"
                },
                MOMENT_KILL, new String[]{
                        "安息？不如说是解脱", "下一位，滚上来", "这是神罚",
                        "死了，就别再排班了", "省了一个名额", "干净",
                        "终于安静了", "睡吧，永远别醒", "一个，还差很多",
                        "你的班，到此为止，连同命"
                }
        );
    }

    // ===== 风格与外观 =====

    /** 全时刻与全档位统一使用米塔滚地风格，语气差异由颜色、颤抖、加粗与语速表达。 */
    @Override
    protected TextUtil.Style styleFor(String moment) {
        return TextUtil.STYLE_MITA_SCROLL;
    }

    /** 按时刻与狂暴档位决定字体配色、颤抖与加粗外观。 */
    @Override
    protected TextUtil.Look lookFor(String moment) {
        String key = moment == null ? "" : moment;
        Tier tier = tier();
        switch (key) {
            case MOMENT_CAST:
                return (tier == Tier.FRENZY ? TextUtil.Look.glowOf(FRENZY_RED)
                        : TextUtil.Look.glowOf(HOLY_WHITE))
                        .withTremble().withBold();
            case MOMENT_SPAWN:
                return (tier == Tier.FRENZY ? TextUtil.Look.glowOf(FRENZY_RED)
                        : TextUtil.Look.glowOf(HOLY_WHITE)).withBold();
            case MOMENT_HURT:
            case MOMENT_LOW_HP:
                return TextUtil.Look.gradientOf(ANGRY_RED).withTremble().withBold();
            case MOMENT_KILL:
                return TextUtil.Look.glowOf(ANGRY_RED).withGradient().withBold();
            default:
                return switch (tier) {
                    case CALM -> TextUtil.Look.colored(CALM_PALE).withBold();
                    case STRAINED -> TextUtil.Look.colored(MUTTER_RED).withTremble().withBold();
                    case FRENZY -> TextUtil.Look.gradientOf(FRENZY_RED).withTremble().withBold();
                };
        }
    }

    /** 为砸地风格保留的各时刻下落高度配置，当前米塔滚地风格不使用该返回值。 */
    @Override
    protected double groundOffsetFor(String moment) {
        String key = moment == null ? "" : moment;
        if (MOMENT_CAST.equals(key)) {
            return CAST_FALL_HEIGHT;
        }
        switch (key) {
            case MOMENT_HURT:
            case MOMENT_LOW_HP:
            case MOMENT_KILL:
            case MOMENT_SPAWN:
                return EMOTE_FALL_HEIGHT;
            default:
                return tier() == Tier.CALM ? CALM_SMASH_FALL_HEIGHT : IDLE_SMASH_FALL_HEIGHT;
        }
    }

    @Override
    protected int speedFor(String moment) {
        String key = moment == null ? "" : moment;
        switch (key) {
            case MOMENT_CAST:
                return 130;
            case MOMENT_HURT:
            case MOMENT_LOW_HP:
            case MOMENT_KILL:
                return 115;
            default:
                return tier() == Tier.CALM ? CALM_SMASH_SPEED : 110;
        }
    }

    @Override
    protected int castBurstMin() {
        return 1;
    }

    @Override
    protected int castBurstMax() {
        return 3;
    }

    @Override
    protected int castBurstGapTicks() {
        return 7; 
    }

    /** 组件描述符，仅强依赖 {@link VitalsComponent}，狂暴被动按可选读取。 */
    public static final class Specification extends FloatingTextComponent.Specification<MatinaFloatingTextComponent> {

        public Specification() {
            super(Component.text("苦怒低语").color(NamedTextColor.RED),
                    List.of(Component.text("状态改变时，周身浮现风格化文本"),
                            Component.text("空闲 / 施法 / 受击 / 击杀 / 濒死 / 登场各有一组台词"),
                            Component.text("台词随狂暴层数在「神性 / 怨气 / 攻击性」三档间迁移")));
            requires(VitalsComponent.class);
        }

        @Override
        protected FloatingTextComponent createComponent(String id, ComponentServicesPort services) {
            return new MatinaFloatingTextComponent(id, services, this);
        }
    }
}
