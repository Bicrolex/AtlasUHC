package com.roccolanciotti.uhc.hud;

import com.roccolanciotti.uhc.UHCPlugin;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Los espectadores (que no son staff) no ven las coordenadas en el F3: se les manda el
 * "reduced debug info" solo a ellos. Los jugadores y el staff siguen viendo todo normal.
 */
public final class SpectatorCoords implements Listener {
   private final UHCPlugin plugin;
   private final Set<UUID> reduced = new HashSet<>();
   private boolean broken;
   private Method getHandle;
   private Field connection;
   private Method send;
   private Constructor<?> packetCtor;

   public SpectatorCoords(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public void start() {
      Bukkit.getPluginManager().registerEvents(this, this.plugin);
      Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 40L, 20L);
   }

   private boolean shouldHide(Player p) {
      return this.plugin.getConfig().getBoolean("spectators.hide-coords", true)
         && p.getGameMode() == GameMode.SPECTATOR
         && !p.hasPermission("uhc.admin")
         && this.plugin.game().state().running()
         && !this.plugin.game().isAlive(p.getUniqueId());
   }

   private void tick() {
      if (this.broken) {
         return;
      }

      for (Player p : Bukkit.getOnlinePlayers()) {
         if (this.shouldHide(p)) {
            // Se reenvía cada segundo: al cambiar de mundo o reaparecer el cliente vuelve al valor normal
            this.send(p, true);
            this.reduced.add(p.getUniqueId());
         } else if (this.reduced.remove(p.getUniqueId())) {
            this.send(p, false);
         }
      }
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onWorld(PlayerChangedWorldEvent e) {
      Bukkit.getScheduler().runTaskLater(this.plugin, this::tick, 2L);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onGameMode(PlayerGameModeChangeEvent e) {
      Bukkit.getScheduler().runTaskLater(this.plugin, this::tick, 2L);
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      this.reduced.remove(e.getPlayer().getUniqueId());
   }

   /** Paquete de estado de entidad: 22 = ocultar coordenadas del F3, 23 = mostrarlas. */
   private void send(Player p, boolean hide) {
      try {
         if (this.getHandle == null) {
            this.getHandle = p.getClass().getMethod("getHandle");
            Object handle = this.getHandle.invoke(p);
            Class<?> c = handle.getClass();
            while (c != null && this.connection == null) {
               try {
                  this.connection = c.getDeclaredField("connection");
                  this.connection.setAccessible(true);
               } catch (NoSuchFieldException ex) {
                  c = c.getSuperclass();
               }
            }

            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity");
            Class<?> packet = Class.forName("net.minecraft.network.protocol.game.ClientboundEntityEventPacket");
            this.packetCtor = packet.getConstructor(entity, byte.class);
            Class<?> packetIface = Class.forName("net.minecraft.network.protocol.Packet");
            Object conn = this.connection.get(handle);
            this.send = conn.getClass().getMethod("send", packetIface);
         }

         Object handle = this.getHandle.invoke(p);
         Object packet = this.packetCtor.newInstance(handle, (byte)(hide ? 22 : 23));
         this.send.invoke(this.connection.get(handle), packet);
      } catch (Throwable t) {
         this.broken = true;
         this.plugin.getLogger().warning("No se pudieron ocultar las coordenadas a los espectadores: " + t);
      }
   }
}
