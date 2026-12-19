package com.shadowHunterRolesPlugin.roleComponent.custom.voice;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.core.util.TextUtil;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FloatingTextComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;

import java.util.List;
import java.util.Map;

/** 通用剧本化悬浮语音组件，通过注入 {@link Script} 台词表按影都或猎影人两套语气自动触发登场、空闲、受击、濒死、击杀与死亡台词，施法台词由技能侧显式调用。 */
public class ScriptedVoiceComponent extends FloatingTextComponent {

    public static final String ID = "role_voice_script";

    /** 自定义死亡遗言时刻，在 {@link #onDamaged} 检测到血量归零时触发。 */
    public static final String MOMENT_DEATH = "death";

    private final Script script;

    public ScriptedVoiceComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
        this.script = specification.script();
    }

    @Override
    protected TextUtil.Lexicon lexicon() {
        return TextUtil.Lexicon.of(script.lines());
    }

    @Override
    protected TextUtil.Style styleFor(String moment) {
        return script.styleFor(moment);
    }

    @Override
    protected TextUtil.Look lookFor(String moment) {
        return script.lookFor(moment);
    }

    @Override
    protected float scaleFor(String moment) {
        return MOMENT_KILL.equals(moment) ? 1.25f : 1.0f;
    }

    @Override
    protected int idleIntervalTicks() {
        return script.idleIntervalTicks();
    }

    @Override
    protected int idleJitterTicks() {
        return script.idleJitterTicks();
    }

    @Override
    protected double idleChance() {
        return script.idleChance();
    }

    @Override
    protected double hurtChance() {
        return script.hurtChance();
    }

    @Override
    public void onDamaged(org.bukkit.entity.Player source, double amount) {
        super.onDamaged(source, amount);
        org.bukkit.entity.Player self = svc().self() == null ? null : svc().self().player();
        if (self != null && (self.isDead() || self.getHealth() <= 0d)) {
            say(self, MOMENT_DEATH, null);
        }
    }

    /** 不可变角色语音台词表，含各时刻候选台词与语气阵营标记。 */
    public static final class Script {

        private final Map<String, List<String>> lines;
        private final TextUtil.Look calmLook;
        private final TextUtil.Look intenseLook;
        private final boolean shadowTone;
        private final int idleIntervalTicks;
        private final int idleJitterTicks;
        private final double idleChance;
        private final double hurtChance;

        public Script(Map<String, List<String>> lines, TextUtil.Look calmLook, TextUtil.Look intenseLook,
                      boolean shadowTone, int idleIntervalTicks, int idleJitterTicks,
                      double idleChance, double hurtChance) {
            this.lines = lines;
            this.calmLook = calmLook;
            this.intenseLook = intenseLook;
            this.shadowTone = shadowTone;
            this.idleIntervalTicks = idleIntervalTicks;
            this.idleJitterTicks = idleJitterTicks;
            this.idleChance = idleChance;
            this.hurtChance = hurtChance;
        }

        public Map<String, List<String>> lines() {
            return lines;
        }

        public boolean shadowTone() {
            return shadowTone;
        }

        public int idleIntervalTicks() {
            return idleIntervalTicks;
        }

        public int idleJitterTicks() {
            return idleJitterTicks;
        }

        public double idleChance() {
            return idleChance;
        }

        public double hurtChance() {
            return hurtChance;
        }

        TextUtil.Style styleFor(String moment) {
            String key = moment == null ? MOMENT_IDLE : moment;
            return switch (key) {
                case MOMENT_SPAWN -> TextUtil.STYLE_WHISPER;
                case MOMENT_KILL -> TextUtil.STYLE_BURST;
                case MOMENT_HURT, MOMENT_LOW_HP -> TextUtil.STYLE_GLITCH;
                case MOMENT_CAST -> TextUtil.STYLE_EMPHASIS;
                default -> TextUtil.STYLE_CALM;
            };
        }

        TextUtil.Look lookFor(String moment) {
            String key = moment == null ? MOMENT_IDLE : moment;
            return switch (key) {
                case MOMENT_CAST, MOMENT_KILL, MOMENT_HURT, MOMENT_LOW_HP -> intenseLook;
                default -> calmLook;
            };
        }
    }

    public static final class Specification extends FloatingTextComponent.Specification<ScriptedVoiceComponent> {

        private final Script script;

        public Specification(Component displayName, List<Component> description, Script script) {
            super(displayName, description);
            this.script = script;
            requires(VitalsComponent.class);
        }

        public Script script() {
            return script;
        }

        @Override
        protected FloatingTextComponent createComponent(String id, ComponentServicesPort services) {
            return new ScriptedVoiceComponent(id, services, this);
        }
    }
}
