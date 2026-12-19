package com.shadowHunterRolesPlugin.roleComponent.builtin;
import com.shadowHunterRolesPlugin.roleComponent.builtin.Buff;

import com.shadowHunterRolesPlugin.roleComponent.base.Skill;
import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.builtin.BuffComponent;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** 示例主动技能组件，演示关闭每刻活状态重绘并通过显式 {@code requestRepaint()} 驱动热键栏刷新。 */
public class ExampleSelfRefreshingSkill extends Skill {

    public static final String ID = "example_self_refreshing_skill";

    private HotbarRenderComponent renderComponent;

    private BuffComponent buff;

    public static final int REQUEST_WINDOW_START_TICKS = 100;
    public static final int REQUEST_WINDOW_END_TICKS = 300;
    public static final int REQUEST_PERIOD_TICKS = 20;

    private int ticks;

    public ExampleSelfRefreshingSkill(String id, ComponentServicesPort services, Specification specification){
        super(id, services, specification);
    }

    @Override
    public void update(){
        ticks++;
        if(ticks < REQUEST_WINDOW_START_TICKS || ticks > REQUEST_WINDOW_END_TICKS) return;
        if(ticks % REQUEST_PERIOD_TICKS != 0) return;
        if(renderComponent != null){
            renderComponent.markDirty();
        }
    }

    /** 去掉冷却秒数后外观不再每刻变化，关闭自动刷新。 */
    @Override
    public boolean dependsOnLiveState(){
        return false;
    }

    /** 去掉冷却秒数后缀并追加自定义计数行。 */
    @Override
    public ItemStack buildItem(){
        ItemStack stack = super.buildItem();
        ItemMeta meta = stack.getItemMeta();
        if(meta != null && meta.displayName() != null){
            String plain = PlainTextComponentSerializer.plainText().serialize(meta.displayName());
            meta.displayName(Component.text(plain.replaceAll("\\s+\\d+\\.\\ds$", "")));
        }
        if(meta != null){
            List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            lore.add(Component.text("示例：请求式刷新计数 #" + ticks));
            meta.lore(lore);
        }
        if(meta != null){
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public int getTicks(){
        return ticks;
    }

    public static final class Specification extends Skill.Specification<ExampleSelfRefreshingSkill> {

        public Specification(){
            super(Component.text("自刷新示例"),
                    List.of(Component.text("外观会自己变：组件只请求重绘，不写物品")),
                    200,
                    0,
                    Material.CLOCK);
        }

        @Override
        public ExampleSelfRefreshingSkill create(String id, ComponentServicesPort services){
            return new ExampleSelfRefreshingSkill(id, services, this);
        }
    }

    @Override
    public void start(){
        renderComponent = svc().components().get(HotbarRenderComponent.class);
        buff = svc().components().get(BuffComponent.class);
    }

    @Override
    protected boolean canUse(){
        return buff.canCastSkill();
    }

    @Override
    protected int currentEnergy(){
        return getEnergyCost();
    }
}
