package com.roccolanciotti.uhc.arena;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.GameState;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class PracticeArenaService implements Listener {
   private final UHCPlugin plugin;
   private final Set<UUID> inArena = ConcurrentHashMap.newKeySet();
   private final Map<UUID, ItemStack[]> lobbySnapshots = new ConcurrentHashMap<>();
   private Location arenaSpawn;
   /** Zona de la arena (null = sin zona: no se puede construir). */
   private ArenaRegion region;
   private boolean regionLoaded;
   /** Esquinas que va marcando cada admin con /arena pos1 y /arena pos2. */
   private final Map<UUID, Location[]> corners = new ConcurrentHashMap<>();
   /** Bloques que pusieron los jugadores en la arena: ubicación -> quién lo puso. */
   private final Map<Location, UUID> placed = new ConcurrentHashMap<>();

   public PracticeArenaService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public boolean isInArena(Player p) {
      return p != null && this.inArena.contains(p.getUniqueId());
   }

   public boolean isInArena(UUID uuid) {
      return uuid != null && this.inArena.contains(uuid);
   }

   public void setArenaSpawn(Location loc) {
      this.arenaSpawn = loc != null ? loc.clone() : null;
      if (loc != null) {
         this.plugin.data().saveArenaSpawn(loc);
      }
   }

   public Location getArenaSpawn() {
      if (this.arenaSpawn != null) {
         return this.arenaSpawn;
      } else {
         Location stored = this.plugin.data().arenaSpawn();
         if (stored != null) {
            this.arenaSpawn = stored;
            return stored;
         } else {
            ArenaRegion r = this.region();
            Location center = r != null ? r.center() : null;
            if (center != null) {
               return center;
            }

            Location lobby = this.plugin.data().lobby();
            return lobby != null ? lobby.clone().add(0.0, 0.0, 30.0) : ((World)Bukkit.getWorlds().get(0)).getSpawnLocation();
         }
      }
   }

   public ArenaRegion region() {
      if (!this.regionLoaded) {
         this.region = this.plugin.data().arenaRegion();
         this.regionLoaded = true;
      }

      return this.region;
   }

   private void setRegion(ArenaRegion r) {
      this.region = r;
      this.regionLoaded = true;
      this.plugin.data().setArenaRegion(r);
   }

   private static final java.util.List<String> ADMIN_SUBS = java.util.List.of(
      "setspawn", "pos1", "pos2", "set", "area", "zona", "borrar-area", "clear-area", "info", "kit"
   );

   public void handleCommand(Player p, String[] args) {
      if (args.length > 0 && ADMIN_SUBS.contains(args[0].toLowerCase(java.util.Locale.ROOT))) {
         if (!p.hasPermission("uhc.admin")) {
            this.plugin.messages().send(p, "no-permission");
         } else {
            this.adminCommand(p, args);
         }
      } else {
         if (this.isInArena(p)) {
            this.leave(p);
         } else {
            this.join(p);
         }
      }
   }

   /**
    * /arena setspawn · /arena pos1 · /arena pos2 · /arena set <x1> <z1> <x2> <z2> (toda la altura)
    * /arena set <x1> <y1> <z1> <x2> <y2> <z2> · /arena borrar-area · /arena info
    */
   private void adminCommand(Player p, String[] args) {
      com.roccolanciotti.uhc.util.Messages m = this.plugin.messages();
      String sub = args[0].toLowerCase(java.util.Locale.ROOT);
      World w = p.getWorld();
      switch (sub) {
         case "setspawn" -> {
            this.setArenaSpawn(p.getLocation());
            m.send(p, "arena.spawn-set");
         }
         case "pos1", "pos2" -> {
            Location[] c = this.corners.computeIfAbsent(p.getUniqueId(), k -> new Location[2]);
            Location here = p.getLocation().getBlock().getLocation();
            c[sub.equals("pos1") ? 0 : 1] = here;
            m.send(p, "arena.corner-set", "n", sub.equals("pos1") ? "1" : "2", "x", String.valueOf(here.getBlockX()), "y", String.valueOf(here.getBlockY()), "z", String.valueOf(here.getBlockZ()));
            if (c[0] != null && c[1] != null) {
               if (!c[0].getWorld().equals(c[1].getWorld())) {
                  m.send(p, "arena.corner-worlds");
               } else {
                  this.setRegion(ArenaRegion.of(c[0].getWorld().getName(), c[0].getBlockX(), c[0].getBlockY(), c[0].getBlockZ(), c[1].getBlockX(), c[1].getBlockY(), c[1].getBlockZ()));
                  this.corners.remove(p.getUniqueId());
                  this.announceRegion(p);
               }
            }
         }
         case "set", "area", "zona" -> {
            try {
               if (args.length == 5) {
                  this.setRegion(ArenaRegion.of(w.getName(), Integer.parseInt(args[1]), w.getMinHeight(), Integer.parseInt(args[2]), Integer.parseInt(args[3]), w.getMaxHeight() - 1, Integer.parseInt(args[4])));
               } else if (args.length == 7) {
                  this.setRegion(ArenaRegion.of(w.getName(), Integer.parseInt(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]), Integer.parseInt(args[4]), Integer.parseInt(args[5]), Integer.parseInt(args[6])));
               } else {
                  m.send(p, "arena.area-usage");
                  return;
               }

               this.announceRegion(p);
            } catch (NumberFormatException ex) {
               m.send(p, "arena.area-usage");
            }
         }
         case "kit" -> {
            if (args.length == 1) {
               new com.roccolanciotti.uhc.gui.KitsMenu(this.plugin, p, null, true).open();
            } else if (args[1].equalsIgnoreCase("clasico") || args[1].equalsIgnoreCase("clásico") || args[1].equalsIgnoreCase("classic")) {
               this.plugin.getConfig().set("arena.kit", "");
               this.plugin.saveConfig();
               m.send(p, "kits.selected-arena-classic");
            } else {
               com.roccolanciotti.uhc.kit.KitManager.Kit k = this.plugin.kits().get(args[1]);
               if (k == null) {
                  m.send(p, "kits.not-found", "kit", args[1]);
               } else {
                  this.plugin.getConfig().set("arena.kit", k.name());
                  this.plugin.saveConfig();
                  m.send(p, "kits.selected-arena", "kit", k.name());
               }
            }
         }
         case "borrar-area", "clear-area" -> {
            this.clearAllPlaced();
            this.setRegion(null);
            m.send(p, "arena.area-cleared");
         }
         default -> {
            ArenaRegion r = this.region();
            if (r == null) {
               m.send(p, "arena.area-none");
            } else {
               this.announceRegion(p);
            }
         }
      }
   }

   private void announceRegion(Player p) {
      ArenaRegion r = this.region();
      this.plugin.messages().send(p, "arena.area-set",
         "x1", String.valueOf(r.minX()), "y1", String.valueOf(r.minY()), "z1", String.valueOf(r.minZ()),
         "x2", String.valueOf(r.maxX()), "y2", String.valueOf(r.maxY()), "z2", String.valueOf(r.maxZ()),
         "world", r.world(), "size", r.sizeX() + "x" + r.sizeZ());
      Location spawn = this.getArenaSpawn();
      if (spawn == null || !r.contains(spawn)) {
         this.plugin.messages().send(p, "arena.spawn-outside");
      }
   }

   // ------------------------------------------------------------ construir en la arena

   private boolean canBuild(Player p, org.bukkit.block.Block b) {
      ArenaRegion r = this.region();
      return r != null && this.isInArena(p) && r.contains(b);
   }

   /** Saca los bloques que puso este jugador en la arena (al morir, salir o desconectarse). */
   public void clearPlacedBy(UUID owner) {
      for (Map.Entry<Location, UUID> e : new java.util.ArrayList<>(this.placed.entrySet())) {
         if (e.getValue().equals(owner)) {
            this.placed.remove(e.getKey());
            org.bukkit.block.Block b = e.getKey().getBlock();
            if (!b.getType().isAir()) {
               b.setType(Material.AIR, false);
            }
         }
      }
   }

   public void clearAllPlaced() {
      for (Location l : new java.util.ArrayList<>(this.placed.keySet())) {
         org.bukkit.block.Block b = l.getBlock();
         if (!b.getType().isAir()) {
            b.setType(Material.AIR, false);
         }
      }

      this.placed.clear();
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onArenaPlace(org.bukkit.event.block.BlockPlaceEvent e) {
      Player p = e.getPlayer();
      if (!this.isInArena(p)) {
         Location l = e.getBlockPlaced().getLocation();
         this.placed.remove(l);
         return;
      }

      if (this.canBuild(p, e.getBlockPlaced()) && e.getBlockReplacedState().getType().isAir() || this.canBuild(p, e.getBlockPlaced()) && this.placed.containsKey(e.getBlockPlaced().getLocation())) {
         e.setCancelled(false);
         this.placed.put(e.getBlockPlaced().getLocation(), p.getUniqueId());
      } else {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onArenaBreak(org.bukkit.event.block.BlockBreakEvent e) {
      Player p = e.getPlayer();
      Location l = e.getBlock().getLocation();
      if (!this.isInArena(p)) {
         this.placed.remove(l);
         return;
      }

      // En la arena solo se rompe lo que pusieron los jugadores; lo construido por los admins no se toca
      if (this.canBuild(p, e.getBlock()) && this.placed.containsKey(l)) {
         e.setCancelled(false);
         e.setDropItems(false);
         e.setExpToDrop(0);
         this.placed.remove(l);
      } else {
         e.setCancelled(true);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onArenaBucket(org.bukkit.event.player.PlayerBucketEmptyEvent e) {
      Player p = e.getPlayer();
      if (this.isInArena(p)) {
         org.bukkit.block.Block target = e.getBlock();
         if (this.canBuild(p, target) && (target.getType().isAir() || target.isReplaceable())) {
            e.setCancelled(false);
            this.placed.put(target.getLocation(), p.getUniqueId());
         } else {
            e.setCancelled(true);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onArenaBucketFill(org.bukkit.event.player.PlayerBucketFillEvent e) {
      Player p = e.getPlayer();
      if (this.isInArena(p)) {
         Location l = e.getBlockClicked().getLocation();
         if (this.canBuild(p, e.getBlockClicked()) && this.placed.containsKey(l)) {
            e.setCancelled(false);
            this.placed.remove(l);
         } else {
            e.setCancelled(true);
         }
      }
   }

   /** Agua y lava que corre desde un bloque puesto por un jugador: también se limpia con él. */
   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onFlow(org.bukkit.event.block.BlockFromToEvent e) {
      UUID owner = this.placed.get(e.getBlock().getLocation());
      if (owner != null) {
         ArenaRegion r = this.region();
         if (r != null && r.contains(e.getToBlock())) {
            this.placed.put(e.getToBlock().getLocation(), owner);
         } else {
            e.setCancelled(true);
         }
      }
   }

   /** No se puede salir de la zona de la arena caminando: vuelve adentro. */
   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onArenaMove(org.bukkit.event.player.PlayerMoveEvent e) {
      if (e.getTo() == null || e.getFrom().getBlockX() == e.getTo().getBlockX() && e.getFrom().getBlockY() == e.getTo().getBlockY() && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) {
         return;
      }

      ArenaRegion r = this.region();
      if (r != null && this.isInArena(e.getPlayer()) && !r.contains(e.getTo())) {
         if (r.contains(e.getFrom())) {
            e.setCancelled(true);
         } else {
            e.getPlayer().teleport(this.getArenaSpawn());
         }

         this.plugin.messages().action(e.getPlayer(), "arena.edge");
      }
   }

   public void join(Player p) {
      if (this.plugin.game().state() != GameState.LOBBY) {
         this.plugin.messages().send(p, "arena.only-in-lobby");
      } else if (!this.plugin.game().settings().bool(Options.ARENA_ENABLED)) {
         this.plugin.messages().send(p, "arena.disabled");
      } else if (this.inArena.contains(p.getUniqueId())) {
         this.plugin.messages().send(p, "arena.already-in");
      } else {
         this.lobbySnapshots.put(p.getUniqueId(), cloneContents(p.getInventory().getContents()));
         p.getInventory().clear();
         this.inArena.add(p.getUniqueId());
         this.equipPracticeKit(p);
         p.setGameMode(GameMode.SURVIVAL);
         p.setHealth(20.0);
         p.setFoodLevel(20);
         p.setSaturation(20.0F);
         p.setFireTicks(0);
         Location spawn = this.getArenaSpawn();
         p.teleport(spawn);
         this.plugin.messages().send(p, "arena.joined");

         try {
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7F, 1.2F);
         } catch (Throwable var4) {
         }
      }
   }

   public void leave(Player p) {
      if (this.inArena.remove(p.getUniqueId())) {
         this.clearPlacedBy(p.getUniqueId());
         p.getInventory().clear();
         ItemStack[] snap = this.lobbySnapshots.remove(p.getUniqueId());
         if (snap != null) {
            p.getInventory().setContents(snap);
         }

         p.setHealth(20.0);
         p.setFoodLevel(20);
         p.setFireTicks(0);
         this.plugin.game().sendToLobby(p);
         this.plugin.messages().send(p, "arena.left");
      }
   }

   private void equipPracticeKit(Player p) {
      PlayerInventory inv = p.getInventory();
      inv.clear();
      // Kit elegido en /arena kit (biblioteca de kits); si no hay, el kit de práctica de siempre
      String kitName = this.plugin.getConfig().getString("arena.kit", "");
      com.roccolanciotti.uhc.kit.KitManager.Kit kit = kitName == null || kitName.isBlank() ? null : this.plugin.kits().get(kitName);
      if (kit != null) {
         this.plugin.kits().apply(p, kit);
         return;
      }

      inv.setHelmet(new ItemStack(Material.IRON_HELMET));
      inv.setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
      inv.setLeggings(new ItemStack(Material.IRON_LEGGINGS));
      inv.setBoots(new ItemStack(Material.IRON_BOOTS));
      ItemStack sword = new ItemBuilder(Material.IRON_SWORD).enchant(Enchantment.SHARPNESS, 1).build();
      ItemStack bow = new ItemStack(Material.BOW);
      ItemStack rod = new ItemStack(Material.FISHING_ROD);
      ItemStack gapples = new ItemStack(Material.GOLDEN_APPLE, 3);
      ItemStack steak = new ItemStack(Material.COOKED_BEEF, 64);
      ItemStack arrows = new ItemStack(Material.ARROW, 32);
      ItemStack water = new ItemStack(Material.WATER_BUCKET);
      inv.setItem(0, sword);
      inv.setItem(1, rod);
      inv.setItem(2, bow);
      inv.setItem(3, gapples);
      inv.setItem(4, steak);
      inv.setItem(5, water);
      inv.setItem(9, arrows);
   }

   @EventHandler(
      priority = EventPriority.LOWEST
   )
   public void onArenaDamage(EntityDamageByEntityEvent e) {
      if (e.getEntity() instanceof Player victim && e.getDamager() instanceof Player attacker && this.isInArena(victim) && this.isInArena(attacker)) {
         e.setCancelled(false);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onLethalDamage(EntityDamageEvent e) {
      if (e.getEntity() instanceof Player p) {
         if (this.isInArena(p)) {
            if (p.getHealth() - e.getFinalDamage() <= 0.0) {
               e.setCancelled(true);
               Player killer = p.getKiller();
               String killerName = killer != null ? killer.getName() : "entorno";
               this.broadcastArena("arena.kill", "victim", p.getName(), "killer", killerName);
               this.clearPlacedBy(p.getUniqueId());
               p.setHealth(20.0);
               p.setFoodLevel(20);
               p.setSaturation(20.0F);
               p.setFireTicks(0);
               this.equipPracticeKit(p);
               p.teleport(this.getArenaSpawn());

               try {
                  p.playSound(p.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0F, 0.8F);
               } catch (Throwable var6) {
               }
            }
         }
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent e) {
      UUID u = e.getPlayer().getUniqueId();
      this.inArena.remove(u);
      this.clearPlacedBy(u);
      this.corners.remove(u);
      this.lobbySnapshots.remove(u);
   }

   private void broadcastArena(String key, String... args) {
      for (UUID u : this.inArena) {
         Player p = Bukkit.getPlayer(u);
         if (p != null && p.isOnline()) {
            this.plugin.messages().send(p, key, args);
         }
      }
   }

   public void closeAndEvacuateAll() {
      for (UUID u : this.inArena) {
         Player p = Bukkit.getPlayer(u);
         if (p != null && p.isOnline()) {
            p.getInventory().clear();
            ItemStack[] snap = this.lobbySnapshots.remove(u);
            if (snap != null) {
               p.getInventory().setContents(snap);
            }

            this.plugin.game().sendToLobby(p);
            this.plugin.messages().send(p, "arena.evacuated");
         }
      }

      this.inArena.clear();
      this.lobbySnapshots.clear();
      this.clearAllPlaced();
   }

   private static ItemStack[] cloneContents(ItemStack[] contents) {
      if (contents == null) {
         return new ItemStack[0];
      } else {
         ItemStack[] copy = new ItemStack[contents.length];

         for (int i = 0; i < contents.length; i++) {
            copy[i] = contents[i] == null ? null : contents[i].clone();
         }

         return copy;
      }
   }
}
