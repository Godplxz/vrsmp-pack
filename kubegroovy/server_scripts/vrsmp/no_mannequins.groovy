package server_scripts.vrsmp

import net.minecraft.world.entity.decoration.Mannequin
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent

// Crash guard. Aether II (alpha.4.2, the newest for 26.1.2) crashes every game that
// draws a Mannequin: its player-data attachment treats the Mannequin as a Player.
// In this pack Mannequins only come from the Friends & Foes Totem of Illusion
// (up to 9 decoys for 30 s) or /summon, so keep them out of the world entirely.
// The totem still triggers; it just makes no decoys. This also removes Mannequins
// that were saved in a chunk before this script existed, when that chunk loads.
$NativeEvents.onEvent(EntityJoinLevelEvent, (event) -> {
  def entity = event.getEntity()
  if (entity instanceof Mannequin && !event.getLevel().isClientSide()) {
    event.setCanceled(true)
    console.log("[mannequin] blocked a mannequin at " + entity.blockPosition().toShortString() +
      " in " + event.getLevel().dimension() + (event.loadedFromDisk() ? " (loaded from disk)" : "") +
      " to stop the Aether II crash")
  }
})
