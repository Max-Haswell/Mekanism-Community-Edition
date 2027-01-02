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
import java.security.CodeSource;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
 * model. Some game setups make it answer "not found" for a file that is inside
 * our own mod file (a log from v6 showed this for models that the published
 * jar does contain; the cause was not found). When that happens the file is
 * read from the class path, and if that fails too, straight from the mod file
 * of the domain. The first failure also writes what the resource manager, its
 * packs and the mod file report, so the next log can show where the
 * disagreement is.
 */
@SideOnly(Side.CLIENT)
final class LegacyModelResources
{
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
        Mekanism.logger.warn("The resource manager could not read " + location
              + " (" + failure.getMessage() + "); it was read from " + source
              + " instead.");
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
        try
        {
            StringBuilder report = new StringBuilder(
                  "Details of the first model file the resource manager could not read:");
            report.append("\n  wanted: ").append(entry);
            report.append("\n  thread: ").append(Thread.currentThread().getName());
            report.append("\n  error: ").append(failure);
            IResourceManager manager =
                  Minecraft.getMinecraft().getResourceManager();
            report.append("\n  resource manager: ")
                  .append(manager.getClass().getName());
            appendPacks(report, manager, location, entry);
            appendFiles(report, location.getResourceDomain(), entry);
            Mekanism.logger.warn(report.toString());
        }
        catch (Throwable throwable)
        {
            Mekanism.logger.warn("Could not collect the details of the failed "
                  + "model read", throwable);
        }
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
        return line.toString();
    }

    private static void appendFiles(StringBuilder report, String domain,
          String entry)
    {
        ClassLoader loader = LegacyModelResources.class.getClassLoader();
        URL url = loader == null ? null : loader.getResource(entry);
        report.append("\n  class path lookup: ")
              .append(url == null ? "not found" : url.toString());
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
}
