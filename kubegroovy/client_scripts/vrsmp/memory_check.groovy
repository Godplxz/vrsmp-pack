// VR SMP: warn players whose game has less than 6 GB of memory.
//
// The modpack is set to 6 GB (Prism instance settings, CurseForge recommended RAM), but players can
// lower it by hand and the auto-updater can't change it back. With less memory the game stutters and
// crashes with out-of-memory errors. So on each launch, once the title screen is up, this script reads
// the game's maximum memory and, if it is under 6 GB, shows a pop-up explaining how to raise it.
// Players with 6 GB or more never see anything.
//
// KubeGroovy's sandbox blocks java.lang.Runtime, so the maximum is read from Minecraft's own system
// report ("Memory: ... up to <N> bytes"), the same line crash reports show.
package client_scripts.vrsmp

import net.minecraft.SystemReport
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.AlertScreen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.network.chat.Component
import net.neoforged.neoforge.client.event.ClientTickEvent

def NEEDED_MIB = 6144
def LIMIT_MIB = 5888  // a little under 6144 so a 6 GB setting always passes

def maxMemoryMiB = {
  String report = new SystemReport().toLineSeparatedString()
  int i = report.indexOf("up to ")
  if (i < 0) return -1L
  int j = report.indexOf(" bytes", i)
  if (j < 0) return -1L
  return Long.parseLong(report.substring(i + 6, j).trim()).intdiv(1048576L)
}

def done = false
$NativeEvents.onEvent(ClientTickEvent.Post, (event) -> {
  if (done) return
  def mc = Minecraft.getInstance()
  // Wait until loading has finished and the title screen is showing.
  if (mc.getOverlay() != null || !(mc.screen instanceof TitleScreen)) return
  done = true
  // A script error must never crash the game: log it and carry on.
  try {
    long mib = maxMemoryMiB()
    if (mib < 0) {
      console.log("[memory] could not read the game's maximum memory, no check done")
      return
    }
    if (mib >= LIMIT_MIB) {
      console.log("[memory] maximum memory " + mib + " MiB, OK")
      return
    }
    console.log("[memory] maximum memory " + mib + " MiB is under " + NEEDED_MIB + " MiB, showing the warning")
    String gb = String.format("%.1f", mib / 1024.0)
    def back = mc.screen
    def title = Component.literal("VR SMP needs 6 GB of memory")
    def message = Component.literal(
      "Your game only has " + gb + " GB. With less than 6 GB the modpack stutters and can crash " +
      "with an out-of-memory error.\n\n" +
      "Prism Launcher: close the game, select the VR SMP instance, click Edit > Settings > Java, " +
      "tick Memory and set Maximum memory allocation to 6144 MiB.\n\n" +
      "CurseForge app: Profile Options > Allocated Memory: 6 GB (6144 MB).")
    def goBack = () -> {
      try {
        mc.setScreen(back)
      } catch (e2) {
        console.log("[memory] could not return to the title screen: " + e2)
      }
    }
    mc.setScreen(new AlertScreen(goBack, title, message, Component.literal("OK"), true))
    console.log("[memory] warning shown: " + (mc.screen instanceof AlertScreen))
  } catch (e) {
    console.log("[memory] check failed, ignored: " + e)
  }
})
