package com.roccolanciotti.uhc.command;

import com.roccolanciotti.uhc.UHCPlugin;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.bukkit.persistence.PersistentDataType;

/**
 * /dis: saca los encantamientos del ítem de la mano (las maldiciones se quedan). No devuelve XP.
 * El plugin anota en cada ítem los niveles que se gastaron en él (mesa de encantamientos y yunque),
 * así /dis devuelve exactamente esos niveles: nunca más de lo que costó, para que no se pueda farmear XP.
 * A los ítems encantados que no pasaron por la mesa ni el yunque (loot, pesca, mobs) se les da la XP de un afilador.
 */
public final class Disenchant implements Listener {
   private final UHCPlugin plugin;
   private final NamespacedKey spentKey;

   public Disenchant(UHCPlugin plugin) {
      this.plugin = plugin;
      this.spentKey = new NamespacedKey(plugin, "spent_levels");
   }

   private int spent(ItemStack it) {
      if (it == null || !it.hasItemMeta()) {
         return 0;
      }

      Integer v = it.getItemMeta().getPersistentDataContainer().get(this.spentKey, PersistentDataType.INTEGER);
      return v == null ? 0 : Math.max(0, v);
   }

   private void setSpent(ItemStack it, int levels) {
      if (it == null || it.getType().isAir()) {
         return;
      }

      ItemMeta meta = it.getItemMeta();
      if (meta == null) {
         return;
      }

      if (levels <= 0) {
         meta.getPersistentDataContainer().remove(this.spentKey);
      } else {
         meta.getPersistentDataContainer().set(this.spentKey, PersistentDataType.INTEGER, levels);
      }

      it.setItemMeta(meta);
   }

   /** Mesa de encantamientos: el botón 1, 2 o 3 cuesta 1, 2 o 3 niveles. */
   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onEnchant(EnchantItemEvent e) {
      if (e.getEnchanter().getGameMode() == GameMode.CREATIVE) {
         return;
      }

      int cost = e.whichButton() + 1;
      org.bukkit.inventory.Inventory inv = e.getInventory();
      // El ítem encantado queda en la casilla de la mesa: se anota un tick después
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         ItemStack it = inv.getItem(0);
         if (it != null && !it.getType().isAir()) {
            this.setSpent(it, this.spent(it) + cost);
            inv.setItem(0, it);
         }
      });
   }

   /** Yunque: al sacar el resultado se suma el costo y lo que ya traía el ítem de la derecha (ej. un libro). */
   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onAnvilTake(InventoryClickEvent e) {
      if (e.getInventory().getType() != InventoryType.ANVIL || e.getRawSlot() != 2 || !(e.getWhoClicked() instanceof Player p)) {
         return;
      }

      ItemStack result = e.getCurrentItem();
      if (result == null || result.getType().isAir() || !(e.getView() instanceof org.bukkit.inventory.view.AnvilView view)) {
         return;
      }

      int cost = view.getRepairCost();
      if (cost <= 0 || p.getGameMode() == GameMode.CREATIVE || p.getLevel() < cost) {
         return;
      }

      ItemStack right = e.getInventory().getItem(1);
      ItemStack tagged = result.clone();
      this.setSpent(tagged, this.spent(result) + this.spent(right) + cost);
      e.setCurrentItem(tagged);
   }

   public void handle(Player p) {
      var m = this.plugin.messages();
      if (!this.plugin.getConfig().getBoolean("disenchant.enabled", true)) {
         m.send(p, "disenchant.disabled");
         return;
      }

      if (this.plugin.getConfig().getBoolean("disenchant.only-in-game", true)
         && (!this.plugin.game().state().running() || !this.plugin.game().isAlive(p.getUniqueId()))) {
         m.send(p, "disenchant.only-in-game");
         return;
      }

      ItemStack it = p.getInventory().getItemInMainHand();
      if (it == null || it.getType().isAir() || !it.hasItemMeta()) {
         m.send(p, "disenchant.nothing");
         return;
      }

      ItemMeta meta = it.getItemMeta();
      Map<Enchantment, Integer> removed = new HashMap<>();
      for (Entry<Enchantment, Integer> en : new HashMap<>(meta.getEnchants()).entrySet()) {
         if (!en.getKey().isCursed()) {
            removed.put(en.getKey(), en.getValue());
            meta.removeEnchant(en.getKey());
         }
      }

      boolean book = meta instanceof EnchantmentStorageMeta;
      if (meta instanceof EnchantmentStorageMeta stored) {
         for (Entry<Enchantment, Integer> en : new HashMap<>(stored.getStoredEnchants()).entrySet()) {
            if (!en.getKey().isCursed()) {
               removed.put(en.getKey(), en.getValue());
               stored.removeStoredEnchant(en.getKey());
            }
         }
      }

      if (removed.isEmpty()) {
         m.send(p, "disenchant.nothing");
         return;
      }

      int levels = this.spent(it);
      if (meta instanceof Repairable rep) {
         rep.setRepairCost(0);
      }

      meta.getPersistentDataContainer().remove(this.spentKey);
      it.setItemMeta(meta);
      if (book && ((EnchantmentStorageMeta)it.getItemMeta()).getStoredEnchants().isEmpty()) {
         it = it.withType(Material.BOOK);
      }

      p.getInventory().setItemInMainHand(it);
      // Ya no devuelve XP: solo saca los encantamientos
      m.send(p, "disenchant.done");

      try {
         p.playSound(p.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.8F, 1.0F);
      } catch (Throwable ignored) {
      }
   }
}
