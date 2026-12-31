package com.roccolanciotti.uhc.listener;

import com.roccolanciotti.uhc.UHCPlugin;
import com.roccolanciotti.uhc.settings.GameSettings;
import com.roccolanciotti.uhc.settings.Options;
import com.roccolanciotti.uhc.util.ItemBuilder;
import io.papermc.paper.event.player.PlayerTradeEvent;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent.Cause;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.RecipeChoice.MaterialChoice;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class RulesListener implements Listener {
   private final UHCPlugin plugin;
   private final NamespacedKey goldenHeadRecipe;

   public RulesListener(UHCPlugin plugin) {
      this.plugin = plugin;
      this.goldenHeadRecipe = new NamespacedKey(plugin, "golden_head");
   }

   private GameSettings s() {
      return this.plugin.game().settings();
   }

   private boolean inGame(World w) {
      return this.plugin.game().state().running() && this.plugin.worlds().isUhcWorld(w);
   }

   /** Textura por defecto de la Golden Head (cabeza dorada). Se puede cambiar en config.yml: golden-heads.texture */
   private static final String GOLDEN_HEAD_TEXTURE = "1e5bf6036386b2eb00fc2e635e575b74e2b5a0c69cbb53691aedfdb6a0c36009";
   private static final java.util.UUID GOLDEN_HEAD_UUID = java.util.UUID.fromString("6f1c2e8a-3b7d-4c55-9a0e-5d2b8f4a1c90");

   private String goldenHeadTexture() {
      String raw = this.plugin.getConfig().getString("golden-heads.texture", GOLDEN_HEAD_TEXTURE).trim();
      if (raw.startsWith("eyJ")) {
         return raw; // ya es el "Value" en base64
      }

      String hash = raw.replaceAll(".*/", "");
      String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
      return java.util.Base64.getEncoder().encodeToString(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
   }

   /** Golden Head: una cabeza de jugador con skin dorada. Se usa con clic derecho. */
   public ItemStack goldenHead() {
      ItemStack head = new ItemBuilder(Material.PLAYER_HEAD)
         .name(this.plugin.messages().item("golden-head.name"))
         .lore(this.plugin.messages().itemLines("golden-head.lore"))
         .tag(this.plugin.goldenHeadKey())
         .build();
      try {
         // Perfil fijo con solo la textura (como /give ...[profile={properties:[...]}]): el juego no lo
         // va a buscar en Mojang, así que siempre se ve con la skin dorada
         head.setData(io.papermc.paper.datacomponent.DataComponentTypes.PROFILE,
            io.papermc.paper.datacomponent.item.ResolvableProfile.resolvableProfile()
               .addProperty(new com.destroystokyo.paper.profile.ProfileProperty("textures", this.goldenHeadTexture()))
               .build());
      } catch (Throwable t) {
         this.plugin.getLogger().warning("No se pudo poner la skin de la Golden Head: " + t.getMessage());
      }

      return head;
   }

   /** Efectos de la Golden Head (configurables en el scenario Golden Heads). */
   public void applyGoldenHead(Player p) {
      GameSettings s = this.s();
      int regenTicks = s.integer(Options.GH_REGEN_SECONDS) * 20;
      int regenLevel = s.integer(Options.GH_REGEN_LEVEL);
      int absPoints = s.integer(Options.GH_ABSORPTION_POINTS);
      int absTicks = s.integer(Options.GH_ABSORPTION_SECONDS) * 20;
      Bukkit.getScheduler().runTask(this.plugin, () -> {
         p.removePotionEffect(PotionEffectType.REGENERATION);
         p.removePotionEffect(PotionEffectType.ABSORPTION);
         p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, regenTicks, regenLevel - 1));
         if (absPoints > 0 && absTicks > 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, absTicks, Math.max(0, (int)Math.ceil(absPoints / 4.0) - 1)));
         }
      });
   }

   private final java.util.Map<java.util.UUID, Long> lastHead = new java.util.HashMap<>();

   /** Clic derecho con la Golden Head en la mano: se come al instante (no se puede poner como bloque). */
   @EventHandler(priority = EventPriority.HIGHEST)
   public void onUseHead(org.bukkit.event.player.PlayerInteractEvent e) {
      if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) {
         return;
      }

      ItemStack item = e.getItem();
      if (item == null || item.getType() != Material.PLAYER_HEAD || !ItemBuilder.hasTag(item, this.plugin.goldenHeadKey())) {
         return;
      }

      e.setCancelled(true);
      Player p = e.getPlayer();
      long now = System.currentTimeMillis();
      Long last = this.lastHead.get(p.getUniqueId());
      if (last != null && now - last < 1000L) {
         return;
      }

      this.lastHead.put(p.getUniqueId(), now);
      if (p.getGameMode() != org.bukkit.GameMode.CREATIVE) {
         item.setAmount(item.getAmount() - 1);
      }

      this.applyGoldenHead(p);
      p.getWorld().playSound(p.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_BURP, 1.0F, 1.0F);
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onPlaceHead(org.bukkit.event.block.BlockPlaceEvent e) {
      if (ItemBuilder.hasTag(e.getItemInHand(), this.plugin.goldenHeadKey())) {
         e.setCancelled(true);
      }
   }

   public void registerRecipe() {
      if (Bukkit.getRecipe(this.goldenHeadRecipe) != null) {
         Bukkit.removeRecipe(this.goldenHeadRecipe);
      }

      ShapedRecipe r = new ShapedRecipe(this.goldenHeadRecipe, this.goldenHead());
      r.shape(new String[]{"GGG", "GHG", "GGG"});
      r.setIngredient('G', Material.GOLD_INGOT);
      r.setIngredient('H', new MaterialChoice(Material.PLAYER_HEAD));
      Bukkit.addRecipe(r);
      this.registerMelonRecipe();
   }

   /**
    * Sandía brillante con lingotes de oro (como en UHC clásico) en vez de pepitas.
    * Las dos recetas quedan registradas y onCraft bloquea la que no corresponde según
    * config.yml: recipes.glistering-melon-ingots (true por defecto). Así se puede cambiar en el juego.
    */
   public static final String MELON_KEY = "glistering_melon_ingots";

   private void registerMelonRecipe() {
      NamespacedKey ours = new NamespacedKey(this.plugin, MELON_KEY);
      try {
         if (Bukkit.getRecipe(ours) != null) {
            Bukkit.removeRecipe(ours);
         }

         ShapedRecipe melon = new ShapedRecipe(ours, new ItemStack(Material.GLISTERING_MELON_SLICE));
         melon.shape(new String[]{"GGG", "GMG", "GGG"});
         melon.setIngredient('G', Material.GOLD_INGOT);
         melon.setIngredient('M', Material.MELON_SLICE);
         Bukkit.addRecipe(melon);
      } catch (Throwable ex) {
         this.plugin.getLogger().warning("No se pudo registrar la sandía brillante con lingotes: " + ex.getMessage());
      }
   }

   public boolean melonIngots() {
      return this.plugin.getConfig().getBoolean("recipes.glistering-melon-ingots", true);
   }

   public void setMelonIngots(boolean on) {
      this.plugin.getConfig().set("recipes.glistering-melon-ingots", on);
      // dura solo hasta reiniciar el server (no se guarda en config.yml)
   }

   public void unregisterRecipe() {
      Bukkit.removeRecipe(this.goldenHeadRecipe);
   }

   @EventHandler(
      priority = EventPriority.HIGH
   )
   public void onCraft(PrepareItemCraftEvent e) {
      if (e.getRecipe() instanceof ShapedRecipe shaped && shaped.getKey().equals(this.goldenHeadRecipe) && !this.s().bool(Options.GOLDEN_HEADS)) {
         e.getInventory().setResult(null);
         return;
      }

      // Una Golden Head no sirve como cabeza para craftear otra
      if (e.getRecipe() instanceof ShapedRecipe shaped2 && shaped2.getKey().equals(this.goldenHeadRecipe)) {
         for (ItemStack in : e.getInventory().getMatrix()) {
            if (in != null && ItemBuilder.hasTag(in, this.plugin.goldenHeadKey())) {
               e.getInventory().setResult(null);
               return;
            }
         }
      }

      if (e.getRecipe() instanceof org.bukkit.Keyed keyed) {
         NamespacedKey k = keyed.getKey();
         // Sandía brillante: con lingotes o con pepitas (vanilla), según la opción
         if (e.getRecipe().getResult().getType() == Material.GLISTERING_MELON_SLICE) {
            boolean ours = k.getNamespace().equalsIgnoreCase(this.plugin.getName()) && k.getKey().equals(MELON_KEY);
            if (ours != this.melonIngots()) {
               e.getInventory().setResult(null);
            }
         }

         // Light Anvil activo: el yunque vanilla (3 bloques + 4 lingotes) no se puede craftear
         if (k.getNamespace().equals("minecraft") && k.getKey().equals("anvil")
            && this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("light-anvil")) {
            e.getInventory().setResult(null);
         }

         // Light Anvil: la receta con lingotes solo con el scenario activo
         if (k.getNamespace().equalsIgnoreCase(this.plugin.getName()) && k.getKey().equals("light_anvil")
            && (this.plugin.scenarios() == null || !this.plugin.scenarios().isEnabled("light-anvil"))) {
            e.getInventory().setResult(null);
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onConsume(PlayerItemConsumeEvent e) {
      Player p = e.getPlayer();
      ItemStack item = e.getItem();
      GameSettings s = this.s();
      if (this.inGame(p.getWorld())) {
         if (item.getType() == Material.ENCHANTED_GOLDEN_APPLE && this.plugin.scenarios().isEnabled("notchless") && !this.plugin.scenarios().chicken().isChickenApple(item)) {
            e.setCancelled(true);
            this.plugin.messages().send(p, "rules.notch-disabled");
         } else {
            // Pociones en vanilla (solo el scenario No Fuerza II las limita)
            if (ItemBuilder.hasTag(item, this.plugin.goldenHeadKey())) {
               // Golden Heads viejas (manzana) que queden en algún inventario
               this.applyGoldenHead(p);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onThrow(ProjectileLaunchEvent e) {
      // Pociones arrojadizas y persistentes: vanilla
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEffect(EntityPotionEffectEvent e) {
      PotionEffect effect = e.getNewEffect();
      if (effect != null && e.getEntity() instanceof Player p && this.inGame(p.getWorld())) {
         Cause c = e.getCause();
         boolean fromPotion = c == Cause.POTION_DRINK || c == Cause.POTION_SPLASH || c == Cause.AREA_EFFECT_CLOUD || c == Cause.ARROW;
         if (fromPotion) {
            // Scenario No Fuerza II: no se puede recibir Fuerza II de pociones
            if (effect.getType().equals(PotionEffectType.STRENGTH) && effect.getAmplifier() >= 1 && this.plugin.scenarios().isEnabled("no-strength-2")) {
               e.setCancelled(true);
               this.plugin.messages().send(p, "rules.strength-disabled");
            }
         }
      }
   }

   /** Scenario No Fuerza II: el soporte de pociones no prepara pociones de Fuerza II. */
   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onBrew(org.bukkit.event.inventory.BrewEvent e) {
      if (!this.plugin.scenarios().isEnabled("no-strength-2")) {
         return;
      }

      for (ItemStack result : e.getResults()) {
         if (result != null && result.getItemMeta() instanceof org.bukkit.inventory.meta.PotionMeta pm
            && pm.getBasePotionType() == org.bukkit.potion.PotionType.STRONG_STRENGTH) {
            e.setCancelled(true);
            return;
         }
      }
   }

   private static boolean dropsApples(Material m) {
      return com.roccolanciotti.uhc.util.HudHelper.dropsApples(m);
   }

   /** Hojas que en vanilla ya sueltan manzanas. */
   private static boolean isAppleLeaf(Material m) {
      return m == Material.OAK_LEAVES || m == Material.DARK_OAK_LEAVES;
   }

   /** Apple Rate: manzanas de oro y de Notch desde las hojas. */
   private void dropExtras(org.bukkit.World w, Location at) {
      if (roll(this.s().decimal(Options.GOLDEN_APPLE_RATE))) {
         w.dropItemNaturally(at, new ItemStack(Material.GOLDEN_APPLE));
      }

      if (roll(this.s().decimal(Options.NOTCH_APPLE_RATE))) {
         w.dropItemNaturally(at, new ItemStack(Material.ENCHANTED_GOLDEN_APPLE));
      }
   }

   private static boolean roll(double percent) {
      return ThreadLocalRandom.current().nextDouble() * 100.0 < percent;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onLeavesDrop(BlockDropItemEvent e) {
      if (this.inGame(e.getBlock().getWorld())) {
         Material type = e.getBlockState().getType();
         boolean appleRate = this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("apple-rate");
         double apple = this.s().decimal(Options.APPLE_RATE);
         // Pedernal: con CutClean la grava suelta pedernal siempre
         double flint = this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("cutclean") ? 100.0 : -1.0;
         Location at = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
         if (appleRate && dropsApples(type)) {
            // La tirada de Apple Rate se hace al romper (onBreakApples); acá solo se sacan las manzanas vanilla
            if (apple >= 0.0) {
               e.getItems().removeIf(ix -> ix.getItemStack().getType() == Material.APPLE);
            }
         } else if (flint >= 0.0 && type == Material.GRAVEL) {
            boolean silk = e.getPlayer().getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH);
            if (silk) {
               return;
            }

            for (Item i : e.getItems()) {
               Material t = i.getItemStack().getType();
               if (t == Material.GRAVEL || t == Material.FLINT) {
                  i.setItemStack(new ItemStack(roll(flint) ? Material.FLINT : Material.GRAVEL));
               }
            }
         }
      }
   }

   /**
    * Apple Rate al romper hojas: la tirada se hace siempre en cada hoja rota (antes dependía del
    * evento de drops, que no salta cuando la hoja no suelta nada, así que casi nunca tiraba).
    */
   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onBreakApples(org.bukkit.event.block.BlockBreakEvent e) {
      Block b = e.getBlock();
      Material type = b.getType();
      if (this.plugin.scenarios() == null || !this.plugin.scenarios().isEnabled("apple-rate") || !dropsApples(type) || !this.inGame(b.getWorld())) {
         return;
      }

      if (e.getPlayer().getGameMode() == org.bukkit.GameMode.CREATIVE
         || e.getPlayer().getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH)) {
         return;
      }

      double apple = this.s().decimal(Options.APPLE_RATE);
      Location at = b.getLocation().add(0.5, 0.5, 0.5);
      if (apple >= 0.0 ? roll(apple) : !isAppleLeaf(type) && roll(0.5)) {
         b.getWorld().dropItemNaturally(at, new ItemStack(Material.APPLE));
      }

      this.dropExtras(b.getWorld(), at);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onDecay(LeavesDecayEvent e) {
      Block b = e.getBlock();
      Material leafType = b.getType();
      double apple = this.s().decimal(Options.APPLE_RATE);
      boolean appleRate = this.plugin.scenarios() != null && this.plugin.scenarios().isEnabled("apple-rate");
      if (appleRate && dropsApples(b.getType()) && this.inGame(b.getWorld())) {
         e.setCancelled(true);
         Collection<ItemStack> drops = b.getDrops();
         Location at = b.getLocation().add(0.5, 0.5, 0.5);
         b.setType(Material.AIR);

         for (ItemStack it : drops) {
            if (apple < 0.0 || it.getType() != Material.APPLE) {
               b.getWorld().dropItemNaturally(at, it);
            }
         }

         // (antes usaba el tipo después de volverlo aire: las hojas de roble tiraban doble)
         if (apple >= 0.0 ? roll(apple) : !isAppleLeaf(leafType) && roll(0.5)) {
            b.getWorld().dropItemNaturally(at, new ItemStack(Material.APPLE));
         }

         this.dropExtras(b.getWorld(), at);
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onTradeOpen(PlayerInteractEntityEvent e) {
      if (e.getRightClicked() instanceof AbstractVillager && this.inGame(e.getPlayer().getWorld()) && this.plugin.scenarios().isEnabled("no-trades")) {
         e.setCancelled(true);
         this.plugin.messages().send(e.getPlayer(), "rules.trades-disabled");
      }
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onAcquire(VillagerAcquireTradeEvent e) {
      // Aldeanos en vanilla: sin topes de libros ni precios más caros
      if (false) {
         GameSettings s = this.s();
         MerchantRecipe old = e.getRecipe();
         ItemStack result = old.getResult().clone();
         if (result.getItemMeta() instanceof EnchantmentStorageMeta book) {
            for (Entry<Enchantment, Integer> en : new ArrayList<>(book.getStoredEnchants().entrySet())) {
               int cap = bookCap(s, en.getKey());
               if (cap > 0 && en.getValue() > cap) {
                  book.removeStoredEnchant(en.getKey());
                  book.addStoredEnchant(en.getKey(), cap, true);
               }
            }

            result.setItemMeta(book);
         }

         int increase = s.integer(Options.TRADES_PRICE_INCREASE);
         List<ItemStack> ingredients = new ArrayList<>();

         for (ItemStack ing : old.getIngredients()) {
            ItemStack copy = ing.clone();
            if (increase > 0 && !copy.getType().isAir()) {
               copy.setAmount(Math.min(copy.getMaxStackSize(), (int)Math.ceil(copy.getAmount() * (1.0 + increase / 100.0))));
            }

            ingredients.add(copy);
         }

         MerchantRecipe r = new MerchantRecipe(
            result,
            old.getUses(),
            old.getMaxUses(),
            old.hasExperienceReward(),
            old.getVillagerExperience(),
            old.getPriceMultiplier(),
            old.getDemand(),
            old.getSpecialPrice()
         );
         r.setIngredients(ingredients);
         e.setRecipe(r);
      }
   }

   private static int bookCap(GameSettings s, Enchantment ench) {
      String key = ench.getKey().getKey();

      for (String entry : s.list(Options.TRADES_BOOK_LIMITS)) {
         String[] parts = entry.split(":");
         if (parts.length == 2) {
            String name = parts[0].trim().toLowerCase(Locale.ROOT).replace("minecraft:", "");
            if (name.equals(key)) {
               try {
                  return Integer.parseInt(parts[1].trim());
               } catch (NumberFormatException var8) {
                  return 0;
               }
            }
         }
      }

      return s.integer(Options.TRADES_MAX_BOOK_LEVEL);
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onTrade(PlayerTradeEvent e) {
      if (false) { // XP de tradeos: vanilla
         e.setRewardExp(ThreadLocalRandom.current().nextBoolean());
      }
   }

   public static boolean validEffect(String raw) {
      NamespacedKey k = NamespacedKey.fromString(raw.toLowerCase(Locale.ROOT));
      return k != null && RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT).get(k) != null;
   }
}
