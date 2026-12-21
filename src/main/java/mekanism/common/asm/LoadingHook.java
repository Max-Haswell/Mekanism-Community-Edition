package mekanism.common.asm;

import cpw.mods.fml.relauncher.IFMLLoadingPlugin;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

/**
 * Coremod-хук Mekanism Community Edition.
 *
 * Регистрирует {@link ApiForceTransformer}: часть модов (например NuclearCraft)
 * врезает в свой jar старую копию пакета mekanism/api, а часть — классы
 * EventHelper. Если чужой jar в classpath раньше нашего, грузятся чужие копии
 * (NoSuchFieldError: METHANE_BURN_TIME, NoSuchMethodError: &lt;init&gt;()V у
 * FakePlayerContainerTileEntity). Трансформер всегда отдаёт классы
 * mekanism.api.* и com.gamerforea.eventhelper.* из нашего релизного jar —
 * независимо от порядка загрузки jar'ов.
 */
// FMLCorePluginContainsFMLMod в 1.7.10 — атрибут манифеста (см. jar{} в build.gradle),
// а не аннотация: без него FML не станет искать @Mod в этом jar
@IFMLLoadingPlugin.Name("MekanismCommunityEdition")
@IFMLLoadingPlugin.MCVersion("1.7.10")
public class LoadingHook implements IFMLLoadingPlugin
{
    @Override
    public String[] getASMTransformerClass()
    {
        // НЕ регистрируем трансформер здесь: этот метод добавляет его В КОНЕЦ
        // цепочки — после FML EventBusTransformer. Наш ApiForceTransformer обязан
        // обрабатывать классы ДО него: EventBusTransformer внедряет в классы
        // событий метод getListenerList(), а мы, стоя позже, затирали эту вставку
        // сырыми байтами — слушатели попадали в корневой список событий и
        // срабатывали на ЛЮБОМ событии (ClassCastException: чужое событие не
        // приводится к MekanismAPI$BoxBlacklistEvent). Регистрация — в injectData,
        // на первое место списка transformers.
        return new String[0];
    }

    @Override
    public String getModContainerClass()
    {
        return null;
    }

    @Override
    public String getSetupClass()
    {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data)
    {
        try
        {
            // ставим ApiForceTransformer на ПЕРВОЕ место цепочки — до
            // FML EventBusTransformer и всех остальных
            Field field = LaunchClassLoader.class.getDeclaredField("transformers");
            field.setAccessible(true);
            List list = (List) field.get(Launch.classLoader);
            list.add(0, new ApiForceTransformer());
        }
        catch (Throwable t)
        {
            // запасной вариант: добавление в конец цепочки
            try
            {
                Launch.classLoader.registerTransformer(ApiForceTransformer.class.getName());
            }
            catch (Throwable ignored)
            {
            }
        }
    }

    @Override
    public String getAccessTransformerClass()
    {
        return null;
    }
}
