package cpw.mods.fml.relauncher;

/**
 * Stand-in for the Forge Mod Loader logger: the two static methods the Mekanism coremod calls, with the
 * signatures of Forge 1.7.10. The lines show up in the CI log the way they would show up in latest.log.
 */
public class FMLRelaunchLog {
    public static void info(String format, Object... data) {
        System.out.println("    [FML/INFO] " + String.format(format, data));
    }

    public static void warning(String format, Object... data) {
        System.out.println("    [FML/WARN] " + String.format(format, data));
    }
}
