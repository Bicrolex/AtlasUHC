package com.roccolanciotti.uhc.util;

import org.bukkit.entity.Player;

/** Vida que se muestra en el tab y debajo del nombre: vida + corazones de absorción. */
public final class HudHelper {
   private HudHelper() {
   }

   /** Barra de arriba (bossbar): solo se muestra si la opción "hud-bossbar" está activada. */
   public static void showBossBar(Player p, net.kyori.adventure.bossbar.BossBar bar) {
      boolean on = false;
      try {
         com.roccolanciotti.uhc.UHCPlugin plugin = org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class);
         on = false; // La barra de arriba del HUD se quitó: queda siempre oculta
      } catch (Throwable ignored) {
      }

      if (on) {
         p.showBossBar(bar);
      } else {
         p.hideBossBar(bar);
      }
   }

   /** Action bar del HUD: solo se manda si la opción "hud-actionbar" está activada. */
   public static void actionBar(Player p, net.kyori.adventure.text.Component text) {
      try {
         com.roccolanciotti.uhc.UHCPlugin plugin = org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class);
         if (false) { // La barra de acción del HUD se quitó
            p.sendActionBar(text);
         }
      } catch (Throwable ignored) {
      }
   }

   /** Qué hojas sueltan manzanas con el apple rate: roble y roble oscuro, o todas si "apple-all-leaves". */
   public static boolean dropsApples(org.bukkit.Material m) {
      if (m == org.bukkit.Material.OAK_LEAVES || m == org.bukkit.Material.DARK_OAK_LEAVES) {
         return true;
      }

      try {
         com.roccolanciotti.uhc.UHCPlugin plugin = org.bukkit.plugin.java.JavaPlugin.getPlugin(com.roccolanciotti.uhc.UHCPlugin.class);
         return plugin.game().settings().bool(com.roccolanciotti.uhc.settings.Options.APPLE_ALL_LEAVES) && org.bukkit.Tag.LEAVES.isTagged(m);
      } catch (Throwable t) {
         return false;
      }
   }

   public static int displayHealth(Player p) {
      double hp = Math.max(0.0, p.getHealth());
      double abs = 0.0;
      try {
         abs = Math.max(0.0, p.getAbsorptionAmount());
      } catch (Throwable ignored) {
      }

      return (int)Math.ceil(hp + abs);
   }
}
