package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.EndPortalFrame;
import org.bukkit.entity.ComplexEntityPart;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;

public final class DragonRush extends Scenario {
   private UUID lastDamager;
   private boolean portalBuilt;

   public DragonRush(UHCPlugin plugin) {
      super(plugin, "dragon-rush", Material.DRAGON_HEAD);
   }

   @Override
   public void reset() {
      this.lastDamager = null;
      this.portalBuilt = false;
   }

   @Override
   public void onEnable() {
      if (this.plugin.game().state().running()) {
         this.buildPortal(this.plugin.worlds().overworld());
      }
   }

   public int missingEyes() {
      return Math.max(1, Math.min(12, this.settings().getInt("missing-eyes", 2)));
   }

   public void buildPortal(World world) {
      if (world != null && !this.portalBuilt) {
         this.portalBuilt = true;
         int y = world.getHighestBlockYAt(0, 0, HeightMap.MOTION_BLOCKING_NO_LEAVES) + 1;

         for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
               world.getBlockAt(x, y - 1, z).setType(Material.STONE_BRICKS, false);

               for (int up = 0; up <= 3; up++) {
                  world.getBlockAt(x, y + up, z).setType(Material.AIR, false);
               }
            }
         }

         List<int[]> frames = new ArrayList<>();

         for (int i = -1; i <= 1; i++) {
            frames.add(new int[]{i, -2});
            frames.add(new int[]{i, 2});
            frames.add(new int[]{-2, i});
            frames.add(new int[]{2, i});
         }

         List<Integer> order = new ArrayList<>();

         for (int i = 0; i < frames.size(); i++) {
            order.add(i);
         }

         Collections.shuffle(order);
         List<Integer> missing = order.subList(0, this.missingEyes());

         for (int i = 0; i < frames.size(); i++) {
            int[] f = frames.get(i);
            Block b = world.getBlockAt(f[0], y, f[1]);
            b.setType(Material.END_PORTAL_FRAME, false);
            EndPortalFrame data = (EndPortalFrame)b.getBlockData();
            BlockFace facing;
            if (f[1] == -2) {
               facing = BlockFace.SOUTH;
            } else if (f[1] == 2) {
               facing = BlockFace.NORTH;
            } else if (f[0] == -2) {
               facing = BlockFace.EAST;
            } else {
               facing = BlockFace.WEST;
            }

            data.setFacing(facing);
            data.setEye(!missing.contains(i));
            b.setBlockData(data, false);
         }

         this.plugin.messages().broadcast("dragonrush.portal", "missing", String.valueOf(this.missingEyes()));
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onDragonDamage(EntityDamageByEntityEvent e) {
      Entity target = e.getEntity();
      if (target instanceof ComplexEntityPart part) {
         target = part.getParent();
      }

      if (target instanceof EnderDragon) {
         Entity d = e.getDamager();
         if (d instanceof Projectile proj && proj.getShooter() instanceof Player shooter) {
            this.lastDamager = shooter.getUniqueId();
         } else if (d instanceof Player p) {
            this.lastDamager = p.getUniqueId();
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onDragonDeath(EntityDeathEvent e) {
      if (e.getEntity() instanceof EnderDragon dragon && this.inGame(dragon.getWorld())) {
         Player killer = dragon.getKiller();
         if (killer == null && this.lastDamager != null) {
            killer = this.plugin.getServer().getPlayer(this.lastDamager);
         }

         this.plugin.game().dragonKilled(killer);
      }
   }
}
