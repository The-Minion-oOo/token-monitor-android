import assert from "node:assert/strict";
import { writeFile } from "node:fs/promises";
import { createRequire } from "node:module";
import { join } from "node:path";

export async function checkV102Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { readSessionTurnEnded } = require("./src/shared/providers/claude/sessionMetadata.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const user = (content, fields = {}) => ({ type: "user", ...fields, message: { role: "user", content } });
    const assistant = (reason) => ({ type: "assistant", message: { id: "synthetic-message", stop_reason: reason } });
    const localCommand = [
        assistant("end_turn"),
        user("<local-command-caveat>Local command fixture.</local-command-caveat>", { isMeta: true }),
        user("<command-name>/compact</command-name>"),
        user("<local-command-stdout>Compacted.</local-command-stdout>"),
    ];
    const transcripts = {
        "v102-local": localCommand,
        "v102-interrupted": [
            user("Synthetic prompt"), assistant("tool_use"), user("[Request interrupted by user for tool use]"),
        ],
        "v102-running": [...localCommand, user("Synthetic follow-up prompt")],
    };
    const sessions = {};
    for (const [id, entries] of Object.entries(transcripts)) {
        const fixture = join(source, id + ".jsonl");
        await writeFile(fixture, entries.map(entry => JSON.stringify(entry)).join("\n") + "\n");
        const turnEnded = readSessionTurnEnded(fixture, { cache: new Map() });
        assert.equal(turnEnded, id !== "v102-running");
        sessions["claude:" + id] = {
            client: "claude", sessionId: id, turnEnded, totalTokens: 100, lastUsedAt: now,
        };
    }
    const model = "synthetic-vibe-model";
    const vibeKey = "mistral:v102-vibe";
    sessions[vibeKey] = {
        client: "mistral", sessionId: "v102-vibe", totalTokens: 320,
        cacheReadTokens: 80, outputTokens: 90, lastUsedAt: now,
    };
    const today = {
        totalTokens: 620, clients: { claude: 300, mistral: 320 },
        models: { [model]: 320 }, cacheReadTokens: 80,
        clientCacheReads: { mistral: 80 }, modelCacheReads: { [model]: 80 }, sessions,
    };
    const { body } = serializeSyncPayload({
        deviceId: "synthetic-v102-desktop", updatedAt: now, today, month: today,
    });
    const ingest = await request("ingest", true, {
        method: "POST", headers: { "content-type": "application/json" }, body,
    });
    assert.equal(ingest.status, 200);
    await ingest.text();

    const result = await request("stats");
    assert.equal(result.status, 200);
    const period = (await result.json()).periods.today;
    for (const key of Object.keys(sessions)) {
        assert.ok(period.sessions[key]);
        assert.equal(period.sessions[key].turnEnded, sessions[key].turnEnded);
    }
    assert.equal(period.sessions[vibeKey].totalTokens, 320);
    assert.equal(period.sessions[vibeKey].cacheReadTokens, 80);
    assert.equal(period.models[model], 320);
    assert.equal(period.modelCacheReads[model], 80);
    return { "v102-sessions.json": { periods: { today: {
        models: { [model]: period.models[model] },
        modelCacheReads: { [model]: period.modelCacheReads[model] },
        sessions: Object.fromEntries(Object.keys(sessions).map(key => [key, period.sessions[key]])),
    } } } };
}
