package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.RewardList;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World.Environment;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

/**
 * BareBones: el hierro es el tier máximo.
 * - Todos los minerales salvo carbón e hierro sueltan hierro (lo resuelve DropPipeline).
 * - No se pueden craftear ni usar mesas de encantamiento, yunques ni manzanas doradas.
 * - El Nether queda deshabilitado (configurable).
 * - Al morir un jugador suelta las recompensas configuradas (por defecto 1 diamante,
 *   1 manzana dorada, 32 flechas y 2 cuerdas).
 */
public final class BareBones extends Scenario {
   public static final List<String> DEFAULT_REWARDS = List.of("DIAMOND:1", "GOLDEN_APPLE:1", "ARROW:32", "STRING:2");
   private static final Set<Material> BLOCKED_CRAFTS = Set.of(
      Material.GOLDEN_APPLE, Material.ENCHANTED_GOLDEN_APPLE, Material.ANVIL, Material.CHIPPED_ANVIL, Material.DAMAGED_ANVIL, Material.ENCHANTING_TABLE
   );

   public BareBones(UHCPlugin plugin) {
      super(plugin, "barebones", Material.BONE);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   public boolean isCraftBlocked(Material mat) {
      return BLOCKED_CRAFTS.contains(mat);
   }

   /** Minerales que BareBones convierte en hierro: todos menos carbón e hierro. */
   public static boolean convertsToIron(Material m) {
      if (m == null) {
         return false;
      } else if (Tag.COAL_ORES.isTagged(m) || Tag.IRON_ORES.isTagged(m)) {
         return false;
      } else {
         return Tag.DIAMOND_ORES.isTagged(m)
            || Tag.GOLD_ORES.isTagged(m)
            || Tag.EMERALD_ORES.isTagged(m)
            || Tag.LAPIS_ORES.isTagged(m)
            || Tag.REDSTONE_ORES.isTagged(m)
            || Tag.COPPER_ORES.isTagged(m)
            || m == Material.NETHER_QUARTZ_ORE
            || m == Material.ANCIENT_DEBRIS;
      }
   }

   public boolean dropOnAnyDeath() {
      return this.settings().getBoolean("drop-on-any-death", true);
   }

   public boolean disableNether() {
      return this.settings().getBoolean("disable-nether", true);
   }

   public List<String> rewardLines() {
      if (this.settings().contains("kill-rewards")) {
         return this.settings().getStringList("kill-rewards");
      }

      // Compatibilidad con las claves viejas de scenarios.yml
      if (this.settings().contains("diamond-kill-reward") || this.settings().contains("gapple-kill-reward")) {
         List<String> legacy = new ArrayList<>();
         int d = this.settings().getInt("diamond-kill-reward", 1);
         int g = this.settings().getInt("gapple-kill-reward", 1);
         int a = this.settings().getInt("arrows-kill-reward", 32);
         int s = this.settings().getInt("string-kill-reward", 2);
         if (d > 0) {
            legacy.add("DIAMOND:" + d);
         }
         if (g > 0) {
            legacy.add("GOLDEN_APPLE:" + g);
         }
         if (a > 0) {
            legacy.add("ARROW:" + a);
         }
         if (s > 0) {
            legacy.add("STRING:" + s);
         }
         return legacy;
      }

      return DEFAULT_REWARDS;
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onCraft(PrepareItemCraftEvent e) {
      if (e.getView().getPlayer() instanceof Player p && this.inGame(p.getWorld())) {
         Recipe r = e.getRecipe();
         if (r != null && this.isCraftBlocked(r.getResult().getType())) {
            e.getInventory().setResult(null);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onUseStation(PlayerInteractEvent e) {
      if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null) {
         Block b = e.getClickedBlock();
         Material t = b.getType();
         if ((t == Material.ENCHANTING_TABLE || Tag.ANVIL.isTagged(t)) && this.inGame(b.getWorld())) {
            e.setCancelled(true);
            this.plugin.messages().action(e.getPlayer(), "barebones.station-blocked");
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onPortal(PlayerPortalEvent e) {
      if (this.disableNether() && e.getCause() == TeleportCause.NETHER_PORTAL && this.inGame(e.getFrom().getWorld())) {
         if (e.getFrom().getWorld().getEnvironment() != Environment.NETHER) {
            e.setCancelled(true);
            this.plugin.messages().action(e.getPlayer(), "barebones.nether-blocked");
         }
      }
   }

   public void dropKillLoot(Location loc) {
      if (loc != null && loc.getWorld() != null) {
         for (RewardList.Entry en : RewardList.parse(this.rewardLines(), this.plugin.getLogger(), "barebones")) {
            RewardList.drop(loc, en.stack());
         }
      }
   }

   /** Convierte el drop de un mineral en hierro. */
   public static ItemStack ironFor(ItemStack original, boolean cutclean) {
      return new ItemStack(cutclean ? Material.IRON_INGOT : Material.RAW_IRON, 1);
   }
}
