package com.imzako.wuwa.assets;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.imzako.wuwa.admin.ControlPanelController;
import com.imzako.wuwa.assets.AssetQueryService.AssetSnapshot;

@RestController
@RequestMapping("/api/assets")
public class AssetController {

    private final AssetQueryService queries;
    private final AssetTransactionService transactions;
    private final EchoTransactionService echoes;
    private final GachaTransactionService gacha;

    public AssetController(
            AssetQueryService queries,
            AssetTransactionService transactions,
            EchoTransactionService echoes,
            GachaTransactionService gacha) {
        this.queries = queries;
        this.transactions = transactions;
        this.echoes = echoes;
        this.gacha = gacha;
    }

    @GetMapping
    AssetSnapshot snapshot(HttpServletRequest request) {
        return queries.snapshot(authenticatedUid(request));
    }

    @PostMapping("/items/adjust")
    Map<String, Object> adjustItem(@Valid @RequestBody ItemAdjustment body, HttpServletRequest request) {
        long quantity = transactions.adjustItem(authenticatedUid(request), body.itemId(), body.delta());
        return Map.of("itemId", body.itemId(), "quantity", quantity);
    }

    @PostMapping("/currencies/adjust")
    Map<String, Object> adjustCurrency(@Valid @RequestBody CurrencyAdjustment body, HttpServletRequest request) {
        long amount = transactions.adjustCurrency(authenticatedUid(request), body.code(), body.delta());
        return Map.of("code", body.code().toUpperCase(), "amount", amount);
    }

    @PostMapping("/weapons/equip")
    Map<String, Object> equipWeapon(@Valid @RequestBody EquipWeapon body, HttpServletRequest request) {
        transactions.equipWeapon(authenticatedUid(request), body.roleId(), body.weaponUid());
        return Map.of("roleId", body.roleId(), "weaponUid", body.weaponUid());
    }

    @PostMapping("/formations")
    Map<String, Object> updateFormation(@Valid @RequestBody FormationUpdate body, HttpServletRequest request) {
        transactions.updateFormation(
                authenticatedUid(request),
                body.index(),
                body.name(),
                body.currentRoleId(),
                body.roleIds());
        return Map.of("index", body.index(), "roleIds", body.roleIds());
    }

    @PostMapping("/echoes/equip")
    Map<String, Object> equipEcho(@Valid @RequestBody EquipEcho body, HttpServletRequest request) {
        echoes.equip(authenticatedUid(request), body.roleId(), body.slot(), body.echoUid());
        return Map.of("roleId", body.roleId(), "slot", body.slot(), "echoUid", body.echoUid());
    }

    @PostMapping("/echoes/unequip")
    Map<String, Object> unequipEcho(@Valid @RequestBody UnequipEcho body, HttpServletRequest request) {
        echoes.unequip(authenticatedUid(request), body.echoUid());
        return Map.of("echoUid", body.echoUid());
    }

    @PostMapping("/echo-presets")
    Map<String, Object> saveEchoPreset(@Valid @RequestBody EchoPresetUpdate body, HttpServletRequest request) {
        echoes.savePreset(authenticatedUid(request), body.presetUid(), body.name(), body.echoUids());
        return Map.of("presetUid", body.presetUid(), "echoUids", body.echoUids());
    }

    @PostMapping("/gacha/pull")
    GachaTransactionService.GachaResult pull(
            @Valid @RequestBody GachaPull body, HttpServletRequest request) {
        return gacha.pull(authenticatedUid(request), body.requestId(), body.gachaId(), body.times());
    }

    private static long authenticatedUid(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object uid = session == null ? null : session.getAttribute(ControlPanelController.SESSION_UID);
        if (!(uid instanceof Long value)) {
            throw new AssetException(HttpStatus.UNAUTHORIZED, "AUTH_REQUIRED", "请先登录控制面板");
        }
        return value;
    }

    record ItemAdjustment(@Min(1) int itemId, long delta) {
    }

    record CurrencyAdjustment(@NotBlank String code, long delta) {
    }

    record EquipWeapon(@Min(1) int roleId, @Min(1) int weaponUid) {
    }

    record FormationUpdate(
            @Min(0) @Max(19) int index,
            @Size(max = 64) String name,
            @Min(0) int currentRoleId,
            @NotNull @Size(max = 3) List<@Min(1) Integer> roleIds) {
    }

    record EquipEcho(@Min(1) int roleId, @Min(0) @Max(4) int slot, @Min(1) int echoUid) {
    }

    record UnequipEcho(@Min(1) int echoUid) {
    }

    record EchoPresetUpdate(
            @Min(1) int presetUid,
            @Size(max = 64) String name,
            @NotNull @Size(max = 5) List<@Min(0) Integer> echoUids) {
    }

    record GachaPull(@NotNull UUID requestId, @Min(1) int gachaId, @Min(1) @Max(10) int times) {
    }
}
