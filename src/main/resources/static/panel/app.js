const authView = document.querySelector("#auth-view");
const dashboardView = document.querySelector("#dashboard-view");
const loginForm = document.querySelector("#login-form");
const registerForm = document.querySelector("#register-form");
const loginTab = document.querySelector("#login-tab");
const registerTab = document.querySelector("#register-tab");
const uidBadge = document.querySelector("#uid-badge");

function selectTab(tab) {
    const login = tab === "login";
    loginTab.classList.toggle("active", login);
    registerTab.classList.toggle("active", !login);
    loginTab.setAttribute("aria-selected", String(login));
    registerTab.setAttribute("aria-selected", String(!login));
    loginForm.classList.toggle("hidden", !login);
    registerForm.classList.toggle("hidden", login);
    clearMessage(loginForm);
    clearMessage(registerForm);
}

function clearMessage(form) {
    const message = form.querySelector(".form-message");
    message.textContent = "";
    message.classList.remove("success");
}

function showMessage(form, text, success = false) {
    const message = form.querySelector(".form-message");
    message.textContent = text;
    message.classList.toggle("success", success);
}

function showSession(session) {
    const authenticated = Boolean(session.authenticated);
    authView.classList.toggle("hidden", authenticated);
    dashboardView.classList.toggle("hidden", !authenticated);
    uidBadge.classList.toggle("hidden", !authenticated);
    if (authenticated) {
        document.querySelector("#uid-value").textContent = session.uid;
        document.querySelector("#account-email").textContent = session.email;
        document.querySelector("#identity-email").textContent = session.email;
        loadAssets();
        loadProgress();
    }
}

async function loadProgress() {
    const meta = document.querySelector("#progress-meta");
    meta.textContent = "正在读取世界进度…";
    try {
        const progress = await request("/api/progress", {method: "GET"});
        document.querySelector("#quest-count").textContent = progress.quests.length;
        document.querySelector("#guide-count").textContent = progress.guides.length;
        document.querySelector("#flow-count").textContent = progress.flows.length;
        document.querySelector("#map-mark-count").textContent = progress.mapMarks.length;
        document.querySelector("#teleporter-count").textContent = progress.teleporterIds.length;
        document.querySelector("#reward-count").textContent = progress.questRewards.length;
        document.querySelector("#progress-revision").textContent = progress.revision;
        meta.textContent = progress.lastImportedAt
            ? `最后同步 ${new Date(progress.lastImportedAt).toLocaleString()} · UID ${progress.uid}`
            : `等待首次世界进度同步 · UID ${progress.uid}`;

        const scene = progress.lastScene;
        renderChips("#last-scene-list", scene
            ? [`地图 ${scene.instanceId} · (${formatCoordinate(scene.x)}, ${formatCoordinate(scene.y)}, ${formatCoordinate(scene.z)})`]
            : ["暂无场景快照"]);
        renderChips("#guide-progress-list", progress.guides.map(guide =>
            `G${guide.groupId} · ${guide.status}`));
        renderChips("#flow-progress-list", progress.flows.map(flow =>
            `F${flow.flowIncId} · ${flow.status}${flow.skipped ? " · SKIPPED" : ""}${flow.clientError ? " · ERROR" : ""}`));
        renderChips("#map-progress-list", progress.mapMarks.map(mark =>
            `M${mark.markId} · MAP ${mark.mapId} · (${formatCoordinate(mark.x)}, ${formatCoordinate(mark.y)}, ${formatCoordinate(mark.z)})${progress.trackedMarkIds.includes(mark.markId) ? " · TRACKED" : ""}`));
        renderChips("#teleporter-progress-list", progress.teleporterIds.map(id => `TP ${id} · UNLOCKED`));
        renderChips("#quest-progress-list", progress.quests.map(quest =>
            `${quest.name} · Q${quest.questId} · ${quest.status}${quest.currentNodeId ? ` · N${quest.currentNodeId}` : ""}${quest.rewardClaimedAt ? " · REWARDED" : ""}`));
        renderChips("#quest-reward-list", progress.questRewards.map(reward =>
            `Q${reward.questId} · R${reward.rewardId} · ${reward.rewards} · ${new Date(reward.grantedAt).toLocaleString()}`));
    } catch (error) {
        meta.textContent = error.message;
    }
}

async function loadGatewayStatus() {
    const target = document.querySelector("#gateway-status");
    try {
        const status = await request("/api/gateway/status", {method: "GET"});
        target.textContent = status.running
            ? `Java 原生网关运行中 · ${status.activeSessions} 个会话`
            : "Java 原生网关未运行";
    } catch (error) {
        target.textContent = "无法读取网关状态";
    }
}

function formatCoordinate(value) {
    return value === null || value === undefined ? "—" : Number(value).toFixed(1);
}

function renderChips(elementId, values) {
    const target = document.querySelector(elementId);
    target.replaceChildren(...values.map(value => {
        const chip = document.createElement("span");
        chip.className = "asset-chip";
        chip.textContent = value;
        return chip;
    }));
}

async function loadAssets() {
    const meta = document.querySelector("#asset-meta");
    meta.textContent = "正在读取数据库快照…";
    try {
        const assets = await request("/api/assets", {method: "GET"});
        document.querySelector("#role-count").textContent = assets.roles.length;
        document.querySelector("#weapon-count").textContent = assets.weapons.length;
        document.querySelector("#item-count").textContent = assets.items.length;
        document.querySelector("#echo-count").textContent = assets.echoes.length;
        document.querySelector("#gacha-count").textContent = assets.gachaHistory.length;
        document.querySelector("#asset-revision").textContent = assets.revision;
        meta.textContent = assets.lastImportedAt
            ? `最后同步 ${new Date(assets.lastImportedAt).toLocaleString()} · UID ${assets.uid}`
            : `等待首次游戏存档同步 · UID ${assets.uid}`;

        renderChips("#currency-list", assets.currencies.map(currency =>
            `${currency.code} · ${currency.amount.toLocaleString()}`));
        const formations = assets.formations.filter(formation => formation.current || formation.roleIds.length > 0);
        renderChips("#formation-list", formations.map(formation =>
            `#${formation.index + 1} ${formation.roleIds.join(" / ") || "空"}${formation.current ? " · CURRENT" : ""}`));
        renderChips("#role-list", assets.roles.slice(0, 16).map(role =>
            `${role.roleId} · Lv.${role.level} · W${role.weaponUid ?? 0}`));
        renderChips("#item-list", assets.items.slice(0, 20).map(item =>
            `${item.itemId} × ${item.quantity.toLocaleString()}`));
        const equippedEchoes = assets.echoes.filter(echo => echo.roleId !== null);
        renderChips("#echo-list", (equippedEchoes.length ? equippedEchoes : assets.echoes.slice(0, 20)).slice(0, 30).map(echo =>
            `E${echo.echoUid} · I${echo.itemId} · Lv.${echo.level}${echo.roleId !== null ? ` · R${echo.roleId}/S${echo.slot}` : ""}`));
        renderChips("#echo-preset-list", assets.echoPresets.map(preset =>
            `#${preset.presetUid} ${preset.name || "未命名"} · ${preset.echoUids.join("/") || "空"}`));
        renderChips("#gacha-state-list", assets.gachaStates.map(state =>
            `B${state.bucketId} · 5★ ${state.pityFive}/80 · 4★ ${state.pityFour}/10${state.guaranteeFive ? " · 5★保底" : ""}`));
        renderChips("#gacha-history-list", assets.gachaHistory.slice(0, 20).map(entry =>
            `${"★".repeat(entry.rarity)} · ${entry.kind} ${entry.itemId}${entry.featured ? " · UP" : ""}`));
    } catch (error) {
        meta.textContent = error.message;
    }
}

async function request(path, options = {}) {
    const response = await fetch(path, {
        credentials: "same-origin",
        headers: {"Content-Type": "application/json", ...(options.headers || {})},
        ...options
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(body.message || "请求失败，请稍后再试");
    }
    return body;
}

async function submitAuth(form, path) {
    clearMessage(form);
    const submit = form.querySelector("button[type=submit]");
    const data = Object.fromEntries(new FormData(form));

    if (path.endsWith("register") && data.password !== data.confirmPassword) {
        showMessage(form, "两次输入的密码不一致");
        return;
    }

    submit.disabled = true;
    try {
        const session = await request(path, {method: "POST", body: JSON.stringify(data)});
        form.reset();
        showSession(session);
    } catch (error) {
        showMessage(form, error.message);
    } finally {
        submit.disabled = false;
    }
}

loginTab.addEventListener("click", () => selectTab("login"));
registerTab.addEventListener("click", () => selectTab("register"));
loginForm.addEventListener("submit", event => {
    event.preventDefault();
    submitAuth(loginForm, "/api/auth/login");
});
registerForm.addEventListener("submit", event => {
    event.preventDefault();
    submitAuth(registerForm, "/api/auth/register");
});
document.querySelector("#logout-button").addEventListener("click", async () => {
    try {
        showSession(await request("/api/auth/logout", {method: "POST", body: "{}"}));
        selectTab("login");
    } catch (error) {
        window.alert(error.message);
    }
});
document.querySelector("#refresh-assets").addEventListener("click", loadAssets);
document.querySelector("#refresh-progress").addEventListener("click", loadProgress);
document.querySelector("#echo-equip-form").addEventListener("submit", async event => {
    event.preventDefault();
    const message = document.querySelector("#echo-action-message");
    const data = Object.fromEntries(new FormData(event.currentTarget));
    try {
        await request("/api/assets/echoes/equip", {
            method: "POST",
            body: JSON.stringify({roleId: Number(data.roleId), slot: Number(data.slot), echoUid: Number(data.echoUid)})
        });
        message.textContent = "装备关系已提交并更新兼容快照";
        await loadAssets();
    } catch (error) {
        message.textContent = error.message;
    }
});
document.querySelector("#gacha-form").addEventListener("submit", async event => {
    event.preventDefault();
    const message = document.querySelector("#gacha-action-message");
    const data = Object.fromEntries(new FormData(event.currentTarget));
    try {
        const result = await request("/api/assets/gacha/pull", {
            method: "POST",
            body: JSON.stringify({
                requestId: crypto.randomUUID(),
                gachaId: Number(data.gachaId),
                times: Number(data.times)
            })
        });
        message.textContent = `成功：消耗 ${result.costAmount} 个 ${result.costItemId}，获得 ${result.rewards.map(reward => reward.itemId).join("、")}`;
        await loadAssets();
    } catch (error) {
        message.textContent = error.message;
    }
});

request("/api/auth/session")
    .then(showSession)
    .catch(() => showSession({authenticated: false}));
loadGatewayStatus();
