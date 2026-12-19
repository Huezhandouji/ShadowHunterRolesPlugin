package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 冷识二技能「召圣」，首次释放抬升全部共鸣圈并开启 5 秒窗口，再次释放召回逻辑箭，超时则引爆全部抬起共鸣圈，结算完成后进入冷却。 */
public class LetheSummonSkill extends Skill {

    public static final String ID = "lethe_summon_skill";

    // ===== 数值常量 =====

    private static final int COOLDOWN_TICKS = 200;

    private static final int WINDOW_TICKS = 100;

    private static final int LIFT_HEIGHT = 1;

    private static final int RECALL_SPEED = 40;

    private static final int DETONATE_RADIUS = 10;

    private static final int RECALL_WAIT_TIMEOUT_TICKS = 200;

    private static final int DETONATE_WAIT_TIMEOUT_TICKS = 20;

    // ===== 状态与依赖 =====

    private enum Phase {
        IDLE,
        WINDOW,
        RECALLING,
        DETONATING
    }

    private Phase phase = Phase.IDLE;

    private int windowTicksLeft;

    private int waitTicksLeft;

    private final List<Location> liftedPoints = new ArrayList<>();

    private LetheResonanceComponent resonance;
    private BuffComponent buff;
    private HotbarRenderComponent render;
    private LetheFloatingTextComponent voice;

    private LetheReshapeSkill reshape;

    public LetheSummonSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<LetheSummonSkill> {

        public Specification() {
            super(Component.text("召圣"),
                    List.of(
                            Component.text("第一次：全部共鸣圈原地上升" + LIFT_HEIGHT
                                    + "格，圈改为1秒/次且不再消失"),
                            Component.text("5秒内再次使用：圈以" + RECALL_SPEED
                                    + "格/秒飞回冷识，途中伤害由共鸣结算"),
                            Component.text("5秒内未再次使用：原地自爆，半径" + DETONATE_RADIUS + "格"),
                            Component.text("召回全部结束 / 自爆结束后开始冷却"),
                            Component.text("CD " + (COOLDOWN_TICKS / 20) + "s（技能完全结束后开始）")
                    ),
                    COOLDOWN_TICKS,
                    0,
                    Material.SOUL_LANTERN);
            requires(LetheResonanceComponent.class)
                    .requires(BuffComponent.class)
                    .requires(HotbarRenderComponent.class)
                    .requires(LetheFloatingTextComponent.class)
                    .requiresOptional(LetheReshapeSkill.class);
        }

        @Override
        public LetheSummonSkill create(String id, ComponentServicesPort services) {
            return new LetheSummonSkill(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        resonance = svc().components().get(LetheResonanceComponent.class);
        buff = svc().components().get(BuffComponent.class);
        render = svc().components().get(HotbarRenderComponent.class);
        voice = svc().components().get(LetheFloatingTextComponent.class);
        reshape = findComponent(LetheReshapeSkill.class);
    }

    @Override
    public void stop() {
        phase = Phase.IDLE;
        windowTicksLeft = 0;
        waitTicksLeft = 0;
        liftedPoints.clear();
        resonance = null;
        buff = null;
        render = null;
        voice = null;
        reshape = null;
    }

    // ===== 施放与状态机 =====

    @Override
    public void onCast(CastSignal signal) {
        if (signal.trigger() != CastTrigger.RIGHT_CLICK) {
            return;
        }
        if (isCoolingDown()) {
            return;
        }
        if (!canUse()) {
            return;
        }
        if (reshape != null && reshape.isChanneling()) {
            return;   
        }
        Player self = selfPlayer();
        if (self == null || resonance == null) {
            return;
        }
        switch (phase) {
            case IDLE -> lift(self);
            case WINDOW -> recall();
            default -> {
            }
        }
    }

    private void lift(Player self) {
        List<Location> before = safePoints(resonance.markedArrowPoints());
        int lifted = resonance.liftMarkedArrows();
        if (lifted <= 0) {
            LetheSound.denied(self.getWorld(), self.getLocation());
            return;
        }
        phase = Phase.WINDOW;
        windowTicksLeft = WINDOW_TICKS;
        waitTicksLeft = 0;
        liftedPoints.clear();
        liftedPoints.addAll(pairLiftedPoints(before, safePoints(resonance.markedArrowPoints())));

        say(self, LetheFloatingTextComponent.MOMENT_SUMMON_LIFT);
        repaint();
    }

    private void recall() {
        phase = Phase.RECALLING;
        waitTicksLeft = RECALL_WAIT_TIMEOUT_TICKS;
        resonance.recallLiftedArrows();
        say(selfPlayer(), LetheFloatingTextComponent.MOMENT_SUMMON_RECALL);
        repaint();
    }

    private void detonate() {
        phase = Phase.DETONATING;
        waitTicksLeft = DETONATE_WAIT_TIMEOUT_TICKS;
        resonance.detonateLiftedArrows();
        say(selfPlayer(), LetheFloatingTextComponent.MOMENT_SUMMON_DETONATE);
        repaint();
    }

    @Override
    public void update() {
        if (phase == Phase.IDLE) {
            return;   
        }
        Player self = selfPlayer();
        if (self == null || !self.isOnline() || self.isDead()) {
            phase = Phase.IDLE;
            windowTicksLeft = 0;
            waitTicksLeft = 0;
            liftedPoints.clear();
            return;
        }
        switch (phase) {
            case WINDOW -> tickWindow(self);
            case RECALLING -> tickRecalling();
            case DETONATING -> tickDetonating();
            default -> {
            }
        }
    }

    private void tickWindow(Player self) {
        windowTicksLeft--;
        if (windowTicksLeft <= 0) {
            detonate();
            return;
        }
        if (resonance == null || !resonance.hasLiftedArrows()) {
            phase = Phase.DETONATING;
            waitTicksLeft = 1;
            return;
        }
        if (windowTicksLeft % 3 == 0) {
            for (Location point : liftedPoints) {
                LetheVfx.summonHover(point.getWorld(), point);
            }
        }
        repaint();   
    }

    private void tickRecalling() {
        waitTicksLeft--;
        if (resonance == null || !resonance.isRecalling() || waitTicksLeft <= 0) {
            finish();
        }
    }

    private void tickDetonating() {
        waitTicksLeft--;
        if (resonance == null || !resonance.hasLiftedArrows() || waitTicksLeft <= 0) {
            finish();
        }
    }

    private void finish() {
        phase = Phase.IDLE;
        windowTicksLeft = 0;
        waitTicksLeft = 0;
        liftedPoints.clear();
        startCooldown();
        repaint();
    }

    // ===== 物品外观与工具 =====

    @Override
    public ItemStack baseItem(String id) {
        if (phase != Phase.WINDOW) {
            return super.baseItem(id);
        }
        ItemStack stack = new ItemStack(Material.LANTERN);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            double seconds = Math.max(0, windowTicksLeft) / 20d;
            meta.displayName(Component.text("召圣 · "
                    + String.format(Locale.ROOT, "%.1f", seconds) + "s"));
            meta.lore(getDescription());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @Override
    protected boolean canUse() {
        return buff == null || buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }

    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }

    private List<Location> safePoints(List<Location> points) {
        if (points == null || points.isEmpty()) {
            return List.of();
        }
        return points.stream()
                .filter(point -> point != null && point.getWorld() != null)
                .toList();
    }

    private List<Location> pairLiftedPoints(List<Location> before, List<Location> after) {
        if (before.isEmpty() || before.size() != after.size()) {
            return List.of();
        }
        List<Location> result = new ArrayList<>();
        for (int i = 0; i < after.size(); i++) {
            Location oldPoint = before.get(i);
            Location newPoint = after.get(i);
            if (!oldPoint.getWorld().equals(newPoint.getWorld())) {
                continue;
            }
            boolean sameColumn = Math.abs(oldPoint.getX() - newPoint.getX()) < 0.01d
                    && Math.abs(oldPoint.getZ() - newPoint.getZ()) < 0.01d;
            double rise = newPoint.getY() - oldPoint.getY();
            if (sameColumn && Math.abs(rise - LIFT_HEIGHT) < 0.01d) {
                result.add(newPoint.clone());
            }
        }
        return result;
    }

    private void repaint() {
        if (render != null) {
            render.requestRepaint();
        }
    }

    private void say(Player self, String moment) {
        if (voice != null && self != null) {
            voice.say(self, moment, null);
        }
    }

    // ===== 状态读口 =====

    public boolean isWindowActive() {
        return phase == Phase.WINDOW;
    }

    public int windowTicksLeft() {
        return phase == Phase.WINDOW ? Math.max(0, windowTicksLeft) : 0;
    }

    public boolean isAwaitingSettlement() {
        return phase == Phase.RECALLING || phase == Phase.DETONATING;
    }
}
