package com.socialmedia.controller;

import com.socialmedia.dto.MessageRequest;
import com.socialmedia.dto.MessageResponse;
import com.socialmedia.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/messages")
@Tag(name = "Messages", description = "Direct messaging, conversations, and read receipts")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @PostMapping("/send")
    @Operation(summary = "Send a direct message by recipient ID, username, or email")
    public ResponseEntity<MessageResponse> sendMessage(@Valid @RequestBody MessageRequest messageRequest,
                                                       Authentication authentication) {
        MessageResponse message = messageService.sendMessage(authentication.getName(), messageRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(message);
    }

    @GetMapping("/conversation/{userIdentifier}")
    @Operation(summary = "Fetch messages between the current user and another user (by username, ID, or email)")
    public ResponseEntity<List<MessageResponse>> getConversation(@PathVariable String userIdentifier,
                                                                 Authentication authentication) {
        return ResponseEntity.ok(messageService.getConversation(authentication.getName(), userIdentifier));
    }

    @GetMapping("/conversations")
    @Operation(summary = "List conversation summaries for the current user (public partner profiles)")
    public ResponseEntity<Map<String, Object>> getAllConversations(Authentication authentication) {
        return ResponseEntity.ok(messageService.getAllConversations(authentication.getName()));
    }

    @PutMapping("/{messageId}/read")
    @Operation(summary = "Mark a received message as read")
    public ResponseEntity<Map<String, Boolean>> markAsRead(@PathVariable String messageId,
                                                           Authentication authentication) {
        messageService.markAsRead(messageId, authentication.getName());
        return ResponseEntity.ok(Map.of("success", true));
    }

    @GetMapping("/unread")
    @Operation(summary = "List unread messages for the current user")
    public ResponseEntity<List<MessageResponse>> getUnreadMessages(Authentication authentication) {
        return ResponseEntity.ok(messageService.getUnreadMessages(authentication.getName()));
    }
}
