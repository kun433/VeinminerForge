package de.miraculixx.veinminer.scheduler;

import de.miraculixx.veinminer.Veinminer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Minimal main-thread tick scheduler, replacing upstream's coroutine tick delays.
 * Driven by TickEvent.ServerTickEvent. Also tracks per-player veinmine cooldowns.
 */
public final class ServerScheduler {
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
    private static final List<ScheduledTask> TASKS = new ArrayList<>();
    private static long tick = 0L;

    private ServerScheduler() {
    }

    public static void tick() {
        tick++;
        Iterator<Map.Entry<UUID, Long>> cdIt = COOLDOWN.entrySet().iterator();
        while (cdIt.hasNext()) {
            if (cdIt.next().getValue() <= tick) {
                cdIt.remove();
            }
        }
        List<ScheduledTask> due = null;
        synchronized (TASKS) {
            Iterator<ScheduledTask> taskIt = TASKS.iterator();
            while (taskIt.hasNext()) {
                ScheduledTask t = taskIt.next();
                if (t.dueTick <= tick) {
                    if (due == null) {
                        due = new ArrayList<>();
                    }
                    due.add(t);
                    taskIt.remove();
                }
            }
        }
        if (due != null) {
            for (ScheduledTask task : due) {
                try {
                    task.runnable.run();
                } catch (Throwable t) {
                    Veinminer.LOGGER.error("Veinminer scheduled task failed", t);
                }
            }
        }
    }

    public static boolean isOnCooldown(UUID player) {
        return COOLDOWN.containsKey(player);
    }

    public static void setCooldown(UUID player, int delayTicks) {
        if (delayTicks > 0) {
            COOLDOWN.put(player, tick + delayTicks);
        }
    }

    public static void schedule(int delayTicks, Runnable runnable) {
        synchronized (TASKS) {
            TASKS.add(new ScheduledTask(tick + Math.max(delayTicks, 0), runnable));
        }
    }

    private static final class ScheduledTask {
        final long dueTick;
        final Runnable runnable;

        ScheduledTask(long dueTick, Runnable runnable) {
            this.dueTick = dueTick;
            this.runnable = runnable;
        }
    }
}
