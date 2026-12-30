package smoke;

import java.nio.charset.Charset;

import net.minecraft.launchwrapper.IClassTransformer;

/**
 * Stands in for the transformers of Forge and FML. Those change classes of mekanism.api on their way through the
 * class loader (the event transformer gives every event class its listener list, the side transformer rewrites every
 * class), and a transformer that runs later must not undo that.
 *
 * <p>Here "changing a class" is replacing the text {@code @@probe-todo@@} in its bytes with {@code @@probe-done@@},
 * which has the same length, so the class stays valid. The result is a new array, as it is with ASM. A class whose
 * MARK constant reads "done" has been through this transformer, and its bytes are whatever this transformer was
 * given: the test can tell from WHO which jar they came from.
 */
public class MarkTransformer implements IClassTransformer {
    private static final Charset ASCII = Charset.forName("US-ASCII");
    private static final byte[] TODO = "@@probe-todo@@".getBytes(ASCII);
    private static final byte[] DONE = "@@probe-done@@".getBytes(ASCII);

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || name.startsWith("smoke.")) {
            return bytes;
        }
        int at = indexOf(bytes, TODO);
        if (at < 0) {
            return bytes;
        }
        byte[] changed = bytes.clone();
        System.arraycopy(DONE, 0, changed, at, DONE.length);
        return changed;
    }

    private static int indexOf(byte[] bytes, byte[] pattern) {
        outer:
        for (int i = 0; i + pattern.length <= bytes.length; i++) {
            for (int j = 0; j < pattern.length; j++) {
                if (bytes[i + j] != pattern[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
}
