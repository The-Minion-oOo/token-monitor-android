import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

export async function checkV114Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { fetchWorkbuddyLimits } = require("./src/shared/providers/workbuddy/limits.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const updatedAt = new Date(Date.parse(now) + 1000).toISOString();
    const send = async (device, options) => {
        const upload = serializeSyncPayload(device, options);
        const response = await request("ingest", true, {
            method: "POST",
            headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" },
            body: upload.body,
        });
        assert.equal(response.status, 200);
        await response.text();
        return upload;
    };
    const read = async (route) => {
        const response = await request(route, true);
        assert.equal(response.status, 200);
        return response.json();
    };

    // A used-up package keeps its credits in the total until it expires.
    const creditPackage = (Status, size, remaining, expires) => ({
        Status, CycleCapacitySizePrecise: size, CycleCapacityRemainPrecise: remaining,
        CycleCapacityUsedPrecise: size - remaining, DeductionEndTime: Date.parse(now) + expires,
    });
    const reading = await fetchWorkbuddyLimits({ workbuddyAccessToken: "fixture-token", workbuddyUserId: "fixture-user" }, {
        env: {},
        now: () => Date.parse(updatedAt),
        fetch: async () => Response.json({ code: 0, data: { Response: { Data: { Accounts: [
            creditPackage(0, 100, 60, 86_400_000),
            creditPackage(3, 50, 0, 86_400_000),
            creditPackage(3, 500, 0, -86_400_000),
        ] } } } }),
    });
    assert.equal(reading.status, "ok");
    const quotaDevice = "synthetic-v114-workbuddy";
    await send({ deviceId: quotaDevice, updatedAt, limits: { updatedAt, providers: [reading] } });
    const providers = (await read("stats")).limits.providers.filter(row =>
        row.provider === "workbuddy" && row.sourceDeviceId === quotaDevice);
    assert.equal(providers.length, 1);
    assert.equal(providers[0].windows[0].usedPercent, 60);
    assert.equal(providers[0].balance.amount, 60);

    // An upload over its budget now gives up Month sessions before the 30-day token breakdown.
    const usageDevice = "synthetic-v114-usage";
    const day = updatedAt.slice(0, 10);
    const counts = { tokens: 100, cost: 1, cacheReadTokens: 60, cacheWriteTokens: 10, outputTokens: 20, unclassifiedTokens: 0 };
    const daily = [{ date: day, ...counts, tokenComponentsAvailable: true, perClient: { claude: counts }, perModel: { "longcat-flash-chat": counts } }];
    const session = { client: "claude", totalTokens: 1, lastUsedAt: updatedAt };
    const period = { totalTokens: 100, costUsd: 1, clients: { claude: 100 }, clientCosts: { claude: 1 },
        models: { "longcat-flash-chat": 100 }, modelCosts: { "longcat-flash-chat": 1 },
        clientModels: { claude: { "longcat-flash-chat": 100 } } };
    const device = {
        deviceId: usageDevice, updatedAt, historyAvailable: true, trackedClients: ["claude"],
        periodWindows: { today: { key: day } },
        today: { ...period, sessions: { "claude:live": { ...session, sessionId: "live" } } },
        month: { ...period, sessions: Object.fromEntries(Array.from({ length: 40 }, (_, index) => [
            `claude:s${index}`, { ...session, sessionId: `s${index}` }])) },
        allTime: period,
        history: { daily, monthly: [], summary: {} },
    };
    const full = serializeSyncPayload(device, { maxBytes: Number.MAX_SAFE_INTEGER });
    const trimmed = await send(device, { maxBytes: full.bytes - 1 });
    assert.ok(trimmed.payload.sessionDetailsOmitted.month > 0);
    const stored = (await read("devices")).devices.find(row => row.deviceId === usageDevice);
    assert.ok(stored);
    const point = stored.history.daily.find(row => row.date === day);
    assert.equal(point.tokenComponentsAvailable, true);
    assert.equal(point.cacheReadTokens, 60);
    assert.equal(point.perModel["longcat-flash-chat"].outputTokens, 20);

    return {
        "v114-workbuddy.json": { limits: { updatedAt, providers } },
        "v114-usage.json": { devices: [{ deviceId: usageDevice, updatedAt, historyAvailable: true,
            periods: { today: stored.periods.today }, history: { daily: [point], monthly: [] } }] },
    };
}
