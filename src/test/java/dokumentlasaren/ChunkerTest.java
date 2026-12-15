package dokumentlasaren;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChunkerTest {

    private final Chunker chunker = new Chunker();

    // Bygger en text med n numrerade meningar: "Mening 1. Mening 2. ..."
    private static String sentences(int n) {
        List<String> list = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            list.add("Mening " + i + ".");
        }
        return String.join(" ", list);
    }

    private static List<String> sentencesIn(String chunk) {
        return List.of(chunk.split("(?<=[.!?])\\s+"));
    }

    @Test
    void nullGerTomLista() {
        assertTrue(chunker.chunkText(null).isEmpty());
    }

    @Test
    void tomTextGerTomLista() {
        assertTrue(chunker.chunkText("").isEmpty());
        assertTrue(chunker.chunkText("   \n  ").isEmpty());
    }

    @Test
    void enMeningGerEnChunk() {
        List<String> chunks = chunker.chunkText("Volvo XC60 är en SUV.");

        assertEquals(List.of("Volvo XC60 är en SUV."), chunks);
    }

    @Test
    void tioMeningarRymsIEnChunk() {
        List<String> chunks = chunker.chunkText(sentences(10));

        assertEquals(1, chunks.size());
        assertEquals(sentences(10), chunks.getFirst());
    }

    @Test
    void elvaMeningarGerTvaChunks() {
        List<String> chunks = chunker.chunkText(sentences(11));

        assertEquals(2, chunks.size());
    }

    @Test
    void sistaMeningenUpprepasForstINastaChunk() {
        List<String> chunks = chunker.chunkText(sentences(25));

        for (int i = 0; i < chunks.size() - 1; i++) {
            List<String> current = sentencesIn(chunks.get(i));
            List<String> next = sentencesIn(chunks.get(i + 1));
            assertEquals(current.getLast(), next.getFirst(),
                    "Chunk " + (i + 1) + " ska börja med sista meningen i chunk " + i);
        }
    }

    @Test
    void ingenChunkHarFlerAnTioMeningar() {
        List<String> chunks = chunker.chunkText(sentences(47));

        for (String chunk : chunks) {
            assertTrue(sentencesIn(chunk).size() <= 10, "För många meningar: " + chunk);
        }
    }

    @Test
    void ingenMeningForsvinner() {
        List<String> chunks = chunker.chunkText(sentences(47));
        String allText = String.join(" ", chunks);

        for (int i = 1; i <= 47; i++) {
            assertTrue(allText.contains("Mening " + i + "."), "Mening " + i + " saknas");
        }
    }

    @Test
    void ingenChunkBestarBaraAvOverlapp() {
        // 19 meningar: chunk 0 = 1–10, chunk 1 = 10–19. Ingen tredje chunk med bara mening 19.
        List<String> chunks = chunker.chunkText(sentences(19));

        assertEquals(2, chunks.size());
    }

    @Test
    void fragetecknOchUtropstecknAvslutarMeningar() {
        String text = "Är det en elbil? Ja! Den laddas hemma.";

        List<String> chunks = chunker.chunkText(text);

        assertEquals(1, chunks.size());
        assertEquals(3, sentencesIn(chunks.getFirst()).size());
    }
}
