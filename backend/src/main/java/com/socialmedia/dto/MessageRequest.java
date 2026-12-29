package com.socialmedia.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class MessageRequest {
    private Long recipientId;

    private String recipientUsername;

    @Email(message = "Recipient email should be valid")
    private String recipientEmail;

    @NotBlank(message = "Content is required")
    @Size(max = 1000, message = "Message content must not exceed 1000 characters")
    private String content;

    private String mediaData;

    @Size(max = 100, message = "Media type must not exceed 100 characters")
    private String mediaType;

    @Size(max = 255, message = "Media filename must not exceed 255 characters")
    private String mediaFilename;

    public MessageRequest() {}

    public MessageRequest(String recipientEmail, String content) {
        this.recipientEmail = recipientEmail;
        this.content = content;
    }

    public static MessageRequest toUsername(String recipientUsername, String content) {
        MessageRequest req = new MessageRequest();
        req.setRecipientUsername(recipientUsername);
        req.setContent(content);
        return req;
    }

    public static MessageRequest toId(Long recipientId, String content) {
        MessageRequest req = new MessageRequest();
        req.setRecipientId(recipientId);
        req.setContent(content);
        return req;
    }

    public Long getRecipientId() { return recipientId; }
    public void setRecipientId(Long recipientId) { this.recipientId = recipientId; }

    public String getRecipientUsername() { return recipientUsername; }
    public void setRecipientUsername(String recipientUsername) { this.recipientUsername = recipientUsername; }

    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getMediaData() { return mediaData; }
    public void setMediaData(String mediaData) { this.mediaData = mediaData; }

    public String getMediaType() { return mediaType; }
    public void setMediaType(String mediaType) { this.mediaType = mediaType; }

    public String getMediaFilename() { return mediaFilename; }
    public void setMediaFilename(String mediaFilename) { this.mediaFilename = mediaFilename; }
}
