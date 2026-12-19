package com.shadowHunterRolesPlugin.roleComponent.custom.lin.passive;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinSound;
import com.shadowHunterRolesPlugin.roleComponent.custom.lin.LinVfx;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.NamespacedKey;

import java.util.List;

/**
 * 「林」被动「殉道」，在特殊值归零时接管惩罚，累计扣除 4 点生命上限与 15 点血量（保底 0.5），回复特殊值至 50 并显示红色加粗提示、爆炸粒子与身后白色十字架。
 * <p>装配点已关闭默认归零惩罚，上限惩罚在本次在役期间累计并在停用换角色时清零。
 */
public class LinMartyrPassive extends PassiveSkill {

    public static final String ID = "lin_passive_martyr";

    public static final double HEALTH_CAP_PENALTY = 4.0d;

    public static final double HEALTH_LOSS = 15.0d;

    public static final int RESTORE_SANTE = 50;

    private static final double MIN_HEALTH_AFTER_LOSS = 0.5d;

    /** 殉道生命上限修饰符的私有键，同键重写实现累计扣减，停用时按键移除。 */
    private static final NamespacedKey MARTYRDOM_KEY = KeyFactory.Registry.of("lin_martyrdom_penalty");

    private SanTEComponent sante;
    private VitalsComponent vitals;
    private BuffComponent buff;

    private SanTEComponent.Listener santeListener;

    private int martyrCount;

    private boolean resolving;

    public LinMartyrPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<LinMartyrPassive> {

        public Specification() {
            super(Component.text("殉道"),
                    List.of(
                            Component.text("特殊值归零时不受到特殊值惩罚"),
                            Component.text("但永久扣除4点生命上限，同时减少15点血量"),
                            Component.text("回复特殊值到50，并留下白色十字架与爆炸粒子"),
                            Component.text("生命上限的扣除在本次在役期间累计，换角色即清零")
                    ));
            requires(SanTEComponent.class).requires(VitalsComponent.class).requires(BuffComponent.class);
        }

        @Override
        public LinMartyrPassive create(String id, ComponentServicesPort services) {
            return new LinMartyrPassive(id, services, this);
        }
    }

    @Override
    public void start() {
        sante = svc().components().get(SanTEComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
        buff = svc().components().get(BuffComponent.class);
        martyrCount = 0;
        resolving = false;
        if (sante != null) {
            santeListener = sante.addListener(this, this::onSanTEChange);
        }
    }

    /** 停用时撤销监听、移除殉道生命上限修饰符并重置计数。 */
    @Override
    public void stop() {
        if (sante != null && santeListener != null) {
            sante.removeListener(santeListener);
            santeListener = null;
        }
        if (vitals != null) {
            vitals.removeHealthModifier(MARTYRDOM_KEY);
        }
        martyrCount = 0;
        resolving = false;
    }

    /** 监听特殊值变更，归零时触发一次殉道。 */
    public void onSanTEChange(SanTEComponent.Change change) {
        if (change == null || resolving) {
            return;
        }
        if (change.current() > 0) {
            return;
        }
        Player owner = svc().self().player();
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            return;
        }
        resolving = true;
        try {
            runMartyrdom(owner);
        } finally {
            resolving = false;
        }
    }

    /** 执行一次殉道结算，累计扣减生命上限与血量、回复特殊值并播放表现。 */
    private void runMartyrdom(Player owner) {
        martyrCount++;
        if (vitals != null) {
            double cap = VitalsComponent.BASE_MAX_HEALTH - HEALTH_CAP_PENALTY * martyrCount;
            vitals.applyHealthModifier(MARTYRDOM_KEY, Math.max(1d, cap));
        }

        double current = owner.getHealth();
        owner.setHealth(Math.max(MIN_HEALTH_AFTER_LOSS, current - HEALTH_LOSS));

        if (sante != null) {
            sante.set(RESTORE_SANTE);
        }

        owner.sendActionBar(Component.text("==殉道==", NamedTextColor.RED, TextDecoration.BOLD));

        Location at = owner.getLocation().clone();
        LinVfx.martyrBurst(owner.getWorld(), at);
        LinVfx.martyrCross(owner.getWorld(), at, owner.getEyeLocation().getDirection());
        LinSound.martyrSound(owner.getWorld(), at);
    }

    // ===== 状态读口 =====

    public int martyrCount() {
        return martyrCount;
    }

    /** 计算累计殉道指定次数后的生命上限总量，下限为 1。 */
    public static double healthCapAfter(int martyrCount) {
        int times = Math.max(0, martyrCount);
        return Math.max(1d, VitalsComponent.BASE_MAX_HEALTH - HEALTH_CAP_PENALTY * times);
    }

    /** 计算扣除 15 点血量后的剩余生命，下限为 {@value #MIN_HEALTH_AFTER_LOSS}。 */
    public static double healthAfterLoss(double currentHealth) {
        return Math.max(MIN_HEALTH_AFTER_LOSS, currentHealth - HEALTH_LOSS);
    }

    static int currentTick() {
        return Bukkit.getCurrentTick();
    }
}
