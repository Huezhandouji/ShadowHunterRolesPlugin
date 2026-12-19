package com.shadowHunterRolesPlugin.roleComponent.custom.resist;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.ActiveComponent.AttackSignal;
import com.shadowHunterRolesPlugin.roleComponent.base.MainWeapon;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.FactionComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** 「抗争」主武器「斗争」（亮紫色加粗铁剑），攻击冷却 0.6 秒，命中对主目标造成击退 1 并随机触发月牙、直刺或裂地砸落剑气，对目标半径 5 格内敌人造成 10 点物理与 3 到 6 点特殊值伤害，附带 TNT 爆炸音效并增加 1 秒战斗时间。 */
public class ResistMainWeapon extends MainWeapon {

    public static final String ID = "resist_main_weapon";

    public static final String WEAPON_NAME = "▓抗争▓";

    public static final int ATTACK_COOLDOWN_TICKS = 12;

    public static final double AOE_RADIUS = 5.0d;

    public static final double KNOCKBACK_STRENGTH = 1.0d;

    public static final int VARIANT_CRESCENT = 0;   
    public static final int VARIANT_LANCE = 1;      
    public static final int VARIANT_SLAM = 2;       

    public static final int VARIANT_COUNT = 3;

    private static final double ATTACK_SPEED_VALUE = 100d;
    private static final NamespacedKey ATTACK_SPEED_KEY = KeyFactory.Registry.of("resist_attack_speed");

    private VitalsComponent vitals;
    private SanTEComponent sante;
    private BuffComponent buff;
    private FactionComponent faction;
    private ResistStrugglePassive passive;
    private ResistFloatingTextComponent voice;
    private HotbarRenderComponent render;

    private final Random random = new Random();

    private int nextAttackTick;

    private final List<ResistSwordSlam> slams = new ArrayList<>();

    public ResistMainWeapon(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends MainWeapon.Specification<ResistMainWeapon> {

        public Specification() {
            super(Component.text(WEAPON_NAME, NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD),
                    List.of(
                            Component.text("左键：击退 1，随机释放「月牙横斩 / 爆裂直刺 / 裂地砸落」三种剑气（TNT 音效）"),
                            Component.text("裂地砸落额外附带巨剑竖直砸落；以目标为心 5 格内所有敌人：10 物理 + 3~6 特殊值"),
                            Component.text("每次命中使战斗时间 +1 秒；攻击 CD 0.6 秒"),
                            Component.text("-----宁作死亡的武器")
                    ),
                    Material.IRON_SWORD, ATTACK_COOLDOWN_TICKS);
            requires(VitalsComponent.class).requires(SanTEComponent.class)
                    .requires(BuffComponent.class).requires(FactionComponent.class)
                    .requires(ResistStrugglePassive.class);
        }

        @Override
        public ResistMainWeapon create(String id, ComponentServicesPort services) {
            return new ResistMainWeapon(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        vitals = svc().components().get(VitalsComponent.class);
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        faction = svc().components().get(FactionComponent.class);
        passive = svc().components().get(ResistStrugglePassive.class);
        voice = getComponent(ResistFloatingTextComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        nextAttackTick = 0;
        slams.clear();
    }

    @Override
    public void stop() {
        for (ResistSwordSlam slam : slams) {
            slam.remove();
        }
        slams.clear();
        vitals = null;
        sante = null;
        buff = null;
        faction = null;
        passive = null;
        voice = null;
        render = null;
    }

    @Override
    protected boolean canUse() {
        Player owner = svc().self().player();
        if (owner == null) {
            return false;
        }
        if (ResistState.isLocked(owner, Bukkit.getCurrentTick())) {
            return false;
        }
        return buff == null || buff.canUseMainWeapon();
    }

    // ===== 近战攻击 =====

    @Override
    public void onAttack(AttackSignal signal) {
        Player owner = svc().self().player();
        Player victim = signal == null ? null : signal.victim();
        if (owner == null || victim == null) {
            return;
        }
        int now = Bukkit.getCurrentTick();
        if (now < nextAttackTick) {
            return;     
        }
        if (!canUse()) {
            return;
        }
        World world = victim.getWorld();
        if (world == null) {
            return;
        }
        nextAttackTick = now + ATTACK_COOLDOWN_TICKS;
        startCooldown(ATTACK_COOLDOWN_TICKS);

        double physical = passive != null ? passive.swordQiPhysical() : ResistStrugglePassive.SWORD_QI_PHYSICAL;
        int variant = random.nextInt(3);
        if (vitals != null) {
            vitals.physicalDamage(victim, owner, physical, KNOCKBACK_STRENGTH);
        }
        if (sante != null) {
            sante.decreaseSanTE(victim.getUniqueId(), rollSpecial());
        }
        victim.setNoDamageTicks(0);

        ResistVfx.swordQi(world, owner.getEyeLocation(),
                victim.getLocation().clone().add(0d, 1d, 0d), variant);
        ResistVfx.swordQiImpact(world, victim.getLocation(), variant);
        ResistVfx.aoeShockwave(world, victim.getLocation(), AOE_RADIUS);
        if (variant == VARIANT_SLAM) {
            ResistSwordSlam slam = ResistSwordSlam.spawn(world, victim.getLocation(), 6.0d);
            if (slam != null) {
                slams.add(slam);
            }
        }
        ResistSound.mainHit(world, victim.getLocation());

        for (Player other : world.getNearbyPlayers(victim.getLocation(), AOE_RADIUS)) {
            if (other == null || other.equals(owner) || other.equals(victim) || !isAlive(other) || !isHostile(other)) {
                continue;
            }
            if (vitals != null) {
                vitals.physicalDamage(other, owner, physical);
            }
            if (sante != null) {
                sante.decreaseSanTE(other.getUniqueId(), rollSpecial());
            }
            other.setNoDamageTicks(0);
            ResistVfx.swordQiSplash(world, other.getLocation());
            ResistSound.swordQiSplash(world, other.getLocation());
        }

        if (passive != null) {
            passive.addBattleSeconds(owner, 1, now);
        }
        if (voice != null) {
            voice.saySpecial(owner, ResistFloatingTextComponent.MOMENT_HIT);
        }
        if (render != null) {
            render.requestRepaint();
        }
    }

    private int rollSpecial() {
        return passive != null ? passive.rollSpecial()
                : ResistStrugglePassive.SWORD_QI_SPECIAL_MIN
                + random.nextInt(ResistStrugglePassive.SWORD_QI_SPECIAL_MAX
                - ResistStrugglePassive.SWORD_QI_SPECIAL_MIN + 1);
    }

    private boolean isHostile(Player other) {
        return faction != null && faction.isHostileTo(other.getUniqueId());
    }

    private static boolean isAlive(Player player) {
        return player.isOnline() && !player.isDead() && player.getHealth() > 0d
                && player.getGameMode() != org.bukkit.GameMode.CREATIVE
                && player.getGameMode() != org.bukkit.GameMode.SPECTATOR;
    }

    // ===== 外观与每刻推进 =====

    @Override
    public ItemStack buildItem() {
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(Component.text(WEAPON_NAME, NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        applyAttackSpeed(meta);
        stack.setItemMeta(meta);
        return stack;
    }

    private static void applyAttackSpeed(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                ATTACK_SPEED_KEY, ATTACK_SPEED_VALUE, AttributeModifier.Operation.ADD_NUMBER));
    }

    @Override
    public void update() {
        if (slams.isEmpty()) {
            return;
        }
        Iterator<ResistSwordSlam> iterator = slams.iterator();
        while (iterator.hasNext()) {
            if (!iterator.next().tick()) {
                iterator.remove();
            }
        }
    }

    // ===== 状态读口 =====

    public int nextAttackTick() {
        return nextAttackTick;
    }
}
