package codechicken.multipart.asm;

import org.junit.jupiter.api.Test;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;

class TastySectionsTest {
    private static Path location(Class<?> type) throws Exception {
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
    }

    private static void compare(String name, byte[] bytes, List<String> differences) {
        String difference = CompilerTasty.difference(bytes);
        if (difference != null) differences.add(name + ": " + difference);
    }

    @Test
    void matchesCompilerForModClasses() throws Exception {
        List<String> differences = new ArrayList<>();
        int count = 0;
        try (var files = Files.walk(location(TastyInfo.class))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".tasty")).toList()) {
                compare(file.getFileName().toString(), Files.readAllBytes(file), differences);
                count++;
            }
        }
        assertTrue(count > 100, "Only " + count + " TASTy files were compared.");
        assertEquals(List.of(), differences);
    }

    /** The compiler's own classes use far more kinds of names than the mod does. */
    @Test
    void matchesCompilerForItsOwnClasses() throws Exception {
        List<String> differences = new ArrayList<>();
        int count = 0;
        try (ZipFile jar = new ZipFile(location(dotty.tools.dotc.Compiler.class).toFile())) {
            for (var entry : jar.stream().filter(file -> file.getName().endsWith(".tasty")).toList()) {
                compare(entry.getName(), jar.getInputStream(entry).readAllBytes(), differences);
                count++;
            }
        }
        assertTrue(count > 1000, "Only " + count + " TASTy files were compared.");
        assertEquals(List.of(), differences.subList(0, Math.min(20, differences.size())));
    }

    @Test
    void rejectsOtherFiles() throws IOException {
        assertThrows(RuntimeException.class, () -> new TastySections(new byte[64]));
    }
}
