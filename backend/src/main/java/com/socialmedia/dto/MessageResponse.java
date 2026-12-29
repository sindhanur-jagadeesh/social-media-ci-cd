package com.socialmedia.dto;

import com.socialmedia.model.Message;
import com.socialmedia.model.User;

import java.time.LocalDateTime;

public record MessageResponse(
        Long id,
        Long senderId,
        String senderUsername,
        Long recipientId,
        String recipientUsername,
        String content,
        LocalDateTime timestamp,
        boolean read,
        String mediaData,
        String mediaType,
        String mediaFilename
) {
    public static MessageResponse from(Message message, User sender, User recipient) {
        return new MessageResponse(
                message.getId(),
                sender != null ? sender.getId() : null,
                sender != null ? sender.getUsername() : null,
                recipient != null ? recipient.getId() : null,
                recipient != null ? recipient.getUsername() : null,
                message.getContent(),
                message.getTimestamp(),
                message.isRead(),
                message.getMediaData(),
                message.getMediaType(),
                message.getMediaFilename()
        );
    }
}
