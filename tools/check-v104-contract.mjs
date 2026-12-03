import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

export async function checkV104Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { extractUsageFromTokscale } = require("./src/shared/usage.js");
    const { normalizeHistory, parseGraphResult } = require("./src/shared/history.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const json = async (path, init) => {
        const response = await request(path, true, init);
        assert.equal(response.status, 200, path);
        return response.json();
    };
    const body = (method, value) => ({
        method, headers: { "content-type": "application/json" }, body: JSON.stringify(value),
    });

    const planPath = "sync/settings/limitAccountPresentation";
    const initial = await json(planPath);
    const deviceId = "synthetic-v103-laptop";
    const limits = async () => {
        const stats = await json("stats");
        return { limits: { providers: stats.limits.providers.filter(row => row.provider === "antigravity") },
            syncSettingsRevisions: stats.syncSettingsRevisions };
    };
    const cli = responses => responses.limits.providers.find(row => row.sourceDeviceId === deviceId);
    const accountKey = cli(await limits()).accountKey;
    const updatePlan = (baseRevision, planLabel) => json(planPath, body("PUT", {
        baseRevision,
        value: { ...initial.value, antigravity: { labels: { [accountKey]: "Synthetic laptop" },
            order: [accountKey], planLabels: { [accountKey]: planLabel } } },
    }));
    const updated = await updatePlan(initial.revision, "Google AI Pro");
    const named = await limits();
    assert.equal(named.syncSettingsRevisions.limitAccountPresentation, updated.revision);
    assert.equal(cli(named).planLabel, "Google AI Pro");
    assert.equal(cli(named).windows[0].remainingPercent, 75);
    assert.equal(named.limits.providers.find(row => row.accountKey !== accountKey).planLabel, "");
    const uploaded = (await json("devices")).devices.find(device => device.deviceId === deviceId);
    assert.equal(uploaded.limits.providers.find(row => row.accountKey === accountKey).planLabel, "Google AI Pro");
    const presentation = await json(planPath);
    assert.equal(presentation.value.antigravity.planLabels[accountKey], "Google AI Pro");

    await updatePlan(updated.revision, "");
    const cleared = await limits();
    assert.equal(cli(cleared).planLabel, "");
    assert.equal(cli(cleared).windows[0].remainingPercent, 75);

    const oldModel = "gemini-pro-orchestrator-neon";
    const gemini = "gemini-4-neon";
    const vibeModel = "synthetic-v104-vibe-model";
    const day = now.slice(0, 10);
    const rows = [
        { client: "antigravity", model: oldModel, sessionId: "v104-agy-old", input: 80, output: 20 },
        { client: "antigravity", model: gemini, sessionId: "v104-agy-new", input: 35, output: 5 },
        { client: "devin-cli", model: "synthetic-devin-model", sessionId: "v104-devin-cli", input: 60, output: 15 },
        { client: "devin-desktop", model: "synthetic-devin-model", sessionId: "v104-devin-desktop", input: 20, output: 5 },
        { client: "mistral", model: vibeModel, sessionId: "v104-vibe-dated", input: 100, output: 70, reasoning: 30 },
    ];
    const dateKnown = extractUsageFromTokscale({ entries: rows });
    // An unbounded scan also sees the Vibe session before its eventual date is known.
    const allTime = extractUsageFromTokscale({ entries: [...rows, {
        client: "mistral", model: vibeModel, sessionId: "v104-vibe-undated", input: 50, output: 0,
    }] });
    const history = normalizeHistory(parseGraphResult({ contributions: [{ date: day, clients: rows.map(row => ({
        client: row.client, modelId: row.model, tokens: { input: row.input, output: row.output, reasoning: row.reasoning },
    })) }] }), { todayKey: day });
    const { body: payload } = serializeSyncPayload({
        deviceId: "synthetic-v104-usage", updatedAt: now, today: dateKnown, month: dateKnown, allTime, history,
    });
    const ingest = await request("ingest", true, {
        method: "POST", headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" }, body: payload,
    });
    assert.equal(ingest.status, 200);
    await ingest.text();

    const { periods } = await json("stats");
    assert.equal(periods.today.clientModels.antigravity[gemini], 140);
    assert.equal(periods.today.clientModels.antigravity[oldModel], undefined);
    assert.equal(periods.today.clients.devin, 100);
    assert.equal(periods.today.sessions["devin:v104-devin-cli"].totalTokens, 75);
    assert.equal(periods.today.sessions["devin:v104-devin-desktop"].totalTokens, 25);
    assert.equal(periods.today.sessions["mistral:v104-vibe-dated"].totalTokens, 200);
    assert.equal(periods.today.sessions["mistral:v104-vibe-dated"].outputTokens, 100);
    assert.equal(periods.today.models[vibeModel], 200);
    assert.equal(periods.allTime.models[vibeModel], 250);
    const historyResponse = await json("history");
    const actualDay = historyResponse.daily.find(row => row.date === day);
    assert.equal(actualDay.perModel[gemini].tokens, 140);
    assert.equal(actualDay.perClient.devin.tokens, 100);
    assert.equal(actualDay.perModel[vibeModel].tokens, 200);
    return {
        "v104-plan.json": named,
        "v104-plan-cleared.json": cleared,
        "v104-account-presentation.json": presentation,
        "v104-usage.json": { periods: {
            today: {
                clients: periods.today.clients, clientModels: periods.today.clientModels, models: periods.today.models,
                sessions: Object.fromEntries(Object.entries(periods.today.sessions).filter(([key]) => key.includes(":v104-"))),
            },
            allTime: { models: periods.allTime.models },
        } },
        "v104-history.json": { daily: [actualDay] },
    };
}
