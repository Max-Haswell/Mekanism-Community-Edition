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
 * Отдаёт для выбранных пакетов байты из нашего релизного jar.
 *
 * 1) mekanism.api.* — NuclearCraft (ветка 1.7.10) врезает в свой jar старую
 *    копию API (нет METHANE_BURN_TIME и т.п.): при «неудачном» порядке
 *    загрузки CommonProxy падал с NoSuchFieldError.
 * 2) com.gamerforea.eventhelper.* — часть модов пака вкладывает классы
 *    EventHelper; их FakePlayerContainerTileEntity без конструктора по
 *    умолчанию перекрывал нашу заглушку (NoSuchMethodError &lt;init&gt;()V
 *    в wrapFake). На сервере этих классов в нашем jar нет — отдача
 *    не срабатывает, грузится настоящий EventHelper.
 *
 * Трансформер не зависит от порядка jar'ов: источником истины становится
 * наш jar. Классы вне перечисленных пакетов не затрагиваются.
 */
public class ApiForceTransformer implements IClassTransformer
{
    private static final String[] PACKAGE_PREFIXES = {
            "mekanism.api.",
            "com.gamerforea.eventhelper."
    };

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
        if (cls == null || !matches(cls))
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

    private static boolean matches(String cls)
    {
        for (String prefix : PACKAGE_PREFIXES)
        {
            if (cls.startsWith(prefix))
            {
                return true;
            }
        }
        return false;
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
