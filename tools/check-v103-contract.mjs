import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

export async function checkV103Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { fetchAntigravityLimits } = require("./src/shared/providers/antigravity/limits.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const nowMs = Date.parse(now);
    const later = new Date(nowMs + 1000).toISOString();
    const reset = new Date(nowMs + 86_400_000).toISOString();
    const devices = ["synthetic-v103-desktop", "synthetic-v103-laptop"];
    const collect = (deviceId, antigravityCliQuota, previousLimits) => fetchAntigravityLimits(
        { deviceId, previousLimits }, {
            now: () => nowMs,
            antigravityCliQuota,
            antigravityProbe: async () => assert.fail("The default CLI source must skip local RPC"),
            fetch: async () => assert.fail("A fixture must not contact an external quota endpoint"),
        },
    );
    const ingest = async (deviceId, row, updatedAt = now) => {
        const { body } = serializeSyncPayload({ deviceId, updatedAt, limits: { updatedAt, providers: [row] } });
        const response = await request("ingest", true, {
            method: "POST", headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" }, body,
        });
        assert.equal(response.status, 200);
        await response.text();
    };
    const stats = async () => {
        const response = await request("stats");
        assert.equal(response.status, 200);
        const { limits } = await response.json();
        return { limits: { ...limits, providers: limits.providers.filter(row => row.provider === "antigravity") } };
    };

    for (const deviceId of devices) await ingest(deviceId, await collect(deviceId, async () => null));
    const signedOut = await stats();
    assert.equal(signedOut.limits.providers.length, 1);
    const [status] = signedOut.limits.providers;
    assert.equal(status.status, "notConfigured");
    assert.deepEqual(status.windows, []);

    const active = [];
    for (const [index, deviceId] of devices.entries()) {
        const reading = await collect(deviceId, async () => ({
            sourceDetail: "cli",
            windows: [{ kind: "weekly", name: "Gemini weekly", remainingFraction: index === 0 ? 0 : 0.75, resetTime: reset }],
        }));
        assert.equal(reading.source, "cli");
        assert.equal(reading.accountEmail || "", "");
        assert.ok(reading.accountKey);
        active.push(reading);
        await ingest(deviceId, reading, later);
    }
    assert.notEqual(active[0].accountKey, active[1].accountKey);

    const saved = await collect(devices[0], async () => null, { providers: [active[0]] });
    assert.equal(saved.status, "unavailable");
    const newest = new Date(nowMs + 2000).toISOString();
    await ingest(devices[0], saved, newest);
    const quota = await stats();
    assert.equal(quota.limits.providers.length, 2);
    const [retained, live] = devices.map(deviceId => quota.limits.providers.find(row => row.sourceDeviceId === deviceId));
    assert.equal(retained.accountKey, active[0].accountKey);
    assert.equal(retained.status, "unavailable");
    assert.equal(retained.windows[0].remainingPercent, 0);
    assert.equal(retained.windows[0].resetsAt, reset);
    assert.equal(live.status, "ok");
    assert.equal(live.windows[0].remainingPercent, 75);
    return { "v103-antigravity-signed-out.json": signedOut, "v103-antigravity-quota.json": quota };
}
