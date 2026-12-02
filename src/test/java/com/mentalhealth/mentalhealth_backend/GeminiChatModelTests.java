package com.mentalhealth.mentalhealth_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mentalhealth.mentalhealth_backend.chatbot.GeminiChatModel;

/** Reading Gemini's answer, without calling Google. */
class GeminiChatModelTests {

    @Test
    void readsTheTextOfTheFirstCandidateAndSkipsThoughts() {
        Map<String, Object> response = Map.of("candidates", List.of(Map.of("content", Map.of("parts", List.of(
                Map.of("text", "thinking...", "thought", true),
                Map.of("text", "Hello "),
                Map.of("text", "there."))))));
        assertEquals("Hello there.", GeminiChatModel.extractText(response));
    }

    @Test
    void emptyOrBlockedAnswersGiveEmptyText() {
        assertEquals("", GeminiChatModel.extractText(Map.of()));
        assertEquals("", GeminiChatModel.extractText(Map.of("candidates", List.of())));
        assertEquals("", GeminiChatModel.extractText(Map.of("promptFeedback", Map.of("blockReason", "SAFETY"))));
    }

    @Test
    void safetyBlocksAreRecognised() {
        assertTrue(GeminiChatModel.blockedForSafety(Map.of("promptFeedback", Map.of("blockReason", "SAFETY"))));
        assertTrue(GeminiChatModel.blockedForSafety(Map.of("candidates", List.of(Map.of("finishReason", "SAFETY")))));
        assertFalse(GeminiChatModel.blockedForSafety(Map.of("candidates", List.of(Map.of("finishReason", "STOP")))));
        assertFalse(GeminiChatModel.blockedForSafety(null));
    }

    @Test
    void withoutAKeyTheModelSaysItIsNotConfigured() {
        assertFalse(new GeminiChatModel("", "").isConfigured());
    }
}
