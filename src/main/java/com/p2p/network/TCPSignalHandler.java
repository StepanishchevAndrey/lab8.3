package com.p2p.network;

import com.p2p.model.PeerInfo;

import java.io.*;
import java.net.*;
import java.util.function.Consumer;

public class TCPSignalHandler {
    private ServerSocket serverSocket;
    private int listeningPort;
    private Consumer<PeerInfo> onIncomingCall;
    private Consumer<String> onCallEnd;
    private volatile boolean running;
    private Socket currentSocket;
    private PrintWriter currentWriter;
    private BufferedReader currentReader;

    public TCPSignalHandler(Consumer<PeerInfo> onIncomingCall, Consumer<String> onCallEnd) {
        this.onIncomingCall = onIncomingCall;
        this.onCallEnd = onCallEnd;
    }

    public boolean startListening(int port) {
        this.listeningPort = port;
        try {
            serverSocket = new ServerSocket(port);
            running = true;
            new Thread(this::acceptLoop).start();
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket clientSocket = serverSocket.accept();
                handleConnection(clientSocket);
            } catch (IOException e) {
                if (running) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void handleConnection(Socket socket) {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            String message = reader.readLine();

            if (message != null && message.startsWith("CALL_START")) {
                String[] parts = message.split("\\|");
                if (parts.length >= 3) {
                    String nickname = parts[1];
                    String ip = parts[2];

                    PeerInfo caller = new PeerInfo(nickname, InetAddress.getByName(ip), socket.getPort());
                    currentSocket = socket;
                    currentWriter = new PrintWriter(socket.getOutputStream(), true);
                    currentReader = reader;

                    // Запускаем слушатель для этого сокета
                    new Thread(() -> listenForMessages(socket, reader)).start();

                    if (onIncomingCall != null) {
                        onIncomingCall.accept(caller);
                    }
                }
            } else if (message != null && message.startsWith("CALL_END")) {
                if (onCallEnd != null) {
                    onCallEnd.accept(message);
                }
                closeCurrentConnection();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void listenForMessages(Socket socket, BufferedReader reader) {
        try {
            String message;
            while ((message = reader.readLine()) != null) {
                if (message.startsWith("CALL_END")) {
                    if (onCallEnd != null) {
                        onCallEnd.accept(message);
                    }
                    break;
                } else if (message.startsWith("CALL_ACCEPTED")) {
                    System.out.println("Звонок принят");
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            closeCurrentConnection();
        }
    }

    public boolean initiateCall(PeerInfo target) {
        try {
            Socket socket = new Socket(target.getAddress(), target.getPort());
            PrintWriter writer = new PrintWriter(socket.getOutputStream(), true);
            String message = String.format("CALL_START|%s|%s",
                    target.getNickname(),
                    InetAddress.getLocalHost().getHostAddress());
            writer.println(message);

            currentSocket = socket;
            currentWriter = writer;
            currentReader = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            new Thread(() -> listenForMessages(socket, currentReader)).start();
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    public void acceptCall() {
        if (currentWriter != null) {
            currentWriter.println("CALL_ACCEPTED");
        }
    }

    public void endCall() {
        if (currentWriter != null) {
            currentWriter.println("CALL_END");
        }
        closeCurrentConnection();
    }

    private void closeCurrentConnection() {
        try {
            if (currentReader != null) {
                currentReader.close();
            }
            if (currentWriter != null) {
                currentWriter.close();
            }
            if (currentSocket != null && !currentSocket.isClosed()) {
                currentSocket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        currentSocket = null;
        currentWriter = null;
        currentReader = null;
    }

    public void stop() {
        running = false;
        closeCurrentConnection();
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}