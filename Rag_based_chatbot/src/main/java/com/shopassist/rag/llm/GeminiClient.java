package com.shopassist.rag.llm;

import com.shopassist.rag.api.ApiException;
import com.shopassist.rag.config.RagProperties;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Generation step. Embeddings stay on this machine. Only the stuffed prompt
 * is sent to Gemini, with temperature 0.3, matching the lecture.
 */
@Component
public class GeminiClient {

    private final RestTemplate restTemplate;
    private final RagProperties properties;

    public GeminiClient(RestTemplate restTemplate, RagProperties properties) {
        this.restTemplate = restTemplate;
        this.properties = properties;
    }

    public String generate(String systemPrompt, String question) {
        String apiKey = properties.resolvedApiKey();
        if (apiKey.isEmpty()) {
            throw new ApiException(503, "GOOGLE_API_KEY is not set. Add it to .env or export it, then restart.");
        }
        String model = properties.getGemini().getModel();
        if (model == null || model.trim().isEmpty()) {
            model = "gemini-3.5-flash-lite";
        }

        Map<String, Object> systemPart = new HashMap<String, Object>();
        systemPart.put("text", systemPrompt);
        Map<String, Object> systemInstruction = new HashMap<String, Object>();
        systemInstruction.put("parts", Collections.singletonList(systemPart));

        Map<String, Object> userPart = new HashMap<String, Object>();
        userPart.put("text", question);
        Map<String, Object> userContent = new HashMap<String, Object>();
        userContent.put("role", "user");
        userContent.put("parts", Collections.singletonList(userPart));

        Map<String, Object> generationConfig = new HashMap<String, Object>();
        generationConfig.put("temperature", properties.getGemini().getTemperature());

        Map<String, Object> body = new HashMap<String, Object>();
        body.put("systemInstruction", systemInstruction);
        body.put("contents", Collections.singletonList(userContent));
        body.put("generationConfig", generationConfig);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey);

        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model.trim() + ":generateContent";
        try {
            Map<String, Object> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    new HttpEntity<Map<String, Object>>(body, headers),
                    Map.class
            ).getBody();
            return extractText(response);
        } catch (HttpStatusCodeException ex) {
            String responseBody = ex.getResponseBodyAsString();
            if (responseBody != null && responseBody.length() > 300) {
                responseBody = responseBody.substring(0, 300);
            }
            throw new ApiException(502, "Failed to generate response. Check your API key and network connection. Gemini API error ("
                    + ex.getRawStatusCode() + "): " + responseBody);
        } catch (RestClientException ex) {
            throw new ApiException(502, "Failed to generate response. Check your API key and network connection. " + ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private String extractText(Map<String, Object> body) {
        if (body == null) {
            throw new ApiException(502, "Failed to generate response. Empty response from Gemini.");
        }
        Object candidatesObject = body.get("candidates");
        if (!(candidatesObject instanceof List) || ((List<?>) candidatesObject).isEmpty()) {
            throw new ApiException(502, "Failed to generate response. Gemini returned no text.");
        }
        Object candidateObject = ((List<?>) candidatesObject).get(0);
        if (!(candidateObject instanceof Map)) {
            throw new ApiException(502, "Failed to generate response. Gemini returned an unexpected response.");
        }
        Object contentObject = ((Map<String, Object>) candidateObject).get("content");
        if (!(contentObject instanceof Map)) {
            throw new ApiException(502, "Failed to generate response. Gemini returned no content.");
        }
        Object partsObject = ((Map<String, Object>) contentObject).get("parts");
        if (!(partsObject instanceof List) || ((List<?>) partsObject).isEmpty()) {
            throw new ApiException(502, "Failed to generate response. Gemini returned an empty answer.");
        }
        Object firstPart = ((List<?>) partsObject).get(0);
        if (!(firstPart instanceof Map) || ((Map<String, Object>) firstPart).get("text") == null) {
            throw new ApiException(502, "Failed to generate response. Gemini returned an empty answer.");
        }
        return ((Map<String, Object>) firstPart).get("text").toString().trim();
    }
}
