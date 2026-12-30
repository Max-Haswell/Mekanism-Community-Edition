package mekanism.api;

/**
 * What an older copy of the Mekanism API looks like, for example the one inside NuclearCraft 1.9.269:
 * {@code general} has ETHENE_BURN_TIME but not METHANE_BURN_TIME, which Mekanism Community Edition reads in
 * CommonProxy.loadConfiguration.
 */
public class MekanismConfig {
    public static class general {
        public static int ETHENE_BURN_TIME = 40;
    }
}
