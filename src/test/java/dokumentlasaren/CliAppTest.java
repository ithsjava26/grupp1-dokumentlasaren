package dokumentlasaren;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

// Testar vilka filer CliApp skickar vidare till DocumentImporter.
// Själva importen kräver MongoDB och testas inte här.
class CliAppTest {

    @ParameterizedTest
    @ValueSource(strings = {"volvo-xc60.md", "test.txt", "VERSALER.MD", "Blandat.Txt"})
    void txtOchMdStods(String fileName) {
        assertTrue(CliApp.isSupported(Path.of(fileName)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"rapport.pdf", "bilregister.csv", "bild.png", "README", "fil.txt.bak", "md"})
    void andraFormatStodsInte(String fileName) {
        assertFalse(CliApp.isSupported(Path.of(fileName)));
    }

    @Test
    void sokvagMedKatalogerAvgorsAvFilnamnet() {
        assertTrue(CliApp.isSupported(Path.of("testdata", "bilar", "saab-9-3.md")));
        assertFalse(CliApp.isSupported(Path.of("testdata.md", "bilregister.csv")));
    }
}
