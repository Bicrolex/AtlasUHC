package com.roccolanciotti.uhc.game;

public enum GameState {
   LOBBY,
   SCATTERING,
   FROZEN,
   GRACE,
   PVP,
   MEETUP,
   FINISHED;

   public boolean running() {
      return this == SCATTERING || this == FROZEN || this == GRACE || this == PVP || this == MEETUP;
   }

   public boolean playing() {
      return this == GRACE || this == PVP || this == MEETUP;
   }

   public boolean pvpEnabled() {
      return this == PVP || this == MEETUP;
   }
}
