// VR SMP: make items stack again after deaths.
//
// The Inventory Restore mod tags every item a player drops on death with
// custom_data {InventoryRestoreDeathSlot: <slot>} so it can put it back in the same slot. It only removes
// that tag when the item is picked up off the ground. Items taken out of a Gravestone grave keep it, so
// they stop stacking with normal items (and with each other). This removes the leftover tag from items in
// players' inventories (once a second) and in any container a player opens. Other custom data is kept.
// Harmless if Inventory Restore is removed later.
package server_scripts.vrsmp

import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.component.CustomData
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent

def KEY = "InventoryRestoreDeathSlot"

// A script error must never crash the server: log it (rate-limited) and let the game carry on.
def errors = 0
def safely = { String where, body ->
  try {
    body()
  } catch (e) {
    errors++
    if (errors <= 5 || errors % 500 == 0) console.log("[deathtags] error in " + where + " (#" + errors + "), ignored: " + e)
  }
}

// Removes the death-slot tag from one stack. Returns true if the stack changed.
def clean = { stack ->
  if (stack == null || stack.isEmpty()) return false
  def cd = stack.get(DataComponents.CUSTOM_DATA)
  if (cd == null) return false
  def tag = cd.copyTag()
  if (!tag.contains(KEY)) return false
  tag.remove(KEY)
  if (tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA)
  else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag))
  return true
}

$NativeEvents.onEvent(PlayerTickEvent.Post, (event) -> safely("inventory") {
  def p = event.entity
  if (p.level().isClientSide() || p.tickCount % 20 != 0) return
  def inv = p.getInventory()
  boolean changed = false
  for (int i = 0; i < inv.getContainerSize(); i++) {
    if (clean(inv.getItem(i))) changed = true
  }
  if (changed) inv.setChanged()
})

$NativeEvents.onEvent(PlayerContainerEvent.Open, (event) -> safely("container") {
  def menu = event.getContainer()
  for (int i = 0; i < menu.slots.size(); i++) {
    def slot = menu.getSlot(i)
    if (clean(slot.getItem())) slot.setChanged()
  }
})
