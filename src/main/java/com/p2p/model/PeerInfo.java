package com.p2p.model;

import java.net.InetAddress;
import java.time.Instant;

public class PeerInfo {
    private String nickname;
    private InetAddress address;
    private int port;
    private Instant lastSeen;

    public PeerInfo(String nickname, InetAddress address, int port) {
        this.nickname = nickname;
        this.address = address;
        this.port = port;
        this.lastSeen = Instant.now();
    }

    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }

    public InetAddress getAddress() { return address; }
    public void setAddress(InetAddress address) { this.address = address; }

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }

    public Instant getLastSeen() { return lastSeen; }
    public void setLastSeen(Instant lastSeen) { this.lastSeen = lastSeen; }

    public boolean isAlive() {
        return Instant.now().minusSeconds(15).isBefore(lastSeen);
    }

    public String getDisplayName() {
        return nickname + " (" + address.getHostAddress() + ":" + port + ")";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        PeerInfo peer = (PeerInfo) obj;
        return port == peer.port && address.equals(peer.address);
    }

    @Override
    public int hashCode() {
        return 31 * address.hashCode() + port;
    }

    @Override
    public String toString() {
        return getDisplayName();
    }
}