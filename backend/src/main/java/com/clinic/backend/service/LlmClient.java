package com.clinic.backend.service;

import java.util.List;

// Talks to a large language model. AiService depends on this interface, not on Groq directly,
// so the tests can replace it with a mock and never call the real API.
public interface LlmClient {

    // Sends the conversation and returns the model's reply as raw text (a JSON object in our case).
    String complete(List<Message> messages);

    // One message in the OpenAI-style format: role is "system", "user" or "assistant".
    record Message(String role, String content) {
        public static Message system(String content) {
            return new Message("system", content);
        }

        public static Message user(String content) {
            return new Message("user", content);
        }

        public static Message assistant(String content) {
            return new Message("assistant", content);
        }
    }
}
