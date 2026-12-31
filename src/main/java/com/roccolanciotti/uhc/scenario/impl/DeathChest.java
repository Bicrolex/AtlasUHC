package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.ChestPlacer;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;

/**
 * DeathChest (incluye TimeBomb): al morir, las cosas quedan en un cofre donde murió la víctima,
 * con un bloque de oro debajo y el nombre del jugador flotando encima (se borra al romper el cofre).
 * Con "explode" activado el cofre explota a los X segundos (lo que antes era TimeBomb).
 */
public final class DeathChest extends Scenario {
   /** Bloque del cofre → cartel con el nombre (todos los bloques de una tumba comparten el mismo cartel). */
   private final Map<Location, TextDisplay> labels = new HashMap<>();

   public DeathChest(UHCPlugin plugin) {
      super(plugin, "death-chest", Material.CHEST);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public boolean explode() {
      return this.settings().getBoolean("explode", false);
   }

   public boolean goldBase() {
      return this.settings().getBoolean("gold-base", true);
   }

   /** Bloque de oro debajo de la tumba (sin drop al romperlo). */
   public void decorate(ChestPlacer.Placed chest) {
      if (chest != null && this.goldBase()) {
         List<Block> gold = ChestPlacer.goldBase(chest);
         if (this.plugin.lootNerf() != null) {
            this.plugin.lootNerf().markTombBase(gold);
         }
      }
   }

   public Runnable spawn(Location where, String owner, List<ItemStack> items) {
      if (this.explode()) {
         return this.plugin.scenarios().timeBomb().spawn(where, owner, items);
      } else {
         ChestPlacer.Placed chest = ChestPlacer.place(where, this.plugin.messages().get("deathchest.title", "player", owner), items);
         this.decorate(chest);
         if (chest == null) {
            return null;
         }

         if (this.plugin.reviveGuard() != null) {
            this.plugin.reviveGuard().registerChest(chest.blocks());
         }

         TextDisplay label = this.label(chest, owner);
         return () -> {
            this.removeLabel(label);
            ChestPlacer.destroy(chest);
         };
      }
   }

   private TextDisplay label(ChestPlacer.Placed chest, String owner) {
      Location top = chest.center().add(0.0, 1.0 + 0.4 * (chest.extra() != null && !chest.extra().isEmpty() ? 2 : 1), 0.0);
      TextDisplay td = top.getWorld().spawn(top, TextDisplay.class, d -> {
         d.setBillboard(Billboard.CENTER);
         d.setPersistent(false);
         d.setSeeThrough(false);
         d.setShadowed(true);
         d.text(Component.text("☠ ", NamedTextColor.RED).append(Component.text(owner, NamedTextColor.YELLOW).decorate(TextDecoration.BOLD)));
      });
      for (Block b : chest.blocks()) {
         this.labels.put(b.getLocation(), td);
      }

      return td;
   }

   private void removeLabel(TextDisplay td) {
      if (td == null) {
         return;
      }

      this.labels.values().removeIf(v -> v == td);
      if (td.isValid()) {
         td.remove();
      }
   }

   private void broken(Block b) {
      TextDisplay td = this.labels.get(b.getLocation());
      if (td != null) {
         this.removeLabel(td);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBreak(BlockBreakEvent e) {
      this.broken(e.getBlock());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBlockExplode(BlockExplodeEvent e) {
      for (Block b : e.blockList()) {
         this.broken(b);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onEntityExplode(EntityExplodeEvent e) {
      for (Block b : e.blockList()) {
         this.broken(b);
      }
   }

   @Override
   public void onDisable() {
      for (TextDisplay td : new ArrayList<>(this.labels.values())) {
         if (td.isValid()) {
            td.remove();
         }
      }

      this.labels.clear();
   }
}
