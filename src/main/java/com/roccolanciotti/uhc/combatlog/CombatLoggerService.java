package com.roccolanciotti.uhc.combatlog;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.scheduler.BukkitTask;

public final class CombatLoggerService implements Listener {
   private final UHCPlugin plugin;
   private final Map<UUID, CombatLoggerService.LoggerEntry> loggersByPlayer = new ConcurrentHashMap<>();
   private final Map<UUID, UUID> playerByEntity = new ConcurrentHashMap<>();

   public CombatLoggerService(UHCPlugin plugin) {
      this.plugin = plugin;
   }

   public boolean hasActiveLogger(UUID playerId) {
      return this.loggersByPlayer.containsKey(playerId);
   }

   public void spawnLogger(final Player p) {
      if (this.plugin.game().settings().bool(Options.COMBAT_LOG_NPC)) {
         this.spawnLogger(p, this.plugin.game().settings().integer(Options.COMBAT_LOG_SECONDS), "combatlog.spawned");
      }
   }

   /**
    * Desconexión en partida sin estar peleando (anti PvE log): zombi con el loot del jugador
    * durante disconnect-logger.seconds. Devuelve true si apareció.
    */
   public boolean spawnDisconnectLogger(Player p) {
      if (!this.plugin.getConfig().getBoolean("disconnect-logger.enabled", true)) {
         return false;
      }

      int seconds = Math.max(1, this.plugin.getConfig().getInt("disconnect-logger.seconds", 10));
      return this.spawnLogger(p, seconds, "combatlog.spawned-disconnect");
   }

   private boolean spawnLogger(final Player p, final int seconds, String messageKey) {
      {
         final UUID playerId = p.getUniqueId();
         Location loc = p.getLocation();
         if (loc.getWorld() != null && this.plugin.worlds().isUhcWorld(loc.getWorld())) {
            if (seconds > 0) {
               final java.util.List<org.bukkit.entity.Mob> hunters = this.huntersOf(p);
               this.removeLogger(playerId, false);
               final Zombie dummy = (Zombie)loc.getWorld().spawnEntity(loc, EntityType.ZOMBIE);
               // Al irse el jugador nadie mantiene cargada la zona: sin esto el chunk se descarga, el zombi
               // queda congelado (los mobs no se mueven), el plugin lo pierde y no suelta nada.
               this.holdChunks(dummy);
               dummy.setAI(false);
               dummy.setAdult();
               dummy.setBaby(false);
               dummy.setSilent(true);
               dummy.setCanPickupItems(false);
               dummy.setRemoveWhenFarAway(false);
               dummy.setCustomNameVisible(true);
               try {
                  dummy.setShouldBurnInDay(false);
               } catch (Throwable ignored) {
               }

               dummy.getPersistentDataContainer().set(this.loggerKey(), org.bukkit.persistence.PersistentDataType.BYTE, (byte)1);
               AttributeInstance maxHealthAttr = dummy.getAttribute(Attribute.MAX_HEALTH);
               double playerMaxHealth = p.getAttribute(Attribute.MAX_HEALTH) != null ? p.getAttribute(Attribute.MAX_HEALTH).getValue() : 20.0;
               if (maxHealthAttr != null) {
                  maxHealthAttr.setBaseValue(playerMaxHealth);
               }

               dummy.setHealth(Math.min(playerMaxHealth, Math.max(1.0, p.getHealth())));
               EntityEquipment eq = dummy.getEquipment();
               if (eq != null) {
                  ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                  SkullMeta meta = (SkullMeta)head.getItemMeta();
                  if (meta != null) {
                     meta.setOwningPlayer(Bukkit.getOfflinePlayer(playerId));
                     head.setItemMeta(meta);
                  }

                  eq.setHelmet(head);
                  eq.setHelmetDropChance(0.0F);
                  ItemStack[] armor = p.getInventory().getArmorContents();
                  if (armor.length > 2 && armor[2] != null) {
                     eq.setChestplate(armor[2].clone());
                  }

                  if (armor.length > 1 && armor[1] != null) {
                     eq.setLeggings(armor[1].clone());
                  }

                  if (armor.length > 0 && armor[0] != null) {
                     eq.setBoots(armor[0].clone());
                  }

                  ItemStack mainHand = p.getInventory().getItemInMainHand();
                  if (mainHand != null && !mainHand.getType().isAir()) {
                     eq.setItemInMainHand(mainHand.clone());
                  }

                  eq.setChestplateDropChance(0.0F);
                  eq.setLeggingsDropChance(0.0F);
                  eq.setBootsDropChance(0.0F);
                  eq.setItemInMainHandDropChance(0.0F);
               }

               final ItemStack[] invContents = cloneContents(p.getInventory().getContents());
               ItemStack[] armorContents = cloneContents(p.getInventory().getArmorContents());
               long expireAt = System.currentTimeMillis() + seconds * 1000L;
               BukkitTask task = Bukkit.getScheduler().runTaskTimer(this.plugin, new Runnable() {
                  int remaining = seconds;

                  @Override
                  public void run() {
                     if (dummy.isDead()) {
                        CombatLoggerService.this.removeLogger(playerId, false);
                     } else if (this.remaining <= 0) {
                        Location finalLoc = dummy.getLocation();
                        CombatLoggerService.this.removeLogger(playerId, true);
                        PlayerData pd = CombatLoggerService.this.plugin.game().data(playerId);
                        if (pd != null) {
                           pd.setOfflineSnapshot(invContents, finalLoc);
                        }
                     } else {
                        Component tag = Text.parse("<red><bold>[CombatLog]</bold> <white>" + p.getName() + " <yellow>(" + this.remaining + "s)</yellow></red>");
                        dummy.customName(tag);
                        CombatLoggerService.this.aimMobs(dummy, hunters);
                        this.remaining--;
                     }
                  }
               }, 0L, 20L);
               CombatLoggerService.LoggerEntry entry = new CombatLoggerService.LoggerEntry(
                  playerId, p.getName(), dummy.getUniqueId(), dummy, invContents, armorContents, p.getLevel(), p.getExp(), expireAt, task
               );
               this.loggersByPlayer.put(playerId, entry);
               this.playerByEntity.put(dummy.getUniqueId(), playerId);
               this.plugin.messages().broadcast(messageKey, "player", p.getName(), "seconds", String.valueOf(seconds));
               return true;
            }
         }
      }

      return false;
   }

   private NamespacedKey loggerKeyCache;

   private NamespacedKey loggerKey() {
      if (this.loggerKeyCache == null) {
         this.loggerKeyCache = new NamespacedKey(this.plugin, "combat_logger");
      }

      return this.loggerKeyCache;
   }

   private boolean mobsAttack() {
      return this.plugin.getConfig().getBoolean("disconnect-logger.mobs-attack", true);
   }

   /** Mobs que estaban persiguiendo al jugador cuando se fue (lobos, abejas, endermen enojados, etc.). */
   private java.util.List<org.bukkit.entity.Mob> huntersOf(Player p) {
      java.util.List<org.bukkit.entity.Mob> out = new ArrayList<>();
      if (!this.mobsAttack()) {
         return out;
      }

      double r = Math.max(4, this.plugin.getConfig().getInt("disconnect-logger.mobs-radius", 16));
      for (org.bukkit.entity.Entity en : p.getNearbyEntities(r, r, r)) {
         if (en instanceof org.bukkit.entity.Mob mob && !(en instanceof org.bukkit.entity.IronGolem) && p.equals(mob.getTarget())) {
            out.add(mob);
         }
      }

      return out;
   }

   /** Todos los mobs hostiles cerca (y los que perseguían al jugador) van contra el zombi. Los golems de hierro no. */
   private void aimMobs(Zombie dummy, java.util.List<org.bukkit.entity.Mob> hunters) {
      if (!this.mobsAttack() || !dummy.isValid()) {
         return;
      }

      double r = Math.max(4, this.plugin.getConfig().getInt("disconnect-logger.mobs-radius", 16));
      for (org.bukkit.entity.Entity en : dummy.getNearbyEntities(r, r, r)) {
         if (en instanceof org.bukkit.entity.Mob mob
            && !(en instanceof org.bukkit.entity.IronGolem)
            && (en instanceof org.bukkit.entity.Enemy || hunters.contains(mob))
            && mob.getTarget() != dummy
            && !this.playerByEntity.containsKey(en.getUniqueId())) {
            mob.setTarget(dummy);
         }
      }
   }

   private boolean isLogger(org.bukkit.entity.Entity e) {
      return e != null && (this.playerByEntity.containsKey(e.getUniqueId())
         || e.getPersistentDataContainer().has(this.loggerKey(), org.bukkit.persistence.PersistentDataType.BYTE));
   }

   /** Los golems de hierro no atacan a los zombis de desconexión. */
   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onTarget(org.bukkit.event.entity.EntityTargetEvent e) {
      if (e.getEntity() instanceof org.bukkit.entity.IronGolem && this.isLogger(e.getTarget())) {
         e.setCancelled(true);
      }
   }

   /** Por si un golem igual le pega (o el zombi viejo quedó de antes): ese daño no cuenta. */
   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onGolemHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
      if (e.getDamager() instanceof org.bukkit.entity.IronGolem && this.isLogger(e.getEntity())) {
         e.setCancelled(true);
      }
   }

   /** Si quedó algún zombi de desconexión suelto (reinicio, etc.), se borra cuando se carga. */
   @EventHandler
   public void onLoad(org.bukkit.event.world.EntitiesLoadEvent e) {
      for (org.bukkit.entity.Entity en : e.getEntities()) {
         if (en.getPersistentDataContainer().has(this.loggerKey(), org.bukkit.persistence.PersistentDataType.BYTE)
            && !this.playerByEntity.containsKey(en.getUniqueId())) {
            en.remove();
         }
      }
   }

   public void handleReconnect(Player p) {
      CombatLoggerService.LoggerEntry entry = this.loggersByPlayer.remove(p.getUniqueId());
      if (entry != null) {
         this.playerByEntity.remove(entry.entityId());
         if (entry.countdownTask() != null) {
            entry.countdownTask().cancel();
         }

         LivingEntity dummy = this.live(entry);
         this.releaseChunks(entry.entityId());
         if (dummy != null && !dummy.isDead()) {
            double health = dummy.getHealth();
            Location loc = dummy.getLocation();
            dummy.remove();
            p.setHealth(Math.min(p.getAttribute(Attribute.MAX_HEALTH).getValue(), Math.max(1.0, health)));
            p.teleport(loc);
            this.plugin.messages().send(p, "combatlog.resumed");
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGHEST
   )
   public void onEntityDeath(EntityDeathEvent e) {
      UUID entityId = e.getEntity().getUniqueId();
      UUID playerId = this.playerByEntity.remove(entityId);
      if (playerId != null) {
         CombatLoggerService.LoggerEntry entry = this.loggersByPlayer.remove(playerId);
         this.releaseChunks(entityId);
         if (entry != null) {
            if (entry.countdownTask() != null) {
               entry.countdownTask().cancel();
            }

            e.getDrops().clear();
            e.setDroppedExp(0);
            LivingEntity dummy = e.getEntity();
            Player killer = dummy.getKiller();
            EntityDamageEvent lastDamage = dummy.getLastDamageCause();
            String cause = lastDamage != null ? lastDamage.getCause().name() : "COMBAT_LOG";
            List<ItemStack> drops = new ArrayList<>();
            if (entry.inventoryContents() != null) {
               for (ItemStack item : entry.inventoryContents()) {
                  if (item != null && !item.getType().isAir()) {
                     drops.add(item.clone());
                  }
               }
            }

            this.plugin
               .game()
               .onCombatLoggerKilled(
                  playerId, entry.playerName(), killer, cause, dummy.getLocation(), drops, entry.inventoryContents(), entry.level(), entry.exp()
               );
         }
      }
   }

   public void removeAll() {
      for (UUID playerId : new ArrayList<>(this.loggersByPlayer.keySet())) {
         this.removeLogger(playerId, true);
      }
   }

   public void removeLogger(UUID playerId, boolean killEntity) {
      CombatLoggerService.LoggerEntry entry = this.loggersByPlayer.remove(playerId);
      if (entry != null) {
         this.playerByEntity.remove(entry.entityId());
         if (entry.countdownTask() != null) {
            entry.countdownTask().cancel();
         }

         if (killEntity) {
            LivingEntity live = this.live(entry);
            if (live != null) {
               live.remove();
            }
         }

         this.releaseChunks(entry.entityId());
      }
   }

   /** El zombi real: la referencia guardada puede quedar vieja si el chunk se recargó. */
   private LivingEntity live(CombatLoggerService.LoggerEntry entry) {
      org.bukkit.entity.Entity e = Bukkit.getEntity(entry.entityId());
      if (e instanceof LivingEntity le) {
         return le;
      }

      LivingEntity old = entry.entity();
      if (old != null) {
         try {
            old.getLocation().getChunk().load();
         } catch (Throwable ignored) {
         }

         e = Bukkit.getEntity(entry.entityId());
         return e instanceof LivingEntity le2 ? le2 : old;
      }

      return null;
   }

   private final Map<UUID, List<org.bukkit.Chunk>> heldChunks = new ConcurrentHashMap<>();

   /** Mantiene cargados (y con mobs activos) el chunk del zombi y los de alrededor. */
   private void holdChunks(org.bukkit.entity.Entity dummy) {
      List<org.bukkit.Chunk> list = new ArrayList<>();
      org.bukkit.World w = dummy.getWorld();
      int cx = dummy.getLocation().getBlockX() >> 4;
      int cz = dummy.getLocation().getBlockZ() >> 4;
      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            try {
               org.bukkit.Chunk c = w.getChunkAt(cx + dx, cz + dz);
               c.addPluginChunkTicket(this.plugin);
               list.add(c);
            } catch (Throwable ignored) {
            }
         }
      }

      this.heldChunks.put(dummy.getUniqueId(), list);
   }

   private void releaseChunks(UUID entityId) {
      List<org.bukkit.Chunk> list = this.heldChunks.remove(entityId);
      if (list != null) {
         for (org.bukkit.Chunk c : list) {
            boolean shared = false;
            for (List<org.bukkit.Chunk> other : this.heldChunks.values()) {
               if (other.contains(c)) {
                  shared = true;
                  break;
               }
            }

            if (shared) {
               continue;
            }

            try {
               c.removePluginChunkTicket(this.plugin);
            } catch (Throwable ignored) {
            }
         }
      }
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

   public record LoggerEntry(
      UUID playerId,
      String playerName,
      UUID entityId,
      LivingEntity entity,
      ItemStack[] inventoryContents,
      ItemStack[] armorContents,
      int level,
      float exp,
      long expireAtMillis,
      BukkitTask countdownTask
   ) {
   }
}
