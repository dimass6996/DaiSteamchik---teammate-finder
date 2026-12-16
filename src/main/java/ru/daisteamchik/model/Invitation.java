package ru.daisteamchik.model;

import java.time.Instant;
import java.util.Objects;

public class Invitation {
    private final long id;
    private final long senderId;
    private final long recipientId;
    private final String message;
    private final String contact;
    private final Instant createdAt;
    private Status status;

    public Invitation(long id, long senderId, long recipientId, String message,
                      String contact, Status status, Instant createdAt) {
        this.id = id;
        this.senderId = senderId;
        this.recipientId = recipientId;
        this.message = Objects.requireNonNull(message, "message");
        this.contact = Objects.requireNonNull(contact, "contact");
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public long getId() { return id; }
    public long getSenderId() { return senderId; }
    public long getRecipientId() { return recipientId; }
    public String getMessage() { return message; }
    public String getContact() { return contact; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }

    public void setStatus(Status status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    public enum Status {
        OPEN,
        ACCEPTED,
        DECLINED
    }
}
