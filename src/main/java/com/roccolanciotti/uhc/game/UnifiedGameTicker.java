package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class UnifiedGameTicker {
   public static final long PERIOD_TICKS = 20L;
   private final UHCPlugin plugin;
   private final GameManager game;
   private BukkitTask task;

   public UnifiedGameTicker(UHCPlugin plugin, GameManager game) {
      this.plugin = plugin;
      this.game = game;
   }

   public synchronized void start() {
      if (this.task == null || this.task.isCancelled()) {
         this.task = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this.game::tick, 20L, 20L);
      }
   }

   public synchronized void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   public synchronized boolean isRunning() {
      return this.task != null && !this.task.isCancelled();
   }
}
