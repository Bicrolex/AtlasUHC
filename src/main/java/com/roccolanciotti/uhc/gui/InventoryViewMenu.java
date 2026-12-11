package com.roccolanciotti.uhc.gui;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.team.Team;
import com.roccolanciotti.uhc.util.HudHelper;
import com.roccolanciotti.uhc.util.ItemBuilder;
import com.roccolanciotti.uhc.util.Messages;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

/**
 * Vista de solo lectura del inventario (o la mochila /bp) de otro jugador.
 * Se actualiza sola cada segundo mientras está abierta.
 */
public final class InventoryViewMenu extends Menu {
   private final UUID targetId;
   private final String targetName;
   private boolean backpack;
   private BukkitTask task;

   public InventoryViewMenu(UHCPlugin plugin, Player viewer, Player target, boolean backpack) {
      super(plugin, viewer, null);
      this.targetId = target.getUniqueId();
      this.targetName = target.getName();
      this.backpack = backpack;
   }

   /** Devuelve null si puede verlo, o la clave del mensaje de error. */
   public static String denyReason(UHCPlugin plugin, Player viewer, Player target, boolean backpack) {
      if (target == null) {
         return "player-not-found";
      } else if (viewer.equals(target) && !backpack) {
         return "inventory-view.self";
      } else if (backpack && !plugin.scenarios().isEnabled("backpacks")) {
         return "backpacks.disabled";
      } else if (viewer.hasPermission("uhc.admin")) {
         return null;
      } else if (!plugin.game().state().running()) {
         return "inventory-view.not-running";
      } else if (!plugin.game().isAlive(target.getUniqueId())) {
         return "inventory-view.target-dead";
      } else if (plugin.game().isAlive(viewer.getUniqueId())) {
         if (!plugin.game().settings().bool(Options.TEAM_INVENTORY_VIEW)) {
            return "inventory-view.team-disabled";
         } else {
            Team a = plugin.teams().teamOf(viewer.getUniqueId());
            Team b = plugin.teams().teamOf(target.getUniqueId());
            return a != null && a == b ? null : "inventory-view.not-teammate";
         }
      } else if (!plugin.game().settings().bool(Options.SPECTATOR_INVENTORY_VIEW)) {
         return "inventory-view.spectator-disabled";
      } else {
         return plugin.game().canSpectate(viewer) ? null : "inventory-view.spectator-disabled";
      }
   }

   @Override
   protected int size() {
      return 54;
   }

   @Override
   protected Component title() {
      return this.plugin.messages().get(this.backpack ? "inventory-view.title-backpack" : "inventory-view.title", "player", this.targetName);
   }

   @Override
   protected void build() {
      Messages m = this.plugin.messages();
      Player target = Bukkit.getPlayer(this.targetId);
      if (target == null || !target.isOnline()) {
         this.set(22, new ItemBuilder(Material.BARRIER).name(m.item("inventory-view.offline", "player", this.targetName)).build(), null);
      } else if (this.backpack) {
         ItemStack[] bag = this.plugin.scenarios().backpacks().snapshot(this.targetId);
         if (bag != null) {
            for (int i = 0; i < Math.min(45, bag.length); i++) {
               this.set(i, bag[i], null);
            }
         }
      } else {
         PlayerInventory inv = target.getInventory();
         // filas 1-3: inventario, fila 4: barra rápida
         for (int i = 9; i < 36; i++) {
            this.set(i - 9, inv.getItem(i), null);
         }

         for (int i = 0; i < 9; i++) {
            this.set(27 + i, inv.getItem(i), null);
         }

         this.set(36, this.orEmpty(inv.getHelmet(), this.emptySlot(m, "helmet")), null);
         this.set(37, this.orEmpty(inv.getChestplate(), this.emptySlot(m, "chestplate")), null);
         this.set(38, this.orEmpty(inv.getLeggings(), this.emptySlot(m, "leggings")), null);
         this.set(39, this.orEmpty(inv.getBoots(), this.emptySlot(m, "boots")), null);
         this.set(41, this.orEmpty(inv.getItemInOffHand(), this.emptySlot(m, "offhand")), null);
         int hp = HudHelper.displayHealth(target);
         this.set(
            43,
            new ItemBuilder(Material.RED_DYE)
               .name(m.item("inventory-view.stats-name", "player", this.targetName))
               .lore(m.itemLines(
                  "inventory-view.stats-lore",
                  "health", String.format("%.1f", hp / 2.0),
                  "level", String.valueOf(target.getLevel()),
                  "food", String.valueOf(target.getFoodLevel())
               ))
               .build(),
            null
         );
         // Al lado de la vida: cofre de ender para ver su inventario de equipo (/ti)
         if (this.plugin.scenarios().isEnabled("backpacks")) {
            ItemStack[] bag = this.plugin.scenarios().backpacks().snapshot(this.targetId);
            int used = 0;
            if (bag != null) {
               for (ItemStack it : bag) {
                  if (it != null && !it.getType().isAir()) {
                     used++;
                  }
               }
            }

            this.set(
               44,
               new ItemBuilder(Material.ENDER_CHEST)
                  .name(m.item("inventory-view.show-backpack"))
                  .lore(m.itemLines("inventory-view.ti-lore", "count", String.valueOf(used)))
                  .build(),
               e -> {
                  this.backpack = true;
                  this.reopen();
               }
            );
         }
      }

      ItemStack bar = new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).name(Component.text(" ")).hideAll().build();
      for (int i = 45; i < 54; i++) {
         this.set(i, bar, null);
      }

      if (this.plugin.scenarios().isEnabled("backpacks")) {
         this.set(
            47,
            new ItemBuilder(this.backpack ? Material.CHEST : Material.ENDER_CHEST)
               .name(m.item(this.backpack ? "inventory-view.show-inventory" : "inventory-view.show-backpack"))
               .build(),
            e -> {
               this.backpack = !this.backpack;
               this.reopen();
            }
         );
      }

      this.set(49, new ItemBuilder(Material.BARRIER).name(m.item("menu.close")).build(), e -> this.viewer.closeInventory());
      this.set(51, new ItemBuilder(Material.CLOCK).name(m.item("inventory-view.live")).build(), null);
      this.startTask();
   }

   private void reopen() {
      Player target = Bukkit.getPlayer(this.targetId);
      String deny = denyReason(this.plugin, this.viewer, target, this.backpack);
      if (deny != null) {
         this.backpack = !this.backpack;
         this.plugin.messages().send(this.viewer, deny, "player", this.targetName);
      } else {
         this.open();
      }
   }

   private ItemStack emptySlot(Messages m, String piece) {
      return new ItemBuilder(Material.LIGHT_GRAY_STAINED_GLASS_PANE)
         .name(m.item("inventory-view.empty-" + piece))
         .hideAll()
         .build();
   }

   private ItemStack orEmpty(ItemStack it, ItemStack empty) {
      return it != null && !it.getType().isAir() ? it : empty;
   }

   private void startTask() {
      if (this.task == null) {
         this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            boolean stillOpen = this.viewer.isOnline() && this.viewer.getOpenInventory().getTopInventory().getHolder(false) == this;
            Player target = Bukkit.getPlayer(this.targetId);
            if (!stillOpen) {
               this.task.cancel();
               this.task = null;
            } else if (denyReason(this.plugin, this.viewer, target, this.backpack) != null) {
               this.viewer.closeInventory();
               this.task.cancel();
               this.task = null;
            } else {
               this.refresh();
            }
         }, 20L, 20L);
      }
   }
}
