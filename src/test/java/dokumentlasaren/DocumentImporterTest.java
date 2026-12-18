package dokumentlasaren;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

// Testar att DocumentImporter.readText läser ut texten ur filerna.
// Själva importen kräver MongoDB och Ollama och testas inte här.
class DocumentImporterTest {

    private static final Path PDF = Path.of("testdata", "bilar", "volvo-240.pdf");

    @Test
    void pdfGerTextenMedAaoo() throws IOException {
        String text = DocumentImporter.readText(PDF);
        assertTrue(text.contains("Volvo 240"));
        assertTrue(text.contains("Säkerhet"));                  // å, ä och ö kommer med
        assertTrue(text.contains("Göteborg"));
        assertTrue(text.contains("ersattes av Volvo 940 och 850")); // sista stycket
    }

    @Test
    void mdLasesSomVanligText() throws IOException {
        Path md = Path.of("testdata", "bilar", "saab-9-3.md");
        assertEquals(Files.readString(md), DocumentImporter.readText(md));
    }

    @Test
    void pdfUtanTextRaknasSomTom(@TempDir Path dir) throws IOException {
        Path empty = dir.resolve("tom.pdf");
        try (PDDocument pdf = new PDDocument()) {
            pdf.addPage(new PDPage()); // en sida utan text
            pdf.save(empty.toFile());
        }
        assertTrue(DocumentImporter.readText(empty).isBlank());
    }

    @Test
    void trasigPdfGerIOException(@TempDir Path dir) throws IOException {
        Path broken = dir.resolve("trasig.pdf");
        Files.writeString(broken, "det här är ingen pdf");
        assertThrows(IOException.class, () -> DocumentImporter.readText(broken));
    }
}
