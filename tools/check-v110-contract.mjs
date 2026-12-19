import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

export async function checkV110Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { parseGeminiUsageResponse } = require("./src/shared/providers/gemini/limits.js");
    const { parseHermesAccount } = require("./src/shared/providers/hermes/limits.js");
    const { createSyncPayloadUploader } = require("./src/shared/syncPayload.js");
    const gemini = percent => parseGeminiUsageResponse(JSON.stringify([{
        data: { viewer: { rpcs: { getUsageInfo: { subscriptionTier: "TIER1", pools: [
            { poolType: "GXU_FIVE_HOURLY", percentageUsed: percent },
            { poolType: "GXU_WEEKLY", percentageUsed: 0.50 },
        ] } } } },
    }]));
    const hermes = parseHermesAccount({
        subscription: { plan: "Ultra" },
        usage_window: { gauges: [
            { id: "day", scope: "all", used_bp: 2500, resets_at_ms: Date.parse(now) + 3_600_000 },
            { id: "top_tier", scope: "top_tier", used_bp: 10000, resets_at_ms: Date.parse(now) + 86_400_000 },
        ] },
        paid_service_access: { purchased_credits_remaining: 1234.5 },
    }, Date.parse(now));
    const providers = [
        { ...gemini(0), provider: "gemini", source: "web", accountKey: "synthetic-gemini-one" },
        { ...gemini(0.20), provider: "gemini", source: "web", accountKey: "synthetic-gemini-two" },
        { ...hermes, provider: "hermes", source: "oauth", accountKey: "synthetic-hermes" },
    ].map(row => ({ ...row, status: "ok", updatedAt: now }));

    const upload = createSyncPayloadUploader();
    const send = (url, options) => {
        const target = new URL(url);
        return request(target.pathname.slice("/api/".length) + target.search, true, {
            ...options, headers: Object.fromEntries(new Headers(options.headers)),
        });
    };
    const ingest = async summary => {
        const result = await upload(send, "https://synthetic-v110.example/api/ingest", { summary });
        assert.equal(result.response.status, 200);
    };
    const stats = async () => {
        const response = await request("stats", true);
        assert.equal(response.status, 200);
        return response.json();
    };
    await ingest({ deviceId: "synthetic-v110-limits", updatedAt: now,
        limits: { updatedAt: now, multiAccountProviders: ["gemini"], providers } });
    const limits = (await stats()).limits.providers.filter(row =>
        providers.some(provider => provider.accountKey === row.accountKey));
    assert.equal(limits.length, 3);
    const account = key => limits.find(row => row.accountKey === key);
    assert.deepEqual(account("synthetic-gemini-one").windows.map(row => row.remainingPercent), [100, 50]);
    assert.deepEqual(account("synthetic-gemini-two").windows.map(row => row.remainingPercent), [80, 50]);
    const balance = account("synthetic-hermes").windows.find(row => row.metric === "credits");
    assert.equal(balance.remaining, 1234.5);
    assert.equal(balance.currency, "USD");
    assert.equal(balance.showMeter, false);

    const deviceId = "synthetic-v110-rollover";
    async function report(updatedAt, day, dayEnd, monthEnd, tool, tokens, lifetime = tokens) {
        const period = count => ({ totalTokens: count, clients: { [tool]: count } });
        await ingest({
            deviceId, updatedAt, trackedClients: [tool],
            periodWindows: {
                timeZone: "America/Los_Angeles",
                today: { key: day, endsAt: dayEnd },
                month: { key: day.slice(0, 7), endsAt: monthEnd },
            },
            today: period(tokens), month: period(tokens), allTime: period(lifetime),
        });
        return (await stats()).devices.find(row => row.deviceId === deviceId);
    }
    const novemberEnd = "2026-12-01T08:00:00Z";
    await report("2026-11-30T23:30:00Z", "2026-11-30", novemberEnd, novemberEnd, "claude", 50);
    const before = await report("2026-12-01T00:30:00Z", "2026-11-30", novemberEnd, novemberEnd, "codex", 5);
    const after = await report("2026-12-01T08:00:00Z", "2026-12-01", "2026-12-02T08:00:00Z",
        "2027-01-01T08:00:00Z", "codex", 7, 12);
    for (const period of ["today", "month"]) {
        assert.equal(before.periods[period].totalTokens, 55);
        assert.equal(after.periods[period].totalTokens, 7);
        assert.equal(after.periods[period].clients.claude, undefined);
    }
    assert.equal(after.periods.allTime.totalTokens, 62);
    return {
        "v110-limits.json": { limits: { providers: limits } },
        "v110-before-rollover.json": { devices: [before] },
        "v110-after-rollover.json": { devices: [after] },
    };
}
