package com.roccolanciotti.uhc.scenario;

import org.bukkit.Material;

public enum ScenarioCategory {
   ALL("all", Material.NETHER_STAR, "Todos"),
   PVP("pvp", Material.DIAMOND_SWORD, "PvP & Combate"),
   MINING("mining", Material.DIAMOND_PICKAXE, "Minería & Recursos"),
   CHAOS("chaos", Material.TNT, "Dinámicas & Caos"),
   TEAMS("teams", Material.SHIELD, "Equipos"),
   OTHER("other", Material.SKELETON_SKULL, "Muerte & Botín");

   private final String id;
   private final Material icon;
   private final String displayName;

   private ScenarioCategory(String id, Material icon, String displayName) {
      this.id = id;
      this.icon = icon;
      this.displayName = displayName;
   }

   public String id() {
      return this.id;
   }

   public Material icon() {
      return this.icon;
   }

   public String displayName() {
      return this.displayName;
   }
}
