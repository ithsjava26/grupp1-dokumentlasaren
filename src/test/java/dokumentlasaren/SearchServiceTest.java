package dokumentlasaren;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// Testar hur SearchService läser sökvägen ur ett dokument i bilar.
// Själva sökningarna kräver Atlas och Ollama och testas inte här.
class SearchServiceTest {

    @Test
    void originalPathAnvandsForst() {
        Document doc = new Document("originalPath", "testdata/bilar/volvo-v70.md").append("path", "gammal.md");
        assertEquals("testdata/bilar/volvo-v70.md", SearchService.fileOf(doc));
    }

    @Test
    void aldreDokumentHarSokvagenIPath() {
        assertEquals("gammal.md", SearchService.fileOf(new Document("path", "gammal.md")));
    }

    @Test
    void dokumentUtanSokvagGerOkandFil() {
        assertEquals("(okänd fil)", SearchService.fileOf(new Document("content", "text")));
    }
}
