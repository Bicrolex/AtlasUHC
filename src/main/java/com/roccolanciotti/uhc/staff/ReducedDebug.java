package com.roccolanciotti.uhc.staff;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ReducedDebug {
   private static final int ENABLE = 22;
   private static final int DISABLE = 23;
   private static boolean available;
   private static Method getApi;
   private static Method getPlayerManager;
   private static Method sendPacket;
   private static Constructor<?> statusPacket;

   private ReducedDebug() {
   }

   public static void init(JavaPlugin plugin) {
      available = false;
      if (Bukkit.getPluginManager().getPlugin("packetevents") == null) {
         plugin.getLogger().info("PacketEvents no está instalado: a los espectadores no se les pueden ocultar las coordenadas.");
      } else {
         try {
            ClassLoader cl = plugin.getClass().getClassLoader();
            Class<?> pe = Class.forName("com.github.retrooper.packetevents.PacketEvents", true, cl);
            Class<?> wrapper = Class.forName("com.github.retrooper.packetevents.wrapper.PacketWrapper", true, cl);
            Class<?> status = Class.forName("com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityStatus", true, cl);
            getApi = pe.getMethod("getAPI");
            getPlayerManager = getApi.getReturnType().getMethod("getPlayerManager");
            sendPacket = getPlayerManager.getReturnType().getMethod("sendPacket", Object.class, wrapper);
            statusPacket = status.getConstructor(int.class, int.class);
            available = true;
            plugin.getLogger().info("PacketEvents detectado: los espectadores no verán coordenadas.");
         } catch (LinkageError | ReflectiveOperationException var5) {
            plugin.getLogger().warning("No se pudo usar PacketEvents (" + var5 + "): las coordenadas de los espectadores quedan visibles.");
         }
      }
   }

   public static boolean available() {
      return available;
   }

   public static void set(Player p, boolean reduced) {
      if (available && p.isOnline()) {
         try {
            Object packet = statusPacket.newInstance(p.getEntityId(), reduced ? 22 : 23);
            Object manager = getPlayerManager.invoke(getApi.invoke(null));
            sendPacket.invoke(manager, p, packet);
         } catch (RuntimeException | ReflectiveOperationException var4) {
            available = false;
            Bukkit.getLogger().warning("[UHC] Falló el envío del F3 reducido; se desactiva: " + var4);
         }
      }
   }
}
