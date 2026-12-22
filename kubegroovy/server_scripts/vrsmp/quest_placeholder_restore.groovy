// VR SMP: turn FTB Quests "Missing Item" placeholders back into the real item.
//
// When a quest reward is an item from a mod the server doesn't have, FTB Quests gives the player its
// placeholder item (ftbquests:missing_item) instead. It remembers the real item and its data, but FTB
// Quests only repairs placeholders inside the quest files, never ones already in inventories or chests.
// On 0.0.3 that happened to Patchouli guide books and Wither Skeleton Tweaks fragments. Both mods are
// in the pack from 0.0.5, so this swaps each placeholder for the real item: in players' inventories
// (once a second) and in any container a player opens (chests, barrels, backpacks, ender chest).
// Placeholders for mods that still aren't installed are left as they are.
package server_scripts.vrsmp

import dev.ftb.mods.ftbquests.item.MissingItem
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent

// A script error must never crash the server: log it (rate-limited) and let the game carry on.
def errors = 0
def safely = { String where, body ->
  try {
    body()
  } catch (e) {
    errors++
    if (errors <= 5 || errors % 500 == 0) console.log("[placeholders] error in " + where + " (#" + errors + "), ignored: " + e)
  }
}

// Returns the real item for a placeholder whose mod is now installed, otherwise null.
def realItem = { stack, provider ->
  if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof MissingItem)) return null
  def real = MissingItem.maybeRestoreItem(stack, provider)
  if (real == null || real.isEmpty() || real.getItem() instanceof MissingItem) return null
  return real
}

def report = { player, real, where ->
  console.log("[placeholders] restored " + real.getCount() + "x " + real.getItem() + " (" + real.getHoverName().getString() + ") for " + player.getName().getString() + " in " + where)
}

$NativeEvents.onEvent(PlayerTickEvent.Post, (event) -> safely("inventory") {
  def p = event.entity
  if (p.level().isClientSide() || p.tickCount % 20 != 0) return
  def inv = p.getInventory()
  boolean changed = false
  for (int i = 0; i < inv.getContainerSize(); i++) {
    def real = realItem(inv.getItem(i), p.registryAccess())
    if (real != null) {
      inv.setItem(i, real)
      report(p, real, "inventory")
      changed = true
    }
  }
  if (changed) inv.setChanged()
})

$NativeEvents.onEvent(PlayerContainerEvent.Open, (event) -> safely("container") {
  def p = event.getEntity()
  def menu = event.getContainer()
  for (int i = 0; i < menu.slots.size(); i++) {
    def slot = menu.getSlot(i)
    def real = realItem(slot.getItem(), p.registryAccess())
    if (real != null) {
      slot.set(real)
      slot.setChanged()
      report(p, real, menu.getClass().getSimpleName())
    }
  }
})
