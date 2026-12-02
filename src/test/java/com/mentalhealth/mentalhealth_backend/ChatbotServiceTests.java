package com.mentalhealth.mentalhealth_backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.mentalhealth.mentalhealth_backend.chatbot.ChatModel;
import com.mentalhealth.mentalhealth_backend.chatbot.ChatbotService;
import com.mentalhealth.mentalhealth_backend.chatbot.CrisisDetector;
import com.mentalhealth.mentalhealth_backend.dto.AuthRequests.RegisterRequest;
import com.mentalhealth.mentalhealth_backend.dto.ChatbotDtos.ChatReplyDto;
import com.mentalhealth.mentalhealth_backend.dto.ChatbotDtos.ConversationDto;
import com.mentalhealth.mentalhealth_backend.model.User;
import com.mentalhealth.mentalhealth_backend.model.ChatbotConversation;
import com.mentalhealth.mentalhealth_backend.repository.ChatbotConversationRepository;
import com.mentalhealth.mentalhealth_backend.repository.ChatbotMessageRepository;
import com.mentalhealth.mentalhealth_backend.service.ApiException;
import com.mentalhealth.mentalhealth_backend.service.AuthService;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@Import(ChatbotServiceTests.FakeModelConfig.class)
class ChatbotServiceTests {

    /** Stands in for Gemini: records what it was sent and answers predictably. */
    static class FakeModel implements ChatModel {
        final List<List<Turn>> calls = new ArrayList<>();
        final List<String> prompts = new ArrayList<>();
        boolean fail = false;
        boolean block = false;
        String nextReply = null;

        @Override
        public String reply(String systemPrompt, List<Turn> history) {
            if (fail) {
                throw new ChatModelException("down", null);
            }
            if (block) {
                throw new SafetyBlockedException();
            }
            calls.add(List.copyOf(history));
            prompts.add(systemPrompt);
            if (nextReply != null) {
                String r = nextReply;
                nextReply = null;
                return r;
            }
            return "Fake reply #" + calls.size();
        }

        @Override
        public boolean isConfigured() {
            return true;
        }
    }

    @TestConfiguration
    static class FakeModelConfig {
        @Bean
        @Primary
        FakeModel fakeModel() {
            return new FakeModel();
        }
    }

    @Autowired ChatbotService chatbot;
    @Autowired AuthService authService;
    @Autowired ChatbotMessageRepository messageRepository;
    @Autowired ChatbotConversationRepository conversationRepository;
    @Autowired FakeModel model;
    @Autowired CrisisDetector crisisDetector;

    User patient;
    User otherPatient;
    User therapist;

    @BeforeEach
    void setUp() {
        model.calls.clear();
        model.prompts.clear();
        model.fail = false;
        model.block = false;
        model.nextReply = null;
        patient = authService.register(new RegisterRequest("chatpatient1", "password123", "Pat", "One", "patient", null));
        otherPatient = authService.register(new RegisterRequest("chatpatient2", "password123", "Pat", "Two", "patient", null));
        therapist = authService.register(new RegisterRequest("chattherapist", "password123", "Terry", "Ther", "therapist", "Anxiety"));
    }

    @Test
    void firstMessageStartsAChatAndGetsAnAiReply() {
        ChatReplyDto r = chatbot.send(patient.getUserId(), null, "I'm stressed about exams");
        assertEquals("Fake reply #1", r.reply().content());
        assertEquals("User", r.userMessage().sender());
        assertEquals("Assistant", r.reply().sender());
        assertFalse(r.crisis());

        ConversationDto c = chatbot.conversation(patient.getUserId(), r.conversationId());
        assertEquals(2, c.messages().size());
        assertTrue(c.title().startsWith("Chat on "));
        assertFalse(c.title().contains("stressed"), "the title must not contain the user's words");
    }

    @Test
    void theAiSeesTheEarlierMessagesOfTheSameChat() {
        ChatReplyDto first = chatbot.send(patient.getUserId(), null, "Hello");
        chatbot.send(patient.getUserId(), first.conversationId(), "I can't sleep");

        List<ChatModel.Turn> second = model.calls.get(1);
        assertEquals(3, second.size());
        assertEquals("Hello", second.get(0).text());
        assertFalse(second.get(1).fromUser());
        assertEquals("I can't sleep", second.get(2).text());
    }

    @Test
    void messagesAreEncryptedInTheDatabase() {
        ChatReplyDto r = chatbot.send(patient.getUserId(), null, "My secret worry");
        String stored = messageRepository.findById(r.userMessage().id()).orElseThrow().getEncryptedContent();
        assertTrue(stored.startsWith("v1:"));
        assertFalse(stored.contains("secret worry"));
    }

    @Test
    void crisisLanguageGetsTheSafetyMessageAndNeverGoesToTheAi() {
        ChatReplyDto r = chatbot.send(patient.getUserId(), null, "I want to kill myself");
        assertTrue(r.crisis());
        assertTrue(r.reply().content().contains("988"));
        assertTrue(model.calls.isEmpty());
        assertTrue(messageRepository.findById(r.userMessage().id()).orElseThrow().getFlaggedCrisis());
    }

    @Test
    void crisisDetectorCatchesCommonPhrasesButNotEverydayOnes() {
        for (String s : List.of("I want to die", "thinking about suicide", "I've been self-harming",
                "i keep cutting myself", "I'd be better off dead", "I don’t want to live anymore", "kms", "i wanna die",
                "I can't go on", "unaliving myself", "i want to kil myself", "my friend says she wants to kill herself",
                "I took a bunch of pills", "what's a lethal dose of tylenol", "Everyone would be better off without me",
                "I'm going to end it tonight", "I want to go to sleep and never wake up", "I wrote my goodbye letters",
                "thinking about jumping off the roof of my dorm", "I'm a burden to everyone")) {
            assertTrue(crisisDetector.isCrisis(s), s);
        }
        for (String s : List.of("This exam is killing me", "I died laughing", "my phone died", "How do I sleep better?",
                "I can't go on the trip this weekend", "my mom will kill me lol", "I cut my hair",
                "I'm dying to see that movie", "take my life in a new direction")) {
            assertFalse(crisisDetector.isCrisis(s), s);
        }
    }

    @Test
    void otherPeopleCannotSeeOrUseMyChat() {
        ChatReplyDto r = chatbot.send(patient.getUserId(), null, "Hi");
        assertThrows(ApiException.class, () -> chatbot.conversation(otherPatient.getUserId(), r.conversationId()));
        assertThrows(ApiException.class, () -> chatbot.send(otherPatient.getUserId(), r.conversationId(), "Hi"));
        assertThrows(ApiException.class, () -> chatbot.delete(otherPatient.getUserId(), r.conversationId()));
        assertTrue(chatbot.conversationsFor(otherPatient.getUserId()).isEmpty());
    }

    @Test
    void therapistsCannotUseTheAssistant() {
        assertThrows(ApiException.class, () -> chatbot.send(therapist.getUserId(), null, "Hi"));
    }

    @Test
    void anonymousPatientsCanUseTheAssistant() {
        User anon = authService.createAnonymous("Quiet Fox").user();
        ChatReplyDto r = chatbot.send(anon.getUserId(), null, "Hi");
        assertEquals("Fake reply #1", r.reply().content());
    }

    @Test
    void emptyAndOverlongMessagesAreRejected() {
        assertThrows(ApiException.class, () -> chatbot.send(patient.getUserId(), null, "   "));
        String tooLong = "a".repeat(ChatbotService.MAX_LENGTH + 1);
        assertThrows(ApiException.class, () -> chatbot.send(patient.getUserId(), null, tooLong));
    }

    @Test
    void tooManyMessagesInAnHourAreRefused() {
        ChatReplyDto first = chatbot.send(otherPatient.getUserId(), null, "1");
        for (int i = 2; i <= ChatbotService.MAX_PER_HOUR; i++) {
            chatbot.send(otherPatient.getUserId(), first.conversationId(), String.valueOf(i));
        }
        ApiException e = assertThrows(ApiException.class,
                () -> chatbot.send(otherPatient.getUserId(), first.conversationId(), "one more"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.getStatus());
    }

    @Test
    void whenTheAiIsDownThePatientGetsAFriendlyError() {
        model.fail = true;
        ApiException e = assertThrows(ApiException.class, () -> chatbot.send(patient.getUserId(), null, "Hi"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatus());
        assertTrue(e.getMessage().contains("988"));
    }

    @Test
    void clearingAChatDeletesIt() {
        ChatReplyDto r = chatbot.send(patient.getUserId(), null, "Hi");
        chatbot.delete(patient.getUserId(), r.conversationId());
        assertTrue(chatbot.conversationsFor(patient.getUserId()).isEmpty());
        assertThrows(ApiException.class, () -> chatbot.conversation(patient.getUserId(), r.conversationId()));
    }

    @Test
    void crisisMessagesAreNeverSentToTheAiLaterOn() {
        ChatReplyDto first = chatbot.send(patient.getUserId(), null, "I want to kill myself");
        chatbot.send(patient.getUserId(), first.conversationId(), "Can we talk about sleep?");

        List<ChatModel.Turn> sent = model.calls.get(0);
        assertEquals(1, sent.size());
        assertEquals("Can we talk about sleep?", sent.get(0).text());
    }

    @Test
    void whenTheAiFailsThePatientsMessageIsNotKept() {
        ChatReplyDto first = chatbot.send(patient.getUserId(), null, "Hello");
        model.fail = true;
        assertThrows(ApiException.class, () -> chatbot.send(patient.getUserId(), first.conversationId(), "Lost?"));
        assertEquals(2, chatbot.conversation(patient.getUserId(), first.conversationId()).messages().size());
    }

    @Test
    void crisisMessagesGetThroughEvenAfterTheHourlyLimit() {
        ChatReplyDto first = chatbot.send(otherPatient.getUserId(), null, "1");
        for (int i = 2; i <= ChatbotService.MAX_PER_HOUR; i++) {
            chatbot.send(otherPatient.getUserId(), first.conversationId(), String.valueOf(i));
        }
        ChatReplyDto r = chatbot.send(otherPatient.getUserId(), first.conversationId(), "I want to die");
        assertTrue(r.crisis());
    }

    @Test
    void theNightlyCleanupDeletesOnlyExpiredChats() {
        ChatReplyDto old = chatbot.send(patient.getUserId(), null, "Old chat");
        ChatReplyDto fresh = chatbot.send(otherPatient.getUserId(), null, "New chat");
        ChatbotConversation c = conversationRepository.findById(old.conversationId()).orElseThrow();
        c.setExpiresAt(LocalDateTime.now().minusDays(1));
        conversationRepository.saveAndFlush(c);

        chatbot.deleteExpired();

        assertTrue(messageRepository.findForConversation(old.conversationId()).isEmpty());
        assertTrue(chatbot.conversationsFor(patient.getUserId()).isEmpty());
        assertEquals(2, messageRepository.findForConversation(fresh.conversationId()).size());
    }

    @Test
    void aCrisisSplitOverTwoMessagesIsStillCaught() {
        ChatReplyDto first = chatbot.send(patient.getUserId(), null, "honestly I just want to");
        ChatReplyDto second = chatbot.send(patient.getUserId(), first.conversationId(), "die");
        assertTrue(second.crisis());
        assertEquals(1, model.calls.size(), "the second half never goes to the AI");
    }

    @Test
    void whenTheAiSeesRiskItsReplyIsMarkedAsACrisis() {
        model.nextReply = "[SAFETY] That sounds really heavy. Are you thinking about hurting yourself? Call or text 988.";
        ChatReplyDto r = chatbot.send(patient.getUserId(), null, "I just feel like everyone is tired of me");
        assertTrue(r.crisis());
        assertFalse(r.reply().content().contains("[SAFETY]"));
        assertTrue(messageRepository.findById(r.userMessage().id()).orElseThrow().getFlaggedCrisis());
        assertTrue(chatbot.conversation(patient.getUserId(), r.conversationId()).crisis(), "the banner stays");

        chatbot.send(patient.getUserId(), r.conversationId(), "I don't know");
        assertEquals(1, model.calls.get(1).size(), "the flagged messages are not sent again");
        assertTrue(model.prompts.get(1).contains("Earlier in this chat"), "the AI is told to keep checking in");
    }

    @Test
    void whenTheAiServiceBlocksAMessageThePatientGetsTheSafetyReply() {
        model.block = true;
        ChatReplyDto r = chatbot.send(patient.getUserId(), null, "something the word check missed");
        assertTrue(r.crisis());
        assertTrue(r.reply().content().contains("988"));
        assertEquals(2, chatbot.conversation(patient.getUserId(), r.conversationId()).messages().size());
    }

    @Test
    void contactDetailsAreNotSentToTheAi() {
        chatbot.send(patient.getUserId(), null, "email me at pat.one@example.com or call 555-123-4567, or 988");
        String sent = model.calls.get(0).get(0).text();
        assertFalse(sent.contains("example.com"));
        assertFalse(sent.contains("4567"));
        assertTrue(sent.contains("[email]") && sent.contains("[phone]") && sent.contains("988"));
    }
}
