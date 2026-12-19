package com.shadowHunterRolesPlugin.api;

import org.junit.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 校验 {@link RoleAPI} 对外方法签名集合与冻结快照一致，仅检查接口签名面。 */
public class RoleApiSurfaceTest {

    /** 对外公开方法签名快照，排序后逐字比较。 */
    private static final String[] FROZEN_SIGNATURES = {
            "boolean clearPlayerRole(java.util.UUID)",
            "boolean hasRole(java.util.UUID)",
            "boolean isValidRoleId(java.lang.String)",
            "boolean setPlayerRole(java.util.UUID,java.lang.String)",
            "com.shadowHunterRolesPlugin.api.RoleEventSubscription subscribeEvents(java.util.function.Consumer)",
            "java.lang.String executeComponentOperation(java.util.UUID,java.lang.String,java.lang.String)",
            "java.lang.String getPlayerRoleId(java.util.UUID)",
            "java.util.List getRoleDescription(java.lang.String)",
            "java.util.List getRoles()",
            "java.util.Set getAllRoleIds()",
            "net.kyori.adventure.text.Component getPlayerRoleDisplayName(java.util.UUID)",
            "net.kyori.adventure.text.Component getRoleDisplayName(java.lang.String)",
            "org.bukkit.Material getRoleIcon(java.lang.String)"
    };

    /** 通过反射提取 {@link RoleAPI} 当前声明的全部公开方法签名。 */
    private static List<String> reflectSignatures() {
        List<String> out = new ArrayList<>();
        for (Method m : RoleAPI.class.getDeclaredMethods()) {
            StringBuilder b = new StringBuilder(m.getReturnType().getName()).append(' ').append(m.getName()).append('(');
            Class<?>[] ps = m.getParameterTypes();
            for (int i = 0; i < ps.length; i++) { if (i > 0) b.append(','); b.append(ps[i].getName()); }
            b.append(')');
            out.add(b.toString());
        }
        Collections.sort(out);
        return out;
    }

    @Test
    public void publicSurfaceMatchesFrozenSnapshot() {
        List<String> actual = reflectSignatures();
        List<String> frozen = new ArrayList<>(Arrays.asList(FROZEN_SIGNATURES));
        Collections.sort(frozen);
        org.junit.Assert.assertEquals("RoleAPI method count drifted", FROZEN_SIGNATURES.length, actual.size());
        org.junit.Assert.assertEquals("RoleAPI signatures drifted", frozen, actual);
    }

    @Test
    public void frozenSnapshotHasNoDuplicates() {
        java.util.Set<String> s = new java.util.HashSet<>(Arrays.asList(FROZEN_SIGNATURES));
        org.junit.Assert.assertEquals("frozen snapshot must be a set of distinct signatures",
                FROZEN_SIGNATURES.length, s.size());
    }
}
