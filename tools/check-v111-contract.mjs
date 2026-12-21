import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

const blocked = "You have hit your weekly limit, the 5-hour limit does not currently apply.";

export async function checkV111Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { fetchAntigravityLimits } = require("./src/shared/providers/antigravity/limits.js");
    const { fetchMuseWebLimits } = require("./src/shared/providers/muse/webLimits.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const deviceId = "synthetic-v111-desktop";
    const sessionReset = new Date(Date.parse(now) + 3_600_000).toISOString();
    const weeklyReset = new Date(Date.parse(now) + 86_400_000).toISOString();
    const antigravity = await fetchAntigravityLimits({ antigravityQuotaSource: "cli", deviceId }, {
        now: () => Date.parse(now),
        previousLimits: { providers: [] },
        antigravityCliQuota: async () => ({ windows: [
            { kind: "session", name: "Claude/GPT 5-hour", showMeter: false, resetDescription: blocked, resetTime: sessionReset },
            { kind: "weekly", name: "Claude/GPT weekly", remainingFraction: 0, resetTime: weeklyReset },
            { kind: "session", name: "Gemini 5-hour", showMeter: false, resetDescription: blocked, resetTime: sessionReset },
            { kind: "weekly", name: "Gemini weekly", remainingFraction: 0.5, resetTime: weeklyReset },
        ] }),
        antigravityProbe: async () => assert.fail("Unexpected local RPC"),
    });
    const web = await fetchMuseWebLimits({ museWebCookie: "hatch_sess=fixture" }, {
        env: {}, now: () => Date.parse(now),
        providerRuntimeState: new Map([["muse:web:actionID", "fixture-action"]]),
        fetch: async (_url, init) => {
            assert.equal(init.method, "POST");
            return new Response("1:" + JSON.stringify({ success: true, subscription: {
                tier: { name: "Maximum" },
                usage: { percentUsed: 3, resetsAt: Date.parse(weeklyReset) / 1000 },
            } }));
        },
    });
    const providers = [antigravity, web, {
        provider: "muse", source: "cli", status: "notConfigured", updatedAt: now, windows: [],
    }];
    const upload = await request("ingest", true, {
        method: "POST", headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" },
        body: serializeSyncPayload({ deviceId, updatedAt: now, limits: { providers, updatedAt: now } }).body,
    });
    assert.equal(upload.status, 200);
    await upload.text();
    const stats = await request("stats", true);
    assert.equal(stats.status, 200);
    const rows = (await stats.json()).limits.providers.filter(row => row.sourceDeviceId === deviceId);
    assert.equal(rows.length, 3);
    const lane = label => rows.find(row => row.provider === "antigravity").windows.find(window => window.label === label);
    assert.equal(lane("Claude/GPT 5-hour").showMeter, false);
    assert.equal(lane("Claude/GPT 5-hour").usedPercent, null);
    assert.equal(lane("Claude/GPT 5-hour").resetsAt, sessionReset);
    assert.equal(lane("Claude/GPT 5-hour").resetDescription, blocked);
    assert.equal(lane("Claude/GPT weekly").usedPercent, 100);
    assert.equal(lane("Claude/GPT weekly").resetsAt, weeklyReset);
    const muse = rows.filter(row => row.provider === "muse");
    assert.equal(muse.find(row => row.source === "web").accountLabel || "", "");
    assert.equal(muse.find(row => row.source === "web").status, "ok");
    assert.equal(muse.find(row => row.source === "cli").status, "notConfigured");
    return { "v111-limits.json": { limits: { updatedAt: now, providers: rows } } };
}
