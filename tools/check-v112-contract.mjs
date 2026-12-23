import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

export async function checkV112Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const deviceId = "synthetic-v112-cli";
    const accountKey = "synthetic-v112-account";
    const accountEmail = "synthetic-v112@example.test";
    const resetsAt = new Date(Date.parse(now) + 86_400_000).toISOString();
    const period = { totalTokens: 105, clients: { raven: 70, augment: 35 } };
    const account = (source, updatedAt, accountLabel, usedPercent) => ({
        provider: "antigravity", source, status: "ok", updatedAt, accountKey, accountEmail, accountLabel,
        windows: [{ kind: "weekly", label: "Gemini weekly", usedPercent, resetsAt }],
    });
    async function ingest(summary) {
        const response = await request("ingest", true, {
            method: "POST",
            headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" },
            body: serializeSyncPayload(summary).body,
        });
        assert.equal(response.status, 200);
        await response.text();
    }

    const earlier = new Date(Date.parse(now) - 60_000).toISOString();
    await ingest({ deviceId: "synthetic-v112-oauth", updatedAt: earlier,
        limits: { updatedAt: earlier, providers: [account("oauth", earlier, "Pro", 20)] } });
    await ingest({ deviceId, updatedAt: now, trackedClients: ["raven", "augment"],
        today: period, month: period, allTime: period,
        limits: { updatedAt: now, providers: [account("cli", now, "", 35)] } });
    const response = await request("stats", true);
    assert.equal(response.status, 200);
    const stats = await response.json();
    const device = stats.devices.find(row => row.deviceId === deviceId);
    assert.deepEqual(device.periods.today.clients, period.clients);
    assert.equal(device.periods.today.totalTokens, period.totalTokens);
    const providers = stats.limits.providers.filter(row => row.accountEmail === accountEmail);
    assert.equal(providers.length, 1);
    assert.equal(providers[0].source, "cli");
    assert.equal(providers[0].accountLabel, "Pro");
    assert.equal(providers[0].windows[0].usedPercent, 35);
    return {
        "v112-usage-and-limits.json": {
            periods: { today: device.periods.today },
            limits: { updatedAt: now, providers },
        },
    };
}
