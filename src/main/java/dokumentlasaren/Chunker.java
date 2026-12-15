package dokumentlasaren;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Chunker {

    private final int maxChars;
    private final int overlapChars;

    //Standardkonstruktor, använder de värden som anges.
    public Chunker() {
        this.maxChars = 1400;
        this.overlapChars = 180;
    }
    //Alternativ konstruktor, kan användas om vi vill ange egna värden, t.ex. för testklassen.
    public Chunker(int maxChars, int overlapChars) {
        if (maxChars <= 0 || overlapChars >= maxChars)
            throw new IllegalArgumentException("Ogiltiga värden för maxChars eller overlapChars.");

        this.maxChars = maxChars;
        this.overlapChars = overlapChars;
    }

    public List<String> chunkText(String documentText) {

        if (documentText == null || documentText.isBlank()) {
            return new ArrayList<>();
        }
            List<String> sentences = Arrays.asList(documentText.trim().split("(?<=[.!?])\\s+"));
            List<String> chunks = new ArrayList<>();
            int i = 0;

            //Ny chunker-loop som utgår från meningarnas storlek (maxChars) för varje chunk samt överlappningens storlek (overlapChars).
            while (i < sentences.size()) {
                StringBuilder currentChunk = new StringBuilder();
                int sentenceIndex = i;

                while (sentenceIndex < sentences.size()) {
                    String sentence = sentences.get(sentenceIndex);
                    if (currentChunk.length() > 0 && currentChunk.length() + 1 + sentence.length() > maxChars)
                        break;

                    if (currentChunk.length() > 0)
                        currentChunk.append(" ");

                    currentChunk.append(sentence);
                    sentenceIndex++;
                }

                chunks.add(currentChunk.toString());

                if (sentenceIndex == sentences.size())
                    break;

                int overlapCount = 0;
                int nextStart = sentenceIndex;

                while (nextStart - 1 > i && overlapCount + sentences.get(nextStart - 1).length() <= overlapChars) {
                    nextStart--;
                    overlapCount += sentences.get(nextStart).length();
                }

                i =  nextStart;

            }

//            for (int i = 0; i < sentences.size(); i+=step) {
//                int end = Math.min(i + sentencesPerChunk, sentences.size());
//
//                List<String> chunkedSentences = sentences.subList(i, end);
//                chunks.add(String.join(" ", chunkedSentences));
//
//                if (end == sentences.size())
//                    break;
//            }

        return chunks;
    }

}
