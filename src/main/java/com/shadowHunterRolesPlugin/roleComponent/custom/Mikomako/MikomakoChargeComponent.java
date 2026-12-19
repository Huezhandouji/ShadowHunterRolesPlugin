package com.shadowHunterRolesPlugin.roleComponent.custom.Mikomako;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.EnergyComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

/** 梅妻鹤子主武器「决爵」的充能组件，最多 3 层，每秒消耗能量换取 1 层充能，并作为角色唯一的 ActionBar 发布者。 */
public class MikomakoChargeComponent extends RoleComponent {

    public static final String ID = "mikomako_charge";

    public static final int MAX_STACKS = 3;

    public static final int GAIN_INTERVAL_TICKS = 20;

    public static final int GAIN_ENERGY_COST = 3;

    public static final int BAR_INTERVAL_TICKS = 5;

    public static final int AURA_INTERVAL_TICKS = 5;

    public static final int AURA_BURST_INTERVAL_TICKS = 40;

    private EnergyComponent energy;
    private HotbarRenderComponent render;
    private MikomakoFloatingTextComponent voice;

    private int stacks;
    private int gainTimer;
    private int barTimer;
    private int auraTimer;
    private int phase;

    public MikomakoChargeComponent(String id, ComponentServicesPort services, Specification specification) {
        super(id, services);
    }

    public static final class Specification extends RoleComponent.Specification<MikomakoChargeComponent> {

        public Specification() {
            super("MikomakoCharge");
            requires(EnergyComponent.class);
            requiresOptional(HotbarRenderComponent.class);
            requiresOptional(MikomakoFloatingTextComponent.class);
        }

        @Override
        public MikomakoChargeComponent create(String id, ComponentServicesPort services) {
            return new MikomakoChargeComponent(id, services, this);
        }
    }

    @Override
    public void start() {
        energy = getComponent(EnergyComponent.class);
        render = getComponent(HotbarRenderComponent.class);
        voice = getComponent(MikomakoFloatingTextComponent.class);
    }

    @Override
    public void update() {
        Player player = svc().self().player();
        if (player == null || !player.isOnline()) {
            return;
        }

        if (++gainTimer >= GAIN_INTERVAL_TICKS) {
            gainTimer = 0;
            if (!isFull()) {
                attemptGain(player);
            }
        }

        if (++barTimer >= BAR_INTERVAL_TICKS) {
            barTimer = 0;
            publishBar(player);
        }

        if (stacks >= MAX_STACKS) {
            auraTimer++;
            if (auraTimer % AURA_INTERVAL_TICKS == 0) {
                phase++;
                MikomakoVfx.chargeAura(player, phase);
            }
            if (auraTimer % AURA_BURST_INTERVAL_TICKS == 0) {
                MikomakoVfx.chargeAuraBurst(player);
            }
        } else {
            auraTimer = 0;
        }
    }

    private void attemptGain(Player player) {
        if (stacks >= MAX_STACKS || energy == null) {
            return;
        }
        if (!energy.tryConsume(GAIN_ENERGY_COST)) {
            return;
        }
        addStacks(1, player);
    }

    /** 增加指定充能层数并同步刷新特效与图标，返回实际增加量。 */
    public int addStacks(int amount, Player player) {
        if (amount <= 0) {
            return 0;
        }
        int before = stacks;
        stacks = Math.min(MAX_STACKS, stacks + amount);
        int gained = stacks - before;
        if (gained <= 0) {
            return 0;
        }
        if (player != null && player.isOnline()) {
            MikomakoVfx.chargeBurst(player);
            MikomakoSound.chargeGain(player);
            if (stacks >= MAX_STACKS) {
                MikomakoSound.fullCharge(player);
                if (voice != null) {
                    voice.sayMoment(player, MikomakoFloatingTextComponent.MOMENT_FULL_CHARGE);
                }
            }
            publishBar(player);
        }
        requestRepaint();
        return gained;
    }

    /** 消耗至多指定层数的充能，返回实际消耗量。 */
    public int consume(int max) {
        if (max <= 0 || stacks <= 0) {
            return 0;
        }
        int used = Math.min(max, stacks);
        stacks -= used;
        requestRepaint();
        return used;
    }

    public void clear() {
        if (stacks == 0) {
            return;
        }
        stacks = 0;
        requestRepaint();
    }

    public int stacks() {
        return stacks;
    }

    public boolean hasCharge() {
        return stacks > 0;
    }

    public boolean isFull() {
        return stacks >= MAX_STACKS;
    }

    public int extraReach() {
        return isFull() ? 1 : 0;
    }

    private void requestRepaint() {
        if (render != null) {
            render.markDirty();
        }
    }

    private void publishBar(Player player) {
        NamedTextColor color = switch (stacks) {
            case 0 -> NamedTextColor.DARK_GRAY;
            case 1 -> NamedTextColor.RED;
            case 2 -> NamedTextColor.GOLD;
            default -> NamedTextColor.YELLOW;
        };

        int slots = 9;
        int filled = stacks * 3;
        Component bar = Component.empty();
        for (int i = 0; i < slots; i++) {
            boolean on = i < filled;
            Component ch = Component.text("/").color(on ? color : NamedTextColor.DARK_GRAY);
            if (on && stacks >= MAX_STACKS) {
                ch = ch.decorate(TextDecoration.BOLD);
            }
            bar = bar.append(ch);
        }

        Component text = Component.text("充能 ", NamedTextColor.GRAY)
                .append(bar)
                .append(Component.text(" " + stacks + "/" + MAX_STACKS + (stacks >= MAX_STACKS ? " MAX" : ""), color));
        player.sendActionBar(text);
    }
}
