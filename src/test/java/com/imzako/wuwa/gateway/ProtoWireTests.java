package com.imzako.wuwa.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProtoWireTests {

    @Test
    void readsKnownFieldsAndSkipsUnknownFields() {
        byte[] message = ProtoWire.writer()
                .integer(1, 7)
                .string(2, "account")
                .string(4, "0123456789abcdef")
                .bool(20, true)
                .toByteArray();

        assertThat(ProtoWire.integer(message, 1)).isEqualTo(7);
        assertThat(ProtoWire.string(message, 2)).isEqualTo("account");
        assertThat(ProtoWire.string(message, 4)).isEqualTo("0123456789abcdef");
        assertThat(ProtoWire.integer(message, 20)).isEqualTo(1);
        assertThat(ProtoWire.string(message, 99)).isEmpty();
    }
}
