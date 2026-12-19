package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/**
 * 冷识的被动「腐化的圣装」，生效期间给玩家穿上四件专属护甲，停止时清空这四个槽。
 * 头盔保护 I，锁链胸甲弹射物保护 I，钻石护腿迅捷潜行 III，靴子摔落保护 X，四件都带绑定诅咒 I。
 * 穿上时的语音不在开始时喊，而是在之后最初的几刻内补喊，因为本组件装配在语音组件之前。
 */
public class LetheEquipmentsPassive extends PassiveSkill {

    public static final String ID = "lethe_equipments_passive";

    public static final String HELMET_NAME = "腐化的甲壳";

    public static final String CHESTPLATE_NAME = "连接的枷锁";

    public static final String LEGGINGS_NAME = "恍然的受难";

    public static final String BOOTS_NAME = "无言的面临";

    private static final int HELMET_ENCHANT_LEVEL = 1;

    private static final int CHESTPLATE_ENCHANT_LEVEL = 1;

    private static final int LEGGINGS_ENCHANT_LEVEL = 3;

    private static final int BOOTS_ENCHANT_LEVEL = 10;

    private static final int BINDING_CURSE_LEVEL = 1;

    private static final TextColor BLUE = TextColor.color(0x5AB4FF);

    private static final TextColor PURPLE = TextColor.color(0x965AFF);

    private static final TextColor CYAN_WHITE = TextColor.color(0xC8EBFF);

    /** 穿上语音的补喊窗口，2 秒，足够覆盖装配顺序和语音组件的内部节流。 */
    private static final int EQUIP_VOICE_RETRY_TICKS = 40;

    /** 语音组件，穿上时用它喊「装备锻成」，判空是为了容忍离线单测。 */
    private LetheFloatingTextComponent voice;

    /** 还要尝试喊几刻，不大于 0 就不再尝试。 */
    private int equipVoiceRetryTicks;

    public LetheEquipmentsPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    /** 被动不占栏位，描述四行对应四件装备。 */
    public static final class Specification extends PassiveSkill.Specification<LetheEquipmentsPassive> {

        public Specification() {
            super(Component.text("腐化的圣装"),
                    List.of(
                            Component.text("腐化的甲壳 · 下界合金头盔（保护 I / 绑定诅咒 I）"),
                            Component.text("连接的枷锁 · 锁链胸甲（弹射物保护 I / 绑定诅咒 I）"),
                            Component.text("恍然的受难 · 钻石护腿（迅捷潜行 III / 绑定诅咒 I）"),
                            Component.text("无言的面临 · 下界合金靴（摔落保护 X / 绑定诅咒 I）")
                    ));
            // 穿上时要用语音组件，声明为必需依赖，漏配在装配期就报
            requires(LetheFloatingTextComponent.class);
        }

        @Override
        public LetheEquipmentsPassive create(String id, ComponentServicesPort services) {
            return new LetheEquipmentsPassive(id, services, this);
        }
    }

    /** 取语音组件，穿上四件，播锻造表现，并打开语音补喊窗口。 */
    @Override
    public void start() {
        voice = getComponent(LetheFloatingTextComponent.class);
        equipVoiceRetryTicks = EQUIP_VOICE_RETRY_TICKS;

        Player player = selfPlayer();
        if (player == null) {
            return;
        }
        equipAll(player);
        LetheVfx.equipForge(player.getWorld(), player.getLocation());
        LetheSound.equipForge(player.getWorld(), player.getLocation());
    }

    /** 停止生效，清空四个槽，语音引用和补喊窗口最后清。 */
    @Override
    public void stop() {
        Player player = selfPlayer();
        if (player != null) {
            player.getInventory().setHelmet(null);
            player.getInventory().setChestplate(null);
            player.getInventory().setLeggings(null);
            player.getInventory().setBoots(null);
        }
        voice = null;
        equipVoiceRetryTicks = 0;
    }

    /** 在补喊窗口内每刻尝试喊一次，喊成功、窗口用尽或语音组件缺席就关窗。 */
    @Override
    public void update() {
        if (equipVoiceRetryTicks <= 0) {
            return;
        }
        Player player = selfPlayer();
        if (player == null || !player.isOnline()) {
            equipVoiceRetryTicks = 0;
            return;
        }
        if (voice == null) {
            equipVoiceRetryTicks = 0;
            return;
        }
        equipVoiceRetryTicks--;
        if (voice.say(player, LetheFloatingTextComponent.MOMENT_EQUIP_FORGE, null)) {
            equipVoiceRetryTicks = 0;
        }
    }

    private void equipAll(Player player) {
        player.getInventory().setHelmet(build(Material.NETHERITE_HELMET, HELMET_NAME, PURPLE,
                Enchantment.PROTECTION, HELMET_ENCHANT_LEVEL));
        player.getInventory().setChestplate(build(Material.CHAINMAIL_CHESTPLATE, CHESTPLATE_NAME, BLUE,
                Enchantment.PROJECTILE_PROTECTION, CHESTPLATE_ENCHANT_LEVEL));
        player.getInventory().setLeggings(build(Material.DIAMOND_LEGGINGS, LEGGINGS_NAME, CYAN_WHITE,
                Enchantment.SWIFT_SNEAK, LEGGINGS_ENCHANT_LEVEL));
        player.getInventory().setBoots(build(Material.NETHERITE_BOOTS, BOOTS_NAME, PURPLE,
                Enchantment.FEATHER_FALLING, BOOTS_ENCHANT_LEVEL));
    }

    /**
     * 造一件装备，名字加粗不倾斜，固定附魔不受原版上限截断，并带绑定诅咒 I。
     * 取不到 meta 时原样返回。
     */
    private static ItemStack build(Material material, String name, TextColor color,
                                   Enchantment enchantment, int level) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(Component.text(name, color, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.addEnchant(enchantment, level, true);
        meta.addEnchant(Enchantment.BINDING_CURSE, BINDING_CURSE_LEVEL, true);
        stack.setItemMeta(meta);
        return stack;
    }

    /** 本实例的玩家，离线或服务集未绑定时返回 {@code null}。 */
    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }
}
