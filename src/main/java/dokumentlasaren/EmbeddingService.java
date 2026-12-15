package dokumentlasaren;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class EmbeddingService {

    private static final String OLLAMA_URL = "http://localhost:11434/api/embed";
    private final String modelName = "bge-m3";

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    public List<Double> getEmbedding(String text) {

        if (text == null || text.isBlank()) {
            return new ArrayList<>();
        }

        Map<String, String> requestBody = Map.of("model", modelName, "input", text);
        try {
            String jsonBody = mapper.writeValueAsString(requestBody);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(OLLAMA_URL))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new RuntimeException("Ollama svarade med följande felkod : "
                        + response.statusCode() + " - " + response.body());
            }

            JsonNode rootNode = mapper.readTree(response.body());
            JsonNode vectorNode = rootNode.path("embeddings").get(0);

            return mapper.convertValue(vectorNode, new TypeReference<List<Double>>() {});

        } catch (JacksonException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }
}
