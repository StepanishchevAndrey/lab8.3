package com.p2p.audio;

import javax.sound.sampled.*;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.function.Consumer;

public class AudioCapture {
    private TargetDataLine line;
    private volatile boolean running;
    private Consumer<byte[]> onAudioData;
    private ByteArrayOutputStream recordingBuffer;
    private boolean isRecording;
    private Thread captureThread;

    public AudioCapture(Consumer<byte[]> onAudioData) {
        this.onAudioData = onAudioData;
        this.recordingBuffer = new ByteArrayOutputStream();
        this.isRecording = false;
    }

    public boolean initialize() {
        try {
            AudioFormat format = AudioFormatConfig.getAudioFormat();
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);

            if (!AudioSystem.isLineSupported(info)) {
                System.err.println("Аудио линия не поддерживается");
                return false;
            }

            line = (TargetDataLine) AudioSystem.getLine(info);
            line.open(format, AudioFormatConfig.BUFFER_SIZE);
            return true;
        } catch (LineUnavailableException e) {
            e.printStackTrace();
            return false;
        }
    }

    public void startCapture() {
        if (line != null && !running) {
            running = true;
            line.start();
            captureThread = new Thread(this::captureLoop);
            captureThread.start();
        }
    }

    public void stopCapture() {
        running = false;
        if (captureThread != null) {
            try {
                captureThread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (line != null) {
            line.stop();
            line.flush();
        }
    }

    private void captureLoop() {
        byte[] buffer = new byte[AudioFormatConfig.BUFFER_SIZE];

        while (running) {
            int bytesRead = line.read(buffer, 0, buffer.length);
            if (bytesRead > 0) {
                byte[] data = new byte[bytesRead];
                System.arraycopy(buffer, 0, data, 0, bytesRead);

                if (onAudioData != null) {
                    onAudioData.accept(data);
                }

                if (isRecording) {
                    try {
                        recordingBuffer.write(data);
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }
        }
    }

    public void enableRecording(boolean enable) {
        this.isRecording = enable;
        if (!enable && recordingBuffer.size() > 0) {
            recordingBuffer.reset();
        }
    }

    public byte[] getRecordedData() {
        return recordingBuffer.toByteArray();
    }

    public void clearRecordingBuffer() {
        recordingBuffer.reset();
    }

    public boolean isRecording() {
        return isRecording;
    }

    public void close() {
        running = false;
        if (line != null) {
            line.close();
        }
    }
}