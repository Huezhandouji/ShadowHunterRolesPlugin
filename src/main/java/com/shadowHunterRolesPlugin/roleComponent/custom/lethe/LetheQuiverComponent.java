package com.shadowHunterRolesPlugin.roleComponent.custom.lethe;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** 冷识的箭袋补给组件，进场发放 2 根血泪与 14 根箭矢，每 6 秒补箭矢，箭矢满后每 10 秒补血泪，停用时按 PDC 标记精准回收。 */
public class LetheQuiverComponent extends RoleComponent {

    public static final String ID = "lethe_quiver_component";

    // ===== 身份键与上限 =====

    private static final NamespacedKey QUIVER_KIND_KEY = KeyFactory.Registry.of("lethe_quiver_kind");

    private static final String KIND_BLOOD_TEAR = "blood_tear";

    private static final String KIND_ARROW = "arrow";

    private static final int BLOOD_TEAR_CAP = 2;

    private static final int ARROW_CAP = 14;

    private static final int ARROW_REFILL_INTERVAL_TICKS = 120;

    private static final int BLOOD_TEAR_REFILL_INTERVAL_TICKS = 200;

    // ===== 背包位置与状态 =====

    private static final int RESERVED_HOTBAR_SLOTS = 4;

    private static final int MAIN_INVENTORY_SIZE = 36;

    private static final Component BLOOD_TEAR_NAME =
            Component.text("血泪", NamedTextColor.GOLD).decorate(TextDecoration.BOLD);

    private static final Component ARROW_NAME =
            Component.text("箭矢", NamedTextColor.WHITE).decorate(TextDecoration.BOLD);

    private int arrowRefillTimer;

    private int bloodTearRefillTimer;

    public LetheQuiverComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services);
    }

    public static final class Specification extends RoleComponent.Specification<LetheQuiverComponent> {

        public Specification() {
            super("Quiver");
        }

        @Override
        public LetheQuiverComponent create(String id, ComponentServicesPort services) {
            return new LetheQuiverComponent(id, services, this);
        }
    }

    // ===== 生命周期 =====

    @Override
    public void start() {
        arrowRefillTimer = 0;
        bloodTearRefillTimer = 0;
        Player player = selfPlayer();
        if (player == null) {
            return;
        }
        fillUpTo(player, KIND_BLOOD_TEAR, BLOOD_TEAR_CAP, true);
        fillUpTo(player, KIND_ARROW, ARROW_CAP, false);
    }

    @Override
    public void stop() {
        arrowRefillTimer = 0;
        bloodTearRefillTimer = 0;
        Player player = selfPlayer();
        if (player == null) {
            return;
        }
        removeQuiverItems(player);
    }

    // ===== 补给推进 =====

    @Override
    public void update() {
        Player player = selfPlayer();
        if (player == null || !player.isOnline() || player.isDead()) {
            return;
        }
        if (++arrowRefillTimer >= ARROW_REFILL_INTERVAL_TICKS) {
            arrowRefillTimer = 0;
            tryRefill(player, KIND_ARROW, ARROW_CAP, false);
        }
        if (countKind(player.getInventory(), KIND_ARROW) < ARROW_CAP) {
            bloodTearRefillTimer = 0;
        } else if (++bloodTearRefillTimer >= BLOOD_TEAR_REFILL_INTERVAL_TICKS) {
            bloodTearRefillTimer = 0;
            tryRefill(player, KIND_BLOOD_TEAR, BLOOD_TEAR_CAP, true);
        }
    }

    private void tryRefill(Player player, String kind, int cap, boolean bloodTear) {
        if (countKind(player.getInventory(), kind) >= cap) {
            return;
        }
        ItemStack item = bloodTear ? newBloodTear() : newArrow();
        if (!giveOne(player, item, kind)) {
            return;
        }
        World world = player.getWorld();
        if (world == null) {
            return;
        }
        LetheVfx.quiverRestore(world, player.getLocation(), bloodTear);
        LetheSound.quiverRestore(world, player.getLocation(), bloodTear);
    }

    private void fillUpTo(Player player, String kind, int cap, boolean bloodTear) {
        PlayerInventory inventory = player.getInventory();
        int current = countKind(inventory, kind);
        while (current < cap) {
            ItemStack item = bloodTear ? newBloodTear() : newArrow();
            if (!giveOne(player, item, kind)) {
                return;
            }
            current++;
        }
    }

    // ===== 背包操作 =====

    private static boolean giveOne(Player player, ItemStack item, String kind) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (existing == null || !kind.equals(quiverKindOf(existing))) {
                continue;
            }
            if (existing.getAmount() >= existing.getMaxStackSize()) {
                continue;
            }
            existing.setAmount(existing.getAmount() + 1);
            inventory.setItem(slot, existing);
            return true;
        }
        for (int slot = RESERVED_HOTBAR_SLOTS; slot < MAIN_INVENTORY_SIZE; slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (existing != null && !existing.getType().isAir()) {
                continue;
            }
            inventory.setItem(slot, item);
            return true;
        }
        return false;
    }

    private static int countKind(Inventory inventory, String kind) {
        int total = 0;
        for (ItemStack stack : inventory.getContents()) {
            if (kind.equals(quiverKindOf(stack))) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private static int removeQuiverItems(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        int removed = 0;
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack stack = contents[slot];
            if (quiverKindOf(stack) == null) {
                continue;
            }
            removed += stack.getAmount();
            inventory.setItem(slot, null);
        }
        return removed;
    }

    private static String quiverKindOf(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        return meta.getPersistentDataContainer().get(QUIVER_KIND_KEY, PersistentDataType.STRING);
    }

    // ===== 物品构造与工具 =====

    private static ItemStack newBloodTear() {
        ItemStack stack = new ItemStack(Material.TIPPED_ARROW);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(BLOOD_TEAR_NAME);
        if (meta instanceof PotionMeta potion) {
            potion.addCustomEffect(new PotionEffect(PotionEffectType.INSTANT_DAMAGE, 1, 1, false, false), true);
        }
        meta.getPersistentDataContainer().set(QUIVER_KIND_KEY, PersistentDataType.STRING, KIND_BLOOD_TEAR);
        stack.setItemMeta(meta);
        return stack;
    }

    private static ItemStack newArrow() {
        ItemStack stack = new ItemStack(Material.ARROW);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        meta.displayName(ARROW_NAME);
        meta.getPersistentDataContainer().set(QUIVER_KIND_KEY, PersistentDataType.STRING, KIND_ARROW);
        stack.setItemMeta(meta);
        return stack;
    }

    private Player selfPlayer() {
        return svc().self() == null ? null : svc().self().player();
    }
}
