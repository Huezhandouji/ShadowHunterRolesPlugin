package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.SinThornVfx;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.passive.SinThornPassive;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;
import java.util.List;

/** 「罪棘」二技能「罪恶的辩护」，持续 5 秒每 0.5 秒刷新 8 点伤害吸收，同时强化「罪棘」尖牙至 0.5 秒攻速与范围群攻并绘制旋转电火花十字架，持续时间完全结束后进入 10 秒冷却。 */
public class SinDefenseSkill extends Skill {

    public static final String ID = "sinThorn_skill_defense";

    private static final int DURATION_TICKS = 100;

    private static final int REFRESH_INTERVAL_TICKS = 10;

    private static final int ABSORPTION_DURATION_TICKS = 15;

    private static final int ABSORPTION_AMPLIFIER = 1;

    private static final long VFX_FRAME_INTERVAL_TICKS = 2L;

    private static final double CROSS_PHASE_PER_FRAME = 0.08d;

    private static final double CROSS_ORBIT_RADIUS = 1.55d;

    private BuffComponent buff;
    private TaskComponent timer;

    private ScheduledHandle defenseTask;

    private ScheduledHandle vfxTask;

    private int elapsedTicks = 0;

    private double crossPhase = 0d;

    private boolean active = false;

    private HotbarRenderComponent render;

    public SinDefenseSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<SinDefenseSkill> {

        public Specification() {
            super(Component.text("罪恶的辩护"),
                    List.of(Component.text("5秒内每0.5秒刷新8点伤害吸收；期间[罪棘]攻速加快，并改为撕咬范围内所有敌人")),
                    200,
                    0,
                    Material.DEAD_BUSH);
            requires(BuffComponent.class).requires(TaskComponent.class).requires(HotbarRenderComponent.class);
        }

        @Override
        public SinDefenseSkill create(String id, ComponentServicesPort services) {
            return new SinDefenseSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        buff = svc().components().get(BuffComponent.class);
        timer = svc().components().get(TaskComponent.class);
        render = svc().components().get(HotbarRenderComponent.class);
    }

    private void repaint() {
        if (render != null) {
            render.requestRepaint();
        }
    }

    @Override
    public void onCast(CastSignal signal) {
        Player caster = svc().self().player();

        if (!buff.canCastSkill()) {
            return;
        }

        if (defenseTask != null) {
            return;
        }

        elapsedTicks = 0;
        crossPhase = 0d;
        setThornEmpowered(true);

        active = true;
        repaint();

        caster.getWorld().playSound(caster.getLocation().clone(), Sound.ENTITY_SHULKER_HURT_CLOSED, 1f, 0.8f);
        caster.getWorld().playSound(caster.getLocation().clone(), Sound.ENTITY_SHULKER_OPEN, 1f, 0.8f);

        defenseTask = timer.addScheduleRepeating(this, REFRESH_INTERVAL_TICKS, REFRESH_INTERVAL_TICKS, () -> {
            Player owner = svc().self().player();
            if (owner == null || owner.isDead() || !owner.isOnline()) {
                finishDefense();
                return;
            }

            buff.applyPotionEffect(PotionEffectType.ABSORPTION, ABSORPTION_DURATION_TICKS, ABSORPTION_AMPLIFIER);

            elapsedTicks += REFRESH_INTERVAL_TICKS;
            if (elapsedTicks >= DURATION_TICKS) {
                finishDefense();
            }
        });

        vfxTask = timer.addScheduleRepeating(this, VFX_FRAME_INTERVAL_TICKS, VFX_FRAME_INTERVAL_TICKS, () -> {
            Player owner = svc().self().player();
            if (owner == null || owner.isDead() || !owner.isOnline()) {
                return;
            }
            crossPhase += CROSS_PHASE_PER_FRAME;
            SinThornVfx.spawnOrbitingCrosses(owner.getWorld(),
                    owner.getLocation().clone().add(0, 1, 0),
                    CROSS_ORBIT_RADIUS, crossPhase, 4, 0.55d, 4, Particle.ELECTRIC_SPARK);
        });

    }

    /** 结束技能，取消刷新与特效任务、移除光效、关闭尖牙强化并启动冷却。 */
    private void finishDefense() {
        if (defenseTask != null) {
            defenseTask.cancel();
            defenseTask = null;
        }
        if (vfxTask != null) {
            vfxTask.cancel();
            vfxTask = null;
        }
        setThornEmpowered(false);
        elapsedTicks = 0;
        active = false;
        startCooldown();
        repaint();
    }

    private void setThornEmpowered(boolean value) {
        SinThornPassive thorn = getComponent(SinThornPassive.class);
        if (thorn != null) {
            thorn.setEmpowered(value);
        }
    }

    /** 生效期间为技能物品附加附魔光效提示。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (!active) {
            return stack;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setEnchantmentGlintOverride(Boolean.TRUE);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    @Override
    public void stop() {
        if (defenseTask != null) {
            defenseTask.cancel();
            defenseTask = null;
        }
        if (vfxTask != null) {
            vfxTask.cancel();
            vfxTask = null;
        }
        setThornEmpowered(false);
        elapsedTicks = 0;
        active = false;
    }

    @Override
    protected boolean canUse() {
        return buff.canCastSkill();
    }

    @Override
    protected int currentEnergy() {
        return getEnergyCost();
    }
}
