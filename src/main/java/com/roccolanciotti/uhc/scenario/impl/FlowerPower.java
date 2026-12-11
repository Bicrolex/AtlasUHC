package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.util.RewardList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Flower Power: romper una flor suelta un ítem al azar.
 * Opcional: todos empiezan con un kit de flores (editable desde los ajustes).
 */
public final class FlowerPower extends Scenario {
   public static final List<String> DEFAULT_KIT = List.of("POPPY:16", "DANDELION:16", "BLUE_ORCHID:8", "OXEYE_DAISY:8");
   private static final Set<Material> TALL_FLOWERS = Set.of(
      Material.SUNFLOWER, Material.LILAC, Material.ROSE_BUSH, Material.PEONY, Material.PITCHER_PLANT
   );
   private static List<Material> pool;
   private final Set<UUID> kitGiven = new HashSet<>();

   public FlowerPower(UHCPlugin plugin) {
      super(plugin, "flower-power", Material.SUNFLOWER);
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   @Override
   public void reset() {
      this.kitGiven.clear();
   }

   @Override
   public void onEnable() {
      if (this.plugin.game().state().running()) {
         for (Player p : this.plugin.getServer().getOnlinePlayers()) {
            if (this.plugin.game().isAlive(p.getUniqueId())) {
               this.giveKit(p);
            }
         }
      }
   }

   public boolean giveKitEnabled() {
      return this.settings().getBoolean("give-kit", true);
   }

   public int maxAmount() {
      return Math.max(1, Math.min(64, this.settings().getInt("max-amount", 16)));
   }

   public List<String> kitLines() {
      return this.settings().contains("start-kit") ? this.settings().getStringList("start-kit") : DEFAULT_KIT;
   }

   public void giveKit(Player p) {
      if (this.enabled() && this.giveKitEnabled() && p != null && this.kitGiven.add(p.getUniqueId())) {
         for (RewardList.Entry en : RewardList.parse(this.kitLines(), this.plugin.getLogger(), "flower-power")) {
            RewardList.give(p, en.stack());
         }
      }
   }

   private static boolean isFlower(Material m) {
      return Tag.SMALL_FLOWERS.isTagged(m) || TALL_FLOWERS.contains(m);
   }

   private static boolean excluded(Material m) {
      String n = m.name();
      return n.contains("COMMAND_BLOCK")
         || n.endsWith("_SPAWN_EGG")
         || n.startsWith("STRUCTURE_")
         || n.startsWith("TEST_")
         || n.contains("INFESTED")
         || m == Material.BARRIER
         || m == Material.BEDROCK
         || m == Material.JIGSAW
         || m == Material.DEBUG_STICK
         || m == Material.LIGHT
         || m == Material.KNOWLEDGE_BOOK
         || m == Material.END_PORTAL_FRAME
         || m == Material.REINFORCED_DEEPSLATE
         || m == Material.PETRIFIED_OAK_SLAB
         || m == Material.SPAWNER
         || m == Material.TRIAL_SPAWNER
         || m == Material.VAULT
         || m == Material.BUDDING_AMETHYST
         || m == Material.FARMLAND
         || m == Material.DIRT_PATH;
   }

   private static synchronized List<Material> pool() {
      if (pool == null) {
         List<Material> out = new ArrayList<>();
         for (Material m : Material.values()) {
            try {
               if (!m.isLegacy() && m.isItem() && !m.isAir() && !excluded(m)) {
                  out.add(m);
               }
            } catch (Throwable ignored) {
            }
         }

         pool = out;
      }

      return pool;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent e) {
      Block b = e.getBlock();
      Player p = e.getPlayer();
      if (isFlower(b.getType()) && p.getGameMode() == GameMode.SURVIVAL && this.inGame(b.getWorld())) {
         e.setDropItems(false);
         List<Material> items = pool();
         ThreadLocalRandom rng = ThreadLocalRandom.current();
         Material m = items.get(rng.nextInt(items.size()));
         int max = Math.min(this.maxAmount(), Math.max(1, m.getMaxStackSize()));
         ItemStack drop = new ItemStack(m, rng.nextInt(1, max + 1));
         b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.3, 0.5), drop);
      }
   }
}
