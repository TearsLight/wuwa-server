package com.imzako.wuwa.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class GameFrameCodecTests {

    private final GameFrameCodec codec = new GameFrameCodec();

    @Test
    void roundTripsEncryptedResponseWithThreeByteLengthPrefix() {
        byte[] key = new byte[32];
        Arrays.fill(key, (byte) 0x5A);
        GameFrame expected = new GameFrame(
                GameFrame.Type.RESPONSE,
                17,
                29,
                104,
                ProtoWire.writer().string(2, "ticket").integer(3, 42).toByteArray());

        byte[] encoded = codec.encode(expected, key);
        int bodyLength = GameFrameCodec.readUInt24LittleEndian(encoded, 0);
        GameFrame actual = codec.decode(Arrays.copyOfRange(encoded, 3, encoded.length), key);

        assertThat(bodyLength).isEqualTo(encoded.length - 3);
        assertThat(actual.type()).isEqualTo(expected.type());
        assertThat(actual.sequence()).isEqualTo(expected.sequence());
        assertThat(actual.rpcId()).isEqualTo(expected.rpcId());
        assertThat(actual.messageId()).isEqualTo(expected.messageId());
        assertThat(actual.payload()).containsExactly(expected.payload());
    }

    @Test
    void rejectsCorruptedWirePayloadBeforeDecrypting() {
        byte[] encoded = codec.encode(
                new GameFrame(GameFrame.Type.PUSH, 1, 0, 113, new byte[] {1, 2, 3}),
                null);
        encoded[encoded.length - 1] ^= 1;

        assertThatThrownBy(() -> codec.decode(Arrays.copyOfRange(encoded, 3, encoded.length), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("checksum");
    }

    @Test
    void accumulatorEmitsMultipleFramesWithoutLosingTheRemainder() {
        byte[] first = codec.encode(new GameFrame(GameFrame.Type.PUSH, 1, 0, 113, new byte[0]), null);
        byte[] second = codec.encode(new GameFrame(GameFrame.Type.PUSH, 2, 0, 113, new byte[0]), null);
        byte[] combined = new byte[first.length + second.length];
        System.arraycopy(first, 0, combined, 0, first.length);
        System.arraycopy(second, 0, combined, first.length, second.length);

        GameFrameCodec.Accumulator accumulator = new GameFrameCodec.Accumulator();
        accumulator.append(Arrays.copyOfRange(combined, 0, 5));
        assertThat(accumulator.poll()).isNull();
        accumulator.append(Arrays.copyOfRange(combined, 5, combined.length));

        assertThat(codec.decode(accumulator.poll(), null).sequence()).isEqualTo(1);
        assertThat(codec.decode(accumulator.poll(), null).sequence()).isEqualTo(2);
        assertThat(accumulator.poll()).isNull();
    }
}
