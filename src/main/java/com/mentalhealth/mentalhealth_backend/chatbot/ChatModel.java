package com.mentalhealth.mentalhealth_backend.chatbot;

import java.util.List;

/** Something that writes the assistant's next reply. The real one is Gemini; tests use a fake. */
public interface ChatModel {

    /** One earlier message in the chat. fromUser = written by the patient, else by the assistant. */
    record Turn(boolean fromUser, String text) {
    }

    /**
     * @param history the chat so far, oldest first, ending with the patient's new message
     * @return the reply text
     * @throws SafetyBlockedException if the AI service refuses for safety reasons
     * @throws ChatModelException if the AI service can't be reached or gives no answer
     */
    String reply(String systemPrompt, List<Turn> history);

    /** False when no AI service is configured (no API key): the app then gives a fixed reply. */
    boolean isConfigured();

    class ChatModelException extends RuntimeException {
        public ChatModelException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** The AI service refused to answer for safety reasons: treat the message as a possible crisis. */
    class SafetyBlockedException extends ChatModelException {
        public SafetyBlockedException() {
            super("The AI service blocked this message for safety reasons.", null);
        }
    }
}
