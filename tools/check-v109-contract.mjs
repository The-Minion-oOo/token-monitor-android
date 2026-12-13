import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

export async function checkV109Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { createSyncPayloadUploader } = require("./src/shared/syncPayload.js");
    const write = (method, data) => ({ method, headers: { "content-type": "application/json" }, body: JSON.stringify(data) });
    const json = async (path, init) => {
        const response = await request(path, true, init);
        assert.equal(response.status, 200, path);
        return response.json();
    };

    const prior = await json("subscriptions");
    const submitted = await json("v2/subscriptions", write("PUT", { baseUpdatedAt: prior.updatedAt, subscriptions: [
        { id: "v109-service", provider: "custom", customName: "Example Service", bindingMode: "none",
            customAccountName: "Studio", periods: [
                { id: "old", planName: "Basic", startDate: "2026-01-01", amountMinor: 9500, currency: "TRY" },
                { id: "current", planName: "Plus", startDate: "2026-03-01", amountMinor: 14500, currency: "TRY" },
            ] },
        { id: "v109-topup", provider: "openrouter", kind: "topup", currency: "TRY", bindingMode: "none",
            customAccountName: "Workspace", topUps: [
                { id: "credited", date: "2026-04-08", amountMinor: 42000, creditAmountMinor: 1000, creditCurrency: "USD" },
                { id: "legacy", date: "2026-03-01", amountMinor: 10000 },
            ] },
    ] }));
    const subscriptions = await json("subscriptions");
    assert.equal(subscriptions.version, 2);
    assert.equal(subscriptions.updatedAt, submitted.updatedAt);
    assert.equal((await request("subscriptions", false)).status, 401);
    const [service, topUp] = subscriptions.subscriptions;
    assert.equal(service.customName, "Example Service");
    assert.equal(service.customAccountName, "Studio");
    assert.equal(service.planName, "Plus");
    assert.equal(service.periods[0].endDate, "2026-03-01");
    assert.deepEqual(topUp.topUps.map(row => [row.amountMinor, row.creditAmountMinor, row.creditCurrency]),
        [[42000, 1000, "USD"], [10000, null, ""]]);

    const deviceId = "synthetic-v109-offline";
    const accountKey = "synthetic-v109-quota";
    const old = new Date(Date.parse(now) - 86_400_000).toISOString();
    const windows = [{ kind: "weekly", usedPercent: 25 }];
    const upload = createSyncPayloadUploader();
    const requests = [];
    const send = (url, options) => {
        const target = new URL(url);
        requests.push(target.pathname);
        return request(target.pathname.slice("/api/".length) + target.search, true, {
            ...options, headers: Object.fromEntries(new Headers(options.headers)),
        });
    };
    const summary = {
        deviceId, updatedAt: old, allTime: { totalTokens: 10, clients: { qoder: 10 } },
        limits: { updatedAt: old, providers: [
            { provider: "qoder", source: "api", accountKey, status: "ok", updatedAt: old, windows },
        ] },
    };
    const ingest = async summary => {
        const result = await upload(send, "https://synthetic-v109.example/api/ingest", { summary });
        assert.equal(result.response.status, 200);
    };
    await ingest(summary);
    await ingest({ ...summary, allTime: { totalTokens: 11, clients: { qoder: 11 } } });
    assert.equal(requests.at(-1), "/api/ingest/delta");
    await ingest({ deviceId: "synthetic-v109-fresh", updatedAt: now, limits: { updatedAt: now, providers: [
        { provider: "qoder", source: "api", accountKey, status: "disabled", updatedAt: now, windows: [] },
    ] } });
    const stats = await json("stats");
    assert.equal(stats.subscriptionsUpdatedAt, subscriptions.updatedAt);
    const usage = stats.devices.find(row => row.deviceId === deviceId);
    assert.equal(usage.periods.allTime.totalTokens, 11);
    const providers = stats.limits.providers.filter(row => row.accountKey === accountKey);
    assert.equal(providers.length, 1);
    assert.equal(providers[0].sourceDeviceId, deviceId);
    assert.equal(providers[0].stale, true);
    assert.equal(providers[0].windows[0].remainingPercent, 75);
    return {
        "v109-subscriptions.json": subscriptions,
        "v109-incremental.json": { devices: [usage], limits: { providers } },
    };
}
