package com.roccolanciotti.uhc.scenario.impl;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.game.PlayerData;
import com.roccolanciotti.uhc.scenario.PeriodicScenario;
import com.roccolanciotti.uhc.scenario.PvpDamageTracker;
import com.roccolanciotti.uhc.scenario.Scenario;
import com.roccolanciotti.uhc.scenario.ScenarioCategory;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * PvP Rewards (adaptado de PvPRewards 1.4.0 "WardenCrit" de un amigo del server, con permiso).
 * Premia el progreso PvP de la partida, en puntos de vida (2 = 1 corazón):
 * progreso = daño cuerpo a cuerpo + daño con proyectiles × su porcentaje + un bonus por cada kill.
 * <ul>
 *   <li>Filo: al llegar al umbral, +1 de Filo a las armas cuerpo a cuerpo que ya tengan Filo.</li>
 *   <li>Protección: al llegar al umbral, +1 de Protección a la armadura que ya tenga Protección.</li>
 *   <li>Fuerza: cada X de progreso, unos segundos de Fuerza I.</li>
 *   <li>Críticos: al llegar al umbral, todos tus golpes cuerpo a cuerpo son críticos (×1,5) por un tiempo.
 *       Se vuelven a ganar cada vez que sumás otra vez el umbral. Suena el rugido del Warden.</li>
 *   <li>Corazón extra: al llegar al umbral, +1 corazón de vida máxima hasta que termine la partida.</li>
 *   <li>Manzanas: cada X de progreso, manzanas doradas.</li>
 * </ul>
 * Los premios grandes (críticos y corazón extra) se anuncian a todos, sin nombre si está Anonymous.
 */
public final class PvpRewards extends Scenario implements PeriodicScenario {
   private static final NamespacedKey HEART_KEY = new NamespacedKey("uhc", "pvp_rewards_heart");
   private final Set<UUID> sharp = new HashSet<>();
   private final Set<UUID> prot = new HashSet<>();
   private final Set<UUID> heart = new HashSet<>();
   private final Map<UUID, Integer> critSteps = new HashMap<>();
   private final Map<UUID, Long> critUntil = new HashMap<>();
   private final Map<UUID, Integer> appleSteps = new HashMap<>();
   private final Map<UUID, Integer> strengthSteps = new HashMap<>();
   private final Map<UUID, Integer> killCount = new HashMap<>();

   public PvpRewards(UHCPlugin plugin) {
      super(plugin, "pvp-rewards", Material.NETHERITE_SWORD);
   }

   @Override
   public ScenarioCategory category() {
      return ScenarioCategory.PVP;
   }

   @Override
   public boolean isConfigurable() {
      return true;
   }

   @Override
   public int periodSeconds() {
      return 1;
   }

   private boolean on(String key, boolean def) {
      return this.settings().getBoolean(key + ".enabled", def);
   }

   private int num(String key, int def) {
      return Math.max(1, this.settings().getInt(key, def));
   }

   public int sharpThreshold() {
      return this.num("sharpness.threshold", 150);
   }

   public int protThreshold() {
      return this.num("protection.threshold", 225);
   }

   public int critThreshold() {
      return this.num("criticals.threshold", 300);
   }

   /** Segundos que duran los críticos (0 = toda la partida). */
   public int critSeconds() {
      return Math.max(0, this.settings().getInt("criticals.duration-seconds", 60));
   }

   public int heartThreshold() {
      return this.num("extra-heart.threshold", 400);
   }

   public int strengthInterval() {
      return this.num("strength.interval", 100);
   }

   public int appleInterval() {
      return this.num("golden-apples.interval", 50);
   }

   public int appleAmount() {
      return this.num("golden-apples.amount", 2);
   }

   public boolean sharpnessOn() {
      return this.on("sharpness", true);
   }

   public boolean protectionOn() {
      return this.on("protection", true);
   }

   public boolean criticalsOn() {
      return this.on("criticals", true);
   }

   public boolean heartOn() {
      return this.on("extra-heart", true);
   }

   public boolean strengthOn() {
      return this.on("strength", true);
   }

   public boolean applesOn() {
      return this.on("golden-apples", true);
   }

   public boolean hasCrits(UUID u) {
      Long until = this.critUntil.get(u);
      return until != null && (until == Long.MAX_VALUE || System.currentTimeMillis() < until);
   }

   public boolean hasSharp(UUID u) {
      return this.sharp.contains(u);
   }

   public boolean hasProt(UUID u) {
      return this.prot.contains(u);
   }

   public boolean hasHeart(UUID u) {
      return this.heart.contains(u);
   }

   /** Progreso en puntos de vida: cuerpo a cuerpo + proyectiles × porcentaje + bonus por kill. */
   public double progress(UUID u) {
      PvpDamageTracker t = this.plugin.scenarios().damageTracker();
      double weight = Math.max(0, this.settings().getInt("projectile-percent", 50)) / 100.0;
      return t.melee(u) + t.ranged(u) * weight + this.killCount.getOrDefault(u, 0) * Math.max(0, this.settings().getInt("kill-bonus", 20));
   }

   private static boolean melee(ItemStack item) {
      if (item == null || item.getType().isAir()) {
         return false;
      }

      String n = item.getType().name();
      return n.endsWith("_SWORD") || n.endsWith("_AXE") || n.equals("MACE") || n.endsWith("_SPEAR");
   }

   private static boolean armor(ItemStack item) {
      if (item == null || item.getType().isAir()) {
         return false;
      }

      String n = item.getType().name();
      return n.endsWith("_HELMET") || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS");
   }

   private void bump(Player p, Enchantment ench, int inc, boolean weapons) {
      for (ItemStack it : p.getInventory().getContents()) {
         if (weapons ? melee(it) : armor(it)) {
            int cur = it.getEnchantmentLevel(ench);
            if (cur > 0) {
               it.addUnsafeEnchantment(ench, cur + inc);
            }
         }
      }
   }

   private void announce(Player p, String key) {
      boolean anon = this.plugin.scenarios().isEnabled("anonymous");
      for (Player o : Bukkit.getOnlinePlayers()) {
         if (!o.equals(p)) {
            boolean dead = !this.plugin.game().isAlive(o.getUniqueId());
            this.plugin.messages().send(o, anon && !dead ? key + "-anonymous" : key, "player", p.getName());
         }
      }
   }

   private void evaluate(Player p) {
      if (!this.plugin.game().state().running() || !this.plugin.game().isAlive(p.getUniqueId())) {
         return;
      }

      UUID u = p.getUniqueId();
      double dmg = this.progress(u);
      if (this.sharpnessOn() && dmg >= this.sharpThreshold() && this.sharp.add(u)) {
         int inc = Math.max(1, this.settings().getInt("sharpness.increase", 1));
         this.bump(p, Enchantment.SHARPNESS, inc, true);
         this.plugin.messages().send(p, "pvp-rewards.sharpness", "increase", String.valueOf(inc));
         p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.2F);
      }

      if (this.protectionOn() && dmg >= this.protThreshold() && this.prot.add(u)) {
         int inc = Math.max(1, this.settings().getInt("protection.increase", 1));
         this.bump(p, Enchantment.PROTECTION, inc, false);
         this.plugin.messages().send(p, "pvp-rewards.protection", "increase", String.valueOf(inc));
         p.playSound(p, Sound.ITEM_ARMOR_EQUIP_NETHERITE, 1.0F, 1.0F);
      }

      if (this.strengthOn()) {
         int step = (int)Math.floor(dmg / this.strengthInterval());
         int old = this.strengthSteps.getOrDefault(u, 0);
         if (step > old) {
            this.strengthSteps.put(u, step);
            int secs = Math.max(1, this.settings().getInt("strength.seconds", 8));
            p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, secs * 20, 0, false, true, true));
            this.plugin.messages().send(p, "pvp-rewards.strength", "seconds", String.valueOf(secs));
         }
      }

      if (this.criticalsOn()) {
         int step = (int)Math.floor(dmg / this.critThreshold());
         int old = this.critSteps.getOrDefault(u, 0);
         if (step > old) {
            this.critSteps.put(u, step);
            int secs = this.critSeconds();
            this.critUntil.put(u, secs == 0 ? Long.MAX_VALUE : System.currentTimeMillis() + secs * 1000L);
            this.plugin.messages().send(p, secs == 0 ? "pvp-rewards.criticals" : "pvp-rewards.criticals-timed", "seconds", String.valueOf(secs));
            p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_ROAR, 1.0F, 1.0F);
            this.announce(p, "pvp-rewards.announce-criticals");
         }
      }

      if (this.heartOn() && dmg >= this.heartThreshold() && this.heart.add(u)) {
         AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
         if (max != null && max.getModifier(HEART_KEY) == null) {
            max.addModifier(new AttributeModifier(HEART_KEY, 2.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
            p.setHealth(Math.min(max.getValue(), p.getHealth() + 2.0));
         }

         this.plugin.messages().send(p, "pvp-rewards.extra-heart");
         p.playSound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 0.8F);
         this.announce(p, "pvp-rewards.announce-heart");
      }

      if (this.applesOn()) {
         int step = (int)Math.floor(dmg / this.appleInterval());
         int old = this.appleSteps.getOrDefault(u, 0);
         if (step > old) {
            int amount = (step - old) * this.appleAmount();
            this.appleSteps.put(u, step);
            int left = amount;
            while (left > 0) {
               int give = Math.min(64, left);
               p.getInventory().addItem(new ItemStack(Material.GOLDEN_APPLE, give)).values().forEach(x -> p.getWorld().dropItemNaturally(p.getLocation(), x));
               left -= give;
            }

            this.plugin.messages().send(p, "pvp-rewards.golden-apples", "amount", String.valueOf(amount), "damage", String.valueOf(step * this.appleInterval()));
         }
      }
   }

   @Override
   public void tick(long elapsed) {
      long now = System.currentTimeMillis();
      for (PlayerData d : this.plugin.game().participants()) {
         Player p = d.alive() ? Bukkit.getPlayer(d.uuid()) : null;
         if (p != null) {
            Long until = this.critUntil.get(d.uuid());
            if (until != null && until != Long.MAX_VALUE && now >= until) {
               this.critUntil.remove(d.uuid());
               this.plugin.messages().send(p, "pvp-rewards.criticals-ended", "next", String.valueOf((this.critSteps.getOrDefault(d.uuid(), 0) + 1) * this.critThreshold()));
            }

            this.evaluate(p);
         }
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void afterHit(EntityDamageByEntityEvent e) {
      Player a = PvpDamageTracker.attacker(e.getDamager());
      if (a != null && e.getEntity() instanceof Player) {
         Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (a.isOnline()) {
               this.evaluate(a);
            }
         });
      }
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onKill(PlayerDeathEvent e) {
      Player k = e.getEntity().getKiller();
      if (k != null && !k.equals(e.getEntity()) && this.plugin.game().state().running() && this.plugin.game().isAlive(k.getUniqueId())) {
         this.killCount.merge(k.getUniqueId(), 1, Integer::sum);
         Bukkit.getScheduler().runTask(this.plugin, () -> {
            if (k.isOnline()) {
               this.evaluate(k);
            }
         });
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void forceCrit(EntityDamageByEntityEvent e) {
      if (!this.criticalsOn() || !(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity)) {
         return;
      }

      if (this.hasCrits(p.getUniqueId()) && melee(p.getInventory().getItemInMainHand()) && !e.isCritical()) {
         e.setDamage(e.getDamage() * 1.5);
         p.getWorld().spawnParticle(Particle.CRIT, e.getEntity().getLocation().add(0.0, 1.0, 0.0), 8, 0.25, 0.35, 0.25, 0.05);
         p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
      }
   }

   /** Saca el corazón extra (al terminar la partida o al apagar el escenario). */
   private void removeHearts() {
      for (Player p : Bukkit.getOnlinePlayers()) {
         AttributeInstance max = p.getAttribute(Attribute.MAX_HEALTH);
         if (max != null && max.getModifier(HEART_KEY) != null) {
            max.removeModifier(HEART_KEY);
            if (p.getHealth() > max.getValue()) {
               p.setHealth(max.getValue());
            }
         }
      }
   }

   @Override
   public void onDisable() {
      this.removeHearts();
   }

   @Override
   public void reset() {
      this.removeHearts();
      this.sharp.clear();
      this.prot.clear();
      this.heart.clear();
      this.critSteps.clear();
      this.critUntil.clear();
      this.appleSteps.clear();
      this.strengthSteps.clear();
      this.killCount.clear();
   }
}
