package com.roccolanciotti.uhc.staff;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * F3 reducido (sin coordenadas) por jugador. Se manda directo el paquete de estado de entidad
 * del propio servidor (22 = ocultar, 23 = mostrar): no hace falta PacketEvents ni ningún otro plugin.
 */
public final class ReducedDebug {
   private static final int ENABLE = 22;
   private static final int DISABLE = 23;
   private static boolean available;
   private static Constructor<?> packetCtor;
   private static Class<?> packetIface;

   private ReducedDebug() {
   }

   public static void init(JavaPlugin plugin) {
      available = false;
      try {
         Class<?> entity = Class.forName("net.minecraft.world.entity.Entity");
         Class<?> packet = Class.forName("net.minecraft.network.protocol.game.ClientboundEntityEventPacket");
         packetCtor = packet.getConstructor(entity, byte.class);
         packetIface = Class.forName("net.minecraft.network.protocol.Packet");
         available = true;
         plugin.getLogger().info("Coordenadas de espectadores: se ocultan en el F3 (integrado, sin plugins extra).");
      } catch (LinkageError | ReflectiveOperationException ex) {
         plugin.getLogger().warning("No se pudo preparar el F3 reducido (" + ex + "): las coordenadas de los espectadores quedan visibles.");
      }
   }

   public static boolean available() {
      return available;
   }

   public static void set(Player p, boolean reduced) {
      if (!available || !p.isOnline()) {
         return;
      }

      try {
         Object handle = p.getClass().getMethod("getHandle").invoke(p);
         Field conn = null;
         for (Class<?> c = handle.getClass(); c != null && conn == null; c = c.getSuperclass()) {
            try {
               conn = c.getDeclaredField("connection");
            } catch (NoSuchFieldException ignored) {
            }
         }

         if (conn == null) {
            throw new NoSuchFieldException("connection");
         }

         conn.setAccessible(true);
         Object connection = conn.get(handle);
         Method send = connection.getClass().getMethod("send", packetIface);
         send.invoke(connection, packetCtor.newInstance(handle, (byte)(reduced ? ENABLE : DISABLE)));
      } catch (RuntimeException | ReflectiveOperationException ex) {
         available = false;
         Bukkit.getLogger().warning("[UHC] Falló el envío del F3 reducido; se desactiva: " + ex);
      }
   }
}
