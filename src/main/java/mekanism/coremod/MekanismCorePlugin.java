package mekanism.coremod;

import java.io.File;
import java.util.Map;

import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/**
 * Early loading plugin ("coremod") of the Mekanism Community Edition jars that contain {@code mekanism.api}
 * (Core and ALL). FML finds it through the {@code FMLCorePlugin} entry in the jar manifest, which
 * {@code build.gradle} writes, and puts the jar on the launch class loader before ordinary mod jars.
 * {@code FMLCorePluginContainsFMLMod} keeps FML scanning the jar for the normal {@code @Mod} classes as well.
 *
 * <p>The only job is to register {@link MekanismApiTransformer}, which keeps other mods' older copies of the
 * Mekanism API from replacing ours.
 *
 * <p>This class is loaded before Minecraft exists. It must not refer to Minecraft or to any other
 * {@code mekanism} class.
 */
@IFMLLoadingPlugin.Name("Mekanism Community Edition")
@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.TransformerExclusions("mekanism.coremod")
public class MekanismCorePlugin implements IFMLLoadingPlugin {
    @Override
    public String[] getASMTransformerClass() {
        return new String[] { MekanismApiTransformer.class.getName() };
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    /** FML calls this after the transformer is registered; "coremodLocation" is the jar this plugin came from. */
    @Override
    public void injectData(Map<String, Object> data) {
        Object location = data == null ? null : data.get("coremodLocation");
        File jar = location instanceof File ? (File) location : null;
        MekanismApiTransformer.setOwnJar(jar);
        MekanismApiTransformer.info("Mekanism Community Edition early loader is active (%s)",
                jar == null ? "jar unknown" : jar.getName());
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
