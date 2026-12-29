package com.socialmedia.service;

import com.socialmedia.dto.MessageRequest;
import com.socialmedia.dto.MessageResponse;
import com.socialmedia.exception.ApiException;
import com.socialmedia.model.Message;
import com.socialmedia.model.User;
import com.socialmedia.repository.MessageRepository;
import com.socialmedia.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private MessageService messageService;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        alice = new User("alice", "Alice", "alice@example.com", "pw1");
        alice.setId(1L);
        bob = new User("bob", "Bob", "bob@example.com", "pw2");
        bob.setId(2L);
    }

    @Test
    void sendMessageSucceedsAndPreventsSelfMessage() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(alice));

        assertThatThrownBy(() -> messageService.sendMessage("alice@example.com",
                new MessageRequest("alice@example.com", "hi me")))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        when(userRepository.findByUsernameIgnoreCase("bob")).thenReturn(Optional.of(bob));
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> {
            Message m = inv.getArgument(0);
            m.setId(42L);
            return m;
        });

        MessageResponse saved = messageService.sendMessage("alice@example.com",
                MessageRequest.toUsername("bob", "  Hello Bob!  "));
        assertThat(saved.id()).isEqualTo(42L);
        assertThat(saved.senderUsername()).isEqualTo("alice");
        assertThat(saved.recipientUsername()).isEqualTo("bob");
        assertThat(saved.content()).isEqualTo("Hello Bob!");

        assertThatThrownBy(() -> messageService.sendMessage("alice@example.com", new MessageRequest()))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void markAsReadEnforcesRecipientOwnershipAndIdValidation() {
        Message message = new Message("alice@example.com", "bob@example.com", "Hello");
        message.setId(5L);
        when(messageRepository.findById(5L)).thenReturn(Optional.of(message));

        // Sender cannot mark recipient's message as read
        assertThatThrownBy(() -> messageService.markAsRead("5", "alice@example.com"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);

        // Recipient can mark as read
        messageService.markAsRead("5", "bob@example.com");
        assertThat(message.isRead()).isTrue();
        verify(messageRepository).save(message);

        // Invalid numeric ID returns 400
        assertThatThrownBy(() -> messageService.markAsRead("abc", "bob@example.com"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
