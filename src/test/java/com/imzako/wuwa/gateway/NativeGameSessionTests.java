package com.imzako.wuwa.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

class NativeGameSessionTests {

    private final NativePlayerSnapshotService.PlayerSnapshot snapshot =
            new NativePlayerSnapshotService.PlayerSnapshot(
                    10000001L,
                    "Rover",
                    80,
                    0,
                    1301,
                    8,
                    -143200,
                    63380,
                    7610,
                    0,
                    90,
                    0,
                    null,
                    (short) 0,
                    1301,
                    List.of(new NativePlayerSnapshotService.FightRole(
                            1301,
                            5,
                            false,
                            80,
                            0,
                            6,
                            0,
                            0,
                            0,
                            0,
                            0,
                            List.of(),
                            List.of(),
                            List.of())),
                    List.of(12, 13),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of());

    @Test
    void buildsRoleEntityActivationWithTransformComponentsAndVisibility() throws Exception {
        byte[] response = NativeGameSession.entityActiveResponse(snapshot, 5);

        assertThat(ProtoWire.bytes(response, 2)).isNotEmpty();
        assertThat(ProtoWire.bytes(response, 4)).isNotEmpty();
        assertThat(ProtoWire.bytes(response, 11)).isNotEmpty();
        assertThat(ProtoWire.integer(response, 12)).isEqualTo(1);
    }

    @Test
    void buildsKnownSceneSupportEntityActivation() throws Exception {
        byte[] response = NativeGameSession.entityActiveResponse(snapshot, 2);

        assertThat(ProtoWire.bytes(response, 2)).isNotEmpty();
        assertThat(ProtoWire.bytes(response, 11)).isNotEmpty();
        assertThat(ProtoWire.integer(response, 12)).isEqualTo(1);
    }

    @Test
    void rejectsUnknownEntityActivation() {
        assertThatThrownBy(() -> NativeGameSession.entityActiveResponse(snapshot, 999))
                .isInstanceOf(java.io.IOException.class)
                .hasMessageContaining("unknown entity 999");
    }
}
