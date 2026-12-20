package mekanism.common.asm;

import net.minecraft.launchwrapper.IClassTransformer;
import net.minecraft.launchwrapper.Launch;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Отдаёт для всех классов mekanism.api.* байты из нашего релизного jar.
 *
 * NuclearCraft (ветка 1.7.10) врезает в свой jar старую копию mekanism/api —
 * без полей, добавленных в новых версиях (нет METHANE_BURN_TIME и т.п.).
 * При порядке загрузки «чужой jar раньше нашего» CommonProxy падал с
 * NoSuchFieldError. Трансформер не зависит от порядка: источником истины
 * становится наш jar. Классы вне mekanism.api.* не затрагиваются.
 */
public class ApiForceTransformer implements IClassTransformer
{
    private static final String PACKAGE_PREFIX = "mekanism.api.";

    private final Map<String, byte[]> cache = new ConcurrentHashMap<String, byte[]>();
    private final URL ownJar;

    public ApiForceTransformer()
    {
        URL jar = null;
        try
        {
            jar = LoadingHook.class.getProtectionDomain().getCodeSource().getLocation();
        }
        catch (Throwable ignored)
        {
        }
        if (jar == null)
        {
            try
            {
                for (URL url : Launch.classLoader.getURLs())
                {
                    if (url.toExternalForm().contains("Mekanism.Community.Edition"))
                    {
                        jar = url;
                        break;
                    }
                }
            }
            catch (Throwable ignored)
            {
            }
        }
        ownJar = jar;
    }

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass)
    {
        if (basicClass == null || ownJar == null)
        {
            return basicClass;
        }
        String cls = transformedName != null && !transformedName.isEmpty() ? transformedName : name;
        if (cls == null || !cls.startsWith(PACKAGE_PREFIX))
        {
            return basicClass;
        }
        String path = cls.replace('.', '/') + ".class";
        byte[] ours = cache.get(path);
        if (ours == null)
        {
            ours = readOwnJar(path);
            if (ours == null)
            {
                // в нашем jar такого класса нет — оставляем найденные байты как есть
                return basicClass;
            }
            cache.put(path, ours);
        }
        return ours;
    }

    private byte[] readOwnJar(String path)
    {
        JarFile jar = null;
        try
        {
            jar = new JarFile(new File(ownJar.toURI()));
            JarEntry entry = jar.getJarEntry(path);
            if (entry == null)
            {
                return null;
            }
            InputStream in = jar.getInputStream(entry);
            try
            {
                ByteArrayOutputStream out = new ByteArrayOutputStream(4096);
                byte[] buf = new byte[8192];
                int read;
                while ((read = in.read(buf)) > 0)
                {
                    out.write(buf, 0, read);
                }
                return out.toByteArray();
            }
            finally
            {
                in.close();
            }
        }
        catch (Throwable t)
        {
            return null;
        }
        finally
        {
            if (jar != null)
            {
                try
                {
                    jar.close();
                }
                catch (Throwable ignored)
                {
                }
            }
        }
    }
}
