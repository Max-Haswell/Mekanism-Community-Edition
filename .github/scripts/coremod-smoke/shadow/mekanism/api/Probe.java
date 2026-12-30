package mekanism.api;

/**
 * A class that both the "other mod" jar and the Mekanism jar contain, in different versions.
 * MARK is what smoke.MarkTransformer looks for: it plays the part of the transformers of Forge, which change classes
 * of mekanism.api on their way through the class loader.
 */
public class Probe {
    public static final String WHO = "shadow";
    public static final String MARK = "@@probe-todo@@";
}
