package com.shadowHunterRolesPlugin.roleComponent.builtin;

import com.shadowHunterRolesPlugin.core.Faction;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/** 头顶名下血量与 SAN/TE 显示组件，使用非持久 {@link TextDisplay} 随玩家移动并在数值变化时更新文本。 */
public class NameplateVitalsDisplayComponent extends PassiveSkill {

    public static final String ID = "nameplateVitalsDisplay";

    public static final double NAME_GAP = 0.5d;

    public static final float VIEW_RANGE = 1.0f;

    public static final String SCOREBOARD_TAG = "shrp_nameplate";

    public static final TextColor HEALTH_COLOR = TextColor.color(0xFF5555);

    public static final TextColor HUNTER_ATTRIBUTE_COLOR = TextColor.color(0xBB55FF);

    public static final TextColor SHADOW_ATTRIBUTE_COLOR = NamedTextColor.YELLOW;

    private SanTEComponent sante;
    private Faction faction;

    private TextDisplay display;

    private int lastHealth = Integer.MIN_VALUE;
    private int lastMaxHealth = Integer.MIN_VALUE;
    private int lastSante = Integer.MIN_VALUE;
    private int lastSanteMax = Integer.MIN_VALUE;

    public NameplateVitalsDisplayComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<NameplateVitalsDisplayComponent> {

        public Specification() {
            super(Component.text("名下属性显示"),
                    List.of(
                            Component.text("其他玩家视角：名字下方显示 ❤ 血量 与 SAN/TE 特殊值"),
                            Component.text("猎影人 SAN = 紫色；影都 TE = 亮黄色"),
                            Component.text("死亡 / 观战 / 隐身 / 掉线时自动隐藏")
                    ));
            requires(FactionComponent.class);
            requires(SanTEComponent.class);
        }

        @Override
        public NameplateVitalsDisplayComponent create(String id, ComponentServicesPort services) {
            return new NameplateVitalsDisplayComponent(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        sante = getComponent(SanTEComponent.class);
        FactionComponent factionComponent = getComponent(FactionComponent.class);
        faction = factionComponent == null ? Faction.UNKNOWN : factionComponent.faction();
        display = null;
        resetTextCache();
    }

    @Override
    public void stop() {
        despawn();
        sante = null;
        faction = null;
        resetTextCache();
    }

    @Override
    public void update() {
        Player player = selfPlayer();
        if (player == null || !player.isOnline()) {
            despawn();
            return;
        }
        if (!shouldShow(player)) {
            despawn();
            return;
        }

        if (display != null && (!display.isValid() || !display.getWorld().equals(player.getWorld()))) {
            despawn();
        }
        if (display == null) {
            spawn(player);
            if (display == null) {
                return;
            }
        }

        display.teleport(displayLocation(player));

        int health = displayHealth(player);
        int maxHealth = displayMaxHealth(player);
        int santeCurrent = sante == null ? 0 : sante.current();
        int santeMax = sante == null ? 0 : sante.max();
        if (health != lastHealth || maxHealth != lastMaxHealth
                || santeCurrent != lastSante || santeMax != lastSanteMax) {
            display.text(nameplateText(faction, player.getHealth(), maxHealth,
                    santeCurrent, santeMax));
            lastHealth = health;
            lastMaxHealth = maxHealth;
            lastSante = santeCurrent;
            lastSanteMax = santeMax;
        }
    }

    // ===== 格式化工具 =====

    /** 返回阵营对应的特殊属性标签，猎影人为 SAN，影都为 TE。 */
    public static String attributeLabel(Faction faction) {
        return faction == Faction.HUNTER ? "SAN" : "TE";
    }

    /** 返回阵营对应的特殊属性文字颜色。 */
    public static TextColor attributeColor(Faction faction) {
        return faction == Faction.HUNTER ? HUNTER_ATTRIBUTE_COLOR : SHADOW_ATTRIBUTE_COLOR;
    }

    /** 拼装名下显示的血量与 SAN/TE 单行文本。 */
    public static Component nameplateText(Faction faction, double health, int maxHealth,
                                          int santeCurrent, int santeMax) {
        int hpMax = maxHealth <= 0 ? (int) VitalsComponent.BASE_MAX_HEALTH : maxHealth;
        int hp = clamp((int) Math.ceil(health), 0, hpMax);
        Component out = Component.text("❤ ", HEALTH_COLOR)
                .append(Component.text(hp + "/" + hpMax, HEALTH_COLOR));
        if (santeMax > 0) {
            TextColor color = attributeColor(faction);
            out = out.append(Component.text("  "))
                    .append(Component.text(attributeLabel(faction) + " ", color)
                            .decoration(TextDecoration.BOLD, true))
                    .append(Component.text(santeCurrent + "/" + santeMax, color)
                            .decoration(TextDecoration.BOLD, true));
        }
        return out;
    }

    /** 计算展示实体相对脚底的 Y 坐标。 */
    public static double displayY(double entityHeight) {
        return entityHeight + NAME_GAP;
    }

    static int displayHealth(Player player) {
        return (int) Math.ceil(player.getHealth());
    }

    static int displayMaxHealth(Player player) {
        AttributeInstance attribute = player.getAttribute(Attribute.MAX_HEALTH);
        double max = attribute == null ? VitalsComponent.BASE_MAX_HEALTH : attribute.getValue();
        return (int) Math.round(max);
    }

    // ===== 实体管理 =====

    private void spawn(Player player) {
        try {
            TextDisplay spawned = player.getWorld().spawn(displayLocation(player), TextDisplay.class, entity -> {
                entity.addScoreboardTag(SCOREBOARD_TAG);
                entity.setBillboard(Display.Billboard.CENTER);
                entity.setAlignment(TextDisplay.TextAlignment.CENTER);
                entity.setDefaultBackground(false);
                entity.setSeeThrough(false);
                entity.setShadowed(true);
                entity.setViewRange(VIEW_RANGE);
                entity.setInterpolationDuration(0);
                entity.setTeleportDuration(0);
                entity.setTextOpacity((byte) -1);
                entity.setPersistent(false);
                entity.text(nameplateText(faction, player.getHealth(), displayMaxHealth(player),
                        sante == null ? 0 : sante.current(), sante == null ? 0 : sante.max()));
            });
            display = spawned;
            resetTextCache();
        } catch (Throwable ignored) {
            display = null;
        }
    }

    private void despawn() {
        if (display != null) {
            try {
                display.remove();
            } catch (Throwable ignored) {
            }
            display = null;
        }
    }

    private Location displayLocation(Player player) {
        return player.getLocation().add(0d, displayY(player.getHeight()), 0d);
    }

    /** 返回玩家当前是否应显示名下数值。 */
    private static boolean shouldShow(Player player) {
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        return !player.isInvisible() && !player.hasPotionEffect(PotionEffectType.INVISIBILITY);
    }

    private void resetTextCache() {
        lastHealth = Integer.MIN_VALUE;
        lastMaxHealth = Integer.MIN_VALUE;
        lastSante = Integer.MIN_VALUE;
        lastSanteMax = Integer.MIN_VALUE;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private Player selfPlayer() {
        try {
            return svc().self() == null ? null : svc().self().player();
        } catch (Throwable ignored) {
            return null;
        }
    }
}
