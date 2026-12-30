package mekanism.coremod;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.CodeSource;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import cpw.mods.fml.relauncher.FMLRelaunchLog;
import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.LaunchClassLoader;

/**
 * Makes sure that a class of {@code mekanism.api} comes from the Mekanism Community Edition jar when another jar
 * carries its own, older copy of it.
 *
 * <p>Some mods put a private copy of the Mekanism API into their own jar (NuclearCraft does, and the copy is old).
 * The launch class loader takes a class from the first jar on its class path that has it. A coremod jar such as
 * NuclearCraft's reaches the class path before an ordinary mod jar, so some classes of the API came from the old copy
 * and the rest from ours. Mekanism then ran against a half old, half new API and stopped during pre-initialization,
 * for example with {@code NoSuchFieldError: METHANE_BURN_TIME} in {@code CommonProxy.loadConfiguration}.
 *
 * <p>The class path order is the first thing that fixes this: Core.jar and ALL.jar are coremods themselves
 * ({@code FMLCorePlugin} in the manifest), and FML puts coremod jars on the class path sorted by file name.
 * This transformer is the second line of defence for a jar that comes before ours anyway.
 *
 * <p>Two rules keep it from doing harm. The class loader hands the bytes of a class through all registered
 * transformers in turn, and Forge's own transformers change classes of {@code mekanism.api} on the way: they give every
 * event class its listener list, and they rewrite every class once more. So:
 * <ol>
 * <li>{@link MekanismCorePlugin} asks FML to register this transformer before every other one, so that it sees a
 * class exactly as the class path offers it.</li>
 * <li>The bytes are only swapped when the class path offers another jar's copy and nothing has changed those bytes yet.
 * A class that something else has already changed is left alone, and when our own copy is the one on offer
 * nothing is touched at all.</li>
 * </ol>
 * Version 4 had neither rule. It replaced every class whose bytes differed from our jar, which threw away
 * Forge's work: the events of {@code mekanism.api} lost their listener lists, a handler for one of them was called
 * with every event posted on the Forge bus, and the game stopped with a ClassCastException.
 *
 * <p>Whatever goes wrong here must not stop a class from loading: any failure is logged once and the class is
 * returned as it came in.
 *
 * <p>This class is loaded by the launch class loader before Minecraft exists. It must not refer to Minecraft
 * or to any other {@code mekanism} class.
 */
public class MekanismApiTransformer implements IClassTransformer {
    /** Only the public API is served from our own jar. */
    private static final String API_PACKAGE = "mekanism.api.";
    /** A class of the API that every copy of it has; used to list the jars that carry a copy. */
    private static final String API_MARKER = "mekanism/api/MekanismAPI.class";
    /** How many classes of each kind are named in the log; the rest is only mentioned. */
    private static final int MAX_LOGGED = 5;

    /** The jar this coremod was loaded from. Set by {@link MekanismCorePlugin#injectData}. */
    private static volatile File ownJarFile;

    private final Object lock = new Object();
    // The fields below are guarded by lock. Nothing is logged while holding it: logging can load classes.
    private ZipFile ownJar;
    private boolean ownJarResolved;
    private boolean failureReported;
    private int replaced;
    private int kept;

    static void setOwnJar(File file) {
        ownJarFile = file;
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || name == null || !name.startsWith(API_PACKAGE)) {
            return basicClass;
        }
        try {
            byte[] own = readOwnClass(name);
            if (own == null || own.length == 0) {
                // Our jar has no such class (or is unknown): nothing to serve.
                return basicClass;
            }
            byte[] offered = readOfferedClass(name);
            if (offered == null || Arrays.equals(offered, own)) {
                // The class path offers our own copy (or we cannot tell what it offers): hands off. Other
                // transformers may have changed the class already, and that is how it has to stay.
                return basicClass;
            }
            if (!Arrays.equals(offered, basicClass)) {
                // Another jar's copy is on offer, but an earlier transformer has already changed it. Replacing it now
                // would throw that work away, so it stays as it is.
                reportKept(name);
                return basicClass;
            }
            reportReplacement(name);
            return own;
        } catch (Throwable t) {
            reportFailure(t);
            return basicClass;
        }
    }

    /** The bytes of the class from our own jar, or null when our jar is unknown or does not have the class. */
    private byte[] readOwnClass(String name) throws IOException {
        ZipFile jar = openOwnJar();
        if (jar == null) {
            return null;
        }
        ZipEntry entry = jar.getEntry(name.replace('.', '/') + ".class");
        if (entry == null) {
            return null;
        }
        InputStream in = jar.getInputStream(entry);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    /**
     * The bytes of the class from the first jar on the class path that has it, as the class loader read them before
     * any transformer ran; null when that cannot be told.
     */
    private static byte[] readOfferedClass(String name) throws IOException {
        ClassLoader loader = MekanismApiTransformer.class.getClassLoader();
        return loader instanceof LaunchClassLoader ? ((LaunchClassLoader) loader).getClassBytes(name) : null;
    }

    /** Opens our own jar on first use and keeps it open; returns null when it cannot be found. */
    private ZipFile openOwnJar() throws IOException {
        File file;
        ZipFile jar;
        synchronized (lock) {
            if (ownJarResolved) {
                return ownJar;
            }
            ownJarResolved = true;
            file = ownJarFile != null ? ownJarFile : locateByCodeSource();
            if (file != null && file.isFile()) {
                ownJar = new ZipFile(file);
            }
            jar = ownJar;
        }
        if (jar == null) {
            info("Cannot find the Mekanism jar (%s); copies of the Mekanism API in other jars are left alone", file);
        }
        return jar;
    }

    /** Where this class itself was loaded from; used only when FML did not tell us the jar. */
    private static File locateByCodeSource() {
        try {
            CodeSource source = MekanismApiTransformer.class.getProtectionDomain().getCodeSource();
            URL url = source == null ? null : source.getLocation();
            if (url != null && "file".equals(url.getProtocol())) {
                return new File(url.toURI());
            }
        } catch (Exception e) {
            // Not a plain file URL: the caller treats this as "unknown".
        }
        return null;
    }

    /**
     * The jars that carry a copy of the Mekanism API, in the order the class loader looks at them, for the log.
     * The first one is where the classes come from unless this transformer replaces them.
     */
    static String describeApiCopies() {
        try {
            ClassLoader loader = MekanismApiTransformer.class.getClassLoader();
            if (loader == null) {
                return "unknown";
            }
            Enumeration<URL> copies = loader.getResources(API_MARKER);
            StringBuilder result = new StringBuilder();
            int count = 0;
            while (copies.hasMoreElements()) {
                if (count++ > 0) {
                    result.append(", ");
                }
                result.append(shortName(copies.nextElement()));
            }
            return count == 0 ? "none" : result.toString();
        } catch (Throwable t) {
            return "unknown (" + t + ")";
        }
    }

    /** The name of the jar (or directory) a resource URL points into. */
    private static String shortName(URL url) {
        String text = String.valueOf(url);
        int bang = text.indexOf("!/");
        if (bang >= 0) {
            text = text.substring(0, bang);
        } else if (text.endsWith(API_MARKER)) {
            text = text.substring(0, text.length() - API_MARKER.length());
        }
        while (text.endsWith("/")) {
            text = text.substring(0, text.length() - 1);
        }
        return text.substring(text.lastIndexOf('/') + 1);
    }

    private void reportReplacement(String name) {
        int count;
        synchronized (lock) {
            count = ++replaced;
        }
        if (count == 1) {
            info("Another jar on the class path carries its own copy of the Mekanism API. The copy from Mekanism "
                    + "Community Edition is used instead. First class: %s (the class path offered it from %s)",
                    name, offeredBy(name));
        } else if (count <= MAX_LOGGED) {
            info("Mekanism API class %s: using the copy from Mekanism Community Edition (the class path offered "
                    + "it from %s)", name, offeredBy(name));
        } else if (count == MAX_LOGGED + 1) {
            info("More Mekanism API classes were replaced the same way; they are not listed");
        }
    }

    private void reportKept(String name) {
        int count;
        synchronized (lock) {
            count = ++kept;
        }
        if (count <= MAX_LOGGED) {
            warn("Another jar offers its own copy of the Mekanism API class %s ahead of the Mekanism jar (%s), but "
                    + "something has already changed that copy, so it is used as it is. Mekanism may stop with "
                    + "NoSuchFieldError or NoSuchMethodError", name, offeredBy(name));
        } else if (count == MAX_LOGGED + 1) {
            warn("More Mekanism API classes are used as another jar offers them; they are not listed");
        }
    }

    /** The URL the class path would have loaded the class from, for the log. */
    private static String offeredBy(String name) {
        try {
            ClassLoader loader = MekanismApiTransformer.class.getClassLoader();
            URL url = loader == null ? null : loader.getResource(name.replace('.', '/') + ".class");
            return url == null ? "unknown" : url.toString();
        } catch (Throwable t) {
            return "unknown";
        }
    }

    private void reportFailure(Throwable t) {
        synchronized (lock) {
            if (failureReported) {
                return;
            }
            failureReported = true;
        }
        warn("Could not read Mekanism API classes from the Mekanism jar, so other copies of them are left alone: %s",
                t);
    }

    static void info(String format, Object... args) {
        try {
            FMLRelaunchLog.info(format, args);
        } catch (Throwable ignored) {
            // Logging must never get in the way of class loading.
        }
    }

    static void warn(String format, Object... args) {
        try {
            FMLRelaunchLog.warning(format, args);
        } catch (Throwable ignored) {
            // Logging must never get in the way of class loading.
        }
    }
}
