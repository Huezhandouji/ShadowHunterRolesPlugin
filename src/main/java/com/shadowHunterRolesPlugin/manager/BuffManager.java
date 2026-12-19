package com.shadowHunterRolesPlugin.manager;

import com.shadowHunterRolesPlugin.roleComponent.builtin.Buff;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffType;

import com.shadowHunterRolesPlugin.roleComponent.RoleComponent;
import com.shadowHunterRolesPlugin.platform.Scheduler;
import com.shadowHunterRolesPlugin.platform.KeyFactory;
import com.shadowHunterRolesPlugin.platform.Task;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;

import java.util.*;

public class BuffManager {

    public static final NamespacedKey BUFF_MOVEMENT_SPEED_MODIFIER_KEY = KeyFactory.Registry.of(
            "buff_movement_speed_modifier"
    );

    private final Player player;
    private final Map<BuffType, Buff> activeBuffs = new HashMap<>();
    private Task updaterTask;

    private final RoleComponent owner;

    private Runnable onBuffRemoved = () -> { };

    /** 注册 buff 被移除时的回调，传 null 时重置为空操作。 */
    public void onBuffRemoved(Runnable listener) {
        this.onBuffRemoved = listener != null ? listener : () -> { };
    }

    private final Scheduler scheduler;

    public BuffManager(Player player, RoleComponent owner, Scheduler scheduler){
        this.player = player;
        this.owner = owner;
        this.scheduler = scheduler;
    }

    /**
     * 施加指定 buff（单位为 tick）。同类 buff 仅在新时长更长时覆盖，免疫期间拒绝施加负面 buff。
     *
     * @return 账本状态发生变化时返回 true
     */
    public boolean addBuff(BuffType type, int durationTicks){
        if(type == null) return false;

        if(type == BuffType.IMMUNE){
            return addImmune(durationTicks);
        }

        if(hasBuff(BuffType.IMMUNE)) return false;

        if(activeBuffs.containsKey(type)){
             Buff existing = activeBuffs.get(type);
             if(durationTicks > existing.getRemainingTicks()){
                 activeBuffs.put(type, new Buff(type, durationTicks));
                 return true;
             }
             return false;
        }

        activeBuffs.put(type, new Buff(type, durationTicks));
        if(type == BuffType.STUN){
                player.getAttribute(Attribute.MOVEMENT_SPEED).addModifier(
                        new AttributeModifier(BUFF_MOVEMENT_SPEED_MODIFIER_KEY, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1)
                );
        }
        applyPotionEffect(type, durationTicks);
        return true;
    }

    private boolean addImmune(int durationTicks){
        if(activeBuffs.containsKey(BuffType.IMMUNE)){
            Buff existing = activeBuffs.get(BuffType.IMMUNE);
            if(durationTicks > existing.getRemainingTicks()){
                activeBuffs.put(BuffType.IMMUNE, new Buff(BuffType.IMMUNE, durationTicks));
                return true;
            }
            return false;
        }

        // 免疫进场前先清除已有负面效果
        clearDebuffs();

        activeBuffs.put(BuffType.IMMUNE, new Buff(BuffType.IMMUNE, durationTicks));
        return true;
    }

    public boolean hasBuff(BuffType type){
        Buff buff = activeBuffs.get(type);
        return buff != null && !buff.isExpired();
    }

    public boolean canCastSkill(){
        return !hasBuff(BuffType.STUN) && !hasBuff(BuffType.SILENCE);
    }

    public boolean canUseMainWeapon(){
        return !hasBuff(BuffType.STUN);
    }

    public long getRemainingTicks(BuffType type){
        Buff buff = activeBuffs.get(type);
        return buff != null ? buff.getRemainingTicks() : 0;
    }

    public void removeBuff(BuffType type){
        activeBuffs.remove(type);
        removePotionEffect(type);

        if(type == BuffType.STUN){
            player.getAttribute(Attribute.MOVEMENT_SPEED).removeModifier(BUFF_MOVEMENT_SPEED_MODIFIER_KEY);
        }

        if(owner != null){
            onBuffRemoved.run();
        }
    }

    private void applyPotionEffect(BuffType type, int durationTicks){
        if(owner == null) return;
        switch (type){
            case STUN:
                applyToOwner(new PotionEffect(
                        PotionEffectType.BLINDNESS, durationTicks, 1, false, true
                ));
                applyToOwner(new PotionEffect(
                        PotionEffectType.DARKNESS, durationTicks, 1, false, true
                ));
                break;
        }
    }

    private void applyToOwner(PotionEffect effect){
        if(owner instanceof BuffComponent buffs){
            buffs.applyPotionEffect(effect);
        }
    }

    private void removePotionEffect(BuffType type){
        switch (type){
            case STUN:
                player.removePotionEffect(PotionEffectType.BLINDNESS);
                player.removePotionEffect(PotionEffectType.DARKNESS);
                break;
        }
    }

    /**
     * 清除账本内全部负面 buff 以及玩家身上的 HARMFUL 原版药水效果，保留免疫类 buff。
     *
     * @return 移除的负面 buff 数与 HARMFUL 药水类型数之和
     */
    public int clearDebuffs(){
        int cleared = 0;

        for(BuffType type : BuffType.values()){
            if(!type.isDebuff() || !activeBuffs.containsKey(type)){
                continue;
            }
            removeBuff(type);
            cleared++;
        }

        return cleared + clearHarmfulPotionEffects();
    }

    private int clearHarmfulPotionEffects(){
        List<PotionEffectType> harmfulTypes = new ArrayList<>();
        for(PotionEffect effect : player.getActivePotionEffects()){
            PotionEffectType type = effect.getType();
            if(type.getCategory() == PotionEffectTypeCategory.HARMFUL){
                harmfulTypes.add(type);
            }
        }

        for(PotionEffectType type : harmfulTypes){
            player.removePotionEffect(type);
        }

        return harmfulTypes.size();
    }

    /** 启动每 tick 一次的过期检查，重复调用无副作用。 */
    public void startUpdater(){
        if(updaterTask != null) return;
        updaterTask = scheduler.runRepeating(
                this::tickAllBuffs,
                0L,
                1L
        );
    }

    private void tickAllBuffs(){
        List<BuffType> toRemove = new ArrayList<>();

        for(Map.Entry<BuffType, Buff> entry : activeBuffs.entrySet()){
            Buff buff = entry.getValue();
            buff.tick();

            if(buff.isExpired()){
                toRemove.add(entry.getKey());
            }
        }

        for(BuffType type : toRemove){
            removeBuff(type);
        }
    }

    public void clearAll(){
        for(BuffType type : new ArrayList<>(activeBuffs.keySet())){
            removeBuff(type);
        }
        activeBuffs.clear();

        if(updaterTask != null){
            updaterTask.cancel();
            updaterTask = null;
        }
    }

    public Set<BuffType> getActiveBuffTypes(){
        Set<BuffType> result = new HashSet<>();
        for(Map.Entry<BuffType, Buff> entry : activeBuffs.entrySet()){
            if(!entry.getValue().isExpired()){
                result.add(entry.getKey());
            }
        }

        return result;
    }
}
