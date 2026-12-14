package dokumentlasaren;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Chunker {

    private final int chunkSize = 5;
    private final int overlap = 2;



    public List<String> chunkText(String chunkText) {

        if (chunkText == null || chunkText.isBlank()) {
            return new ArrayList<>();
        }
            List<String> words = Arrays.asList(chunkText.trim().split("\\s+"));
            List<String> chunks = new ArrayList<>();
            int step = chunkSize - overlap;


            for (int i = 0; i < words.size(); i+=step) {
                int end = Math.min(i + chunkSize, words.size());

                List<String> chunkedWords = words.subList(i, end);
                chunks.add(String.join(" ", chunkedWords));

                if (end == words.size())
                    break;
            }

        return chunks;
    }

}
