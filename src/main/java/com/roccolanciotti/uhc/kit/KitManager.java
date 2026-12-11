package com.roccolanciotti.uhc.kit;

import com.roccolanciotti.uhc.UHCPlugin;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * Biblioteca de kits (plugins/UHC/kits.yml), para el scenario UHC Meetup (BuildUHC).
 * Un kit guarda el inventario tal cual: cada ítem en su casilla, la armadura y la segunda mano,
 * con encantamientos, nombres, pociones y golden heads incluidos. Los kits quedan guardados
 * para usarlos en cualquier partida.
 */
public final class KitManager implements org.bukkit.event.Listener {
   public static final int CONTENT_SLOTS = 36;
   private final UHCPlugin plugin;
   private final File file;
   private final Map<String, Kit> kits = new LinkedHashMap<>();
   /** Staff armando un kit: no reciben la estrella ni la brújula del lobby mientras tanto. */
   private final java.util.Set<java.util.UUID> editing = new java.util.HashSet<>();

   /** contents: 36 casillas (0-8 barra rápida); armor: botas, pantalones, pechera, casco. */
   public record Kit(String name, Material icon, ItemStack[] contents, ItemStack[] armor, ItemStack offhand) {
      public int itemCount() {
         int n = 0;
         for (ItemStack it : this.contents) {
            if (it != null && !it.getType().isAir()) {
               n++;
            }
         }

         return n;
      }
   }

   public KitManager(UHCPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "kits.yml");
   }

   public void load() {
      this.kits.clear();
      YamlConfiguration y = YamlConfiguration.loadConfiguration(this.file);
      ConfigurationSection root = y.getConfigurationSection("kits");
      if (root != null) {
         for (String name : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(name);
            if (s == null) {
               continue;
            }

            ItemStack[] contents = new ItemStack[CONTENT_SLOTS];
            ConfigurationSection c = s.getConfigurationSection("contents");
            if (c != null) {
               for (String slot : c.getKeys(false)) {
                  try {
                     int i = Integer.parseInt(slot);
                     if (i >= 0 && i < CONTENT_SLOTS) {
                        contents[i] = c.getItemStack(slot);
                     }
                  } catch (NumberFormatException ignored) {
                  }
               }
            }

            ItemStack[] armor = new ItemStack[]{s.getItemStack("armor.boots"), s.getItemStack("armor.leggings"), s.getItemStack("armor.chestplate"), s.getItemStack("armor.helmet")};
            Material icon = Material.matchMaterial(s.getString("icon", "DIAMOND_SWORD"));
            this.kits.put(name.toLowerCase(Locale.ROOT), new Kit(name, icon == null ? Material.CHEST : icon, contents, armor, s.getItemStack("offhand")));
         }
      }
   }

   private void saveFile() {
      YamlConfiguration y = new YamlConfiguration();
      y.options().setHeader(List.of(
         "Kits del UHC Meetup. Se crean y editan en el juego: /uhc kit (o en la configuración del scenario).",
         "Cada kit guarda el inventario completo con las casillas exactas."
      ));
      for (Kit k : this.kits.values()) {
         String base = "kits." + k.name();
         y.set(base + ".icon", k.icon().name());
         for (int i = 0; i < CONTENT_SLOTS; i++) {
            ItemStack it = k.contents()[i];
            if (it != null && !it.getType().isAir()) {
               y.set(base + ".contents." + i, it);
            }
         }

         String[] names = new String[]{"boots", "leggings", "chestplate", "helmet"};
         for (int i = 0; i < 4; i++) {
            ItemStack it = k.armor()[i];
            if (it != null && !it.getType().isAir()) {
               y.set(base + ".armor." + names[i], it);
            }
         }

         if (k.offhand() != null && !k.offhand().getType().isAir()) {
            y.set(base + ".offhand", k.offhand());
         }
      }

      try {
         y.save(this.file);
      } catch (IOException ex) {
         this.plugin.getLogger().warning("No se pudo guardar kits.yml: " + ex.getMessage());
      }
   }

   public Collection<Kit> all() {
      return new ArrayList<>(this.kits.values());
   }

   public Kit get(String name) {
      return name == null ? null : this.kits.get(name.toLowerCase(Locale.ROOT));
   }

   public boolean exists(String name) {
      return this.get(name) != null;
   }

   /** Nombre válido: letras, números, guiones; hasta 24. Devuelve null si no sirve. */
   public static String cleanName(String raw) {
      if (raw == null) {
         return null;
      }

      String n = raw.trim().replaceAll("[^A-Za-z0-9_\\-]", "");
      return n.isEmpty() || n.length() > 24 ? null : n;
   }

   /** Guarda (o reemplaza) un kit con lo que el jugador tiene en el inventario. */
   public Kit saveFrom(Player p, String name) {
      PlayerInventory inv = p.getInventory();
      ItemStack[] contents = new ItemStack[CONTENT_SLOTS];
      ItemStack[] storage = inv.getStorageContents();
      for (int i = 0; i < CONTENT_SLOTS && i < storage.length; i++) {
         contents[i] = storage[i] == null || this.lobbyItem(storage[i]) ? null : storage[i].clone();
      }

      ItemStack[] armor = inv.getArmorContents().clone();
      for (int i = 0; i < armor.length; i++) {
         armor[i] = armor[i] == null ? null : armor[i].clone();
      }

      ItemStack off = inv.getItemInOffHand();
      if (this.lobbyItem(off)) {
         off = null;
      }

      Kit old = this.get(name);
      Material icon = old != null ? old.icon() : guessIcon(contents, armor);
      String keep = old != null ? old.name() : name;
      Kit k = new Kit(keep, icon, contents, armor, off == null || off.getType().isAir() ? null : off.clone());
      this.kits.put(keep.toLowerCase(Locale.ROOT), k);
      this.saveFile();
      return k;
   }

   public void setIcon(Kit k, Material icon) {
      this.kits.put(k.name().toLowerCase(Locale.ROOT), new Kit(k.name(), icon, k.contents(), k.armor(), k.offhand()));
      this.saveFile();
   }

   public boolean delete(String name) {
      boolean removed = this.kits.remove(name.toLowerCase(Locale.ROOT)) != null;
      if (removed) {
         this.saveFile();
      }

      return removed;
   }

   /** Pone el kit en el inventario del jugador, cada cosa en su casilla (lo que sobre cae al piso). */
   public void apply(Player p, Kit k) {
      PlayerInventory inv = p.getInventory();
      for (int i = 0; i < CONTENT_SLOTS; i++) {
         ItemStack it = k.contents()[i];
         if (it == null || it.getType().isAir()) {
            continue;
         }

         ItemStack current = inv.getItem(i);
         if (current == null || current.getType().isAir()) {
            inv.setItem(i, it.clone());
         } else {
            inv.addItem(it.clone()).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
         }
      }

      ItemStack[] armor = new ItemStack[4];
      for (int i = 0; i < 4; i++) {
         armor[i] = k.armor()[i] == null ? null : k.armor()[i].clone();
      }

      inv.setArmorContents(armor);
      if (k.offhand() != null) {
         inv.setItemInOffHand(k.offhand().clone());
      }
   }

   private static Material guessIcon(ItemStack[] contents, ItemStack[] armor) {
      for (ItemStack it : contents) {
         if (it != null && it.getType().name().endsWith("_SWORD")) {
            return it.getType();
         }
      }

      for (ItemStack it : contents) {
         if (it != null && !it.getType().isAir()) {
            return it.getType();
         }
      }

      return armor[2] != null ? armor[2].getType() : Material.CHEST;
   }

   public void putRaw(String name, Material icon, ItemStack[] contents, ItemStack[] armor, ItemStack offhand) {
      this.kits.put(name.toLowerCase(Locale.ROOT), new Kit(name, icon, contents, armor, offhand));
      this.saveFile();
   }

   public boolean editing(Player p) {
      return p != null && this.editing.contains(p.getUniqueId());
   }

   /** Empieza a armar un kit: saca la estrella y la brújula del lobby (y opcionalmente vacía el inventario). */
   public void startEditing(Player p, boolean clear) {
      this.editing.add(p.getUniqueId());
      if (clear) {
         p.getInventory().clear();
      } else {
         com.roccolanciotti.uhc.gui.StarItem.remove(this.plugin, p);
         com.roccolanciotti.uhc.gui.StaffCompass.remove(this.plugin, p);
         com.roccolanciotti.uhc.gui.ArenaItem.remove(this.plugin, p);
      }
   }

   /** Termina: vacía el inventario y devuelve la estrella y la brújula del lobby. */
   public void stopEditing(Player p) {
      this.editing.remove(p.getUniqueId());
      p.getInventory().clear();
      if (this.plugin.game().state() == com.roccolanciotti.uhc.game.GameState.LOBBY || !this.plugin.game().isAlive(p.getUniqueId())) {
         com.roccolanciotti.uhc.gui.StarItem.give(this.plugin, p);
         com.roccolanciotti.uhc.gui.StaffCompass.give(this.plugin, p);
         com.roccolanciotti.uhc.gui.ArenaItem.give(this.plugin, p);
      }
   }

   @org.bukkit.event.EventHandler
   public void onQuit(org.bukkit.event.player.PlayerQuitEvent e) {
      if (this.editing.remove(e.getPlayer().getUniqueId())) {
         e.getPlayer().getInventory().clear();
      }
   }

   private boolean lobbyItem(ItemStack it) {
      return com.roccolanciotti.uhc.gui.StarItem.is(this.plugin, it)
         || com.roccolanciotti.uhc.gui.StaffCompass.is(this.plugin, it)
         || com.roccolanciotti.uhc.gui.ArenaItem.is(this.plugin, it);
   }

   public boolean isEmpty() {
      return this.kits.isEmpty();
   }
}
