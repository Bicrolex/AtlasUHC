package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.gui.StarItem;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

public final class DeathListener implements Listener {
   private final UHCPlugin plugin;

   public DeathListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onDeath(PlayerDeathEvent e) {
      Player p = e.getEntity();
      if (this.plugin.arena() != null && this.plugin.arena().isInArena(p)) {
         e.getDrops().clear();
         e.setDroppedExp(0);
      } else {
         e.getDrops().removeIf(it -> StarItem.is(this.plugin, it));
         if (this.plugin.game().isAlive(p.getUniqueId())) {
            if (this.plugin.scenarios().isEnabled("anonymous") && e.deathMessage() != null) {
               String disguise = this.plugin.scenarios().anonymous().disguiseName();
               Component msg = e.deathMessage().replaceText(b -> b.matchLiteral(p.getName()).replacement(disguise));
               if (p.getKiller() != null) {
                  String killerName = p.getKiller().getName();
                  msg = msg.replaceText(b -> b.matchLiteral(killerName).replacement(disguise));
               }

               e.deathMessage(msg);
            }

            EntityDamageEvent last = p.getLastDamageCause();
            String cause = last == null ? "UNKNOWN" : last.getCause().name();
            List<ItemStack> drops = null;
            ItemStack[] contents = p.getInventory().getContents();
            if (this.plugin.worlds().isUhcWorld(p.getWorld())) {
               drops = new ArrayList<>(e.getDrops());
               e.getDrops().clear();
            }

            this.plugin.game().onDeath(p, p.getKiller(), cause, drops, contents);
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
               if (p.isOnline() && p.isDead()) {
                  p.spigot().respawn();
               }
            });
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onRespawn(PlayerRespawnEvent e) {
      Player p = e.getPlayer();
      if (this.plugin.arena() != null && this.plugin.arena().isInArena(p)) {
         e.setRespawnLocation(this.plugin.arena().getArenaSpawn());
      } else {
         if (this.plugin.game().state() == GameState.LOBBY) {
            Location lobby = this.plugin.data().lobby();
            if (lobby != null) {
               e.setRespawnLocation(lobby);
            }
         } else {
            e.setRespawnLocation(this.plugin.game().respawnLocation(p));
         }

         this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            if (p.isOnline()) {
               this.plugin.game().afterRespawn(p);
            }
         });
      }
   }
}
