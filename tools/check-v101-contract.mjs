import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

export async function checkV101Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const { projectPageUpload, sendProjectPages, fetchProjectPages } = require("./src/shared/projectPageClient.js");
    const deviceId = "synthetic-v101-desktop";
    const parent = "v101-hermes-parent";
    const child = "v101-hermes-child";
    const model = "synthetic-hermes-model";
    const historyTiming = Object.fromEntries(Array.from({ length: 32 }, (_, i) => [
        "synthetic-past-model-" + i,
        { timedTokens: 10, timedOutputTokens: 5, timedDurationMs: 1000 },
    ]));
    const timing = { timedTokens: 500, timedOutputTokens: 260, timedDurationMs: 5000 };
    const today = {
        ...timing, totalTokens: 1000, outputTokens: 400, costUsd: 0.2,
        clients: { hermes: 1000 }, clientCosts: { hermes: 0.2 },
        models: { [model]: 1000 }, modelOutputs: { [model]: 400 },
        modelThroughput: { [model]: timing },
        sessions: {
            ["hermes:" + parent]: {
                client: "hermes", sessionId: parent, totalTokens: 700, outputTokens: 300,
                costUsd: 0.15, lastUsedAt: now,
            },
            ["hermes:" + child]: {
                client: "hermes", sessionId: child, parentSessionId: parent, totalTokens: 300,
                outputTokens: 100, costUsd: 0.05, lastUsedAt: now,
                timedTokens: 200, timedOutputTokens: 80, timedDurationMs: 4000,
            },
        },
    };
    const summary = {
        deviceId, updatedAt: now, today,
        month: { totalTokens: 1500, modelThroughput: historyTiming },
        allTime: { totalTokens: 1500, projects: {
            "synthetic-project": { label: "Sample paged project", totalTokens: 850, clients: { hermes: 850 } },
        } },
    };
    const project = projectPageUpload(summary);
    assert.ok(project);
    const protocol = {
        omitAllTimeProjects: true, getAllTimeProjectsRevision: () => project.revision,
    };
    const budget = 2500;
    assert.ok(serializeSyncPayload(summary, protocol).bytes > budget, "historical timing must exceed the test budget");
    async function publish(value) {
        const { payload, body, bytes } = serializeSyncPayload(value, { ...protocol, maxBytes: budget });
        assert.ok(bytes <= budget);
        assert.ok(!Object.hasOwn(payload.month, "modelThroughput"));
        assert.deepEqual(payload.today.modelThroughput, value.today.modelThroughput);
        assert.equal(payload.allTimeProjectsRevision, project.revision);
        const ingest = await request("ingest", true, {
            method: "POST",
            headers: { "content-type": "application/json", "x-token-monitor-upload": "1" },
            body,
        });
        assert.equal(ingest.status, 200);
        await ingest.text();
    }
    await publish(summary);
    const index = "all-time-projects?" + new URLSearchParams({ deviceId });
    const denied = await request(index, false);
    assert.equal(denied.status, 401);
    await denied.text();
    const unavailable = await request(index);
    assert.equal(unavailable.status, 404);
    await unavailable.text();

    const scopedFetch = (url, init = {}) => {
        const { pathname, search } = new URL(url);
        return request(pathname.slice("/api/".length) + search, true,
            { ...init, headers: Object.fromEntries(new Headers(init.headers)) });
    };
    await sendProjectPages(scopedFetch, "http://127.0.0.1", deviceId, project, {});
    const recovered = await fetchProjectPages(scopedFetch, "http://127.0.0.1", deviceId, project.revision, {});
    assert.deepEqual(recovered, summary.allTime.projects);

    async function androidStats() {
        const result = await request("stats");
        assert.equal(result.status, 200);
        const stats = await result.json();
        assert.equal(stats.projectsIncomplete, true, "inline project rollup is still incomplete");
        assert.equal(stats.allTimeProjectRevisions[deviceId], project.revision);
        assert.ok(!Object.hasOwn(stats.periods.allTime.projects, "synthetic-project"));
        const period = stats.periods.today;
        const sessions = Object.fromEntries([parent, child].map(id => {
            const key = "hermes:" + id;
            assert.ok(period.sessions[key]);
            return [key, period.sessions[key]];
        }));
        assert.equal(sessions["hermes:" + child].parentSessionId, parent);
        assert.equal(sessions["hermes:" + child].timedOutputTokens, 80);
        return {
            projectsIncomplete: stats.projectsIncomplete,
            allTimeProjectRevisions: { [deviceId]: project.revision },
            periods: { today: {
                totalTokens: period.totalTokens,
                timedTokens: period.timedTokens,
                timedOutputTokens: period.timedOutputTokens,
                timedDurationMs: period.timedDurationMs,
                modelThroughput: { [model]: period.modelThroughput[model] },
                sessions,
            } },
        };
    }
    const initial = await androidStats();
    assert.deepEqual(initial.periods.today.modelThroughput[model], timing);
    const nextTiming = { timedTokens: 600, timedOutputTokens: 300, timedDurationMs: 7000 };
    await publish({
        ...summary,
        updatedAt: new Date(Date.parse(now) + 1000).toISOString(),
        today: { ...today, ...nextTiming, modelThroughput: { [model]: nextTiming } },
    });
    const next = await androidStats();
    assert.deepEqual(next.periods.today.modelThroughput[model], nextTiming);
    return { "v101-stats.json": initial, "v101-next-stats.json": next };
}
