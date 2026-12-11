package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.ChestPlacer;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

public final class TimeBomb extends Scenario {
   private final List<TimeBomb.Bomb> bombs = new ArrayList<>();
   private BukkitTask task;

   public TimeBomb(UHCPlugin plugin) {
      super(plugin, "time-bomb", Material.TNT);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   /** TimeBomb ahora vive dentro de DeathChest: usa sus ajustes. */
   @Override
   public ConfigurationSection settings() {
      ConfigurationSection s = this.plugin.scenarios().file().getConfigurationSection("settings.death-chest");
      return s != null ? s : super.settings();
   }

   public int seconds() {
      return Math.max(1, this.settings().getInt("seconds", 30));
   }

   public Runnable spawn(Location where, String owner, List<ItemStack> items) {
      ChestPlacer.Placed chest = ChestPlacer.place(where, this.plugin.messages().get("timebomb.title", "player", owner), items);
      if (chest == null) {
         return null;
      } else {
         this.plugin.scenarios().deathChest().decorate(chest);
         if (this.plugin.reviveGuard() != null) {
            this.plugin.reviveGuard().registerChest(chest.blocks());
         }

         Location top = chest.center().add(0.0, 1.4, 0.0);
         int total = this.seconds();
         TextDisplay label = (TextDisplay)top.getWorld().spawn(top, TextDisplay.class, td -> {
            td.setBillboard(Billboard.CENTER);
            td.setPersistent(false);
            td.text(this.plugin.messages().get("timebomb.hologram", "player", owner, "seconds", String.valueOf(total)));
         });
         TimeBomb.Bomb bomb = new TimeBomb.Bomb(chest, label, owner, this.plugin.game().clockMillis() + total * 1000L);
         this.bombs.add(bomb);
         if (this.task == null) {
            this.task = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, this::tick, 5L, 5L);
         }

         return () -> this.defuse(bomb);
      }
   }

   public void onPause() {
   }

   public void onResume() {
   }

   private void tick() {
      if (!this.plugin.game().paused()) {
         long now = this.plugin.game().clockMillis();

         for (TimeBomb.Bomb b : new ArrayList<>(this.bombs)) {
            long left = (b.explodeAtMillis - now + 999L) / 1000L;
            if (left <= 0L) {
               this.explode(b);
            } else if (left != b.shown) {
               b.shown = left;
               if (b.label.isValid()) {
                  b.label.text(this.plugin.messages().get("timebomb.hologram", "player", b.owner, "seconds", String.valueOf(left)));
               }
            }
         }

         if (this.bombs.isEmpty() && this.task != null) {
            this.task.cancel();
            this.task = null;
         }
      }
   }

   private void explode(TimeBomb.Bomb bomb) {
      this.bombs.remove(bomb);
      if (bomb.label.isValid()) {
         bomb.label.remove();
      }

      Location at = bomb.chest.center().add(0.0, 0.5, 0.0);
      ChestPlacer.destroy(bomb.chest);
      float power = (float)Math.max(0.0, this.settings().getDouble("power", 4.0));
      if (power > 0.0F) {
         at.getWorld().createExplosion(at, power, this.settings().getBoolean("fire", false), this.settings().getBoolean("break-blocks", true));
      }

      if (!this.plugin.scenarios().isEnabled("anonymous")) {
         this.plugin.messages().actionAll("timebomb.exploded", "player", bomb.owner);
      }
   }

   private void defuse(TimeBomb.Bomb bomb) {
      if (this.bombs.remove(bomb)) {
         if (bomb.label.isValid()) {
            bomb.label.remove();
         }

         ChestPlacer.destroy(bomb.chest);
      }
   }

   @Override
   public void reset() {
      for (TimeBomb.Bomb b : new ArrayList<>(this.bombs)) {
         if (b.label.isValid()) {
            b.label.remove();
         }
      }

      this.bombs.clear();
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   private static final class Bomb {
      final ChestPlacer.Placed chest;
      final TextDisplay label;
      final String owner;
      final long explodeAtMillis;
      long shown = -1L;

      Bomb(ChestPlacer.Placed chest, TextDisplay label, String owner, long explodeAtMillis) {
         this.chest = chest;
         this.label = label;
         this.owner = owner;
         this.explodeAtMillis = explodeAtMillis;
      }
   }
}
