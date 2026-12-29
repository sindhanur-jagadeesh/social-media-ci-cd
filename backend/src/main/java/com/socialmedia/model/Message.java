package com.socialmedia.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "messages",
        indexes = {
                @Index(name = "idx_messages_sender_recipient_ts", columnList = "sender_email, recipient_email, timestamp"),
                @Index(name = "idx_messages_recipient_sender_ts", columnList = "recipient_email, sender_email, timestamp"),
                @Index(name = "idx_messages_recipient_read_deleted", columnList = "recipient_email, is_read, deleted")
        }
)
public class Message {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Sender email is required")
    @Column(name = "sender_email", nullable = false)
    private String senderEmail;

    @NotBlank(message = "Recipient email is required")
    @Column(name = "recipient_email", nullable = false)
    private String recipientEmail;

    @NotBlank(message = "Content is required")
    @Size(max = 1000, message = "Message content must not exceed 1000 characters")
    @Column(length = 1000, nullable = false)
    private String content;

    @Column(nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(nullable = false)
    private boolean deleted = false;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String mediaData;

    private String mediaType;
    private String mediaFilename;

    public Message() {
        this.timestamp = LocalDateTime.now();
    }

    public Message(String senderEmail, String recipientEmail, String content) {
        this();
        this.senderEmail = senderEmail;
        this.recipientEmail = recipientEmail;
        this.content = content;
    }

    @PrePersist
    protected void onCreate() {
        if (this.timestamp == null) {
            this.timestamp = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSenderEmail() { return senderEmail; }
    public void setSenderEmail(String senderEmail) { this.senderEmail = senderEmail; }

    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }

    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    public String getMediaData() { return mediaData; }
    public void setMediaData(String mediaData) { this.mediaData = mediaData; }

    public String getMediaType() { return mediaType; }
    public void setMediaType(String mediaType) { this.mediaType = mediaType; }

    public String getMediaFilename() { return mediaFilename; }
    public void setMediaFilename(String mediaFilename) { this.mediaFilename = mediaFilename; }
}
