package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.Option;
import com.roccolanciotti.uhc.settings.Options;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Skull;
import org.bukkit.block.data.Rotatable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

/**
 * - Menos XP al picar bloques de sculk (porcentaje configurable).
 * - Ancient cities: las manzanas de Notch, los pantalones de diamante y las pociones de
 *   regeneración se quedan en el cofre solo el % configurado en /config » Recursos; los ítems
 *   extra de config.yml » loot-nerf.ancient-city se sacan siempre.
 * - Tumbas del Death Chest: el bloque de oro de abajo no suelta nada al romperlo.
 * - Cabezas en valla: al morir un jugador su cabeza queda clavada en una valla de Nether;
 *   al romper la cabeza se suelta la cabeza y desaparece la valla.
 */
public final class LootNerfListener implements Listener {
   private static final Set<Material> SCULK = Set.of(
      Material.SCULK, Material.SCULK_CATALYST, Material.SCULK_SENSOR, Material.CALIBRATED_SCULK_SENSOR, Material.SCULK_SHRIEKER, Material.SCULK_VEIN
   );
   private final UHCPlugin plugin;
   /** ubicación de la cabeza -> (dueño, nombre) */
   private final Map<Location, Pole> poles = new HashMap<>();

   /** Bloques de oro debajo de las tumbas del Death Chest (no sueltan nada). */
   private final Set<Location> tombBases = new HashSet<>();

   private record Pole(UUID owner, String name) {
   }

   public LootNerfListener(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   private boolean inGame(org.bukkit.World w) {
      return this.plugin.game().state().running() && this.plugin.worlds().isUhcWorld(w);
   }

   // ------------------------------------------------------------- sculk

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onSculk(BlockBreakEvent e) {
      Block b = e.getBlock();
      if (SCULK.contains(b.getType()) && e.getExpToDrop() > 0 && this.inGame(b.getWorld())
         && this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("sculk-nerf")) {
         int pct = Math.max(0, Math.min(100, this.plugin.game().settings().integer(Options.SCULK_XP_PERCENT)));
         if (pct < 100) {
            double scaled = e.getExpToDrop() * pct / 100.0;
            int whole = (int)Math.floor(scaled);
            if (ThreadLocalRandom.current().nextDouble() < scaled - whole) {
               whole++;
            }

            e.setExpToDrop(whole);
         }
      }
   }

   // ----------------------------------------------------- ancient cities

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onLoot(LootGenerateEvent e) {
      String key = e.getLootTable().getKey().getKey();
      if (key.startsWith("chests/ancient_city")
         && this.plugin.game().settings().bool(Options.ANCIENT_CITY_NERF)
         && this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("sculk-nerf")
         && e.getLootContext().getLocation() != null
         && this.plugin.worlds().isUhcWorld(e.getLootContext().getLocation().getWorld())) {
         List<String> rules = this.plugin.getConfig().getStringList("loot-nerf.ancient-city");
         ThreadLocalRandom r = ThreadLocalRandom.current();
         Iterator<ItemStack> it = e.getLoot().iterator();
         while (it.hasNext()) {
            ItemStack item = it.next();
            if (item != null) {
               int keep = this.keepPercent(item, rules);
               if (keep < 100 && (keep <= 0 || r.nextInt(100) >= keep)) {
                  it.remove();
               }
            }
         }
      }
   }

   /** % de veces que el ítem se queda en el cofre (100 = no se toca). */
   private int keepPercent(ItemStack item, List<String> rules) {
      Material t = item.getType();
      Option opt = null;
      if (t == Material.ENCHANTED_GOLDEN_APPLE) {
         opt = Options.ANCIENT_GAPPLE_PERCENT;
      } else if (t == Material.DIAMOND_LEGGINGS) {
         opt = Options.ANCIENT_LEGGINGS_PERCENT;
      } else if ((t == Material.POTION || t == Material.SPLASH_POTION || t == Material.LINGERING_POTION)
         && item.getItemMeta() instanceof PotionMeta pm
         && pm.getBasePotionType() != null
         && pm.getBasePotionType().name().contains("REGENERATION")) {
         opt = Options.ANCIENT_REGEN_PERCENT;
      }

      if (opt != null) {
         return Math.max(0, Math.min(100, this.plugin.game().settings().integer(opt)));
      } else {
         return matches(item, rules) ? 0 : 100;
      }
   }

   private static boolean matches(ItemStack item, List<String> rules) {
      for (String raw : rules) {
         String[] parts = raw.trim().toUpperCase(Locale.ROOT).split(":");
         Material m = Material.matchMaterial(parts[0]);
         if (m != null && item.getType() == m) {
            if (parts.length < 2) {
               return true;
            } else if (item.getItemMeta() instanceof PotionMeta pm && pm.getBasePotionType() != null) {
               PotionType t = pm.getBasePotionType();
               if (t.name().contains(parts[1])) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   // ------------------------------------------------- cabezas en valla

   /** Clava la cabeza en una valla de Nether. Devuelve false si no hay lugar (entonces se tira el ítem). */
   public boolean placePole(Location where, UUID owner, String name) {
      if (where == null || where.getWorld() == null) {
         return false;
      }

      Block base = where.getBlock();
      for (int dy = 0; dy <= 6; dy++) {
         Block fence = base.getRelative(0, dy, 0);
         Block head = fence.getRelative(BlockFace.UP);
         if (free(fence) && free(head) && fence.getY() < where.getWorld().getMaxHeight() - 2) {
            fence.setType(Material.NETHER_BRICK_FENCE, false);
            head.setType(Material.PLAYER_HEAD, false);
            if (head.getBlockData() instanceof Rotatable rot) {
               BlockFace[] faces = new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
               rot.setRotation(faces[ThreadLocalRandom.current().nextInt(faces.length)]);
               head.setBlockData(rot, false);
            }

            if (head.getState() instanceof Skull skull) {
               skull.setOwningPlayer(Bukkit.getOfflinePlayer(owner));
               skull.update(true, false);
            }

            this.poles.put(head.getLocation(), new Pole(owner, name));
            return true;
         }
      }

      return false;
   }

   private static boolean free(Block b) {
      return b.getType().isAir() || b.isReplaceable() && b.getType() != Material.WATER && b.getType() != Material.LAVA;
   }

   public void reset() {
      this.poles.clear();
      this.tombBases.clear();
   }

   public void markTombBase(List<Block> blocks) {
      for (Block b : blocks) {
         this.tombBases.add(b.getLocation());
      }
   }

   private boolean isTombBase(Block b) {
      return b.getType() == Material.GOLD_BLOCK && this.tombBases.contains(b.getLocation());
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBreakTombBase(BlockBreakEvent e) {
      if (this.isTombBase(e.getBlock())) {
         this.tombBases.remove(e.getBlock().getLocation());
         e.setDropItems(false);
         e.setExpToDrop(0);
      }
   }

   /** Las explosiones (TimeBomb, TNT) rompen el oro de la tumba sin soltarlo. */
   private void explodeTombBases(List<Block> blocks) {
      Iterator<Block> it = blocks.iterator();
      while (it.hasNext()) {
         Block b = it.next();
         if (this.isTombBase(b)) {
            it.remove();
            this.tombBases.remove(b.getLocation());
            b.setType(Material.AIR, false);
         }
      }
   }

   private Location headOf(Block b) {
      if (this.poles.containsKey(b.getLocation())) {
         return b.getLocation();
      } else {
         Location above = b.getRelative(BlockFace.UP).getLocation();
         return b.getType() == Material.NETHER_BRICK_FENCE && this.poles.containsKey(above) ? above : null;
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBreakPole(BlockBreakEvent e) {
      Location headLoc = this.headOf(e.getBlock());
      if (headLoc != null) {
         Pole pole = this.poles.remove(headLoc);
         Block head = headLoc.getBlock();
         Block fence = head.getRelative(BlockFace.DOWN);
         e.setDropItems(false);
         if (head.getType() == Material.PLAYER_HEAD) {
            head.setType(Material.AIR, false);
         }

         if (fence.getType() == Material.NETHER_BRICK_FENCE) {
            fence.setType(Material.AIR, false);
         }

         headLoc.getWorld().dropItemNaturally(headLoc.clone().add(0.5, 0.3, 0.5), this.plugin.drops().playerHead(pole.owner(), pole.name()));
      }
   }

   private void protectList(List<Block> blocks) {
      blocks.removeIf(b -> this.headOf(b) != null);
      this.explodeTombBases(blocks);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEntityExplode(EntityExplodeEvent e) {
      this.protectList(e.blockList());
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBlockExplode(BlockExplodeEvent e) {
      this.protectList(e.blockList());
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPistonPush(BlockPistonExtendEvent e) {
      for (Block b : e.getBlocks()) {
         if (this.headOf(b) != null || this.isTombBase(b)) {
            e.setCancelled(true);
            return;
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPistonPull(BlockPistonRetractEvent e) {
      for (Block b : e.getBlocks()) {
         if (this.headOf(b) != null || this.isTombBase(b)) {
            e.setCancelled(true);
            return;
         }
      }
   }
}
