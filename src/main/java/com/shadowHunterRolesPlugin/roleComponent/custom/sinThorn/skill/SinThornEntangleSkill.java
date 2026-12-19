package com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.skill;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.ScheduledHandle;
import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.TaskComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import com.shadowHunterRolesPlugin.roleComponent.custom.sinThorn.SinThornVfx;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffectType;
import java.util.List;

/** 「罪棘」一技能「罪棘缠」，1 秒前摇期间展示旋转生长粒子与附魔光效，结束后对半径 7 格敌人造成 8 点物理伤害、2 秒缓慢 255 与 2 秒失明并进入 7 秒冷却。 */
public class SinThornEntangleSkill extends Skill {

    public static final String ID = "sinThorn_skill_entangle";

    private static final long WINDUP_TICKS = 20L;

    private static final long WINDUP_FRAME_INTERVAL_TICKS = 2L;

    private static final int WINDUP_FRAMES = 10;

    private static final double ENTANGLE_RADIUS = 7.0;

    private static final double ENTANGLE_DAMAGE = 8.0;

    private static final int DEBUFF_DURATION_TICKS = 40;

    private static final int SLOWNESS_AMPLIFIER = 255;

    private BuffComponent buff;
    private VitalsComponent vitals;
    private TaskComponent timer;

    private ScheduledHandle castTask;

    /** 前摇引导中标志，用于显示附魔光效并阻挡重复施放。 */
    private boolean channelling = false;

    private HotbarRenderComponent render;

    public SinThornEntangleSkill(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends Skill.Specification<SinThornEntangleSkill> {

        public Specification() {
            super(Component.text("罪棘缠"),
                    List.of(Component.text("1秒前摇后，召唤荆棘缠绕7格内所有敌人：8点物理伤害、2秒缓慢255与失明")),
                    140,
                    0,
                    Material.QUARTZ);
            requires(BuffComponent.class).requires(VitalsComponent.class).requires(TaskComponent.class)
                    .requires(HotbarRenderComponent.class)
                    .requires(FactionComponent.class);
        }

        @Override
        public SinThornEntangleSkill create(String id, ComponentServicesPort services) {
            return new SinThornEntangleSkill(id, services, this);
        }
    }

    @Override
    public void start() {
        buff = svc().components().get(BuffComponent.class);
        vitals = svc().components().get(VitalsComponent.class);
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

        if (channelling) {
            return;
        }

        caster.getWorld().playSound(caster.getLocation().clone(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.7f);

        channelling = true;
        repaint();

        for (int frame = 1; frame <= WINDUP_FRAMES; frame++) {
            final int f = frame;
            timer.addScheduleLater(this, f * WINDUP_FRAME_INTERVAL_TICKS, () -> windupFrame(f));
        }

        castTask = timer.addScheduleLater(this, WINDUP_TICKS, () -> {
            channelling = false;
            startCooldown();
            repaint();

            Player owner = svc().self().player();
            if (owner == null || owner.isDead() || !owner.isOnline()) {
                return;
            }

            Location center = owner.getLocation();
            drawThornRing(center);

            for (Player victim : center.getNearbyPlayers(ENTANGLE_RADIUS)) {
                if (victim == null || victim.equals(owner)) continue;
                if (victim.isDead() || !victim.isOnline() || victim.getHealth() <= 0d) continue;
                if (!svc().components().get(FactionComponent.class).isHostile(victim)) continue;

                vitals.physicalDamage(victim, owner, ENTANGLE_DAMAGE);
                buff.applyPotionEffectTo(victim, PotionEffectType.SLOWNESS, DEBUFF_DURATION_TICKS, SLOWNESS_AMPLIFIER);
                buff.applyPotionEffectTo(victim, PotionEffectType.BLINDNESS, DEBUFF_DURATION_TICKS, 0);
            }

            center.getWorld().playSound(center, Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1f, 0.6f);
        });

    }

    /** 绘制单帧前摇特效，在角色四周斜角生成绕身旋转的单个生长粒子。 */
    private void windupFrame(int frame) {
        Player owner = svc().self().player();
        if (owner == null || owner.isDead() || !owner.isOnline()) {
            return;
        }
        World world = owner.getWorld();
        if (world == null) {
            return;
        }

        Location center = owner.getLocation();
        double phase = frame * 0.7d;                 
        double radius = 1.25d;

        for (int i = 0; i < 4; i++) {
            double angle = Math.PI / 4d + phase + i * (Math.PI / 2d);   
            Location at = center.clone().add(Math.cos(angle) * radius, 0.9d, Math.sin(angle) * radius);
            world.spawnParticle(Particle.HAPPY_VILLAGER, at, 1, 0, 0, 0, 0);
        }
    }

    private void drawThornRing(Location center) {
        Particle.DustOptions options = new Particle.DustOptions(org.bukkit.Color.fromRGB(70, 15, 35), 1f);
        int points = 64;
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2d * i / points;
            double x = Math.cos(angle) * ENTANGLE_RADIUS;
            double z = Math.sin(angle) * ENTANGLE_RADIUS;
            center.getWorld().spawnParticle(Particle.DUST, center.clone().add(x, 0.3, z), 1, 0, 0, 0, options);
        }
        SinThornVfx.spawnBurst(center.getWorld(), center, 24, 0.8d, Particle.CRIT);
    }

    /** 前摇引导期间为技能物品附加附魔光效提示。 */
    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        if (!channelling) {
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
        if (castTask != null) {
            castTask.cancel();
            castTask = null;
        }
        channelling = false;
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
