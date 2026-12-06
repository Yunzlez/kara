package be.zlz.kara.bin.characterization;

import org.junit.jupiter.api.Assertions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Golden-file comparison. Run with -Dkara.golden.record=true to (re)write the expected files; review the diff in git
 * before committing, since the golden files ARE the specification of today's behaviour.
 */
public final class Golden {

    private static final Path DIR = Path.of("src", "test", "resources", "golden");

    private Golden() {
    }

    public static void check(String name, String actual) {
        Path file = DIR.resolve(name + ".txt");
        try {
            if (Boolean.getBoolean("kara.golden.record")) {
                Files.createDirectories(DIR);
                Files.writeString(file, actual, StandardCharsets.UTF_8);
                return;
            }
            Assertions.assertTrue(Files.exists(file),
                    "No golden file " + file + " - record it with -Dkara.golden.record=true");
            String expected = Files.readString(file, StandardCharsets.UTF_8);
            if (!expected.equals(actual)) {
                // leave the actual output next to the build output so it can be diffed against the golden file
                Path actualDir = Path.of("target", "golden-actual");
                Files.createDirectories(actualDir);
                Files.writeString(actualDir.resolve(name + ".txt"), actual, StandardCharsets.UTF_8);
            }
            Assertions.assertEquals(expected, actual, "Behaviour differs from golden file " + file);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
