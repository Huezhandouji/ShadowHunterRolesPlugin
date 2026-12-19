package com.shadowHunterRolesPlugin.roleComponent.custom.tek;

import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 校验「特克」全局真理账本 {@link TekTruth} 的叠加、过期清理、解锁阈值与全场清空行为。 */
public class TekTruthTest {

    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    /** 每条用例前清空静态账本。 */
    @Before
    public void reset() {
        TekTruth.resetForTest();
    }

    @Test
    public void 空账本读零层() {
        assertEquals(0, TekTruth.layersOf(A));
        assertEquals(0, TekTruth.size());
        assertFalse(TekTruth.isUnlocked());
    }

    @Test
    public void null键读零层且不写账本() {
        assertEquals(0, TekTruth.layersOf(null));
        assertEquals(0, TekTruth.add(null, 5));
        assertEquals(0, TekTruth.size());
    }

    @Test
    public void 叠加一层返回新层数() {
        assertEquals(1, TekTruth.addOne(A));
        assertEquals(2, TekTruth.addOne(A));
        assertEquals(3, TekTruth.add(A, 1));
        assertEquals(3, TekTruth.layersOf(A));
        assertEquals(1, TekTruth.size());
    }

    @Test
    public void 层数按目标各自独立() {
        TekTruth.add(A, 7);
        TekTruth.add(B, 3);
        assertEquals(7, TekTruth.layersOf(A));
        assertEquals(3, TekTruth.layersOf(B));
        assertEquals(2, TekTruth.size());
    }

    @Test
    public void 归零的条目即时移除() {
        TekTruth.add(A, 4);
        assertEquals(1, TekTruth.size());
        assertEquals(0, TekTruth.add(A, -4));
        assertEquals(0, TekTruth.layersOf(A));
        assertEquals(0, TekTruth.size());
    }

    @Test
    public void 层数上限被钳制() {
        TekTruth.add(A, TekTruth.MAX_LAYERS + 50);
        assertEquals(TekTruth.MAX_LAYERS, TekTruth.layersOf(A));
    }

    @Test
    public void 解锁阈值是十层() {
        assertEquals(10, TekTruth.UNLOCK_THRESHOLD);
        TekTruth.add(A, 9);
        assertFalse("9 层不该解锁", TekTruth.isUnlocked());
        TekTruth.add(A, 1);
        assertTrue("10 层应当解锁", TekTruth.isUnlocked());
    }

    @Test
    public void 解锁只看是否存在达标者_与其它低层者无关() {
        TekTruth.add(A, 3);
        TekTruth.add(B, 4);
        assertFalse(TekTruth.isUnlocked());
        TekTruth.add(B, 6); 
        assertTrue(TekTruth.isUnlocked());
    }

    @Test
    public void 清空单个目标返回被清层数() {
        TekTruth.add(A, 6);
        assertEquals(6, TekTruth.clearOne(A));
        assertEquals(0, TekTruth.layersOf(A));
        assertEquals(0, TekTruth.clearOne(A));
    }

    @Test
    public void 清空全场返回总层数() {
        TekTruth.add(A, 5);
        TekTruth.add(B, 8);
        assertEquals(13, TekTruth.clearAll());
        assertEquals(0, TekTruth.size());
        assertEquals(0, TekTruth.layersOf(A));
        assertEquals(0, TekTruth.layersOf(B));
    }

    @Test
    public void 快照列出全部有真理的目标() {
        TekTruth.add(A, 12);
        TekTruth.add(B, 2);
        List<TekTruth.Target> snapshot = TekTruth.snapshot();
        assertEquals(2, snapshot.size());
        int total = snapshot.stream().mapToInt(TekTruth.Target::layers).sum();
        assertEquals(14, total);
    }

    @Test
    public void 快照为空时不抛异常() {
        assertTrue(TekTruth.snapshot().isEmpty());
    }
}
