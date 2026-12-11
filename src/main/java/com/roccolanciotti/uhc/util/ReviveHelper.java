package com.roccolanciotti.uhc.util;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Options;
import org.bukkit.plugin.java.JavaPlugin;

/** Duración (en ticks) de Resistencia V + Resistencia al fuego al revivir con /revive. */
public final class ReviveHelper {
   private ReviveHelper() {
   }

   /** Llamado (por bytecode) en GameManager.revive justo después de marcar al jugador como vivo. */
   public static void onRevive(org.bukkit.entity.Player target, boolean withInventory) {
      try {
         UHCPlugin plugin = JavaPlugin.getPlugin(UHCPlugin.class);
         if (plugin.reviveGuard() != null) {
            plugin.reviveGuard().onRevive(target, withInventory);
         }
      } catch (Throwable t) {
         JavaPlugin.getPlugin(UHCPlugin.class).getLogger().warning("ReviveGuard: " + t);
      }
   }

   public static int protectionTicks() {
      try {
         UHCPlugin plugin = JavaPlugin.getPlugin(UHCPlugin.class);
         return Math.max(0, plugin.game().settings().integer(Options.REVIVE_PROTECTION_SECONDS)) * 20;
      } catch (Throwable t) {
         return 1800;
      }
   }
}
