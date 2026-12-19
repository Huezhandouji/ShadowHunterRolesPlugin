package com.shadowHunterRolesPlugin.core.util;

import com.shadowHunterRolesPlugin.ShadowHunterRolesPlugin;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * 音效播放工具，提供提示音与基于半音序列的旋律播放和循环。
 */
public final class SoundUtil {

    private static JavaPlugin host() {
        return ShadowHunterRolesPlugin.getInstance();
    }

    public static void playNoticeSuccessCombinedSound(Player player) {
        JavaPlugin plugin = host();
        if(plugin == null){
            return;
        }
        plugin.getServer().getGlobalRegionScheduler().runAtFixedRate(
                plugin,
                new Consumer<ScheduledTask>() {
                    int count = 0;
                    @Override
                    public void accept(ScheduledTask scheduledTask) {
                        if(!player.isOnline() || player.isDead() || count >= 4){
                            scheduledTask.cancel();
                            return;
                        }
                        if (count == 0) {
                            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.8f);
                        } else if (count == 1) {
                            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
                        } else if (count == 2 || count == 3) {
                            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.5f);
                        }
                        count += 1;
                    }
                },
                1L, 2L
        );
    }

    public static void playNoticeFailCombinedSound(Player player) {
        JavaPlugin plugin = host();
        if(plugin == null){
            return;
        }
        plugin.getServer().getGlobalRegionScheduler().runAtFixedRate(
                plugin,
                new Consumer<ScheduledTask>() {
                    int count = 0;
                    @Override
                    public void accept(ScheduledTask scheduledTask) {
                        if(!player.isOnline() || player.isDead() || count >= 3){
                            scheduledTask.cancel();
                            return;
                        }
                        if (count == 0) {
                            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.5f);
                        }
                        if(count >= 1){
                            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.8f);
                        }
                        count += 1;
                    }
                },
                1L, 2L
        );
    }

    public static void playGunReloadSound(Player player) {
        JavaPlugin plugin = host();
        if(plugin == null){
            return;
        }
        plugin.getServer().getGlobalRegionScheduler().runAtFixedRate(
                plugin,
                new Consumer<ScheduledTask>() {
                    int count = 0;
                    @Override
                    public void accept(ScheduledTask scheduledTask) {
                        if(!player.isOnline() || player.isDead() || count >= 2){
                            scheduledTask.cancel();
                            return;
                        }
                        if (count == 0) {
                            player.playSound(player.getLocation(), Sound.BLOCK_PISTON_CONTRACT, 1f, 1f);
                        }
                        if(count >= 1){
                            player.playSound(player.getLocation(), Sound.ENTITY_BLAZE_HURT, 1f, 1.2f);
                        }
                        count += 1;
                    }
                },
                1L, 4L
        );
    }

    // ===== 旋律 =====

    /**
     * 不可变旋律描述，以相对 {@code basePitch} 的半音数表示音高。
     *
     * @param sound         音色
     * @param volume        音量
     * @param basePitch     半音为 0 时的原版 pitch
     * @param semitones     半音偏移序列
     * @param intervalTicks 相邻音符间隔 tick，小于等于 0 时按 1 处理
     */
    public record Melody(Sound sound, float volume, double basePitch, int[] semitones, long intervalTicks) {

        public long durationTicks() {
            return Math.max(1L, intervalTicks) * semitones.length;
        }

        public double pitchAt(int index) {
            return pitchOf(semitones[index]);
        }

        public double pitchOf(int semitonesFromBase) {
            return basePitch * Math.pow(2d, semitonesFromBase / 12d);
        }
    }

    /** 按音符间隔依次延迟播放整段旋律，返回所有已调度任务以便提前取消。 */
    public static List<ScheduledTask> playMelody(Player player, Melody melody) {
        List<ScheduledTask> handles = new ArrayList<>();
        JavaPlugin plugin = host();
        if (plugin == null || player == null || melody == null || melody.semitones().length == 0) {
            return handles;
        }
        long interval = Math.max(1L, melody.intervalTicks());
        for (int i = 0; i < melody.semitones().length; i++) {
            final double pitch = melody.pitchAt(i);
            final long delay = interval * (i + 1);
            handles.add(plugin.getServer().getGlobalRegionScheduler().runDelayed(plugin, task -> {
                if (!player.isOnline() || player.isDead()) {
                    return;
                }
                Location at = player.getLocation();
                player.playSound(at, melody.sound(), melody.volume(), (float) pitch);
            }, delay));
        }
        return handles;
    }

    /** 循环播放旋律，直到玩家离线、死亡或 {@code shouldContinue} 返回 false。 */
    public static ScheduledTask loopMelody(Player player, Melody melody, long loopTicks,
                                           BooleanSupplier shouldContinue) {
        JavaPlugin plugin = host();
        if (plugin == null || player == null || melody == null || melody.semitones().length == 0) {
            return null;
        }
        long period = loopTicks > 0 ? loopTicks : melody.durationTicks();
        return plugin.getServer().getGlobalRegionScheduler().runAtFixedRate(plugin, task -> {
            if (!player.isOnline() || player.isDead()) {
                task.cancel();
                return;
            }
            if (shouldContinue != null) {
                boolean go;
                try {
                    go = shouldContinue.getAsBoolean();
                } catch (RuntimeException failure) {
                    task.cancel();
                    return;
                }
                if (!go) {
                    task.cancel();
                    return;
                }
            }
            playMelody(player, melody);
        }, period, period);
    }

}
