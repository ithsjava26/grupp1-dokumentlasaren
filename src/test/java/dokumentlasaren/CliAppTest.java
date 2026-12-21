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
    @ValueSource(strings = {"volvo-xc60.md", "test.txt", "VERSALER.MD", "Blandat.Txt", "volvo-240.pdf", "RAPPORT.PDF"})
    void txtMdOchPdfStods(String fileName) {
        assertTrue(CliApp.isSupported(Path.of(fileName)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"bilregister.csv", "rapport.pdf.bak", "bild.png", "README", "fil.txt.bak", "md"})
    void andraFormatStodsInte(String fileName) {
        assertFalse(CliApp.isSupported(Path.of(fileName)));
    }

    @Test
    void sokvagMedKatalogerAvgorsAvFilnamnet() {
        assertTrue(CliApp.isSupported(Path.of("testdata", "bilar", "saab-9-3.md")));
        assertFalse(CliApp.isSupported(Path.of("testdata.md", "bilregister.csv")));
    }

    // Utdraget i fulltextsökningen (menyval 2). Själva sökningen ligger i SearchService och kräver Atlas, så den testas inte här.
    @Test
    void kortTextVisasHelPaEnRad() {
        assertEquals("Volvo XC60 är en SUV.", CliApp.snippet("  Volvo XC60\n\när en   SUV.  "));
    }

    @Test
    void langTextKortasMedPunkter() {
        String snippet = CliApp.snippet("a".repeat(200));
        assertEquals("a".repeat(150) + "...", snippet);
    }

    @Test
    void sakandeTextGerTomtUtdrag() {
        assertEquals("", CliApp.snippet(null));
    }
}
