package com.imzako.wuwa.assets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import com.imzako.wuwa.admin.ControlPanelController;
import com.imzako.wuwa.assets.AssetQueryService.AssetSnapshot;

class AssetControllerTests {

    @Test
    void returnsAssetsForAuthenticatedUid() {
        AssetQueryService queries = mock(AssetQueryService.class);
        AssetTransactionService transactions = mock(AssetTransactionService.class);
        AssetSnapshot snapshot = new AssetSnapshot(
                10_000_001L, 7, OffsetDateTime.now(),
                List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of());
        when(queries.snapshot(10_000_001L)).thenReturn(snapshot);
        AssetController controller = controller(queries, transactions);
        MockHttpServletRequest request = authenticatedRequest();

        assertThat(controller.snapshot(request)).isSameAs(snapshot);
    }

    @Test
    void rejectsAnonymousAssetAccess() {
        AssetController controller = controller(
                mock(AssetQueryService.class), mock(AssetTransactionService.class));

        assertThatThrownBy(() -> controller.snapshot(new MockHttpServletRequest()))
                .isInstanceOf(AssetException.class)
                .hasMessage("请先登录控制面板");
    }

    @Test
    void routesItemAdjustmentThroughTransactionalService() {
        AssetTransactionService transactions = mock(AssetTransactionService.class);
        when(transactions.adjustItem(10_000_001L, 50001, -2)).thenReturn(775L);
        AssetController controller = controller(mock(AssetQueryService.class), transactions);

        var response = controller.adjustItem(
                new AssetController.ItemAdjustment(50001, -2), authenticatedRequest());

        assertThat(response).containsEntry("quantity", 775L);
        verify(transactions).adjustItem(10_000_001L, 50001, -2);
    }

    @Test
    void routesEchoEquipAndGachaThroughTransactionalServices() {
        EchoTransactionService echoes = mock(EchoTransactionService.class);
        GachaTransactionService gacha = mock(GachaTransactionService.class);
        UUID requestId = UUID.randomUUID();
        AssetController controller = new AssetController(
                mock(AssetQueryService.class), mock(AssetTransactionService.class), echoes, gacha);

        controller.equipEcho(new AssetController.EquipEcho(1203, 0, 1000), authenticatedRequest());
        controller.pull(new AssetController.GachaPull(requestId, 2, 10), authenticatedRequest());

        verify(echoes).equip(10_000_001L, 1203, 0, 1000);
        verify(gacha).pull(10_000_001L, requestId, 2, 10);
    }

    private static AssetController controller(AssetQueryService queries, AssetTransactionService transactions) {
        return new AssetController(
                queries, transactions, mock(EchoTransactionService.class), mock(GachaTransactionService.class));
    }

    private static MockHttpServletRequest authenticatedRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true).setAttribute(ControlPanelController.SESSION_UID, 10_000_001L);
        return request;
    }
}
