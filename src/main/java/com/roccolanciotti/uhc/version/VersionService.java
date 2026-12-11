package com.roccolanciotti.uhc.version;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Options;
import org.bukkit.World;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

public final class VersionService implements Listener {
   private final UHCPlugin plugin;

   public VersionService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public VersionProfile current() {
      return VersionProfile.fromString("1.21");
   }

   private boolean inGame(World w) {
      return this.plugin.game().state().running() && this.plugin.worlds().isUhcWorld(w);
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onCraft(PrepareItemCraftEvent e) {
      if (!e.getViewers().isEmpty() && this.inGame(((HumanEntity)e.getViewers().get(0)).getWorld())) {
         ItemStack result = e.getInventory().getResult();
         if (result != null && !this.current().allowsMaterial(result.getType())) {
            e.getInventory().setResult(null);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onSmithing(PrepareSmithingEvent e) {
      if (!e.getViewers().isEmpty() && this.inGame(((HumanEntity)e.getViewers().get(0)).getWorld())) {
         ItemStack result = e.getResult();
         if (result != null && !this.current().allowsMaterial(result.getType())) {
            e.setResult(null);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onSmelt(FurnaceSmeltEvent e) {
      if (this.inGame(e.getBlock().getWorld())) {
         ItemStack result = e.getResult();
         if (result != null && !this.current().allowsMaterial(result.getType())) {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onInteract(PlayerInteractEvent e) {
      Player p = e.getPlayer();
      if (this.inGame(p.getWorld())) {
         VersionProfile vp = this.current();
         if (vp != VersionProfile.V1_21) {
            ItemStack item = e.getItem();
            if (item != null && !vp.allowsMaterial(item.getType())) {
               e.setCancelled(true);
               this.plugin.messages().send(p, "version.item-blocked", "version", vp.id());
            } else {
               if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null && !vp.allowsWorkstationBlock(e.getClickedBlock().getType())) {
                  e.setCancelled(true);
                  this.plugin.messages().send(p, "version.block-blocked", "version", vp.id());
               }
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onHit(EntityDamageByEntityEvent e) {
      if (e.getDamager() instanceof Player p && this.inGame(p.getWorld())) {
         VersionProfile vp = this.current();
         if (vp != VersionProfile.V1_21) {
            ItemStack inHand = p.getInventory().getItemInMainHand();
            if (!inHand.getType().isAir() && !vp.allowsMaterial(inHand.getType())) {
               e.setCancelled(true);
               this.plugin.messages().send(p, "version.item-blocked", "version", vp.id());
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onSpawn(CreatureSpawnEvent e) {
      if (this.inGame(e.getLocation().getWorld())) {
         if (!this.current().allowsEntity(e.getEntityType())) {
            e.setCancelled(true);
         }
      }
   }
}
