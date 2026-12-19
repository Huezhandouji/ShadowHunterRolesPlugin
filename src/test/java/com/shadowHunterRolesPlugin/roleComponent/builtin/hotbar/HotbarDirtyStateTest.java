package com.shadowHunterRolesPlugin.roleComponent.builtin.hotbar;

import com.shadowHunterRolesPlugin.core.ports.ComponentServicesPort;
import com.shadowHunterRolesPlugin.roleComponent.builtin.HotbarRenderComponent;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验 {@code HotbarRenderComponent} 脏标记状态机的初始状态、置脏与幂等清脏行为。 */
public class HotbarDirtyStateTest {

    private static HotbarRenderComponent component() {
        return new HotbarRenderComponent("hotbarRender", new ComponentServicesPort(null, null, null));
    }

    /** 初始脏标记为 true 以保证首帧渲染。 */
    @Test
    public void startsDirtySoTheFirstFlushAlwaysRuns() {
        assertTrue("构造期初值必须是脏的（否则首位 flush 会被跳过）", component().isDirty());
    }

    /** 脏标记按置脏、清脏、再置脏迁移且清脏幂等。 */
    @Test
    public void dirtyTransitionsAreExactlyTheThreeMethods() {
        HotbarRenderComponent component = component();

        component.clearDirty();
        assertFalse("clearDirty() 之后必须是干净的", component.isDirty());
        component.clearDirty();
        assertFalse("重复清脏必须保持干净（幂等）", component.isDirty());

        component.markDirty();
        assertTrue("markDirty() 之后必须是脏的", component.isDirty());
        component.markDirty();
        assertTrue("重复置脏必须仍然是脏的（幂等）", component.isDirty());

        component.clearDirty();
        assertFalse(component.isDirty());
    }

    /** 三个脏标记方法在空服务集桩下正常工作。 */
    @Test
    public void stateMachineDoesNotTouchTheServices() {
        HotbarRenderComponent component = component();
        component.markDirty();
        assertTrue(component.isDirty());
        component.clearDirty();
        assertFalse(component.isDirty());
    }
}
