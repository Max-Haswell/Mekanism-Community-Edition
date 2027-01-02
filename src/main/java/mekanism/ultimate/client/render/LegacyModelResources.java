package mekanism.ultimate.client.render;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.CodeSource;
import java.util.Date;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import mekanism.common.Mekanism;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.AbstractResourcePack;
import net.minecraft.client.resources.FallbackResourceManager;
import net.minecraft.client.resources.FileResourcePack;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.util.ResourceLocation;

/**
 * Opens the model files of the legacy JSON block models.
 * <p>
 * The resource manager is asked first, so a resource pack can still replace a
 * model. It can answer "not found" for a file that is inside our own mod file:
 * GTNHLib (and the forks of it in use) refuses assets/&lt;domain&gt;/models/*.json
 * from a jar whose pack.mcmeta says a pack_format below 4 or that has no
 * pack.mcmeta; the game log of v9 showed all 16 models refused this way while
 * the jar contained them. The jars now say pack_format 4 (see build.gradle),
 * and the read below is the safety net for a setup that still refuses: the
 * file is then read from the class path, and if that fails too, straight from
 * the mod file of the domain. The first failure writes what the resource
 * manager, its packs and the mod file report (including the pack.mcmeta of the
 * mod file), a test read of one file of every kind, and what other mods have
 * added to the game's resource classes.
 */
@SideOnly(Side.CLIENT)
final class LegacyModelResources
{
    /** Mods (by part of the id or of the file name) named in the first report. */
    private static final String[] RELATED_MODS = {"gtnhlib", "angelica",
          "hodgepodge", "archaicfix", "falsetweaks", "lwjgl3ify", "unimixins",
          "spongemixins", "mixinbooter", "optifine", "fastcraft", "neodymium",
          "lumi", "mcpatcher", "resourc", "texture"};

    private static boolean diagnosed;
    private static int fallbackReads;

    private LegacyModelResources()
    {
    }

    /** How many files so far could not be read by the resource manager. */
    static int getFallbackReads()
    {
        return fallbackReads;
    }

    static InputStream open(ResourceLocation location) throws IOException
    {
        IOException failure;
        try
        {
            return Minecraft.getMinecraft().getResourceManager()
                  .getResource(location).getInputStream();
        }
        catch (IOException exception)
        {
            failure = exception;
        }
        catch (RuntimeException exception)
        {
            failure = new IOException(exception.toString(), exception);
        }

        String domain = location.getResourceDomain();
        if ("minecraft".equals(domain))
        {
            throw failure;
        }
        String entry = "assets/" + domain + "/" + location.getResourcePath();
        diagnose(location, entry, failure);
        String source = "the class path";
        InputStream stream = fromClassPath(entry);
        if (stream == null)
        {
            source = "the mod file";
            stream = fromJar(domain, entry);
        }
        if (stream == null)
        {
            throw failure;
        }
        fallbackReads++;
        String message = "The resource manager could not read " + location
              + " (" + failure.getMessage() + "); it was read from " + source
              + " instead.";
        if (fallbackReads == 1)
        {
            Mekanism.logger.warn(message);
        }
        else
        {
            // Every stitch logs how many files were read this way.
            Mekanism.logger.debug(message);
        }
        return stream;
    }

    private static InputStream fromClassPath(String entry)
    {
        try
        {
            ClassLoader loader = LegacyModelResources.class.getClassLoader();
            return loader == null ? null
                  : copy(loader.getResourceAsStream(entry));
        }
        catch (IOException exception)
        {
            return null;
        }
        catch (RuntimeException exception)
        {
            return null;
        }
    }

    private static InputStream fromJar(String domain, String entryName)
    {
        File jar = jarFor(domain);
        if (jar == null)
        {
            return null;
        }
        ZipFile zip = null;
        try
        {
            zip = new ZipFile(jar);
            ZipEntry entry = zip.getEntry(entryName);
            return entry == null ? null : copy(zip.getInputStream(entry));
        }
        catch (IOException exception)
        {
            return null;
        }
        finally
        {
            close(zip);
        }
    }

    /** The whole file is read at once, so no handle stays open. */
    private static InputStream copy(InputStream stream) throws IOException
    {
        if (stream == null)
        {
            return null;
        }
        try
        {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count = stream.read(buffer);
            while (count >= 0)
            {
                bytes.write(buffer, 0, count);
                count = stream.read(buffer);
            }
            return new ByteArrayInputStream(bytes.toByteArray());
        }
        finally
        {
            stream.close();
        }
    }

    private static void close(ZipFile zip)
    {
        if (zip != null)
        {
            try
            {
                zip.close();
            }
            catch (IOException exception)
            {
                /* Nothing left to do. */
            }
        }
    }

    /**
     * The file of the mod whose id is the resource domain (the models of
     * MekaSuit and Nuclear are in their own jars when the jars are used one
     * by one), otherwise the file this class was loaded from.
     */
    private static File jarFor(String domain)
    {
        try
        {
            for (ModContainer container : Loader.instance().getActiveModList())
            {
                if (domain.equals(container.getModId().toLowerCase(Locale.ROOT)))
                {
                    File source = container.getSource();
                    if (source != null && source.isFile())
                    {
                        return source;
                    }
                }
            }
        }
        catch (RuntimeException exception)
        {
            /* Use the file this class came from instead. */
        }
        return ownJar();
    }

    private static File ownJar()
    {
        try
        {
            CodeSource source = LegacyModelResources.class.getProtectionDomain()
                  .getCodeSource();
            if (source != null)
            {
                File file = new File(source.getLocation().toURI());
                if (file.isFile())
                {
                    return file;
                }
            }
        }
        catch (Exception exception)
        {
            /* A directory or an unusual class loader: no single file. */
        }
        return null;
    }

    private static void diagnose(ResourceLocation location, String entry,
          IOException failure)
    {
        if (diagnosed)
        {
            return;
        }
        diagnosed = true;
        StringBuilder report = new StringBuilder(
              "Details of the first model file the resource manager could not read:");
        try
        {
            report.append("\n  wanted: ").append(entry);
            report.append("\n  thread: ").append(Thread.currentThread().getName());
            report.append("\n  error: ").append(failure);
            StackTraceElement[] frames = failure.getStackTrace();
            for (int index = 0; index < frames.length && index < 12; index++)
            {
                report.append("\n    at ").append(frames[index]);
            }
            IResourceManager manager =
                  Minecraft.getMinecraft().getResourceManager();
            report.append("\n  resource manager: ")
                  .append(manager.getClass().getName());
            try
            {
                appendPacks(report, manager, location, entry);
            }
            catch (Throwable throwable)
            {
                report.append("\n  packs of the domain: could not be listed: ")
                      .append(throwable);
            }
            appendFiles(report, location.getResourceDomain(), entry);
            appendProbes(report, manager, jarFor(location.getResourceDomain()));
            appendRetry(report, manager, location);
            appendHooks(report);
            appendMods(report);
        }
        catch (Throwable throwable)
        {
            report.append("\n  (the report stops here: ").append(throwable)
                  .append(')');
        }
        Mekanism.logger.warn(report.toString());
    }

    private static void appendPacks(StringBuilder report,
          IResourceManager manager, ResourceLocation location, String entry)
          throws Exception
    {
        if (!(manager instanceof SimpleReloadableResourceManager))
        {
            return;
        }
        Field domainsField = ReflectionHelper.findField(
              SimpleReloadableResourceManager.class,
              "domainResourceManagers", "field_110548_a");
        Map<?, ?> domains = (Map<?, ?>)domainsField.get(manager);
        String domain = location.getResourceDomain();
        Object domainManager = domains.get(domain);
        if (!(domainManager instanceof FallbackResourceManager))
        {
            report.append("\n  no pack list for the domain ").append(domain);
            return;
        }
        Field packsField = ReflectionHelper.findField(
              FallbackResourceManager.class, "resourcePacks", "field_110540_a");
        List<?> packs = (List<?>)packsField.get(domainManager);
        report.append("\n  packs of the domain ").append(domain).append(" (")
              .append(packs.size()).append(", the last one is asked first):");
        for (int index = 0; index < packs.size() && index < 40; index++)
        {
            report.append("\n    #").append(index).append(' ')
                  .append(describe((IResourcePack)packs.get(index), location,
                              entry));
        }
    }

    private static String describe(IResourcePack pack, ResourceLocation location,
          String entry)
    {
        StringBuilder line = new StringBuilder(pack.getClass().getName());
        try
        {
            line.append(" \"").append(pack.getPackName()).append('"');
            line.append(", resourceExists=").append(pack.resourceExists(location));
            if (pack instanceof AbstractResourcePack)
            {
                Field file = ReflectionHelper.findField(AbstractResourcePack.class,
                      "resourcePackFile", "field_110597_b");
                line.append(", file=").append(file.get(pack));
            }
            if (pack instanceof FileResourcePack)
            {
                Method open = ReflectionHelper.findMethod(FileResourcePack.class,
                      (FileResourcePack)pack,
                      new String[] {"getResourcePackZipFile", "func_110599_c"});
                ZipFile zip = (ZipFile)open.invoke(pack);
                line.append(", zip=@")
                      .append(Integer.toHexString(System.identityHashCode(zip)));
                line.append(", zipEntries=").append(zip.size());
                line.append(", zipHasFile=").append(zip.getEntry(entry) != null);
            }
        }
        catch (Throwable throwable)
        {
            line.append(" (probe failed: ").append(throwable).append(')');
        }
        line.append(", directRead=").append(probePack(pack, location));
        return line.toString();
    }

    /** Asks one pack for the file itself, without the resource manager. */
    private static String probePack(IResourcePack pack, ResourceLocation location)
    {
        try
        {
            InputStream stream = copy(pack.getInputStream(location));
            return stream == null ? "null" : stream.available() + " bytes";
        }
        catch (Throwable throwable)
        {
            return "FAILED(" + throwable.getClass().getSimpleName() + ")";
        }
    }

    /** Asks the resource manager for the file. */
    private static String probeManager(IResourceManager manager,
          ResourceLocation location)
    {
        try
        {
            InputStream stream =
                  copy(manager.getResource(location).getInputStream());
            return stream == null ? "null" : "ok";
        }
        catch (Throwable throwable)
        {
            return "FAILED(" + throwable.getClass().getSimpleName() + ")";
        }
    }

    private static void appendFiles(StringBuilder report, String domain,
          String entry)
    {
        ClassLoader loader = LegacyModelResources.class.getClassLoader();
        StringBuilder urls = new StringBuilder();
        try
        {
            Enumeration<URL> found = loader == null ? null
                  : loader.getResources(entry);
            int count = 0;
            while (found != null && found.hasMoreElements() && count < 6)
            {
                urls.append(count == 0 ? "" : ", ").append(found.nextElement());
                count++;
            }
        }
        catch (Throwable throwable)
        {
            urls.append("failed: ").append(throwable);
        }
        report.append("\n  class path lookup: ")
              .append(urls.length() == 0 ? "not found" : urls.toString());
        File jar = jarFor(domain);
        if (jar == null)
        {
            report.append("\n  mod file of the domain: not found");
            return;
        }
        report.append("\n  mod file of the domain: ").append(jar).append(", ")
              .append(jar.length()).append(" bytes, modified ")
              .append(new Date(jar.lastModified()));
        ZipFile zip = null;
        try
        {
            zip = new ZipFile(jar);
            report.append(", ").append(zip.size()).append(" entries, the file is ")
                  .append(zip.getEntry(entry) != null ? "present" : "MISSING");
            report.append("\n  pack.mcmeta of the mod file: ").append(readMeta(zip));
        }
        catch (IOException exception)
        {
            report.append(", cannot be opened: ").append(exception);
        }
        finally
        {
            close(zip);
        }
    }

    /** The start of pack.mcmeta: its pack_format decides what GTNHLib allows. */
    private static String readMeta(ZipFile zip)
    {
        try
        {
            ZipEntry meta = zip.getEntry("pack.mcmeta");
            if (meta == null)
            {
                return "MISSING (FML then supplies one that says pack_format 1)";
            }
            InputStream stream = copy(zip.getInputStream(meta));
            byte[] bytes = new byte[Math.min(stream.available(), 300)];
            int count = stream.read(bytes);
            return new String(bytes, 0, Math.max(count, 0), StandardCharsets.UTF_8)
                  .replaceAll("\\s+", " ").trim();
        }
        catch (IOException exception)
        {
            return "cannot be read: " + exception;
        }
    }

    /**
     * Reads one file of every kind (model, other json, texture, language
     * file) of every domain in the mod file through the resource manager, so
     * the log shows whether only the model files are refused.
     */
    private static void appendProbes(StringBuilder report,
          IResourceManager manager, File jar)
    {
        if (jar == null)
        {
            return;
        }
        ZipFile zip = null;
        try
        {
            zip = new ZipFile(jar);
            Map<String, Map<String, String>> samples =
                  new TreeMap<String, Map<String, String>>();
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements())
            {
                ZipEntry zipEntry = entries.nextElement();
                String name = zipEntry.getName();
                if (zipEntry.isDirectory() || !name.startsWith("assets/"))
                {
                    continue;
                }
                int slash = name.indexOf('/', 7);
                if (slash < 0)
                {
                    continue;
                }
                String domain = name.substring(7, slash);
                String path = name.substring(slash + 1);
                String kind = kindOf(path);
                if (kind == null)
                {
                    continue;
                }
                Map<String, String> kinds = samples.get(domain);
                if (kinds == null)
                {
                    kinds = new TreeMap<String, String>();
                    samples.put(domain, kinds);
                }
                if (!kinds.containsKey(kind))
                {
                    kinds.put(kind, path);
                }
            }
            report.append("\n  test reads through the resource manager "
                  + "(first file of each kind per domain):");
            for (Map.Entry<String, Map<String, String>> domain
                  : samples.entrySet())
            {
                report.append("\n    ").append(domain.getKey()).append(':');
                for (Map.Entry<String, String> sample
                      : domain.getValue().entrySet())
                {
                    report.append(' ').append(sample.getKey()).append(' ')
                          .append(probeManager(manager, new ResourceLocation(
                                      domain.getKey(), sample.getValue())))
                          .append(';');
                }
            }
        }
        catch (Throwable throwable)
        {
            report.append("\n  test reads: could not be done: ").append(throwable);
        }
        finally
        {
            close(zip);
        }
    }

    private static String kindOf(String path)
    {
        if (path.startsWith("models/"))
        {
            return path.endsWith(".json") ? "models/*.json" : "models/other";
        }
        if (path.startsWith("blockstates/"))
        {
            return "blockstates";
        }
        if (path.endsWith(".json"))
        {
            return "other.json";
        }
        if (path.startsWith("textures/") && path.endsWith(".png"))
        {
            return "textures/*.png";
        }
        if (path.startsWith("lang/"))
        {
            return "lang";
        }
        return null;
    }

    /** The same file once more: a second answer that differs points to timing. */
    private static void appendRetry(StringBuilder report,
          IResourceManager manager, ResourceLocation location)
    {
        report.append("\n  same file asked again through the resource manager: ")
              .append(probeManager(manager, location));
    }

    /**
     * Members that other mods (through Mixin) have added to the game's
     * resource classes. Their names carry a '$'; the vanilla classes have none
     * apart from the synthetic "access$" methods.
     */
    private static void appendHooks(StringBuilder report)
    {
        Class<?>[] types = {AbstractResourcePack.class, FileResourcePack.class,
              FallbackResourceManager.class, SimpleReloadableResourceManager.class};
        report.append("\n  members other mods added to the game's resource "
              + "classes:");
        for (Class<?> type : types)
        {
            StringBuilder names = new StringBuilder();
            try
            {
                for (Method method : type.getDeclaredMethods())
                {
                    addHook(names, method.getName());
                }
                for (Field field : type.getDeclaredFields())
                {
                    addHook(names, field.getName());
                }
                for (Class<?> face : type.getInterfaces())
                {
                    String name = face.getName();
                    if (!name.startsWith("java.")
                          && !name.startsWith("net.minecraft."))
                    {
                        names.append(" implements ").append(name);
                    }
                }
            }
            catch (Throwable throwable)
            {
                names.append(" (cannot be listed: ").append(throwable).append(')');
            }
            report.append("\n    ").append(type.getSimpleName()).append(':')
                  .append(names.length() == 0 ? " nothing" : names.toString());
        }
    }

    private static void addHook(StringBuilder names, String name)
    {
        if (name.indexOf('$') >= 0 && !name.startsWith("access$"))
        {
            names.append(' ').append(name);
        }
    }

    /** Versions of the mods that are known to touch resources or rendering. */
    private static void appendMods(StringBuilder report)
    {
        try
        {
            StringBuilder found = new StringBuilder();
            int count = 0;
            for (ModContainer container : Loader.instance().getActiveModList())
            {
                String id = container.getModId().toLowerCase(Locale.ROOT);
                File source = container.getSource();
                String file = source == null ? ""
                      : source.getName().toLowerCase(Locale.ROOT);
                for (String related : RELATED_MODS)
                {
                    if (id.contains(related) || file.contains(related))
                    {
                        if (count++ < 40)
                        {
                            found.append("\n    ").append(container.getModId())
                                  .append(' ').append(container.getVersion())
                                  .append(" (")
                                  .append(source == null ? "?" : source.getName())
                                  .append(')');
                        }
                        break;
                    }
                }
            }
            report.append("\n  mods that may touch resources or rendering (")
                  .append(count).append("):")
                  .append(count == 0 ? " none" : found.toString());
        }
        catch (Throwable throwable)
        {
            report.append("\n  mods: could not be listed: ").append(throwable);
        }
    }
}
