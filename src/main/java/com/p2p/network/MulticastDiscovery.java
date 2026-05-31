package com.p2p.network;

import com.p2p.model.PeerInfo;

import java.io.IOException;
import java.net.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class MulticastDiscovery {
    private static final String MULTICAST_GROUP = "230.0.0.1";
    private static final int MULTICAST_PORT = 8888;
    private static final int HELLO_INTERVAL_SECONDS = 3;
    private static final int PEER_TIMEOUT_SECONDS = 15;

    private MulticastSocket multicastSocket;
    private ScheduledExecutorService scheduler;
    private ConcurrentHashMap<String, PeerInfo> discoveredPeers;
    private Consumer<PeerInfo> onPeerDiscovered;
    private Consumer<PeerInfo> onPeerLost;
    private volatile boolean running;

    private String localNickname;
    private int localPort;

    public MulticastDiscovery(Consumer<PeerInfo> onPeerDiscovered, Consumer<PeerInfo> onPeerLost) {
        this.discoveredPeers = new ConcurrentHashMap<>();
        this.onPeerDiscovered = onPeerDiscovered;
        this.onPeerLost = onPeerLost;
        this.scheduler = Executors.newScheduledThreadPool(2);
    }

    public boolean initialize(String nickname, int port) {
        this.localNickname = nickname;
        this.localPort = port;

        try {
            multicastSocket = new MulticastSocket(MULTICAST_PORT);
            InetAddress group = InetAddress.getByName(MULTICAST_GROUP);
            multicastSocket.joinGroup(new InetSocketAddress(group, MULTICAST_PORT), NetworkInterface.getByInetAddress(InetAddress.getLocalHost()));
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    public void start() {
        running = true;

        scheduler.scheduleAtFixedRate(this::sendHello, 0, HELLO_INTERVAL_SECONDS, TimeUnit.SECONDS);
        scheduler.execute(this::receiveLoop);
        scheduler.scheduleAtFixedRate(this::checkAlivePeers, 5, 5, TimeUnit.SECONDS);
    }

    private void sendHello() {
        if (!running) return;

        String message = String.format("HELLO|%s|%s|%d",
                localNickname,
                getLocalIpAddress(),
                localPort);

        try {
            byte[] buffer = message.getBytes();
            InetAddress group = InetAddress.getByName(MULTICAST_GROUP);
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length, group, MULTICAST_PORT);
            multicastSocket.send(packet);
        } catch (IOException e) {
            if (running) {
                e.printStackTrace();
            }
        }
    }

    private void receiveLoop() {
        byte[] buffer = new byte[1024];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

        while (running) {
            try {
                multicastSocket.receive(packet);
                String message = new String(packet.getData(), 0, packet.getLength());
                processMessage(message, packet.getAddress());
            } catch (IOException e) {
                if (running) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void processMessage(String message, InetAddress senderAddress) {
        String[] parts = message.split("\\|");
        if (parts.length >= 4 && parts[0].equals("HELLO")) {
            String nickname = parts[1];
            String ipStr = parts[2];
            int port = Integer.parseInt(parts[3]);

            if (nickname.equals(localNickname) && senderAddress.getHostAddress().equals(getLocalIpAddress())) {
                return;
            }

            try {
                InetAddress peerAddress = InetAddress.getByName(ipStr);
                String key = peerAddress.getHostAddress() + ":" + port;
                PeerInfo peer = discoveredPeers.get(key);

                if (peer == null) {
                    peer = new PeerInfo(nickname, peerAddress, port);
                    discoveredPeers.put(key, peer);
                    if (onPeerDiscovered != null) {
                        onPeerDiscovered.accept(peer);
                    }
                } else {
                    peer.setLastSeen(java.time.Instant.now());
                }
            } catch (UnknownHostException e) {
                e.printStackTrace();
            }
        }
    }

    private void checkAlivePeers() {
        discoveredPeers.values().removeIf(peer -> {
            if (!peer.isAlive()) {
                if (onPeerLost != null) {
                    onPeerLost.accept(peer);
                }
                return true;
            }
            return false;
        });
    }

    private String getLocalIpAddress() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (UnknownHostException e) {
            return "127.0.0.1";
        }
    }

    public ConcurrentHashMap<String, PeerInfo> getDiscoveredPeers() {
        return discoveredPeers;
    }

    public void stop() {
        running = false;
        scheduler.shutdown();
        if (multicastSocket != null && !multicastSocket.isClosed()) {
            try {
                InetAddress group = InetAddress.getByName(MULTICAST_GROUP);
                multicastSocket.leaveGroup(new InetSocketAddress(group, MULTICAST_PORT), NetworkInterface.getByInetAddress(InetAddress.getLocalHost()));
                multicastSocket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}