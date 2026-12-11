package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.gui.StarItem;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.team.Team;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Team Inventory (/ti): un inventario compartido por equipo. Lo abre cualquier vivo del equipo
 * y todos ven lo mismo. Si juega solo (FFA), es suyo. Cuando muere el último vivo del equipo,
 * lo que tiene se suelta con sus cosas.
 */
public final class Backpacks extends Scenario {
   /** Clave: "t<id>" para un equipo, "p<uuid>" para un jugador solo. */
   private final Map<String, Inventory> bags = new HashMap<>();

   public Backpacks(UHCPlugin plugin) {
      super(plugin, "backpacks", Material.CHEST_MINECART);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public int size() {
      int raw = this.settings().getInt("size", 27);
      int rows = Math.max(1, Math.min(6, (raw + 8) / 9));
      return rows * 9;
   }

   private Team teamOf(UUID u) {
      Team t = this.plugin.teams().teamOf(u);
      return t != null && t.size() > 1 ? t : null;
   }

   private String keyOf(UUID u) {
      Team t = this.teamOf(u);
      return t != null ? "t" + t.id() : "p" + u;
   }

   private Inventory bag(UUID u, String fallbackName) {
      return this.bags.computeIfAbsent(this.keyOf(u), k -> {
         Team t = this.teamOf(u);
         String label = t != null ? t.name() : fallbackName;
         return Bukkit.createInventory(null, this.size(), this.plugin.messages().get("backpacks.title", "team", label, "player", label));
      });
   }

   public void open(Player p) {
      if (!this.enabled()) {
         this.plugin.messages().send(p, "backpacks.disabled");
      } else if (!this.plugin.game().state().playing()) {
         this.plugin.messages().send(p, "backpacks.not-playing");
      } else if (this.plugin.game().isAlive(p.getUniqueId()) && !this.plugin.game().frozen()) {
         p.openInventory(this.bag(p.getUniqueId(), p.getName()));
      } else {
         this.plugin.messages().send(p, "backpacks.only-alive");
      }
   }

   private boolean isProtectedSpecial(ItemStack it) {
      return it != null && !it.getType().isAir()
         ? StarItem.is(this.plugin, it) || this.plugin.scenarios().teamRevive() != null && this.plugin.scenarios().teamRevive().isCrystal(it)
         : false;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onClick(InventoryClickEvent e) {
      Inventory top = e.getView().getTopInventory();
      if (this.bags.containsValue(top)) {
         ItemStack current = e.getCurrentItem();
         ItemStack cursor = e.getCursor();
         ItemStack hotbar = e.getHotbarButton() >= 0 && e.getWhoClicked() instanceof Player p ? p.getInventory().getItem(e.getHotbarButton()) : null;
         if (this.isProtectedSpecial(current) || this.isProtectedSpecial(cursor) || this.isProtectedSpecial(hotbar)) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDrag(InventoryDragEvent e) {
      Inventory top = e.getView().getTopInventory();
      if (this.bags.containsValue(top)) {
         if (this.isProtectedSpecial(e.getOldCursor())) {
            e.setCancelled(true);
         }
      }
   }

   /** Copia del inventario de equipo del jugador (para verlo o para el revive). */
   public ItemStack[] snapshot(UUID uuid) {
      Inventory inv = this.bags.get(this.keyOf(uuid));
      if (inv == null) {
         return null;
      } else {
         ItemStack[] raw = inv.getContents();
         ItemStack[] copy = new ItemStack[raw.length];

         for (int i = 0; i < raw.length; i++) {
            copy[i] = raw[i] == null ? null : raw[i].clone();
         }

         return copy;
      }
   }

   /**
    * Al morir: si quedan compañeros vivos, el inventario sigue siendo del equipo;
    * se suelta como objetos solo cuando muere el último del equipo.
    */
   public List<ItemStack> drain(UUID uuid, boolean killedByPlayer) {
      List<ItemStack> out = new ArrayList<>();
      Team t = this.teamOf(uuid);
      if (t != null && !killedByPlayer) {
         for (UUID mate : t.members()) {
            if (!mate.equals(uuid) && this.plugin.game().isAlive(mate)) {
               return out;
            }
         }
      }

      Inventory inv = this.bags.get(this.keyOf(uuid));
      if (inv == null) {
         return out;
      } else {
         new ArrayList<>(inv.getViewers()).forEach(v -> v.closeInventory());
         for (ItemStack it : inv.getContents()) {
            if (it != null && !it.getType().isAir() && !this.isProtectedSpecial(it)) {
               out.add(it.clone());
            }
         }

         inv.clear();
         return out;
      }
   }

   /** Revive: si el inventario del equipo quedó vacío (se había soltado), vuelve lo que tenía. */
   public void restore(UUID uuid, String playerName, ItemStack[] contents) {
      if (contents != null) {
         Inventory inv = this.bag(uuid, playerName);
         if (!inv.isEmpty()) {
            return;
         }

         for (int i = 0; i < Math.min(inv.getSize(), contents.length); i++) {
            inv.setItem(i, contents[i] == null ? null : contents[i].clone());
         }
      }
   }

   @Override
   public void onDisable() {
      if (this.plugin.game() != null && this.plugin.game().state().running()) {
         for (Entry<String, Inventory> entry : new ArrayList<>(this.bags.entrySet())) {
            Inventory inv = entry.getValue();
            new ArrayList<>(inv.getViewers()).forEach(v -> v.closeInventory());
            Player owner = null;
            for (Player p : Bukkit.getOnlinePlayers()) {
               if (this.plugin.game().isAlive(p.getUniqueId()) && this.keyOf(p.getUniqueId()).equals(entry.getKey())) {
                  owner = p;
                  break;
               }
            }

            if (owner != null) {
               for (ItemStack it : inv.getContents()) {
                  if (it != null && !it.getType().isAir()) {
                     Player o = owner;
                     Map<Integer, ItemStack> left = o.getInventory().addItem(new ItemStack[]{it.clone()});
                     left.values().forEach(rem -> o.getWorld().dropItemNaturally(o.getLocation(), rem));
                  }
               }
            }

            inv.clear();
         }
      }

      this.bags.clear();
   }

   @Override
   public void reset() {
      for (Inventory inv : this.bags.values()) {
         new ArrayList<>(inv.getViewers()).forEach(v -> v.closeInventory());
         inv.clear();
      }

      this.bags.clear();
   }
}
