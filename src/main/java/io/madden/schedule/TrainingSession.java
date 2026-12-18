package io.madden.schedule;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
public class TrainingSession {
    public enum Type { CLASS, PT }
    public enum Status { SCHEDULED, COMPLETED, CLIENT_NO_SHOW, CANCELLED }

    @Id @GeneratedValue private Long id;
    private String title;
    @Enumerated(EnumType.STRING) private Type type;
    private String trainerEmail;
    /** Local gym time (Nairobi), so no time-zone conversion is needed on screen. */
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private int capacity;
    private String room;
    @Enumerated(EnumType.STRING) private Status status = Status.SCHEDULED;

    protected TrainingSession() {}
    public TrainingSession(String title, Type type, String trainerEmail, LocalDateTime startTime,
            LocalDateTime endTime, int capacity, String room) {
        this.title = title; this.type = type; this.trainerEmail = trainerEmail; this.startTime = startTime;
        this.endTime = endTime; this.capacity = type == Type.PT ? 1 : capacity; this.room = room;
    }
    public Long getId() { return id; }
    public String getTitle() { return title; }
    public Type getType() { return type; }
    public String getTrainerEmail() { return trainerEmail; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public int getCapacity() { return capacity; }
    public String getRoom() { return room; }
    public Status getStatus() { return status; }
    void setStatus(Status status) { this.status = status; }
}
