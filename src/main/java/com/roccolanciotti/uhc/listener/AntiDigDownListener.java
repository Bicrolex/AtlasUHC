package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Options;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

public final class AntiDigDownListener implements Listener {
   private final UHCPlugin plugin;
   private final Map<UUID, AntiDigDownListener.DigRecord> records = new ConcurrentHashMap<>();

   public AntiDigDownListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBlockBreak(BlockBreakEvent e) {
      Player p = e.getPlayer();
      if (false) { // Anti Dig-Down se quitó
         if (this.plugin.game().state().running() && this.plugin.worlds().isUhcWorld(p.getWorld())) {
            Block b = e.getBlock();
            int bx = b.getX();
            int by = b.getY();
            int bz = b.getZ();
            UUID uuid = p.getUniqueId();
            AntiDigDownListener.DigRecord rec = this.records.get(uuid);
            int maxAllowed = this.plugin.game().settings().integer(Options.DIG_DOWN_MAX);
            if (rec == null) {
               this.records.put(uuid, new AntiDigDownListener.DigRecord(bx, by, bz));
            } else {
               if (rec.lastX != bx || rec.lastZ != bz) {
                  rec.lastX = bx;
                  rec.lastZ = bz;
                  rec.lastY = by;
                  rec.consecutiveDown = 1;
               } else if (by == rec.lastY - 1) {
                  rec.consecutiveDown++;
                  rec.lastY = by;
                  if (rec.consecutiveDown > maxAllowed) {
                     e.setCancelled(true);
                     this.plugin.messages().action(p, "anti-dig-down.warning", "max", String.valueOf(maxAllowed));

                     try {
                        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0F, 0.5F);
                     } catch (Throwable var11) {
                     }

                     return;
                  }
               } else if (by >= rec.lastY) {
                  rec.consecutiveDown = 0;
                  rec.lastY = by;
               } else {
                  rec.consecutiveDown = 1;
                  rec.lastY = by;
               }
            }
         }
      }
   }

   public void reset() {
      this.records.clear();
   }

   private static final class DigRecord {
      int lastX;
      int lastZ;
      int lastY;
      int consecutiveDown;

      DigRecord(int x, int y, int z) {
         this.lastX = x;
         this.lastY = y;
         this.lastZ = z;
         this.consecutiveDown = 1;
      }
   }
}
