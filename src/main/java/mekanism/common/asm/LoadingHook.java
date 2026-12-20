package mekanism.common.asm;

import cpw.mods.fml.relauncher.FMLCorePluginContainsFMLMod;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

import java.util.Map;

/**
 * Coremod-хук Mekanism Community Edition.
 *
 * Регистрирует {@link ApiForceTransformer}: часть модов (например NuclearCraft)
 * врезает в свой jar старую копию пакета mekanism/api. Если её jar в classpath
 * раньше нашего, классы API загружаются из старой копии и CE-код падает с
 * NoSuchFieldError (например METHANE_BURN_TIME в CommonProxy.loadConfiguration).
 * Трансформер всегда отдаёт классы mekanism.api.* из нашего релизного jar —
 * независимо от порядка загрузки jar'ов.
 */
@IFMLLoadingPlugin.Name("MekanismCommunityEdition")
@IFMLLoadingPlugin.MCVersion("1.7.10")
@FMLCorePluginContainsFMLMod
public class LoadingHook implements IFMLLoadingPlugin
{
    @Override
    public String[] getASMTransformerClass()
    {
        return new String[] { "mekanism.common.asm.ApiForceTransformer" };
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
    }

    @Override
    public String getAccessTransformerClass()
    {
        return null;
    }
}
