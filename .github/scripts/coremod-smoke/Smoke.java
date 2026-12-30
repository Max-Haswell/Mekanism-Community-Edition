import java.io.File;
import java.lang.annotation.Annotation;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * Smoke test for the Mekanism coremod (mekanism.coremod), run by CI against the jars it has just built.
 *
 * <p>The game cannot be started in CI, so this reproduces two of its crashes instead, with the real launchwrapper
 * LaunchClassLoader. Both jars go onto it, and the coremod is started the way FML starts it
 * (CoreModManager.loadCoreMod and FMLPluginWrapper.injectIntoClassLoader).
 *
 * <p>Crash 1 (Mekanism 1.0.0 "v3"). NuclearCraft 1.9.269 carries an older copy of the Mekanism API in its own jar.
 * That jar is a coremod itself, so FML puts it on the launch class loader before the Mekanism jar, and the class loader
 * takes the first copy of a class it finds. Mekanism then reads MekanismConfig.general.METHANE_BURN_TIME from the older
 * class, which does not have it (NoSuchFieldError in CommonProxy.loadConfiguration). Here the "other mod" jar is a
 * small jar with the same kind of older MekanismConfig, and the Mekanism jar is the one the build produced.
 *
 * <p>Crash 2 ("v4"). The first version of the coremod replaced every class of mekanism.api whose bytes differed from
 * the bytes in the Mekanism jar. Transformers that ran before it (Forge's, which give every event class its listener
 * list) had changed those bytes, so their work was thrown away, and a handler for one event was called with every
 * event on the Forge bus (ClassCastException: TextureStitchEvent$Pre cannot be cast to BoxBlacklistEvent). The
 * transformers of Forge are played here by smoke.MarkTransformer, which marks the classes it sees: a class that has
 * kept its mark has not had the work of earlier transformers thrown away.
 */
public final class Smoke {
    private static final String PLUGIN = "mekanism.coremod.MekanismCorePlugin";
    private static final String TRANSFORMER = "mekanism.coremod.MekanismApiTransformer";
    private static final String MARKER = "smoke.MarkTransformer";
    private static final String GENERAL = "mekanism.api.MekanismConfig$general";
    private static final String PROBE = "mekanism.api.Probe";

    private static int failures;

    private interface Body {
        void run() throws Exception;
    }

    private Smoke() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 6) {
            System.err.println("usage: Smoke <Mekanism jar> <other mod jar> <FML stubs dir> <own probe jar> "
                    + "<support dir> <scratch dir>");
            System.exit(2);
        }
        final File mekanism = new File(args[0]).getAbsoluteFile();
        final File other = new File(args[1]).getAbsoluteFile();
        final File stubs = new File(args[2]).getAbsoluteFile();
        final File own = new File(args[3]).getAbsoluteFile();
        final File support = new File(args[4]).getAbsoluteFile();
        final File notAJar = new File(args[5], "not-a-jar.jar").getAbsoluteFile();
        final File missing = new File(args[5], "missing.jar").getAbsoluteFile();
        Files.write(notAJar.toPath(), "this is not a zip file".getBytes(StandardCharsets.UTF_8));

        System.out.println("Mekanism jar under test: " + mekanism.getName());
        System.out.println("Launch class loader from: "
                + new File(LaunchClassLoader.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getName());

        scenario("Crash 1, reproduced: without the coremod the older API wins", () -> {
            LaunchClassLoader loader = loader(other, stubs, mekanism);
            check("MekanismConfig$general comes from the older copy and has no METHANE_BURN_TIME",
                    !hasField(load(loader, GENERAL), "METHANE_BURN_TIME"));
        });

        scenario("Crash 1, fixed: with the coremod, started the way FML starts it; the other jar is first", () -> {
            LaunchClassLoader loader = loader(other, stubs, mekanism);
            Object plugin = install(loader, location(mekanism));
            Class<?> type = plugin.getClass();
            Object name = annotationValue(type, "Name");
            Object mcVersion = annotationValue(type, "MCVersion");
            Object exclusions = annotationValue(type, "TransformerExclusions");
            Object index = annotationValue(type, "SortingIndex");
            check("the plugin has a name", name instanceof String && !((String) name).isEmpty());
            check("the plugin asks for Minecraft 1.7.10", "1.7.10".equals(mcVersion));
            check("the plugin keeps mekanism.coremod out of class transformation",
                    exclusions instanceof String[] && Arrays.asList((String[]) exclusions).contains("mekanism.coremod"));
            check("the plugin sorts before the plugins of FML and Forge (their sorting index is 0), so that its "
                    + "transformer is registered first", index instanceof Integer && ((Integer) index) < 0);
            check("the plugin registers the API transformer",
                    Arrays.equals((String[]) type.getMethod("getASMTransformerClass").invoke(plugin),
                            new String[] {TRANSFORMER}));
            check("the plugin has no mod container, setup class or access transformer",
                    type.getMethod("getModContainerClass").invoke(plugin) == null
                            && type.getMethod("getSetupClass").invoke(plugin) == null
                            && type.getMethod("getAccessTransformerClass").invoke(plugin) == null);
            check("MekanismConfig$general is the Mekanism copy and has METHANE_BURN_TIME",
                    hasField(load(loader, GENERAL), "METHANE_BURN_TIME"));
            check("a class outside mekanism.api (mekanism.common.Mekanism) is left alone",
                    "shadow".equals(who(load(loader, "mekanism.common.Mekanism"))));
        });

        scenario("With the coremod; the Mekanism jar is first on the class path (nothing to replace)", () -> {
            LaunchClassLoader loader = loader(mekanism, stubs, other);
            install(loader, location(mekanism));
            check("MekanismConfig$general has METHANE_BURN_TIME", hasField(load(loader, GENERAL), "METHANE_BURN_TIME"));
        });

        scenario("With the coremod; FML does not tell the jar (it is found from the plugin's own code source)", () -> {
            LaunchClassLoader loader = loader(other, stubs, mekanism);
            install(loader, Collections.<String, Object>emptyMap());
            check("MekanismConfig$general has METHANE_BURN_TIME", hasField(load(loader, GENERAL), "METHANE_BURN_TIME"));
        });

        scenario("Another jar is first; the coremod is registered first, so later transformers work on its copy", () -> {
            LaunchClassLoader loader = loader(other, own, support, stubs, mekanism);
            install(loader, location(own));
            loader.registerTransformer(MARKER);
            System.out.println("    transformer order: " + order(loader));
            Class<?> probe = load(loader, PROBE);
            check("mekanism.api.Probe comes from the Mekanism jar", "own".equals(who(probe)));
            check("a transformer registered after the coremod has worked on that copy", "done".equals(mark(probe)));
            check("mekanism.api.OldOnly, which the Mekanism jar lacks, stays as the class path offered it",
                    "shadow".equals(who(load(loader, "mekanism.api.OldOnly"))));
            check("mekanism.common.Mekanism is left alone", "shadow".equals(who(load(loader, "mekanism.common.Mekanism"))));
        });

        scenario("Crash 2, fixed: our jar is first, and an earlier transformer has changed the class", () -> {
            LaunchClassLoader loader = loader(own, other, support, stubs, mekanism);
            loader.registerTransformer(MARKER);
            install(loader, location(own));
            System.out.println("    transformer order: " + order(loader));
            Class<?> probe = load(loader, PROBE);
            check("mekanism.api.Probe is the Mekanism copy", "own".equals(who(probe)));
            check("the change the earlier transformer made is still there (it was thrown away in v4)",
                    "done".equals(mark(probe)));
        });

        scenario("Another jar is first, and an earlier transformer has already changed its copy", () -> {
            LaunchClassLoader loader = loader(other, own, support, stubs, mekanism);
            loader.registerTransformer(MARKER);
            install(loader, location(own));
            System.out.println("    transformer order: " + order(loader));
            Class<?> probe = load(loader, PROBE);
            check("mekanism.api.Probe is left as the other jar offered it, with the earlier change",
                    "shadow".equals(who(probe)) && "done".equals(mark(probe)));
        });

        scenario("With the coremod; the jar it is given does not exist (class loading must not break)", () -> {
            LaunchClassLoader loader = loader(other, stubs, mekanism);
            install(loader, location(missing));
            check("mekanism.api.Probe is loaded as offered", "shadow".equals(who(load(loader, PROBE))));
            check("mekanism.api.OldOnly is loaded as offered", "shadow".equals(who(load(loader, "mekanism.api.OldOnly"))));
        });

        scenario("With the coremod; the jar it is given is not a zip file (class loading must not break)", () -> {
            LaunchClassLoader loader = loader(other, stubs, mekanism);
            install(loader, location(notAJar));
            check("mekanism.api.Probe is loaded as offered", "shadow".equals(who(load(loader, PROBE))));
            check("mekanism.api.OldOnly is loaded as offered", "shadow".equals(who(load(loader, "mekanism.api.OldOnly"))));
        });

        System.out.println();
        if (failures == 0) {
            System.out.println("Coremod smoke test passed.");
        } else {
            System.out.println("Coremod smoke test FAILED: " + failures + " problem(s).");
        }
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void scenario(String title, Body body) {
        System.out.println();
        System.out.println("== " + title);
        try {
            body.run();
        } catch (Throwable t) {
            failures++;
            System.out.println("FAIL  unexpected " + t);
            t.printStackTrace(System.out);
        }
    }

    private static void check(String what, boolean ok) {
        if (!ok) {
            failures++;
        }
        System.out.println((ok ? "OK    " : "FAIL  ") + what);
    }

    /** A new launch class loader over the given jars and directories, in this order. */
    private static LaunchClassLoader loader(File... entries) throws Exception {
        URL[] urls = new URL[entries.length];
        for (int i = 0; i < entries.length; i++) {
            urls[i] = entries[i].toURI().toURL();
        }
        return new LaunchClassLoader(urls);
    }

    private static Map<String, Object> location(File jar) {
        return Collections.<String, Object>singletonMap("coremodLocation", jar);
    }

    /** The registered transformers in the order they run, for the log. */
    private static String order(LaunchClassLoader loader) {
        StringBuilder result = new StringBuilder();
        for (IClassTransformer transformer : loader.getTransformers()) {
            if (result.length() > 0) {
                result.append(" -> ");
            }
            result.append(transformer.getClass().getSimpleName());
        }
        return result.length() == 0 ? "(none)" : result.toString();
    }

    /**
     * Does what FML does for a coremod jar: CoreModManager.loadCoreMod (exclude and load the plugin class, read its
     * annotations) and FMLPluginWrapper.injectIntoClassLoader (register the transformers, then injectData).
     */
    private static Object install(LaunchClassLoader loader, Map<String, Object> data) throws Exception {
        loader.addTransformerExclusion(PLUGIN);
        Class<?> type = Class.forName(PLUGIN, true, loader);
        Object exclusions = annotationValue(type, "TransformerExclusions");
        if (exclusions instanceof String[]) {
            for (String exclusion : (String[]) exclusions) {
                loader.addTransformerExclusion(exclusion);
            }
        }
        Object plugin = type.getDeclaredConstructor().newInstance();
        for (String transformer : (String[]) type.getMethod("getASMTransformerClass").invoke(plugin)) {
            loader.registerTransformer(transformer);
        }
        type.getMethod("injectData", Map.class).invoke(plugin, data);
        return plugin;
    }

    /** The value() of the annotation with this simple name; the annotations come from the loader under test. */
    private static Object annotationValue(Class<?> type, String simpleName) throws Exception {
        for (Annotation annotation : type.getAnnotations()) {
            if (annotation.annotationType().getSimpleName().equals(simpleName)) {
                return annotation.annotationType().getMethod("value").invoke(annotation);
            }
        }
        return null;
    }

    /** Loads without initializing, like the class loading that happens while Mekanism's classes link up. */
    private static Class<?> load(LaunchClassLoader loader, String name) throws Exception {
        return Class.forName(name, false, loader);
    }

    private static boolean hasField(Class<?> type, String field) {
        try {
            type.getField(field);
            return true;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }

    /** Which jar a probe class comes from. */
    private static String who(Class<?> type) throws Exception {
        return (String) type.getField("WHO").get(null);
    }

    /** "done" when smoke.MarkTransformer has worked on the class, "todo" when it has not. */
    private static String mark(Class<?> type) throws Exception {
        String value = (String) type.getField("MARK").get(null);
        return value.contains("-done@") ? "done" : value.contains("-todo@") ? "todo" : value;
    }
}
