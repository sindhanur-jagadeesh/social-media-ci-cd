package com.socialmedia.service;

import com.socialmedia.dto.MessageRequest;
import com.socialmedia.dto.MessageResponse;
import com.socialmedia.dto.PublicUserResponse;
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
    public MessageResponse sendMessage(String senderEmail, MessageRequest messageRequest) {
        String normalizedSender = normalizeEmail(senderEmail);
        User sender = userRepository.findByEmail(normalizedSender)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Sender not found"));

        User recipient = resolveRecipient(messageRequest)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recipient not found"));

        if (sender.getId().equals(recipient.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot send a message to yourself");
        }

        Message message = new Message(sender.getEmail(), recipient.getEmail(), messageRequest.getContent().trim());

        if (messageRequest.getMediaData() != null && !messageRequest.getMediaData().isEmpty()) {
            message.setMediaData(messageRequest.getMediaData());
            message.setMediaType(messageRequest.getMediaType());
            message.setMediaFilename(messageRequest.getMediaFilename());
        }

        Message saved = messageRepository.save(message);
        return MessageResponse.from(saved, sender, recipient);
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> getConversation(String currentUserEmail, String partnerIdentifier) {
        String normalizedCurrent = normalizeEmail(currentUserEmail);
        User currentUser = userRepository.findByEmail(normalizedCurrent)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Current user not found"));

        User partner = resolveUserByIdentifier(partnerIdentifier)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        List<Message> messages = messageRepository.findConversationBetweenUsers(currentUser.getEmail(), partner.getEmail());
        Map<String, User> usersByEmail = Map.of(
                currentUser.getEmail(), currentUser,
                partner.getEmail(), partner
        );
        return messages.stream()
                .map(m -> MessageResponse.from(m, usersByEmail.get(m.getSenderEmail()), usersByEmail.get(m.getRecipientEmail())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAllConversations(String userEmail) {
        String normalizedEmail = normalizeEmail(userEmail);
        User currentUser = userRepository.findByEmail(normalizedEmail)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Current user not found"));

        List<Message> allMessages = messageRepository.findAllUserMessages(normalizedEmail);

        Map<String, List<Message>> conversationMap = new LinkedHashMap<>();
        for (Message message : allMessages) {
            String partnerEmail = message.getSenderEmail().equals(normalizedEmail)
                    ? message.getRecipientEmail()
                    : message.getSenderEmail();
            conversationMap.computeIfAbsent(partnerEmail, k -> new ArrayList<>()).add(message);
        }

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

            Message latest = messages.get(0);
            User sender = latest.getSenderEmail().equals(normalizedEmail) ? currentUser : partner;
            User recipient = latest.getRecipientEmail().equals(normalizedEmail) ? currentUser : partner;

            Map<String, Object> conversation = new LinkedHashMap<>();
            conversation.put("partner", PublicUserResponse.from(partner));
            conversation.put("lastMessage", MessageResponse.from(latest, sender, recipient));
            conversation.put("unreadCount", unreadCount);
            conversations.add(conversation);
        }

        conversations.sort((a, b) -> {
            MessageResponse lastA = (MessageResponse) a.get("lastMessage");
            MessageResponse lastB = (MessageResponse) b.get("lastMessage");
            return lastB.timestamp().compareTo(lastA.timestamp());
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
    public List<MessageResponse> getUnreadMessages(String userEmail) {
        String normalizedEmail = normalizeEmail(userEmail);
        User currentUser = userRepository.findByEmail(normalizedEmail)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Current user not found"));

        List<Message> unread = messageRepository.findUnreadMessages(normalizedEmail);
        if (unread.isEmpty()) {
            return List.of();
        }
        Set<String> senderEmails = unread.stream().map(Message::getSenderEmail).collect(Collectors.toSet());
        Map<String, User> sendersByEmail = userRepository.findByEmailIn(senderEmails).stream()
                .collect(Collectors.toMap(User::getEmail, Function.identity()));

        return unread.stream()
                .map(m -> MessageResponse.from(m, sendersByEmail.get(m.getSenderEmail()), currentUser))
                .toList();
    }

    private Optional<User> resolveRecipient(MessageRequest request) {
        if (request.getRecipientId() != null) {
            return userRepository.findById(request.getRecipientId());
        }
        if (request.getRecipientUsername() != null && !request.getRecipientUsername().trim().isEmpty()) {
            return userRepository.findByUsernameIgnoreCase(request.getRecipientUsername().trim());
        }
        if (request.getRecipientEmail() != null && !request.getRecipientEmail().trim().isEmpty()) {
            return userRepository.findByEmailIgnoreCase(request.getRecipientEmail().trim());
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "Recipient identifier is required");
    }

    private Optional<User> resolveUserByIdentifier(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) {
            return Optional.empty();
        }
        String trimmed = identifier.trim();
        if (trimmed.contains("@")) {
            return userRepository.findByEmailIgnoreCase(trimmed);
        }
        Optional<User> byUsername = userRepository.findByUsernameIgnoreCase(trimmed);
        if (byUsername.isPresent()) {
            return byUsername;
        }
        try {
            return userRepository.findById(Long.valueOf(trimmed));
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
