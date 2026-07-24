package com.sentinel.network.packet;

public enum ProtocolState {
    STATUS(1),
    LOGIN(2);

    private final int id;

    ProtocolState(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }
}
