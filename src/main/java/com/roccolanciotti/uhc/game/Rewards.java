package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.util.Text;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Recompensas configurables del Ironman y el Paperman (config.yml » rewards.ironman / rewards.paperman):
 * corazones extra, manzanas doradas, ítems ("MATERIAL" o "MATERIAL:cantidad") y comandos de consola.
 */
public final class Rewards {
   private Rewards() {
   }

   public static void give(UHCPlugin plugin, Player p, String which) {
      ConfigurationSection s = plugin.getConfig().getConfigurationSection("rewards." + which);
      if (p == null || !p.isOnline() || s == null || !s.getBoolean("enabled", true)) {
         return;
      }

      StringBuilder got = new StringBuilder();
      double hearts = s.getDouble("extra-hearts", 0.0);
      if (hearts > 0.0) {
         AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
         if (max != null) {
            max.setBaseValue(max.getBaseValue() + hearts * 2.0);
            p.setHealth(Math.min(max.getValue(), p.getHealth() + hearts * 2.0));
            got.append("+").append(trim(hearts)).append(" ❤ ");
         }
      }

      int gapples = s.getInt("golden-apples", 0);
      if (gapples > 0) {
         giveItem(p, new ItemStack(Material.GOLDEN_APPLE, gapples));
         got.append("+").append(gapples).append(" manzana(s) dorada(s) ");
      }

      for (String raw : s.getStringList("items")) {
         String[] parts = raw.trim().split(":");
         Material m = Material.matchMaterial(parts[0].trim().toUpperCase(Locale.ROOT));
         if (m == null || !m.isItem()) {
            plugin.getLogger().warning("rewards." + which + ".items: material desconocido '" + raw + "'");
            continue;
         }

         int amount = 1;
         if (parts.length > 1) {
            try {
               amount = Math.max(1, Integer.parseInt(parts[1].trim()));
            } catch (NumberFormatException ignored) {
            }
         }

         giveItem(p, new ItemStack(m, amount));
         got.append("+").append(amount).append(" ").append(m.name().toLowerCase(Locale.ROOT).replace('_', ' ')).append(" ");
      }

      for (String cmd : s.getStringList("commands")) {
         Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("{player}", p.getName()));
      }

      if (got.length() > 0) {
         p.sendMessage(Text.parse(plugin.messages().raw("prefix") + "<gold>Recompensa de " + (which.equals("ironman") ? "Ironman" : "Paperman") + ": <yellow>"
            + got.toString().trim()));
      }
   }

   private static void giveItem(Player p, ItemStack it) {
      for (ItemStack rest : p.getInventory().addItem(it).values()) {
         p.getWorld().dropItemNaturally(p.getLocation(), rest);
      }
   }

   private static String trim(double d) {
      return d == Math.floor(d) ? String.valueOf((int)d) : String.valueOf(d);
   }
}
