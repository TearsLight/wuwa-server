package com.imzako.wuwa.gateway;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.zip.CRC32;

final class GameFrameCodec {

    private static final int REQUEST_RESPONSE_HEADER_BYTES = 9;
    private static final int PUSH_HEADER_BYTES = 7;
    private static final int CHECKSUM_BYTES = 4;

    GameFrame decode(byte[] body, byte[] sessionKey) {
        if (body.length < PUSH_HEADER_BYTES + CHECKSUM_BYTES) {
            throw new IllegalArgumentException("Game frame is too short");
        }

        ByteBuffer input = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN);
        GameFrame.Type type = GameFrame.Type.fromWire(Byte.toUnsignedInt(input.get()));
        long sequence = Integer.toUnsignedLong(input.getInt());
        int rpcId = type == GameFrame.Type.PUSH ? 0 : Short.toUnsignedInt(input.getShort());
        int messageId = Short.toUnsignedInt(input.getShort());
        long expectedChecksum = Integer.toUnsignedLong(input.getInt());
        byte[] wirePayload = new byte[input.remaining()];
        input.get(wirePayload);

        CRC32 crc = new CRC32();
        crc.update(wirePayload);
        if (crc.getValue() != expectedChecksum) {
            throw new IllegalArgumentException("Game frame checksum mismatch");
        }

        byte[] payload = sessionKey == null
                ? wirePayload
                : GamePayloadCrypto.decrypt(wirePayload, sessionKey, sequence);
        return new GameFrame(type, sequence, rpcId, messageId, payload);
    }

    byte[] encode(GameFrame frame, byte[] sessionKey) {
        byte[] wirePayload = sessionKey == null
                ? Arrays.copyOf(frame.payload(), frame.payload().length)
                : GamePayloadCrypto.encrypt(frame.payload(), sessionKey, frame.sequence());
        CRC32 crc = new CRC32();
        crc.update(wirePayload);

        int headerBytes = frame.type() == GameFrame.Type.PUSH
                ? PUSH_HEADER_BYTES
                : REQUEST_RESPONSE_HEADER_BYTES;
        int bodyLength = headerBytes + CHECKSUM_BYTES + wirePayload.length;
        ByteBuffer output = ByteBuffer.allocate(3 + bodyLength).order(ByteOrder.LITTLE_ENDIAN);
        putUInt24LittleEndian(output, bodyLength);
        output.put((byte) frame.type().wireValue());
        output.putInt((int) frame.sequence());
        if (frame.type() != GameFrame.Type.PUSH) {
            output.putShort((short) frame.rpcId());
        }
        output.putShort((short) frame.messageId());
        output.putInt((int) crc.getValue());
        output.put(wirePayload);
        return output.array();
    }

    static int readUInt24LittleEndian(byte[] value, int offset) {
        return Byte.toUnsignedInt(value[offset])
                | (Byte.toUnsignedInt(value[offset + 1]) << 8)
                | (Byte.toUnsignedInt(value[offset + 2]) << 16);
    }

    private static void putUInt24LittleEndian(ByteBuffer output, int value) {
        if (value < 0 || value > 0xFFFFFF) {
            throw new IllegalArgumentException("Game frame exceeds UInt24 length");
        }
        output.put((byte) value);
        output.put((byte) (value >>> 8));
        output.put((byte) (value >>> 16));
    }

    static final class Accumulator {

        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        void append(byte[] chunk) {
            bytes.writeBytes(chunk);
        }

        byte[] poll() {
            byte[] current = bytes.toByteArray();
            if (current.length < 3) {
                return null;
            }
            int bodyLength = readUInt24LittleEndian(current, 0);
            int frameLength = 3 + bodyLength;
            if (current.length < frameLength) {
                return null;
            }
            byte[] body = Arrays.copyOfRange(current, 3, frameLength);
            bytes.reset();
            bytes.write(current, frameLength, current.length - frameLength);
            return body;
        }
    }
}
