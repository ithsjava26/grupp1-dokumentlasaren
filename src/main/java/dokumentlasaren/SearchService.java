package dokumentlasaren;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import org.bson.BinaryVector;
import org.bson.Document;

import java.util.ArrayList;
import java.util.List;

/*
 * Sökningarna i Atlas. Klassen söker och lämnar tillbaka träffarna, men skriver
 * aldrig ut något: utskrifterna sköter CliApp och cachen RedisCache.
 * CliApp anropar bara SearchService vid MISS, alltså när svaret inte finns i Redis.
 *
 * Kedjan vid en sökning:
 *   CliApp -> search.fullText(fråga)  $text med text-indexet på bilar
 *   CliApp -> search.vector(fråga)    EmbeddingService (Ollama) gör frågan till en vektor,
 *                                     $vectorSearch med vektorindexet på chunks
 */
public class SearchService {

    // Antal träffar som sökningarna lämnar tillbaka
    static final int MAX_HITS = 5;

    /**
     * En träff i fulltextsökningen: ett helt dokument i bilar.
     *
     * @param file    filens sökväg
     * @param content hela texten
     * @param score   hur väl dokumentet matchar orden (textScore)
     */
    public record TextHit(String file, String content, double score) {}

    /**
     * En träff i vektorsökningen: en bit (chunk) av en fil.
     *
     * @param file       filens sökväg, hämtad från bilar
     * @param chunkIndex vilken bit i filen, från 0
     * @param text       bitens text
     * @param score      hur lik biten är frågan (vectorSearchScore)
     */
    public record VectorHit(String file, int chunkIndex, String text, double score) {}

    private final MongoDatabase database;
    private final EmbeddingService embeddingService;

    public SearchService(MongoDatabase database, EmbeddingService embeddingService) {
        this.database = database;
        this.embeddingService = embeddingService;
    }

    /**
     * Fulltextsökning med text-indexet på bilar (originalPath och content).
     * Den bästa träffen kommer först.
     *
     * @param query frågan
     * @return högst MAX_HITS träffar, tom lista om inget matchar
     * @throws com.mongodb.MongoException om Atlas inte går att nå
     */
    public List<TextHit> fullText(String query) {
        List<TextHit> hits = new ArrayList<>();
        // $text söker med text-indexet; textScore är hur väl dokumentet matchar
        for (Document doc : database.getCollection("bilar").find(Filters.text(query))
                .projection(Projections.fields(
                        Projections.include("originalPath", "path", "content"),
                        Projections.metaTextScore("score")))
                .sort(Sorts.metaTextScore("score")) // bästa träffen först
                .limit(MAX_HITS)) {
            hits.add(new TextHit(fileOf(doc), doc.getString("content"), doc.getDouble("score")));
        }
        return hits;
    }

    /**
     * Vektorsökning: frågan blir en vektor i Ollama (bge-m3), och $vectorSearch i Atlas
     * hittar de chunks vars vektorer ligger närmast. Atlas returnerar dem redan
     * sorterade, med den mest lika först.
     *
     * @param query frågan
     * @return högst MAX_HITS träffar, tom lista om inget hittas
     * @throws com.mongodb.MongoException om Atlas inte går att nå
     * @throws RuntimeException           om Ollama inte går att nå
     */
    public List<VectorHit> vector(String query) {
        float[] queryVector = embeddingService.getEmbedding(query);

        List<Document> pipeline = List.of(
                // Söker med vektorindexet på chunks.embedding (skapas i MongoConnection)
                new Document("$vectorSearch", new Document("index", "vector_index")
                        .append("path", "embedding")
                        .append("queryVector", BinaryVector.floatVector(queryVector))
                        .append("numCandidates", 100)
                        .append("limit", MAX_HITS)),
                // Hämtar filens sökväg från bilar, eftersom en chunk bara har documentId
                new Document("$lookup", new Document("from", "bilar")
                        .append("localField", "documentId")
                        .append("foreignField", "_id")
                        .append("as", "doc")),
                new Document("$project", new Document("_id", 0)
                        .append("chunkIndex", 1)
                        .append("text", 1)
                        .append("file", new Document("$first", "$doc.originalPath"))
                        .append("score", new Document("$meta", "vectorSearchScore"))));

        List<VectorHit> hits = new ArrayList<>();
        for (Document hit : database.getCollection("chunks").aggregate(pipeline)) {
            String file = hit.getString("file") != null ? hit.getString("file") : "(okänd fil)";
            hits.add(new VectorHit(file, hit.getInteger("chunkIndex", 0), hit.getString("text"),
                    hit.getDouble("score")));
        }
        return hits;
    }

    /**
     * Filens sökväg i ett dokument från bilar.
     * Dokument importerade före PR #27 har sökvägen i "path" i stället för "originalPath",
     * och ännu äldre dokument sparades helt utan sökväg.
     * Inte private, så att SearchServiceTest i samma paket kan testa den.
     *
     * @param doc dokumentet
     * @return sökvägen, eller "(okänd fil)"
     */
    static String fileOf(Document doc) {
        String file = doc.getString("originalPath");
        if (file == null) {
            file = doc.getString("path");
        }
        return file != null ? file : "(okänd fil)";
    }
}
