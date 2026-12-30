package mekanism.coremod;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.CodeSource;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import cpw.mods.fml.relauncher.FMLRelaunchLog;
import net.minecraft.launchwrapper.IClassTransformer;

/**
 * Makes sure every {@code mekanism.api.*} class is the one from the Mekanism Community Edition jar.
 *
 * <p>Some mods carry a private copy of the Mekanism API inside their own jar (NuclearCraft does, and the copy is
 * old). If such a jar reaches the launch class loader before ours, its classes win for every name both jars
 * contain, while classes that only our jar has still come from us. Mekanism then runs against a half old, half
 * new API and stops during pre-initialization, for example with
 * {@code NoSuchFieldError: METHANE_BURN_TIME} in {@code CommonProxy.loadConfiguration}.
 *
 * <p>This transformer runs for each class the launch class loader defines. For a {@code mekanism.api.*} class it
 * reads the same class from our own jar and, when the bytes differ from what the class path offered, returns ours.
 * Classes outside {@code mekanism.api} and classes our jar does not contain are returned untouched.
 *
 * <p>Whatever goes wrong here must not stop a class from loading: any failure is logged once and the class
 * is returned as it came in.
 *
 * <p>This class is loaded by the launch class loader before Minecraft exists. It must not refer to Minecraft
 * or to any other {@code mekanism} class.
 */
public class MekanismApiTransformer implements IClassTransformer {
    /** Only the public API is served from our own jar. */
    private static final String API_PACKAGE = "mekanism.api.";
    /** How many replaced classes are named in the log; the rest is only counted. */
    private static final int MAX_LOGGED = 5;

    /** The jar this coremod was loaded from. Set by {@link MekanismCorePlugin#injectData}. */
    private static volatile File ownJarFile;

    private final Object lock = new Object();
    // The fields below are guarded by lock. Nothing is logged while holding it: logging can load classes.
    private ZipFile ownJar;
    private boolean ownJarResolved;
    private boolean failureReported;
    private int replaced;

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
            if (own == null || own.length == 0 || Arrays.equals(own, basicClass)) {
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
