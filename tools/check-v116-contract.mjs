import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

const MAIN = "synthetic-v116-main";
const FAR = "synthetic-v116-far";
const THREAD = "synthetic-v116-thread";

/** T3 Code hands work to another device, which knows only the thread it came from. */
export async function checkV116Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { copyT3Identity } = require("./src/shared/t3/sessionIdentity.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const updatedAt = new Date(Date.parse(now) + 1000).toISOString();
    const day = updatedAt.slice(0, 10);
    const upload = async (deviceId, client, sessionId, totalTokens, identity) => {
        const session = { client, sessionId, totalTokens, lastUsedAt: updatedAt };
        copyT3Identity(session, identity);
        const period = { totalTokens, costUsd: 1, clients: { [client]: totalTokens }, clientCosts: { [client]: 1 },
            sessions: { [`${client}:${sessionId}`]: session } };
        const response = await request("ingest", true, {
            method: "POST",
            headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" },
            body: serializeSyncPayload({ deviceId, updatedAt, trackedClients: [client], periodWindows: { today: { key: day } },
                today: structuredClone(period), month: structuredClone(period), allTime: structuredClone(period) }).body,
        });
        assert.equal(response.status, 200);
        await response.text();
    };
    await upload("synthetic-v116-desk", "codex", MAIN, 70, { t3ThreadId: THREAD });
    await upload("synthetic-v116-laptop", "claude", FAR, 30, { t3ThreadId: `${THREAD}-far`, t3ParentThreadId: THREAD });

    const response = await request("stats", true);
    assert.equal(response.status, 200);
    const stats = await response.json();
    const own = rows => Object.fromEntries(Object.entries(rows ?? {}).filter(([, row]) => [MAIN, FAR].includes(row.sessionId)));
    const sessions = own(stats.periods.today.sessions);
    assert.equal(Object.keys(sessions).length, 2);
    const far = Object.values(sessions).find(row => row.sessionId === FAR);
    assert.equal(far.t3ParentThreadId, THREAD);
    assert.ok(!far.parentSessionId);

    // Live Flow names the device from the sessions each one lists.
    const devices = stats.devices.filter(row => row.deviceId.startsWith("synthetic-v116-")).map(row => ({
        deviceId: row.deviceId, updatedAt: row.updatedAt, periods: { today: { totalTokens: row.periods.today.totalTokens, sessions: own(row.periods.today.sessions) } },
    }));
    assert.equal(devices.length, 2);
    return { "v116-delegated.json": { updatedAt, periods: { today: { totalTokens: 100, sessions } }, devices } };
}
