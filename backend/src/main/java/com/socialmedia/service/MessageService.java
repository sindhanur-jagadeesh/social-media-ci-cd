package com.socialmedia.service;

import com.socialmedia.dto.MessageRequest;
import com.socialmedia.dto.UserResponse;
import com.socialmedia.exception.ApiException;
import com.socialmedia.model.Message;
import com.socialmedia.model.User;
import com.socialmedia.repository.MessageRepository;
import com.socialmedia.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    public MessageService(MessageRepository messageRepository, UserRepository userRepository) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Message sendMessage(String senderEmail, MessageRequest messageRequest) {
        String normalizedSender = normalizeEmail(senderEmail);
        String normalizedRecipient = normalizeEmail(messageRequest.getRecipientEmail());

        if (normalizedSender.equals(normalizedRecipient)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot send a message to yourself");
        }

        userRepository.findByEmail(normalizedSender)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Sender not found"));

        userRepository.findByEmail(normalizedRecipient)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recipient not found"));

        Message message = new Message(normalizedSender, normalizedRecipient, messageRequest.getContent().trim());

        if (messageRequest.getMediaData() != null && !messageRequest.getMediaData().isEmpty()) {
            message.setMediaData(messageRequest.getMediaData());
            message.setMediaType(messageRequest.getMediaType());
            message.setMediaFilename(messageRequest.getMediaFilename());
        }

        return messageRepository.save(message);
    }

    @Transactional(readOnly = true)
    public List<Message> getConversation(String userEmail1, String userEmail2) {
        return messageRepository.findConversationBetweenUsers(
                normalizeEmail(userEmail1),
                normalizeEmail(userEmail2)
        );
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAllConversations(String userEmail) {
        String normalizedEmail = normalizeEmail(userEmail);
        List<Message> allMessages = messageRepository.findAllUserMessages(normalizedEmail);

        Map<String, List<Message>> conversationMap = new LinkedHashMap<>();
        for (Message message : allMessages) {
            String partnerEmail = message.getSenderEmail().equals(normalizedEmail)
                    ? message.getRecipientEmail()
                    : message.getSenderEmail();
            conversationMap.computeIfAbsent(partnerEmail, k -> new ArrayList<>()).add(message);
        }

        // Batch-load partners in a single query (avoids N+1 lookups)
        Map<String, User> partnersByEmail = conversationMap.isEmpty()
                ? Map.of()
                : userRepository.findByEmailIn(conversationMap.keySet()).stream()
                        .collect(Collectors.toMap(User::getEmail, Function.identity()));

        List<Map<String, Object>> conversations = new ArrayList<>();
        for (Map.Entry<String, List<Message>> entry : conversationMap.entrySet()) {
            User partner = partnersByEmail.get(entry.getKey());
            if (partner == null) {
                continue;
            }
            List<Message> messages = entry.getValue();
            messages.sort(Comparator.comparing(Message::getTimestamp).reversed());

            long unreadCount = messages.stream()
                    .filter(m -> !m.isRead() && m.getRecipientEmail().equals(normalizedEmail))
                    .count();

            Map<String, Object> conversation = new LinkedHashMap<>();
            conversation.put("partner", UserResponse.from(partner));
            conversation.put("lastMessage", messages.get(0));
            conversation.put("unreadCount", unreadCount);
            conversations.add(conversation);
        }

        conversations.sort((a, b) -> {
            Message lastA = (Message) a.get("lastMessage");
            Message lastB = (Message) b.get("lastMessage");
            return lastB.getTimestamp().compareTo(lastA.getTimestamp());
        });

        return Map.of("conversations", conversations);
    }

    @Transactional
    public void markAsRead(String messageId, String userEmail) {
        Long parsedId;
        try {
            parsedId = Long.valueOf(messageId);
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid message ID format");
        }

        Message message = messageRepository.findById(parsedId)
                .filter(m -> !m.isDeleted())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Message not found"));

        if (!message.getRecipientEmail().equals(normalizeEmail(userEmail))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Not authorized to mark this message as read");
        }

        message.setRead(true);
        messageRepository.save(message);
    }

    @Transactional(readOnly = true)
    public List<Message> getUnreadMessages(String userEmail) {
        return messageRepository.findUnreadMessages(normalizeEmail(userEmail));
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
