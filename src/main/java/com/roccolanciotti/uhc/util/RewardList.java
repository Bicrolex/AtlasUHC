package com.roccolanciotti.uhc.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Listas de recompensas configurables en scenarios.yml.
 * Formato de cada línea: "MATERIAL:cantidad" o "MATERIAL:cantidad:peso".
 */
public final class RewardList {
   public static final int MAX_AMOUNT = 256;

   private RewardList() {
   }

   public record Entry(Material material, int amount, int weight) {
      public ItemStack stack() {
         return new ItemStack(this.material, Math.max(1, this.amount));
      }

      public String serialize(boolean weighted) {
         return this.material.name() + ":" + this.amount + (weighted ? ":" + this.weight : "");
      }

      public String describe() {
         return this.material.name() + " x" + this.amount;
      }
   }

   public static List<Entry> parse(List<String> raw, Logger log, String context) {
      List<Entry> out = new ArrayList<>();
      if (raw == null) {
         return out;
      }

      for (String line : raw) {
         if (line == null || line.isBlank()) {
            continue;
         }

         String[] parts = line.split(":");
         Material m = Material.matchMaterial(parts[0].trim().toUpperCase(Locale.ROOT));
         if (m == null || !m.isItem() || m.isAir()) {
            if (log != null) {
               log.warning("Recompensa inválida en " + context + ": " + line);
            }
            continue;
         }

         try {
            int amount = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 1;
            int weight = parts.length > 2 ? Integer.parseInt(parts[2].trim()) : 1;
            out.add(new Entry(m, clamp(amount, 1, MAX_AMOUNT), Math.max(1, weight)));
         } catch (NumberFormatException ex) {
            if (log != null) {
               log.warning("Recompensa inválida en " + context + ": " + line);
            }
         }
      }

      return out;
   }

   public static List<String> serialize(List<Entry> entries, boolean weighted) {
      List<String> out = new ArrayList<>();
      for (Entry e : entries) {
         out.add(e.serialize(weighted));
      }
      return out;
   }

   public static Entry pickWeighted(List<Entry> entries) {
      if (entries.isEmpty()) {
         return null;
      }

      int total = 0;
      for (Entry e : entries) {
         total += Math.max(1, e.weight());
      }

      int roll = ThreadLocalRandom.current().nextInt(total);
      for (Entry e : entries) {
         roll -= Math.max(1, e.weight());
         if (roll < 0) {
            return e;
         }
      }

      return entries.get(entries.size() - 1);
   }

   /** Entrega el ítem en stacks válidos; lo que no entra se tira al suelo. */
   public static void give(Player p, ItemStack item) {
      if (p == null || item == null || item.getType().isAir()) {
         return;
      }

      int left = item.getAmount();
      int max = Math.max(1, item.getMaxStackSize());
      while (left > 0) {
         ItemStack part = item.clone();
         part.setAmount(Math.min(left, max));
         left -= part.getAmount();
         Map<Integer, ItemStack> overflow = p.getInventory().addItem(part);
         for (ItemStack drop : overflow.values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), drop);
         }
      }
   }

   /** Tira el ítem al suelo en stacks válidos. */
   public static void drop(Location loc, ItemStack item) {
      if (loc == null || loc.getWorld() == null || item == null || item.getType().isAir()) {
         return;
      }

      int left = item.getAmount();
      int max = Math.max(1, item.getMaxStackSize());
      while (left > 0) {
         ItemStack part = item.clone();
         part.setAmount(Math.min(left, max));
         left -= part.getAmount();
         loc.getWorld().dropItemNaturally(loc, part);
      }
   }

   public static int clamp(int v, int min, int max) {
      return Math.max(min, Math.min(max, v));
   }
}
