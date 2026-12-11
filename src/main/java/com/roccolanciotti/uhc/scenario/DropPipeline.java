package com.roccolanciotti.uhc.scenario;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.ReviveGuard;
import com.roccolanciotti.uhc.scenario.impl.BareBones;
import com.roccolanciotti.uhc.scenario.impl.CutClean;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.version.VersionProfile;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

public final class DropPipeline implements Listener {
   private static final Map<Material, Material> SMELT = new EnumMap<>(Material.class);
   private final UHCPlugin plugin;

   public DropPipeline(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public static String oreGroup(Material m) {
      if (Tag.DIAMOND_ORES.isTagged(m)) {
         return "diamond";
      } else if (Tag.IRON_ORES.isTagged(m)) {
         return "iron";
      } else if (Tag.GOLD_ORES.isTagged(m)) {
         return "gold";
      } else if (Tag.COPPER_ORES.isTagged(m)) {
         return "copper";
      } else if (Tag.COAL_ORES.isTagged(m)) {
         return "coal";
      } else if (Tag.REDSTONE_ORES.isTagged(m)) {
         return "redstone";
      } else if (Tag.LAPIS_ORES.isTagged(m)) {
         return "lapis";
      } else if (Tag.EMERALD_ORES.isTagged(m)) {
         return "emerald";
      } else if (m == Material.NETHER_QUARTZ_ORE) {
         return "quartz";
      } else {
         return m == Material.ANCIENT_DEBRIS ? "debris" : null;
      }
   }

   private boolean active(Player p, Block b) {
      return p.getGameMode() == GameMode.SURVIVAL && this.plugin.game().state().running() && this.plugin.worlds().isUhcWorld(b.getWorld());
   }

   public List<ItemStack> process(Material blockType, Collection<ItemStack> drops) {
      ScenarioManager sm = this.plugin.scenarios();
      VersionProfile vp = this.plugin.versions().current();
      boolean ore = oreGroup(blockType) != null;
      boolean cutclean = sm.isEnabled("cutclean");
      List<ItemStack> out = new ArrayList<>();
      Iterator var8 = drops.iterator();

      while (true) {
         ItemStack it;
         while (true) {
            while (true) {
               if (!var8.hasNext()) {
                  return out;
               }

               ItemStack original = (ItemStack)var8.next();
               if (original != null && !original.getType().isAir()) {
                  it = original.clone();
                  if (vp.isAtLeast(VersionProfile.V1_16) || blockType != Material.ANCIENT_DEBRIS) {
                     if (vp.isAtLeast(VersionProfile.V1_17)) {
                        break;
                     }

                     if (!Tag.COPPER_ORES.isTagged(blockType)) {
                        if (!cutclean) {
                           if (it.getType() == Material.RAW_IRON) {
                              it = new ItemStack(Material.IRON_ORE, 1);
                           } else if (it.getType() == Material.RAW_GOLD && blockType != Material.NETHER_GOLD_ORE) {
                              it = new ItemStack(Material.GOLD_ORE, 1);
                           }
                        }
                        break;
                     }
                  }
               }
            }

            if (!sm.isEnabled("barebones") || !BareBones.convertsToIron(blockType)) {
               if (sm.isEnabled("diamondless") && Tag.DIAMOND_ORES.isTagged(blockType) && it.getType() == Material.DIAMOND) {
                  continue;
               }
               break;
            }

            it = BareBones.ironFor(it, cutclean);
            break;
         }

         int amount = it.getAmount();
         if (ore && sm.isEnabled("triple-ores")) {
            amount *= sm.tripleOres().multiplier();
         }

         if (cutclean && (!sm.isEnabled("barebones") || !BareBones.convertsToIron(blockType))) {
            Material smelted = SMELT.get(it.getType());
            if (smelted != null && vp.allowsMaterial(smelted)) {
               it = it.withType(smelted);
            }
         }

         it = this.onlyConversions(sm, it);
         while (amount > 0) {
            int n = Math.min(amount, it.getMaxStackSize());
            ItemStack part = it.clone();
            part.setAmount(n);
            out.add(part);
            amount -= n;
         }
      }
   }

   private static final java.util.Set<Material> COBBLE_VARIANTS = java.util.EnumSet.of(
      Material.GRANITE, Material.DIORITE, Material.ANDESITE, Material.COBBLED_DEEPSLATE, Material.DEEPSLATE, Material.TUFF, Material.STONE
   );

   /** Oak Only (troncos y retoños de roble) y Cobble Only (variantes de piedra a cobblestone). */
   private ItemStack onlyConversions(ScenarioManager sm, ItemStack it) {
      Material t = it.getType();
      if (sm.isEnabled("cobble-only") && COBBLE_VARIANTS.contains(t)) {
         return it.withType(Material.COBBLESTONE);
      }

      if (sm.isEnabled("oak-only")) {
         String n = t.name();
         boolean overworldLog = (n.endsWith("_LOG") || n.endsWith("_WOOD")) && Tag.LOGS_THAT_BURN.isTagged(t);
         boolean isOak = n.equals("OAK_LOG") || n.equals("OAK_WOOD") || n.equals("STRIPPED_OAK_LOG") || n.equals("STRIPPED_OAK_WOOD");
         if (overworldLog && !isOak) {
            return it.withType(n.startsWith("STRIPPED_") ? Material.STRIPPED_OAK_LOG : Material.OAK_LOG);
         }

         if (Tag.SAPLINGS.isTagged(t) && t != Material.OAK_SAPLING) {
            return it.withType(Material.OAK_SAPLING);
         }
      }

      return it;
   }

   /** Oak Only: los retoños que caen de las hojas al pudrirse también salen de roble. */
   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onSaplingSpawn(org.bukkit.event.entity.ItemSpawnEvent e) {
      ItemStack it = e.getEntity().getItemStack();
      if (Tag.SAPLINGS.isTagged(it.getType()) && it.getType() != Material.OAK_SAPLING
         && this.plugin.scenarios().isEnabled("oak-only") && this.plugin.worlds().isUhcWorld(e.getLocation().getWorld())) {
         e.getEntity().setItemStack(it.withType(Material.OAK_SAPLING));
      }
   }

   public int expForBlock(Material type, ItemStack tool) {
      VersionProfile vp = this.plugin.versions().current();
      if (!vp.isAtLeast(VersionProfile.V1_16) && type == Material.ANCIENT_DEBRIS) {
         return 0;
      } else if (!vp.isAtLeast(VersionProfile.V1_17) && Tag.COPPER_ORES.isTagged(type)) {
         return 0;
      } else {
         boolean silk = tool != null && tool.containsEnchantment(Enchantment.SILK_TOUCH);
         boolean cutclean = this.plugin.scenarios().isEnabled("cutclean");
         boolean diamondless = this.plugin.scenarios().isEnabled("diamondless");
         ThreadLocalRandom rng = ThreadLocalRandom.current();
         if (Tag.DIAMOND_ORES.isTagged(type)) {
            return !diamondless && !silk ? rng.nextInt(3, 8) : 0;
         } else if (Tag.EMERALD_ORES.isTagged(type)) {
            return silk ? 0 : rng.nextInt(3, 8);
         } else if (!Tag.LAPIS_ORES.isTagged(type) && type != Material.NETHER_QUARTZ_ORE) {
            if (Tag.REDSTONE_ORES.isTagged(type)) {
               return silk ? 0 : rng.nextInt(1, 6);
            } else if (Tag.COAL_ORES.isTagged(type)) {
               return silk ? 0 : rng.nextInt(0, 3);
            } else if (type == Material.NETHER_GOLD_ORE) {
               return silk ? 0 : rng.nextInt(0, 2);
            } else if (Tag.IRON_ORES.isTagged(type) || Tag.GOLD_ORES.isTagged(type) || Tag.COPPER_ORES.isTagged(type)) {
               return cutclean && !silk ? 1 : 0;
            } else if (type == Material.ANCIENT_DEBRIS) {
               return cutclean ? 2 : 0;
            } else {
               return 0;
            }
         } else {
            return silk ? 0 : rng.nextInt(2, 6);
         }
      }
   }

   private boolean needsProcessing(Material type) {
      ScenarioManager sm = this.plugin.scenarios();
      if (CutClean.isSand(type)) {
         return sm.isEnabled("cutclean") && (sm.cutClean().sandToGlass() || sm.cutClean().sandXp() > 0.0);
      } else if (RAW_BLOCKS.contains(type)) {
         return sm.isEnabled("cutclean");
      } else if (oreGroup(type) == null) {
         return false;
      } else {
         VersionProfile vp = this.plugin.versions().current();
         return vp.isAtLeast(VersionProfile.V1_17)
               || !Tag.IRON_ORES.isTagged(type) && !Tag.GOLD_ORES.isTagged(type) && !Tag.COPPER_ORES.isTagged(type) && type != Material.ANCIENT_DEBRIS
            ? sm.isEnabled("triple-ores")
               || sm.isEnabled("cutclean")
               || sm.isEnabled("diamondless") && Tag.DIAMOND_ORES.isTagged(type)
               || sm.isEnabled("barebones") && BareBones.convertsToIron(type)
               || sm.isEnabled("risky-retrieval")
               || sm.isEnabled("diamond-limit") && Tag.DIAMOND_ORES.isTagged(type)
            : true;
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDrop(BlockDropItemEvent e) {
      Material type = e.getBlockState().getType();
      ScenarioManager smx = this.plugin.scenarios();
      if ((smx.isEnabled("oak-only") || smx.isEnabled("cobble-only")) && this.active(e.getPlayer(), e.getBlock())) {
         for (Item item : e.getItems()) {
            ItemStack conv = this.onlyConversions(smx, item.getItemStack());
            if (conv.getType() != item.getItemStack().getType()) {
               item.setItemStack(conv);
            }
         }
      }

      if (this.active(e.getPlayer(), e.getBlock()) && this.needsProcessing(type)) {
         List<ItemStack> stacks = new ArrayList<>();

         for (Item item : e.getItems()) {
            stacks.add(item.getItemStack());
         }

         e.getItems().clear();
         Location at = e.getBlock().getLocation().add(0.5, 0.5, 0.5);

         if (CutClean.isSand(type)) {
            this.dropSand(e.getPlayer(), at, stacks);
            return;
         }

         for (ItemStack it : this.limitDiamonds(e.getPlayer(), type, this.process(type, stacks))) {
            if (!this.plugin.scenarios().isEnabled("risky-retrieval") || !this.plugin.scenarios().riskyRetrieval().interceptMinedDrop(e.getPlayer(), it)) {
               this.deliver(e.getPlayer(), at, it);
            }
         }
      }
   }

   /** Diamond Limit: recorta los diamantes de minerales que superan el límite del jugador. */
   private List<ItemStack> limitDiamonds(Player p, Material blockType, List<ItemStack> drops) {
      if (p == null || !Tag.DIAMOND_ORES.isTagged(blockType) || !this.plugin.scenarios().isEnabled("diamond-limit")) {
         return drops;
      } else {
         List<ItemStack> out = new ArrayList<>();
         for (ItemStack it : drops) {
            if (it.getType() == Material.DIAMOND || Tag.DIAMOND_ORES.isTagged(it.getType())) {
               int give = this.plugin.scenarios().diamondLimit().allow(p, it.getAmount());
               if (give > 0) {
                  ItemStack part = it.clone();
                  part.setAmount(give);
                  out.add(part);
               }
            } else {
               out.add(it);
            }
         }

         return out;
      }
   }

   private boolean autoPickup() {
      return this.plugin.scenarios().isEnabled("cutclean") && this.plugin.scenarios().cutClean().autoPickup();
   }

   /** Entrega un drop de mineral: al inventario con auto-recolección de CutClean, o al suelo. */
   private void deliver(Player p, Location at, ItemStack it) {
      if (this.autoPickup() && p != null) {
         com.roccolanciotti.uhc.util.RewardList.give(p, it);
      } else {
         at.getWorld().dropItemNaturally(at, it);
      }
   }

   private void dropSand(Player p, Location at, List<ItemStack> stacks) {
      CutClean cc = this.plugin.scenarios().cutClean();
      boolean any = false;
      for (ItemStack it : stacks) {
         if (it != null && !it.getType().isAir()) {
            any = true;
            ItemStack out = cc.sandToGlass() && CutClean.isSand(it.getType()) ? it.withType(Material.GLASS) : it;
            at.getWorld().dropItemNaturally(at, out);
         }
      }

      double xp = cc.sandXp();
      if (any && xp > 0.0) {
         int whole = (int)Math.floor(xp);
         if (ThreadLocalRandom.current().nextDouble() < xp - whole) {
            whole++;
         }

         if (whole > 0) {
            int amount = whole;
            if (this.autoPickup() && p != null) {
               p.giveExp(amount);
            } else {
               at.getWorld().spawn(at, ExperienceOrb.class, orb -> orb.setExperience(amount));
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onBreak(BlockBreakEvent e) {
      Player p = e.getPlayer();
      Block b = e.getBlock();
      if (this.active(p, b)) {
         Material type = b.getType();
         ItemStack tool = p.getInventory().getItemInMainHand();
         this.afterBlock(p, type);
         if (oreGroup(type) != null) {
            boolean harvestable = !b.getDrops(tool, p).isEmpty();
            if (!harvestable) {
               e.setExpToDrop(0);
            } else {
               VersionProfile vp = this.plugin.versions().current();
               if ((vp.isAtLeast(VersionProfile.V1_16) || type != Material.ANCIENT_DEBRIS)
                  && (vp.isAtLeast(VersionProfile.V1_17) || !Tag.COPPER_ORES.isTagged(type))
                  && (!this.plugin.scenarios().isEnabled("diamondless") || !Tag.DIAMOND_ORES.isTagged(type))) {
                  if (this.plugin.scenarios().isEnabled("cutclean") && e.getExpToDrop() == 0) {
                     int ccXp = this.expForBlock(type, tool);
                     if (ccXp > 0) {
                        e.setExpToDrop(ccXp);
                     }
                  }
               } else {
                  e.setExpToDrop(0);
               }
            }
         }

         if (oreGroup(type) != null && this.autoPickup() && e.getExpToDrop() > 0) {
            p.giveExp(e.getExpToDrop());
            e.setExpToDrop(0);
         }

         if (this.plugin.scenarios().isEnabled("vein-miner")) {
            this.plugin.scenarios().veinMiner().mine(p, b);
         }
      }
   }

   public void breakExtra(Player p, Block b, ItemStack tool) {
      Material type = b.getType();
      Collection<ItemStack> base = b.getDrops(tool, p);
      Location at = b.getLocation().add(0.5, 0.5, 0.5);
      int xp = base.isEmpty() ? 0 : this.expForBlock(type, tool);
      b.setType(Material.AIR);

      for (ItemStack it : this.limitDiamonds(p, type, this.process(type, base))) {
         if (!this.plugin.scenarios().isEnabled("risky-retrieval") || !this.plugin.scenarios().riskyRetrieval().interceptMinedDrop(p, it)) {
            this.deliver(p, at, it);
         }
      }

      if (xp > 0) {
         if (this.autoPickup() && p != null) {
            p.giveExp(xp);
         } else {
            b.getWorld().spawn(at, ExperienceOrb.class, orb -> orb.setExperience(xp));
         }
      }

      this.afterBlock(p, type);
   }

   private void afterBlock(Player p, Material type) {
      if (this.plugin.scenarios().isEnabled("blood-diamonds") && Tag.DIAMOND_ORES.isTagged(type)) {
         this.plugin.scenarios().bloodDiamonds().hurt(p);
      }

   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEntityDeath(EntityDeathEvent e) {
      LivingEntity entity = e.getEntity();
      if (!(entity instanceof Player)) {
         if (this.plugin.game().state().running() && this.plugin.worlds().isUhcWorld(entity.getWorld())) {
            if (this.plugin.scenarios().isEnabled("cutclean")) {
               for (int i = 0; i < e.getDrops().size(); i++) {
                  ItemStack it = (ItemStack)e.getDrops().get(i);
                  Material cooked = it == null ? null : CutClean.getCooked(it.getType());
                  if (cooked != null) {
                     e.getDrops().set(i, it.withType(cooked));
                  }
               }
            }

            if (this.plugin.scenarios().isEnabled("beta-zombies") && entity.getType() == EntityType.ZOMBIE) {
               for (int ix = 0; ix < e.getDrops().size(); ix++) {
                  ItemStack it = (ItemStack)e.getDrops().get(ix);
                  if (it != null && it.getType() == Material.ROTTEN_FLESH) {
                     e.getDrops().set(ix, new ItemStack(Material.FEATHER, it.getAmount()));
                  }
               }
            }
         }
      }
   }

   public void processPlayerKillRewards(Player killer, Player victim, Location where) {
      if (this.plugin.scenarios().isEnabled("barebones") && where != null && (killer != null || this.plugin.scenarios().bareBones().dropOnAnyDeath())) {
         this.plugin.scenarios().bareBones().dropKillLoot(where);
      }

      if (killer != null) {
         if (this.plugin.scenarios().isEnabled("bleeding-sweets")) {
            this.plugin.scenarios().bleedingSweets().reward(killer);
         }

         if (this.plugin.scenarios().isEnabled("no-clean")) {
            this.plugin.scenarios().noClean().protect(killer);
         }

         if (this.plugin.scenarios().isEnabled("best-pve")) {
            this.plugin.scenarios().bestPve().onKill(killer);
         }

         if (this.plugin.scenarios().isEnabled("upgrades")) {
            this.plugin.scenarios().upgrades().onKill(killer);
         }

         if (this.plugin.scenarios().isEnabled("krenzinator") && victim != null) {
            this.plugin.scenarios().krenzinator().checkSpecialKill(victim);
         }

         if (this.plugin.scenarios().isEnabled("permaglow")) {
            this.plugin.scenarios().permaglow().onPlayerDeath();
         }

         if (this.plugin.scenarios().isEnabled("permakill")) {
            this.plugin.scenarios().permakill().onPlayerDeath();
         }
      }
   }

   public Runnable processPlayerDeathLoot(UUID victim, String name, Location where, List<ItemStack> items, List<Item> dropped) {
      ReviveGuard guard = this.plugin.reviveGuard();
      if (guard != null) {
         guard.beginDeath(victim);
      }

      try {
         Runnable r = this.processPlayerDeathLoot0(victim, name, where, items, dropped);
         if (guard != null && dropped != null) {
            for (Item it : dropped) {
               guard.tagDrop(it);
            }
         }

         return r;
      } finally {
         if (guard != null) {
            guard.endDeath();
         }
      }
   }

   private Runnable processPlayerDeathLoot0(UUID victim, String name, Location where, List<ItemStack> items, List<Item> dropped) {
      if (where == null) {
         return null;
      } else {
         List<ItemStack> stuff = new ArrayList<>();
         if (items != null) {
            for (ItemStack it : items) {
               if (it != null && !it.getType().isAir()) {
                  stuff.add(it);
               }
            }
         }

         if (this.plugin.game().settings().bool(Options.GOLDEN_HEADS)) {
            // Con Death Chest la cabeza va adentro del cofre (no en la valla)
            boolean onPole = this.plugin.game().settings().bool(Options.HEAD_POLE)
               && !this.plugin.scenarios().deathChestEnabled()
               && this.plugin.lootNerf() != null
               && this.plugin.lootNerf().placePole(where, victim, name);
            if (!onPole) {
               stuff.add(this.createPlayerHead(victim, name));
            }
         }

         if (this.plugin.scenarios().isEnabled("preamblees-grave-robbers")) {
            this.plugin.scenarios().preambleesGraveRobbers().spawnPyramid(where, stuff);
            if (this.plugin.scenarios().isEnabled("webcage")) {
               this.plugin.scenarios().webcage().trap(where);
            }

            return null;
         } else if (this.plugin.scenarios().isEnabled("skyblock-grave-robbers")) {
            this.plugin.scenarios().skyblockGraveRobbers().spawnIsland(where, stuff);
            if (this.plugin.scenarios().isEnabled("webcage")) {
               this.plugin.scenarios().webcage().trap(where);
            }

            return null;
         } else if (this.plugin.scenarios().deathChestEnabled()) {
            Location chestAt = where;
            // Opción: el cofre aparece al lado del que lo mató
            if (this.plugin.scenarios().file().getBoolean("settings.death-chest.at-killer", false)) {
               org.bukkit.entity.Player dead = org.bukkit.Bukkit.getPlayer(victim);
               org.bukkit.entity.Player killer = dead != null ? dead.getKiller() : null;
               if (killer != null && killer.isOnline() && !killer.equals(dead)) {
                  Location k = killer.getLocation();
                  org.bukkit.util.Vector back = k.getDirection().setY(0);
                  if (back.lengthSquared() < 1.0E-4) {
                     back = new org.bukkit.util.Vector(1, 0, 0);
                  }

                  chestAt = k.clone().subtract(back.normalize().multiply(1.5));
               }
            }

            Runnable remover = this.plugin.scenarios().spawnDeathChest(chestAt, name, stuff);
            if (this.plugin.scenarios().isEnabled("webcage")) {
               this.plugin.scenarios().webcage().trap(where);
            }

            return remover;
         } else {
            for (ItemStack itx : stuff) {
               dropped.add(where.getWorld().dropItemNaturally(where, itx));
            }

            if (this.plugin.scenarios().isEnabled("webcage")) {
               this.plugin.scenarios().webcage().trap(where);
            }

            return null;
         }
      }
   }

   public ItemStack playerHead(UUID owner, String name) {
      return this.createPlayerHead(owner, name);
   }

   private ItemStack createPlayerHead(UUID owner, String name) {
      ItemStack head = new ItemStack(Material.PLAYER_HEAD);
      SkullMeta meta = (SkullMeta)head.getItemMeta();
      meta.setOwningPlayer(Bukkit.getOfflinePlayer(owner));
      meta.displayName(this.plugin.messages().item("golden-head.head-name", "player", name));
      head.setItemMeta(meta);
      return head;
   }

   static {
      SMELT.put(Material.RAW_IRON, Material.IRON_INGOT);
      SMELT.put(Material.RAW_GOLD, Material.GOLD_INGOT);
      SMELT.put(Material.RAW_COPPER, Material.COPPER_INGOT);
      SMELT.put(Material.IRON_ORE, Material.IRON_INGOT);
      SMELT.put(Material.DEEPSLATE_IRON_ORE, Material.IRON_INGOT);
      SMELT.put(Material.GOLD_ORE, Material.GOLD_INGOT);
      SMELT.put(Material.DEEPSLATE_GOLD_ORE, Material.GOLD_INGOT);
      SMELT.put(Material.COPPER_ORE, Material.COPPER_INGOT);
      SMELT.put(Material.DEEPSLATE_COPPER_ORE, Material.COPPER_INGOT);
      SMELT.put(Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP);
      SMELT.put(Material.RAW_IRON_BLOCK, Material.IRON_BLOCK);
      SMELT.put(Material.RAW_GOLD_BLOCK, Material.GOLD_BLOCK);
      SMELT.put(Material.RAW_COPPER_BLOCK, Material.COPPER_BLOCK);
   }

   /** Bloques de mineral crudo (salen en las vetas grandes): con CutClean caen ya cocinados. */
   private static final java.util.Set<Material> RAW_BLOCKS = java.util.EnumSet.of(Material.RAW_IRON_BLOCK, Material.RAW_GOLD_BLOCK, Material.RAW_COPPER_BLOCK);

   /** CutClean: lo crudo que se agarra del piso (cofres, mobs, drops de otros) también se cocina. */
   @EventHandler(ignoreCancelled = true)
   public void onPickupRaw(org.bukkit.event.entity.EntityPickupItemEvent e) {
      if (e.getEntity() instanceof Player p && this.plugin.game().state().running() && this.plugin.worlds().isUhcWorld(p.getWorld())
         && this.plugin.scenarios().isEnabled("cutclean")) {
         ItemStack it = e.getItem().getItemStack();
         Material t = it.getType();
         if (t == Material.RAW_IRON || t == Material.RAW_GOLD || t == Material.RAW_COPPER || RAW_BLOCKS.contains(t)) {
            Material smelted = SMELT.get(t);
            if (smelted != null && this.plugin.versions().current().allowsMaterial(smelted)) {
               e.getItem().setItemStack(it.withType(smelted));
            }
         }
      }
   }
}
