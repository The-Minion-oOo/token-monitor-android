import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

const DESK = "synthetic-v118-desk";
const OLDER = "synthetic-v118-older";

/** Drive space, Vercel's allowances, several Antigravity logins and OpenCode helpers all pass through the Hub. */
export async function checkV118Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { fetchVercelLimits } = require("./src/shared/providers/vercel/limits.js");
    const { normalizeLimitProvider } = require("./src/shared/limits/core.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const updatedAt = new Date(Date.parse(now) + 1000).toISOString();
    const put = body => request("system", true, { method: "PUT", headers: { "content-type": "application/json" }, body: JSON.stringify(body) });

    const reading = { cpu: 20, ram: 4_294_967_296, gpu: null, rx: 100, tx: 50, read: null, write: null, total: 8_589_934_592 };
    for (const body of [
        { deviceId: DESK, ...reading, storage: { total: 994_662_584_320, free: 380_184_330_240 } },
        // A desktop before v0.118.0 leaves its drives out.
        { deviceId: OLDER, ...reading },
    ]) {
        const response = await put(body);
        assert.equal(response.status, 200, await response.text());
    }
    const system = await (await request("system", true)).json();
    const devices = system.devices.filter(row => row.deviceId.startsWith("synthetic-v118-"));
    assert.equal(devices.length, 2);
    assert.deepEqual(devices.find(row => row.deviceId === DESK).storage, { total: 994_662_584_320, free: 380_184_330_240 });

    const vercel = async (key, body) => {
        const row = await fetchVercelLimits({ vercelApiKey: key }, { env: {}, now: () => Date.parse(updatedAt), fetch: async () => Response.json(body) });
        assert.equal(row.status, "ok");
        return row;
    };
    const resets = hours => new Date(Date.parse(now) + hours * 3_600_000).toISOString();
    const antigravity = (name, used) => normalizeLimitProvider({
        provider: "antigravity", source: "cli", status: "ok", updatedAt, accountKey: `antigravity:fixture-${name}`, accountEmail: `${name}@example.com`,
        windows: [{ kind: "weekly", label: "Gemini Weekly", usedPercent: used, resetsAt: resets(48) }],
    });
    const providers = [
        await vercel("fixture-metered", { balance: "7.25", token_pass: { remaining: "3.60", granted: "5", resets_at: resets(240), window: { used: "0.21", limit: "1", resets_at: resets(3) } } }),
        await vercel("fixture-open", { balance: "-2.50", token_pass: { remaining: "0" } }),
        antigravity("first", 25),
        antigravity("second", 80),
    ];
    const session = (sessionId, totalTokens, extra) => ({ client: "opencode", sessionId, totalTokens, lastUsedAt: updatedAt, ...extra });
    const sessions = {
        "opencode:v118-parent": session("v118-parent", 70),
        "opencode:v118-child": session("v118-child", 30, { parentSessionId: "v118-parent" }),
        // The tool is still open, but its turn is over.
        "claude:v118-done": { client: "claude", sessionId: "v118-done", totalTokens: 10, lastUsedAt: updatedAt, turnEnded: true, liveActivity: { state: "idle", observedAt: now } },
    };
    const period = { totalTokens: 110, costUsd: 1, clients: { opencode: 100, claude: 10 }, clientCosts: { opencode: 1, claude: 0 }, sessions };
    const response = await request("ingest", true, {
        method: "POST",
        headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" },
        body: serializeSyncPayload({ deviceId: DESK, updatedAt, trackedClients: ["opencode", "claude"], periodWindows: { today: { key: updatedAt.slice(0, 10) } },
            today: structuredClone(period), month: structuredClone(period), allTime: structuredClone(period), limits: { updatedAt, providers } }).body,
    });
    assert.equal(response.status, 200);
    await response.text();

    const stats = await (await request("stats", true)).json();
    const limits = stats.limits.providers.filter(row => row.sourceDeviceId === DESK && ["vercel", "antigravity"].includes(row.provider));
    assert.deepEqual(limits.map(row => row.provider).sort(), ["antigravity", "antigravity", "vercel", "vercel"]);
    const own = Object.fromEntries(Object.entries(stats.periods.today.sessions).filter(([, row]) => row.sessionId.startsWith("v118-")));
    assert.equal(Object.keys(own).length, 3);
    assert.equal(Object.values(own).find(row => row.sessionId === "v118-child").parentSessionId, "v118-parent");
    return {
        "v118-system.json": { devices: devices.map(row => ({ ...row, ageMs: 1_000 })) },
        "v118-stats.json": { updatedAt, periods: { today: { totalTokens: 110, sessions: own } }, limits: { updatedAt, providers: limits } },
    };
}
