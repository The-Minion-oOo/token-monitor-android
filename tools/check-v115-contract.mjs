import assert from "node:assert/strict";
import { mkdir, mkdtemp, rm, writeFile } from "node:fs/promises";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import { join } from "node:path";

const PARENT = "synthetic-v115-parent";
const CHILD = "synthetic-v115-child";

export async function checkV115Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { applySessionMetadata } = require("./src/shared/sessionMetadata.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const updatedAt = new Date(Date.parse(now) + 1000).toISOString();
    const day = updatedAt.slice(0, 10);
    const deviceId = "synthetic-v115-workbuddy";
    const session = (sessionId, totalTokens) => ({ client: "workbuddy", sessionId, totalTokens, lastUsedAt: updatedAt });
    const period = { totalTokens: 100, costUsd: 1, clients: { workbuddy: 100 }, clientCosts: { workbuddy: 1 },
        sessions: { [`workbuddy:${PARENT}`]: session(PARENT, 70), [`workbuddy:${CHILD}`]: session(CHILD, 30) } };
    const periods = { today: structuredClone(period), month: structuredClone(period), allTime: structuredClone(period) };

    // The released collector links a subagent to its parent by the folder its transcript is in.
    const home = await mkdtemp(join(tmpdir(), "token-monitor-v115-"));
    try {
        const project = join(home, ".workbuddy", "projects", "synthetic");
        const line = sessionId => `${JSON.stringify({ type: "message", role: "user", sessionId, content: [] })}\n`;
        await mkdir(join(project, PARENT, "subagents"), { recursive: true });
        await writeFile(join(project, `${PARENT}.jsonl`), line(PARENT));
        await writeFile(join(project, PARENT, "subagents", "agent-a.jsonl"), line(CHILD));
        applySessionMetadata(periods, home, {});
    } finally {
        await rm(home, { recursive: true, force: true });
    }
    assert.equal(periods.today.sessions[`workbuddy:${CHILD}`].parentSessionId, PARENT);

    const daily = [{ date: day, tokens: 100, cost: 1, perClient: { workbuddy: { tokens: 100, cost: 1 } }, perModel: {} }];
    const upload = await request("ingest", true, {
        method: "POST",
        headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" },
        body: serializeSyncPayload({ deviceId, updatedAt, historyAvailable: true, trackedClients: ["workbuddy"],
            periodWindows: { today: { key: day } }, ...periods, history: { daily, monthly: [], summary: {} } }).body,
    });
    assert.equal(upload.status, 200);
    await upload.text();
    const read = async (route) => {
        const response = await request(route, true);
        assert.equal(response.status, 200);
        return response.json();
    };
    const pick = rows => rows.find(row => row.deviceId === deviceId);

    const sessions = Object.fromEntries(Object.entries((await read("stats")).periods.today.sessions)
        .filter(([, row]) => [PARENT, CHILD].includes(row.sessionId)));
    assert.equal(Object.keys(sessions).length, 2);
    assert.equal(Object.values(sessions).find(row => row.sessionId === CHILD).parentSessionId, PARENT);

    // The option drops sessions from every device and changes nothing else, history included.
    const full = (await read("devices")).devices;
    const light = (await read("devices?sessions=0")).devices;
    assert.ok(Object.keys(pick(full).periods.today.sessions).length === 2);
    assert.ok(light.every(device => Object.values(device.periods).every(row => !("sessions" in row))));
    for (const device of full) for (const row of Object.values(device.periods)) delete row.sessions;
    assert.deepEqual(light, full);
    const device = pick(light);
    assert.equal(device.history.daily.find(row => row.date === day).tokens, 100);

    return {
        "v115-subagents.json": { updatedAt, periods: { today: { ...period, sessions } } },
        "v115-devices.json": { devices: [device] },
    };
}
