package com.p2p.network;

import com.p2p.audio.AudioCapture;
import com.p2p.audio.AudioPlayer;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

public class UDPAudioStream {
    private DatagramSocket udpSocket;
    private int localPort;
    private InetAddress remoteAddress;
    private int remotePort;

    private AudioCapture audioCapture;
    private AudioPlayer audioPlayer;
    private AudioRecorder audioRecorder;

    private volatile boolean isCallActive;
    private Thread receiveThread;

    public UDPAudioStream(int localPort) {
        this.localPort = localPort;
        this.audioRecorder = new AudioRecorder();
    }

    public boolean initialize() {
        try {
            udpSocket = new DatagramSocket(localPort);
            audioCapture = new AudioCapture(this::sendAudioData);
            audioPlayer = new AudioPlayer();

            return audioCapture.initialize() && audioPlayer.initialize();
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public void startCall(InetAddress remoteAddress, int remotePort) {
        this.remoteAddress = remoteAddress;
        this.remotePort = remotePort;
        this.isCallActive = true;

        audioCapture.startCapture();
        audioPlayer.startPlayback();

        receiveThread = new Thread(this::receiveLoop);
        receiveThread.start();
    }

    public void endCall() {
        isCallActive = false;

        if (audioCapture.isRecording()) {
            stopRecording();
        }

        audioCapture.stopCapture();
        audioPlayer.stopPlayback();

        if (receiveThread != null) {
            try {
                receiveThread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void sendAudioData(byte[] data) {
        if (isCallActive && remoteAddress != null && data != null && data.length > 0) {
            try {
                DatagramPacket packet = new DatagramPacket(data, data.length, remoteAddress, remotePort);
                udpSocket.send(packet);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private void receiveLoop() {
        byte[] buffer = new byte[4096];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

        while (isCallActive) {
            try {
                udpSocket.receive(packet);
                byte[] data = new byte[packet.getLength()];
                System.arraycopy(packet.getData(), 0, data, 0, packet.getLength());
                audioPlayer.playAudio(data);
            } catch (Exception e) {
                if (isCallActive) {
                    e.printStackTrace();
                }
            }
        }
    }

    public void startRecording(String peerName) {
        if (isCallActive && !audioCapture.isRecording()) {
            String filePath = audioRecorder.startRecording(peerName);
            audioCapture.enableRecording(true);
            System.out.println("Запись начата: " + filePath);
        }
    }

    public void stopRecording() {
        if (audioCapture.isRecording()) {
            audioCapture.enableRecording(false);
            byte[] recordedData = audioCapture.getRecordedData();
            audioRecorder.stopRecording(recordedData);
            audioCapture.clearRecordingBuffer();
            System.out.println("Запись остановлена");
        }
    }

    public boolean isRecording() {
        return audioCapture.isRecording();
    }

    public void close() {
        isCallActive = false;
        if (audioCapture != null) {
            audioCapture.close();
        }
        if (audioPlayer != null) {
            audioPlayer.close();
        }
        if (udpSocket != null && !udpSocket.isClosed()) {
            udpSocket.close();
        }
    }
}