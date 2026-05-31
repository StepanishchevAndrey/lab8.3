package com.p2p.audio;

import javax.sound.sampled.*;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public class AudioPlayer {
    private SourceDataLine line;
    private volatile boolean running;
    private Queue<byte[]> audioQueue;
    private Thread playbackThread;

    public AudioPlayer() {
        this.audioQueue = new ConcurrentLinkedQueue<>();
    }

    public boolean initialize() {
        try {
            AudioFormat format = AudioFormatConfig.getAudioFormat();
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);

            if (!AudioSystem.isLineSupported(info)) {
                System.err.println("Аудио линия не поддерживается");
                return false;
            }

            line = (SourceDataLine) AudioSystem.getLine(info);
            line.open(format, AudioFormatConfig.BUFFER_SIZE);
            return true;
        } catch (LineUnavailableException e) {
            e.printStackTrace();
            return false;
        }
    }

    public void startPlayback() {
        if (line != null && !running) {
            running = true;
            line.start();
            playbackThread = new Thread(this::playbackLoop);
            playbackThread.start();
        }
    }

    public void stopPlayback() {
        running = false;
        if (playbackThread != null) {
            try {
                playbackThread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (line != null) {
            line.stop();
            line.flush();
            audioQueue.clear();
        }
    }

    private void playbackLoop() {
        while (running) {
            byte[] data = audioQueue.poll();
            if (data != null && data.length > 0) {
                line.write(data, 0, data.length);
            } else {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    public void playAudio(byte[] data) {
        if (running && data != null && data.length > 0) {
            audioQueue.offer(data);
        }
    }

    public void close() {
        running = false;
        if (line != null) {
            line.close();
        }
    }
}