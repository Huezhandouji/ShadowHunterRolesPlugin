package com.shadowHunterRolesPlugin.platform;

import org.bukkit.NamespacedKey;

/** 创建插件 {@link NamespacedKey} 的工厂接口。 */
public interface KeyFactory {

    NamespacedKey of(String key);

    /** 供静态常量初始化阶段访问已安装的 {@link KeyFactory}，由主类在 onEnable 中安装。 */
    final class Registry {

        private static KeyFactory installed;

        private Registry() {
        }

        public static void install(KeyFactory factory) {
            installed = factory;
        }

        public static NamespacedKey of(String key) {
            KeyFactory factory = installed;
            if (factory == null) {
                throw new IllegalStateException("KeyFactory is not installed yet (onEnable did not finish).");
            }
            return factory.of(key);
        }
    }
}
