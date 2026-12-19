package com.shadowHunterRolesPlugin.roleComponent.custom.canglu;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.roleComponent.base.PassiveSkill;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.CombatStateComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.SanTEComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.VitalsComponent;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;

import javax.annotation.Nonnegative;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** 苍鹭被动「深度癔症」，攻击与施法可叠加创伤（上限 16 层，每 4 层一档），满 4 层可显式结算回血并通知订阅者，脱战后触发短暂隐身。 */
public class HeronTraumaPassive extends PassiveSkill {

    public static final String ID = "cangluHysteriaPassive";

    private int hysteriaTimer;
    private int stackCount;

    private CombatStateComponent combat;

    private boolean hysteriaActive;

    private static final int MAX_STACK_COUNT = 16;
    private static final int RESOLVE_COUNT = 4;
    private static final int MAX_TIER = MAX_STACK_COUNT / RESOLVE_COUNT;

    private static final int[] TIER_COLORS = {
            0x8C8C8C,   
            0x1E4FB8,   
            0x2F7BFF,   
            0x35C8FF,   
            0xB96BFF    
    };

    private static final Sound[] TIER_SOUNDS = {
            Sound.BLOCK_AMETHYST_BLOCK_CHIME,
            Sound.BLOCK_NOTE_BLOCK_CHIME,
            Sound.BLOCK_NOTE_BLOCK_BELL,
            Sound.ENTITY_PLAYER_LEVELUP
    };
    private static final float[] TIER_PITCH = {1.25f, 1.05f, 0.95f, 1.0f};

    public record ResolveListener(RoleComponent owner, Consumer<HeronTraumaPassive> callback) { }

    private final List<ResolveListener> resolveListeners = new ArrayList<>();

    private SanTEComponent sante;
    private BuffComponent buff;
    private HotbarRenderComponent render;
    private VitalsComponent vitals;
    private VitalsComponent.DamagedListener damagedEntry;

    BossBar bossbar;

    public HeronTraumaPassive(String id, ComponentServicesPort services, Specification specification) {
        super(id, services, specification);
    }

    public static final class Specification extends PassiveSkill.Specification<HeronTraumaPassive> {

        public Specification(){
            super(Component.text("创伤"), List.of(Component.text("苍鹭的创伤被动，给自己叠层数")));
            requires(VitalsComponent.class);
            requires(CombatStateComponent.class);
        }

        @Override
        public HeronTraumaPassive create(String id, ComponentServicesPort services){
            return new HeronTraumaPassive(id, services, this);
        }
    }

    @Override
    public void awake(){
        super.awake();
        stackCount = 0;
    }

    @Override
    public void start(){
        super.start();
        sante = svc().components().get(SanTEComponent.class);
        buff = svc().components().get(BuffComponent.class);
        render = svc().components().get(HotbarRenderComponent.class);
        combat = svc().components().get(CombatStateComponent.class);
        hysteriaActive = false;
        vitals = svc().components().get(VitalsComponent.class);
        if (vitals != null) {
            damagedEntry = vitals.addDamagedListener(this, event -> onDamaged(event.source(), event.amount()));
        }

        bossbar = BossBar.bossBar(
                Component.empty(),
                0f,
                BossBar.Color.BLUE,
                BossBar.Overlay.PROGRESS
        );
    }

    @Override
    public void update(){
        Player player = svc().self().player();
        if(player == null || !player.isOnline()){
            return;
        }
        net.kyori.adventure.text.Component bar = net.kyori.adventure.text.Component.empty();
        for (int i = 0; i < MAX_STACK_COUNT; i++) {
            boolean on = i < stackCount;
            boolean groupComplete = on && (i / RESOLVE_COUNT) < (stackCount / RESOLVE_COUNT);
            bar = bar.append(net.kyori.adventure.text.Component.text("/",
                    !on ? net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY
                        : groupComplete ? net.kyori.adventure.text.format.NamedTextColor.RED
                                        : net.kyori.adventure.text.format.NamedTextColor.AQUA));
        }
        player.sendActionBar(net.kyori.adventure.text.Component.text("忧郁创伤 ", net.kyori.adventure.text.format.NamedTextColor.DARK_AQUA)
                .append(bar)
                .append(net.kyori.adventure.text.Component.text(
                        " " + stackCount + "/" + MAX_STACK_COUNT, net.kyori.adventure.text.format.NamedTextColor.WHITE)));

        if (combat == null || combat.inCombat()) {
            hysteriaTimer = 0;
            if (hysteriaActive) {
                hysteriaActive = false;
                if (buff != null) {
                    buff.removePotionEffect(PotionEffectType.INVISIBILITY);
                }
            }
            return;
        }
        if (++hysteriaTimer >= 20) {
            hysteriaTimer = 0;
            sante.increase(10);
            buff.applyPotionEffect(PotionEffectType.INVISIBILITY, 45, 0, true, false);
            hysteriaActive = true;
        }
    }

    private void onDamaged(Player source, double amount){
        sante.increase(1);
    }

    @Override
    public void stop()  {
        super.stop();
        if (vitals != null && damagedEntry != null) {
            vitals.removeDamagedListener(damagedEntry);
        }
        damagedEntry = null;
        vitals = null;
        sante = null;
        buff = null;
        render = null;
        combat = null;
        hysteriaTimer = 0;
        hysteriaActive = false;
        resolveListeners.clear();
        bossbar = null;
    }

    /** 叠加创伤层数，上限 16 层，满层后不再自动结算，跨档时播放对应音效。 */
    public void requestAddStackCount(@Nonnegative int amount){
        writeStacks(Math.clamp(stackCount + amount, 0, MAX_STACK_COUNT));
    }

    /** 将创伤直接补满并立即触发一次结算，随后恢复满层。 */
    public boolean requestRefillStacks(){
        writeStacks(MAX_STACK_COUNT);
        boolean resolved = requestResolve();
        writeStacks(MAX_STACK_COUNT);
        return resolved;
    }

    /** 消耗 4 层创伤结算一次深度癔症，回复 4 点生命并通知全部订阅者。 */
    public boolean requestResolve(){
        if(stackCount < RESOLVE_COUNT) return false;
        writeStacks(stackCount - RESOLVE_COUNT);
        Player self = svc().self().player();
        if(self != null){
            self.setHealth(Math.min(self.getMaxHealth(), self.getHealth() + 4d));
        }
        notifyResolveListeners();
        return true;
    }

    // ===== 层数写入与通知 =====

    /** 统一写入创伤层数，按档位上升播放音效并请求热键栏重绘。 */
    private void writeStacks(int next){
        int before = stackCount;
        if(next == before){
            return;
        }
        stackCount = next;
        playTierSounds(tierOf(before), tierOf(next));
        if(render != null){
            render.requestRepaint();
        }
    }

    private void playTierSounds(int fromTier, int toTier){
        if(toTier <= fromTier){
            return;
        }
        Player player = svc().self().player();
        if(player == null){
            return;
        }
        for(int tier = fromTier + 1; tier <= Math.min(toTier, MAX_TIER); tier++){
            player.playSound(player.getLocation(), TIER_SOUNDS[tier - 1], 0.9f, TIER_PITCH[tier - 1]);
            if(tier >= MAX_TIER){
                player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.5f, 1.5f);
            }
        }
    }

    public static int tierOf(int stacks){
        if(stacks < RESOLVE_COUNT){
            return 0;
        }
        return Math.min(MAX_TIER, stacks / RESOLVE_COUNT);
    }

    public static int tierColor(int tier){
        return TIER_COLORS[Math.clamp(tier, 0, MAX_TIER)];
    }

    public int tier(){
        return tierOf(stackCount);
    }

    public int stackCount(){
        return stackCount;
    }

    public static int maxStackCount(){
        return MAX_STACK_COUNT;
    }

    public ResolveListener addResolveListener(RoleComponent owner, Consumer<HeronTraumaPassive> callback){
        if(owner == null || callback == null) return null;
        ResolveListener entry = new ResolveListener(owner, callback);
        if(!resolveListeners.contains(entry)) resolveListeners.add(entry);
        return entry;
    }

    public boolean removeResolveListener(ResolveListener entry){
        return entry != null && resolveListeners.remove(entry);
    }

    private void notifyResolveListeners(){
        for(ResolveListener entry : List.copyOf(resolveListeners)){
            entry.callback().accept(this);
        }
    }
}
