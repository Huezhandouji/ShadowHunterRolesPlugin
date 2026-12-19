package com.shadowHunterRolesPlugin.platform;

import org.bukkit.plugin.Plugin;

import java.util.logging.Logger;

/**
 * 平台上下文，向角色与组件层提供插件实例、日志、调度器与键工厂。
 */
public record RolesContext(Plugin plugin, Logger logger, Scheduler scheduler,
                           KeyFactory keys) {
}
