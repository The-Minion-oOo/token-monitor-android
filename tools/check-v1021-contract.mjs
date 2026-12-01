import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

/** Exercise subscriber reads while a synthetic desktop uploads to a disposable Hub. */
export async function checkV1021Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const deviceId = "synthetic-v1021-desktop";
    const sessionId = "v1021-shared-session";
    const olderPairing = "00000000-0000-4000-8000-000000000001";
    const currentPairing = "00000000-0000-4000-8000-000000000002";
    const currentTitle = "Synthetic title from the current pairing";
    const day = now.slice(0, 10);
    const previousDay = new Date(Date.parse(now) - 86_400_000).toISOString().slice(0, 10);
    // The released desktop scanner's Goose ledger test reports 1790 legacy tokens
    // on the creation date and 1000 on the resumed call date. Translate the dates to this run.
    const goose = [[previousDay, 1790], [day, 1000]];
    const history = { daily: goose.map(([date, tokens]) => ({ date, tokens, perClient: { goose: { tokens } } })) };

    const read = async (path, init) => {
        const response = await request(path, true, init);
        assert.equal(response.status, 200, path);
        return response.json();
    };
    const setPolicy = (payload) => read(`sync/titles/${deviceId}`, {
        method: "PUT", headers: { "content-type": "application/json" }, body: JSON.stringify(payload),
    });
    const ingest = async (generation, title) => {
        const today = {
            totalTokens: 1040, clients: { goose: 1000, codex: 40 },
            sessions: { [`codex:${sessionId}`]: { client: "codex", sessionId, totalTokens: 40, title, lastUsedAt: now } },
        };
        const { body } = serializeSyncPayload({ deviceId, updatedAt: now, today, month: today, history },
            { syncSessionTitles: true, sessionTitleSyncGeneration: generation });
        await read("ingest", { method: "POST", headers: { "content-type": "application/json" }, body });
    };
    const stats = async (title) => {
        const { sessions } = (await read("stats")).periods.today;
        const key = `codex:${sessionId}`;
        const row = sessions[key];
        assert.ok(row);
        assert.equal(row.title || "", title);
        assert.equal(row.totalTokens, 40);
        return { periods: { today: { sessions: { [key]: row } } } };
    };

    const old = await setPolicy({ enabled: true, owner: olderPairing, claim: true });
    await ingest(old.generation, "Synthetic title from the older pairing");
    await stats("Synthetic title from the older pairing");
    const current = await setPolicy({ enabled: true, owner: currentPairing, claim: true });
    assert.ok(current.generation > old.generation);
    await ingest(current.generation, currentTitle);

    await setPolicy({ enabled: false, owner: olderPairing });
    const shared = await stats(currentTitle);
    await setPolicy({ enabled: false, owner: currentPairing });
    const revoked = await stats("");

    const historyResponse = await read("history");
    assert.deepEqual(historyResponse.daily.filter(row => row.perClient?.goose)
        .map(row => [row.date, row.perClient.goose.tokens]), goose);
    return {
        "v1021-history.json": historyResponse,
        "v1021-titles-shared.json": shared,
        "v1021-titles-revoked.json": revoked,
    };
}
