package com.socialmedia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialmedia.dto.LoginRequest;
import com.socialmedia.dto.MessageRequest;
import com.socialmedia.dto.SignupRequest;
import com.socialmedia.dto.UpdateProfileRequest;
import com.socialmedia.repository.MessageRepository;
import com.socialmedia.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SocialMediaApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MessageRepository messageRepository;

    @BeforeEach
    void cleanDatabase() {
        messageRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String signupAndGetToken(String username, String displayName, String email, String password) throws Exception {
        SignupRequest request = new SignupRequest(username, displayName, email, password);
        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email.toLowerCase()))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("password");
        return objectMapper.readTree(body).get("token").asText();
    }

    private void assertNoPrivateAccountFields(String jsonBody) {
        assertThat(jsonBody)
                .doesNotContain("\"password\"")
                .doesNotContain("\"email\"")
                .doesNotContain("\"birthDate\"")
                .doesNotContain("\"lastModified\"")
                .doesNotContain("\"active\"")
                .doesNotContain("\"senderEmail\"")
                .doesNotContain("\"recipientEmail\"");
    }

    @Test
    void fullAuthProfileFollowAndMessagingWorkflowWithPrivacyGuards() throws Exception {
        // 1. Unauthenticated protected request returns 401
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 2. Register two users
        String aliceToken = signupAndGetToken("alice_dev", "Alice Dev", "alice@example.com", "password123");
        String bobToken = signupAndGetToken("bob_ops", "Bob Ops", "bob@example.com", "password123");

        // 3. Duplicate signup returns 409 Conflict
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new SignupRequest("alice_dev", "Alice 2", "alice2@example.com", "password123"))))
                .andExpect(status().isConflict());

        // 4. Login works and password is never returned; own account retains email
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("alice@example.com", "password123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("alice@example.com"))
                .andReturn();
        assertThat(loginResult.getResponse().getContentAsString()).doesNotContain("password");

        // 5. Private self endpoints (/me & /users/profile) keep birthDate and email for the owner
        UpdateProfileRequest profileUpdate = new UpdateProfileRequest();
        profileUpdate.setBio("Spring Boot & Kubernetes");
        profileUpdate.setLocation("India");
        profileUpdate.setBirthDate("1998-05-10");
        MvcResult updateResult = mockMvc.perform(put("/api/users/profile")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(profileUpdate)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("Spring Boot & Kubernetes"))
                .andExpect(jsonPath("$.birthDate").value("1998-05-10"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andReturn();
        assertThat(updateResult.getResponse().getContentAsString()).doesNotContain("password");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice_dev"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.birthDate").value("1998-05-10"));

        // 6. User discovery & search return PublicUserResponse ONLY (no email/birthDate/lastModified/active/password)
        MvcResult usersResult = mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andReturn();
        assertNoPrivateAccountFields(usersResult.getResponse().getContentAsString());

        MvcResult searchResult = mockMvc.perform(get("/api/users/search?query=alice")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("alice_dev"))
                .andReturn();
        assertNoPrivateAccountFields(searchResult.getResponse().getContentAsString());

        // 7. Follow and unfollow by username return PublicUserResponse
        MvcResult followResult = mockMvc.perform(post("/api/users/follow/bob_ops")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followers").value(1))
                .andReturn();
        assertNoPrivateAccountFields(followResult.getResponse().getContentAsString());

        // 8. Send message by username returns MessageResponse (no emails leaked)
        MvcResult sendResult = mockMvc.perform(post("/api/messages/send")
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(MessageRequest.toUsername("bob_ops", "Hey Bob!"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.content").value("Hey Bob!"))
                .andExpect(jsonPath("$.senderUsername").value("alice_dev"))
                .andExpect(jsonPath("$.recipientUsername").value("bob_ops"))
                .andReturn();
        assertNoPrivateAccountFields(sendResult.getResponse().getContentAsString());

        JsonNode sentJson = objectMapper.readTree(sendResult.getResponse().getContentAsString());
        long messageId = sentJson.get("id").asLong();

        // Sender trying to mark recipient's message read -> 403 Forbidden
        mockMvc.perform(put("/api/messages/" + messageId + "/read")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isForbidden());

        // Recipient marks message read -> 200 OK
        mockMvc.perform(put("/api/messages/" + messageId + "/read")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Conversation list returns PublicUserResponse partner + MessageResponse without private fields
        MvcResult conversationsResult = mockMvc.perform(get("/api/messages/conversations")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversations[0].partner.username").value("alice_dev"))
                .andExpect(jsonPath("$.conversations[0].unreadCount").value(0))
                .andReturn();
        assertNoPrivateAccountFields(conversationsResult.getResponse().getContentAsString());

        // Conversation thread by username returns MessageResponse without private fields
        MvcResult threadResult = mockMvc.perform(get("/api/messages/conversation/alice_dev")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("Hey Bob!"))
                .andReturn();
        assertNoPrivateAccountFields(threadResult.getResponse().getContentAsString());

        // Unfollow by username restores follower count to 0
        mockMvc.perform(delete("/api/users/follow/bob_ops")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followers").value(0));

        // Missing user returns 404
        mockMvc.perform(get("/api/users/99999")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void validationAndHealthEndpointsWork() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("PulseSocial API"));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new SignupRequest("a", "", "bad-email", "123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.username").exists())
                .andExpect(jsonPath("$.fieldErrors.displayName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }
}
