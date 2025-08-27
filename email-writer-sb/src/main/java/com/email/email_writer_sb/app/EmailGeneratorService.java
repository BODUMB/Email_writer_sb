package com.email.email_writer_sb.app;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;

@Service
public class EmailGeneratorService {

    private final WebClient webClient;

    @Value("${gemini.api.url}")
    private String geminiApiUrl;

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    public EmailGeneratorService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.build();
    }


    public String generateEmailReply(EmailRequest emailRequest){

//        Build the prompt
        String prompt = buildPrompt(emailRequest);

//        Craft a Request
        Map<String, Object> requestBody = Map.of(
                "contents", new Object[]{
                    Map.of("parts", new Object[]{
                            Map.of("text", prompt)
                    })
                }
        );

//          Do request and get response
        String response = webClient.post()
                .uri(geminiApiUrl)
                .header("Content-Type", "application/json")
                .header("X-goog-api-key", geminiApiKey)
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(String.class)
                .block();

//        Extract Response and Return
        return extractResponseContent(response);
    }

    private String extractResponseContent(String response) {
        System.out.println("Full API Response: " + response);

        try {
            ObjectMapper mapper  = new ObjectMapper();
            JsonNode rootNode = mapper.readTree(response);
            JsonNode candidatesNode = rootNode.path("candidates");

            if (!candidatesNode.isArray() || candidatesNode.size() == 0) {
                return "No candidates found in response";
            }

            JsonNode firstCandidate = candidatesNode.get(0);
            JsonNode contentNode = firstCandidate.path("content"); // content is an object, not array
            if (contentNode.isMissingNode()) {
                return "No content found in candidate";
            }

            JsonNode partsNode = contentNode.path("parts");
            if (!partsNode.isArray() || partsNode.size() == 0) {
                return "No parts found in content";
            }

            JsonNode firstPart = partsNode.get(0);
            String text = firstPart.path("text").asText();
            return text.isEmpty() ? "No text found in parts" : text;

        } catch (Exception e) {
            e.printStackTrace();
            return "Error processing request:" + e.getMessage();
        }
    }


    private String buildPrompt(EmailRequest emailRequest) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Generate a professional email reply for the following email content. Please don't generate a subject line ");
        if(emailRequest.getTone() != null && !emailRequest.getTone().isEmpty()){
            prompt.append("Use a ").append(emailRequest.getTone()).append("tone.");
        }
        prompt.append("\nOriginal email: \n").append(emailRequest.getEmailContent());
        return prompt.toString();
    }
}
