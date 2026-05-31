package com.p2p.model;

import java.time.LocalDateTime;
import java.time.Duration;
import java.time.format.DateTimeFormatter;

public class CallSession {
    private PeerInfo peer;
    private boolean isIncoming;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private boolean isRecording;
    private String recordingFilePath;

    public CallSession(PeerInfo peer, boolean isIncoming) {
        this.peer = peer;
        this.isIncoming = isIncoming;
        this.startTime = LocalDateTime.now();
        this.isRecording = false;
        this.recordingFilePath = null;
    }

    public PeerInfo getPeer() { return peer; }
    public boolean isIncoming() { return isIncoming; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }

    public boolean isRecording() { return isRecording; }
    public void setRecording(boolean recording) { isRecording = recording; }

    public String getRecordingFilePath() { return recordingFilePath; }
    public void setRecordingFilePath(String path) { this.recordingFilePath = path; }

    public Duration getDuration() {
        if (endTime == null) {
            return Duration.between(startTime, LocalDateTime.now());
        }
        return Duration.between(startTime, endTime);
    }

    public String getFormattedDuration() {
        Duration duration = getDuration();
        long hours = duration.toHours();
        long minutes = duration.toMinutes() % 60;
        long seconds = duration.getSeconds() % 60;
        return String.format("%02d:%02d:%02d", hours, minutes, seconds);
    }

    public String getFormattedStartTime() {
        return startTime.format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }

    public String getSummary() {
        return String.format("%s - %s (%s)",
                peer.getNickname(),
                isIncoming ? "входящий" : "исходящий",
                getFormattedDuration());
    }
}