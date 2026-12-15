package dokumentlasaren;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Chunker {

    private final int sentencesPerChunk = 10;
    private final int overlapSentences = 1;



    public List<String> chunkText(String chunkText) {

        if (chunkText == null || chunkText.isBlank()) {
            return new ArrayList<>();
        }
            List<String> sentences = Arrays.asList(chunkText.trim().split("(?<=[.!?])\\s+"));
            List<String> chunks = new ArrayList<>();
            int step = sentencesPerChunk - overlapSentences;


            for (int i = 0; i < sentences.size(); i+=step) {
                int end = Math.min(i + sentencesPerChunk, sentences.size());

                List<String> chunkedSentences = sentences.subList(i, end);
                chunks.add(String.join(" ", chunkedSentences));

                if (end == sentences.size())
                    break;
            }

        return chunks;
    }

}
