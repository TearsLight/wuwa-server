package com.imzako.wuwa.gateway;

public record GameFrame(Type type, long sequence, int rpcId, int messageId, byte[] payload) {

    public enum Type {
        REQUEST(1),
        RESPONSE(2),
        PUSH(4);

        private final int wireValue;

        Type(int wireValue) {
            this.wireValue = wireValue;
        }

        int wireValue() {
            return wireValue;
        }

        static Type fromWire(int value) {
            for (Type type : values()) {
                if (type.wireValue == value) {
                    return type;
                }
            }
            throw new IllegalArgumentException("Unsupported game frame type: " + value);
        }
    }
}
