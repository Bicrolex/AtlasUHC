package com.roccolanciotti.uhc.game;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Options;
import java.lang.reflect.Field;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Final de partida:
 * - Cámara lenta unos segundos (baja el tick rate del server y lo vuelve a la normalidad).
 * - Opción para NO volver solo al lobby (para sacar fotos): un admin termina con /uhc finalizar.
 */
public final class EndGame {
   private static volatile boolean slowmo;
   private static volatile boolean held;

   private EndGame() {
   }

   private static UHCPlugin plugin() {
      return JavaPlugin.getPlugin(UHCPlugin.class);
   }

   public static boolean held() {
      return held;
   }

   /** Llamado al principio de GameManager.finish (vía ResultTracker.onFinish). */
   public static void onFinish() {
      UHCPlugin plugin = plugin();
      startSlowmo(plugin);
      boolean auto = plugin.game().settings().bool(Options.AUTO_RETURN);
      held = !auto;
      if (!auto) {
         // finish() fija finishAt después de este hook: lo pisamos en el próximo tick
         Bukkit.getScheduler().runTask(plugin, () -> {
            if (plugin.game().state() == GameState.FINISHED) {
               setFinishAt(plugin, Long.MAX_VALUE);
               plugin.messages().broadcast("endgame.held");
            }
         });
      }
   }

   /** /uhc finalizar: vuelve todos al lobby ahora. */
   public static void finishNow(CommandSender sender) {
      UHCPlugin plugin = plugin();
      if (plugin.game().state() != GameState.FINISHED) {
         plugin.messages().send(sender, "endgame.not-finished");
      } else {
         held = false;
         stopSlowmo();
         setFinishAt(plugin, 0L);
         plugin.messages().send(sender, "endgame.returning");
      }
   }

   private static void setFinishAt(UHCPlugin plugin, long value) {
      try {
         Field f = GameManager.class.getDeclaredField("finishAt");
         f.setAccessible(true);
         f.setLong(plugin.game(), value);
      } catch (Throwable t) {
         plugin.getLogger().warning("No se pudo cambiar la vuelta al lobby: " + t);
      }
   }

   private static void startSlowmo(UHCPlugin plugin) {
      if (!plugin.game().settings().bool(Options.END_SLOWMO)) {
         return;
      }

      double seconds = Math.max(0.5, plugin.getConfig().getDouble("end-slowmo.seconds", 5.0));
      float rate = (float)Math.max(1.0, Math.min(20.0, plugin.getConfig().getDouble("end-slowmo.tick-rate", 6.0)));
      try {
         Bukkit.getServerTickManager().setTickRate(rate);
         slowmo = true;
      } catch (Throwable t) {
         plugin.getLogger().warning("Cámara lenta no disponible: " + t);
         return;
      }

      // tiempo real (no ticks: con la cámara lenta los ticks van más lentos)
      CompletableFuture.delayedExecutor((long)(seconds * 1000.0), TimeUnit.MILLISECONDS).execute(() -> {
         try {
            Bukkit.getScheduler().runTask(plugin, EndGame::stopSlowmo);
         } catch (Throwable ignored) {
         }
      });
   }

   public static void stopSlowmo() {
      if (slowmo) {
         slowmo = false;
         try {
            Bukkit.getServerTickManager().setTickRate(20.0F);
         } catch (Throwable ignored) {
         }
      }
   }

   public static void reset() {
      held = false;
      stopSlowmo();
   }
}
