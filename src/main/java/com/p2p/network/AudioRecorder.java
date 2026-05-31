package com.p2p.network;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class AudioRecorder {
    private String currentRecordingPath;
    private boolean isRecording;

    public AudioRecorder() {
        this.isRecording = false;
        this.currentRecordingPath = null;
    }

    public String startRecording(String peerName) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String filename = "record_" + peerName + "_" + timestamp + ".wav";

        // Создаём папку для записей если её нет
        File recordsDir = new File("call_records");
        if (!recordsDir.exists()) {
            recordsDir.mkdirs();
        }

        currentRecordingPath = recordsDir.getAbsolutePath() + File.separator + filename;
        isRecording = true;

        System.out.println("Начата запись разговора: " + currentRecordingPath);
        return currentRecordingPath;
    }

    public void stopRecording(byte[] audioData) {
        if (!isRecording || audioData == null || audioData.length == 0) {
            if (currentRecordingPath != null) {
                System.out.println("Нет аудиоданных для сохранения");
            }
            isRecording = false;
            currentRecordingPath = null;
            return;
        }

        try {
            saveToWav(audioData, currentRecordingPath);
            System.out.println("Разговор сохранён: " + currentRecordingPath);
        } catch (IOException e) {
            System.err.println("Ошибка сохранения записи: " + e.getMessage());
            e.printStackTrace();
        } finally {
            isRecording = false;
            currentRecordingPath = null;
        }
    }

    private void saveToWav(byte[] audioData, String filePath) throws IOException {
        ByteArrayInputStream bais = new ByteArrayInputStream(audioData);
        AudioInputStream ais = new AudioInputStream(
                bais,
                com.p2p.audio.AudioFormatConfig.getAudioFormat(),
                audioData.length / com.p2p.audio.AudioFormatConfig.getFrameSize()
        );

        File file = new File(filePath);
        AudioSystem.write(ais, AudioFileFormat.Type.WAVE, file);
        ais.close();
        bais.close();
    }

    public String getCurrentRecordingPath() {
        return currentRecordingPath;
    }

    public boolean isRecording() {
        return isRecording;
    }
}