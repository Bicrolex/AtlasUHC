package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Limited Enchants: nivel máximo por encantamiento (0 = prohibido).
 * Se aplica en la mesa de encantamientos, el yunque y al agarrar ítems (libros incluidos).
 * Los encantamientos que no estén en la lista no tienen límite.
 */
public class LimitedEnchants extends Scenario {
   /** Límites predeterminados (también los que se ven en el menú). */
   public static final Map<String, Integer> DEFAULTS = new LinkedHashMap<>();

   static {
      DEFAULTS.put("sharpness", 3);
      DEFAULTS.put("protection", 3);
      DEFAULTS.put("power", 3);
      DEFAULTS.put("projectile_protection", 3);
      DEFAULTS.put("smite", 3);
      DEFAULTS.put("bane_of_arthropods", 3);
      DEFAULTS.put("punch", 1);
      DEFAULTS.put("knockback", 1);
      DEFAULTS.put("fire_aspect", 1);
      DEFAULTS.put("flame", 1);
   }

   public LimitedEnchants(UHCPlugin plugin) {
      super(plugin, "limited-enchants", Material.ENCHANTED_BOOK);
   }

   protected LimitedEnchants(UHCPlugin plugin, String id, Material icon) {
      super(plugin, id, icon);
   }

   /** Límites que se usan si no hay nada guardado. */
   protected Map<String, Integer> defaults() {
      return DEFAULTS;
   }

   /** Clave del mensaje que se muestra cuando se recorta un encantamiento. */
   protected String cappedMessage() {
      return "limited-enchants.capped";
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   /** Límite de cada encantamiento (clave de Minecraft, ej. sharpness). */
   public Map<Enchantment, Integer> limits() {
      Map<String, Integer> raw = new LinkedHashMap<>(this.defaults());
      ConfigurationSection s = this.settings().getConfigurationSection("limits");
      if (s != null) {
         for (String k : s.getKeys(false)) {
            raw.put(k, s.getInt(k));
         }
      }

      Map<Enchantment, Integer> out = new HashMap<>();
      for (Entry<String, Integer> e : raw.entrySet()) {
         NamespacedKey key = NamespacedKey.fromString(e.getKey().toLowerCase(java.util.Locale.ROOT));
         Enchantment ench = key == null ? null : (Enchantment)RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key);
         if (ench != null && e.getValue() >= 0) {
            out.put(ench, e.getValue());
         }
      }

      return out;
   }

   /** Baja los encantamientos del ítem a su límite. Devuelve true si cambió algo. */
   public boolean cap(ItemStack item) {
      if (item == null || !item.hasItemMeta()) {
         return false;
      }

      Map<Enchantment, Integer> limits = this.limits();
      ItemMeta meta = item.getItemMeta();
      boolean changed = false;
      for (Entry<Enchantment, Integer> e : new HashMap<>(meta.getEnchants()).entrySet()) {
         Integer max = limits.get(e.getKey());
         if (max != null && e.getValue() > max) {
            meta.removeEnchant(e.getKey());
            if (max > 0) {
               meta.addEnchant(e.getKey(), max, true);
            }

            changed = true;
         }
      }

      if (meta instanceof EnchantmentStorageMeta book) {
         for (Entry<Enchantment, Integer> e : new HashMap<>(book.getStoredEnchants()).entrySet()) {
            Integer max = limits.get(e.getKey());
            if (max != null && e.getValue() > max) {
               book.removeStoredEnchant(e.getKey());
               if (max > 0) {
                  book.addStoredEnchant(e.getKey(), max, true);
               }

               changed = true;
            }
         }
      }

      if (changed) {
         item.setItemMeta(meta);
         if (meta instanceof EnchantmentStorageMeta book && book.getStoredEnchants().isEmpty()) {
            item.setType(Material.BOOK);
         }
      }

      return changed;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEnchant(EnchantItemEvent e) {
      if (this.inGame(e.getEnchanter().getWorld())) {
         Map<Enchantment, Integer> limits = this.limits();
         boolean changed = false;
         for (Entry<Enchantment, Integer> en : new HashMap<>(e.getEnchantsToAdd()).entrySet()) {
            Integer max = limits.get(en.getKey());
            if (max != null && en.getValue() > max) {
               if (max > 0) {
                  e.getEnchantsToAdd().put(en.getKey(), max);
               } else {
                  e.getEnchantsToAdd().remove(en.getKey());
               }

               changed = true;
            }
         }

         if (changed) {
            if (e.getEnchantsToAdd().isEmpty()) {
               // Todo lo que salía estaba prohibido: no se cobra nada
               e.setCancelled(true);
            }

            this.plugin.messages().action(e.getEnchanter(), this.cappedMessage());
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onAnvil(PrepareAnvilEvent e) {
      ItemStack result = e.getResult();
      if (result != null && e.getView().getPlayer() instanceof Player p && this.inGame(p.getWorld())) {
         ItemStack copy = result.clone();
         if (this.cap(copy)) {
            e.setResult(copy);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPickup(EntityPickupItemEvent e) {
      if (e.getEntity() instanceof Player p && this.inGame(p.getWorld())) {
         ItemStack it = e.getItem().getItemStack();
         if (this.cap(it)) {
            e.getItem().setItemStack(it);
            this.plugin.messages().action(p, this.cappedMessage());
         }
      }
   }

   /** Cofres del mundo (loot de estructuras, etc.): se recortan al abrirlos. */
   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onOpen(org.bukkit.event.inventory.InventoryOpenEvent e) {
      if (e.getPlayer() instanceof Player p && this.inGame(p.getWorld()) && !(e.getInventory().getHolder() instanceof com.roccolanciotti.uhc.gui.Menu)) {
         org.bukkit.inventory.Inventory inv = e.getInventory();
         for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (it != null && this.cap(it)) {
               inv.setItem(i, it);
            }
         }
      }
   }
}
