import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

const blocked = "You have hit your weekly limit, the 5-hour limit does not currently apply.";

export async function checkV108Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { fetchAntigravityLimits } = require("./src/shared/providers/antigravity/limits.js");
    const { mapCodexRateLimitsToProvider } = require("./src/shared/providers/codex/limits.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const cases = {
        funded: { hasCredits: true, balance: "42.5" },
        zero: { has_credits: true, balance: "0" },
        unlimited: { unlimited: true },
        omitted: { has_credits: false, balance: "0" },
        invalid: { has_credits: true, balance: "-5" },
    };
    const reset = new Date(Date.parse(now) + 3_600_000).toISOString();
    const providers = Object.entries(cases).map(([name, credits]) => mapCodexRateLimitsToProvider({
        rateLimits: {
            primary: { usedPercent: 25, windowDurationMins: 300, resetsAt: reset },
            secondary: { usedPercent: 50, windowDurationMins: 10_080, resetsAt: reset },
            credits,
        },
        ...(name === "funded" ? { rateLimitResetCredits: { availableCount: 2 } } : {}),
    }, { accountKey: `v108-codex-${name}`, accountName: name, updatedAt: now }));
    providers.push(await fetchAntigravityLimits({ antigravityQuotaSource: "cli", deviceId: "synthetic-v108-desktop" }, {
        now: () => Date.parse(now),
        previousLimits: { providers: [] },
        antigravityCliQuota: async () => ({ windows: [
            { kind: "session", name: "Claude/GPT 5-hour", showMeter: false, resetDescription: blocked },
            { kind: "weekly", name: "Claude/GPT weekly", remainingFraction: 0, resetTime: reset },
            { kind: "session", name: "Gemini 5-hour", showMeter: false, resetDescription: "No five-hour reading." },
            { kind: "weekly", name: "Gemini weekly", remainingFraction: 0, resetTime: reset },
            { kind: "session", name: "Gemini 4 Argon 5-hour", showMeter: false, resetDescription: blocked },
            { kind: "weekly", name: "Gemini 4 Argon weekly", remainingFraction: 0.25, resetTime: reset },
        ] }),
        antigravityProbe: async () => assert.fail("No local RPC for this fixture"),
    }));
    const deviceId = "synthetic-v108-desktop";
    const upload = await request("ingest", true, {
        method: "POST", headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" },
        body: serializeSyncPayload({ deviceId, updatedAt: now, limits: { providers, updatedAt: now } }).body,
    });
    assert.equal(upload.status, 200);
    await upload.text();
    const stats = await request("stats", true);
    assert.equal(stats.status, 200);
    const rows = (await stats.json()).limits.providers.filter(row => row.sourceDeviceId === deviceId);
    assert.equal(rows.length, 6);
    for (const [name, expected] of [["funded", 42.5], ["zero", 0], ["unlimited", null]]) {
        const row = rows.find(row => row.accountKey === `v108-codex-${name}`);
        const wallet = row.windows.find(window => window.metric === "credits");
        assert.equal(wallet.kind, "billing");
        assert.equal(wallet.remaining, expected);
        assert.equal(wallet.currency, "CREDITS");
        assert.equal(wallet.showMeter, false);
        assert.equal(wallet.remainingPercent, null);
        assert.equal(wallet.detail, name === "unlimited" ? "Unlimited" : "");
    }
    for (const name of ["omitted", "invalid"]) {
        assert.ok(!rows.find(row => row.accountKey === `v108-codex-${name}`).windows.some(window => window.metric === "credits"));
    }
    assert.equal(rows.find(row => row.accountKey === "v108-codex-funded").resetCredits.availableCount, 2);
    const antigravity = rows.find(row => row.provider === "antigravity");
    const lane = label => antigravity.windows.find(window => window.label === label);
    assert.equal(lane("Claude/GPT 5-hour").showMeter, false);
    assert.equal(lane("Claude/GPT 5-hour").usedPercent, null);
    assert.equal(lane("Claude/GPT 5-hour").resetDescription, blocked);
    assert.equal(lane("Claude/GPT weekly").usedPercent, 100);
    assert.equal(lane("Gemini 4 Argon weekly").usedPercent, 75);
    return { "v108-limits.json": { limits: { updatedAt: now, providers: rows } } };
}
