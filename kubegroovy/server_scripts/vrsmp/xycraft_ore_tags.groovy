// VR SMP: per-colour xychorium ore tags for XyCraft World.
//
// ATM11's recipe scripts (EnderIO SAG mill, Integrated Dynamics squeezer) use c:ores/xychorium_<colour>,
// but XyCraft World for 26.1 only tags all colours together as c:ores/xychorium. Adding the per-colour
// tags lets those recipes work as written.
// requires xycraft_world
package server_scripts.vrsmp

def colours = ["light", "dark", "red", "green", "blue"]
def bases = ["stone", "deepslate", "kivi"]

$ServerEvents.tags("item", (event) -> {
  colours.each { colour ->
    bases.each { base -> event.add("c:ores/xychorium_" + colour, "xycraft_world:xychorium_ore_" + base + "_" + colour) }
  }
})

$ServerEvents.tags("block", (event) -> {
  colours.each { colour ->
    bases.each { base -> event.add("c:ores/xychorium_" + colour, "xycraft_world:xychorium_ore_" + base + "_" + colour) }
  }
})
