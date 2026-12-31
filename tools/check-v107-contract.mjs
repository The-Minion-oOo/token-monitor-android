import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { createRequire } from "node:module";
import { join } from "node:path";
import { runInNewContext } from "node:vm";

const origin = "https://synthetic-agent.example";
const dayMillis = 86_400_000;

async function publishHeadless(send, source, summary) {
    const entry = join(source, "src", "agent", "agent.js");
    const require = createRequire(entry);
    const runtime = {
        async runAgentOnce({ usageOptions, transformUsage, deliver }) {
            assert.equal(usageOptions.dailySessionSyncEnabled, true);
            await deliver(transformUsage(summary, new Date(summary.updatedAt)));
        },
    };
    const process = {
        argv: ["node", entry, "--once"],
        pid: 123,
        env: {
            TOKEN_MONITOR_HUB_URL: origin, TOKEN_MONITOR_SECRET: "synthetic-agent-fixture",
            TOKEN_MONITOR_DEVICE_ID: summary.deviceId, TOKEN_MONITOR_CLIENTS: "codex",
            TOKEN_MONITOR_SESSION_USAGE_ARCHIVE_ENABLED: "false",
        },
        on() {},
    };
    const errors = [];
    await runInNewContext(await readFile(entry, "utf8"), {
        process, fetch: send,
        console: { log() {}, warn() {}, error(error) { errors.push(error); } },
        require(id) {
            if (id === "../shared/config") {
                return { ...require(id), loadDotEnv() {}, pidFilePath: () => join(source, "v107-agent.pid") };
            }
            if (id === "../shared/collector") return { normalizeHistoryIntervalMs: () => 0 };
            if (id === "../shared/usage/collectorLock") return { claimCollector() {} };
            if (id === "./hubCli") return { getCombined: () => null };
            if (id === "./settings") {
                const { resolveSettings } = require(id);
                return { resolveSettings: (args, env) => resolveSettings(args, env, null) };
            }
            if (id === "./seedClients") return { seedAgentClients: clients => clients };
            if (id === "./titleSync") {
                return { createAgentTitleSync: () => ({
                    async negotiate() { return { syncSessionTitles: false }; }, invalidate() {},
                }) };
            }
            if (id === "../shared/usage/sessionUsageArchiveStore") {
                return { createSessionUsageArchiveStore: () => ({ close() {} }) };
            }
            if (id === "./runtime") return runtime;
            return require(id);
        },
    }, { filename: entry });
    assert.deepEqual(errors, []);
    assert.equal(process.exitCode, undefined);
}

export async function checkV107Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { mergePeriods } = require("./src/shared/usage.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const { fetchFixedRange } = require("./src/shared/fixedRangeClient.js");
    const { fetchAntigravityLimits } = require("./src/shared/providers/antigravity/limits.js");
    const instant = new Date(now);
    const dateAt = offset => new Date(instant.getTime() + offset * dayMillis).toISOString().slice(0, 10);
    const day = dateAt(0);
    const yesterday = dateAt(-1);
    const month = day.slice(0, 7);
    const nextMonth = new Date(Date.UTC(instant.getUTCFullYear(), instant.getUTCMonth() + 1, 1)).toISOString();
    const deviceId = "synthetic-v107-headless";
    const model = "ernie-4.5-turbo";
    const sessionKey = "codex:v107-codex";
    const projectLabel = "Headless fixtures";
    const usage = (totalTokens, date) => ({
        totalTokens, clients: { codex: totalTokens }, models: { [model]: totalTokens },
        sessions: { [sessionKey]: {
            client: "codex", sessionId: "v107-codex", projectLabel, totalTokens,
            models: { [model]: totalTokens }, lastUsedAt: date + "T00:00:00.000Z",
            title: "NEVER_EXPORT_HEADLESS_TITLE", prompt: "NEVER_EXPORT_HEADLESS_PROMPT",
        } },
    });
    const today = usage(120, day);
    const prior = usage(50, yesterday);
    const monthUsage = mergePeriods(today, yesterday.startsWith(month) ? prior : null);
    const summary = {
        deviceId, updatedAt: now, agentRuntime: "headless-agent", projectsEnabled: true,
        today, month: monthUsage, allTime: mergePeriods(today, prior),
        periodWindows: { timeZone: "UTC", today: { key: day, endsAt: dateAt(1) + "T00:00:00.000Z" },
            month: { key: month, endsAt: nextMonth } },
        nativeRanges: { yesterday: prior },
        nativeRangeWindows: { yesterday: { start: yesterday, end: yesterday } },
        dailySessionPeriods: Object.fromEntries(Array.from({ length: 31 }, (_, index) => {
            const offset = index - 30;
            return [dateAt(offset), offset === 0 ? today : offset === -1 ? prior : { totalTokens: 0 }];
        })),
    };
    const send = (url, init = {}) => {
        const target = new URL(url);
        assert.equal(target.origin, origin);
        assert.ok(target.pathname.startsWith("/api/"));
        const headers = new Headers(init.headers);
        if (init.method && init.method !== "GET") {
            assert.equal(headers.get("authorization"), "Bearer synthetic-agent-fixture");
        }
        headers.delete("authorization");
        return request(target.pathname.slice("/api/".length) + target.search, true, {
            ...init, headers: Object.fromEntries(headers),
        });
    };
    await publishHeadless(send, source, summary);

    const provider = await fetchAntigravityLimits({ antigravityQuotaSource: "auto" }, {
        now: () => instant.getTime(),
        antigravityCliQuota: async () => null,
        antigravityProbe: async () => ({
            accountPlan: "antigravity starter quota",
            windows: [{ kind: "weekly", name: "Gemini Pro", remainingFraction: 0.5, resetTime: null }],
        }),
    });
    const quotaDeviceId = "synthetic-v107-antigravity";
    const quota = await request("ingest", true, {
        method: "POST", headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" },
        body: serializeSyncPayload({ deviceId: quotaDeviceId, updatedAt: now, limits: { providers: [provider], updatedAt: now } }).body,
    });
    assert.equal(quota.status, 200);
    await quota.text();

    const response = await request("stats", true);
    assert.equal(response.status, 200);
    const stats = await response.json();
    const revision = stats.fixedRangeRevisions[deviceId];
    assert.ok(revision);
    const daily = await send(`${origin}/api/fixed-ranges?deviceId=${deviceId}&daily=1`);
    assert.equal(daily.status, 200);
    const index = await daily.json();
    assert.equal(index.revision, revision);
    assert.equal(Object.keys(index.ranges).length, 31);
    assert.equal(index.ranges[yesterday].start, yesterday);
    const yesterdayUsage = await fetchFixedRange(send, origin, deviceId, "yesterday",
        { start: yesterday, end: yesterday }, {}, revision);
    assert.ok(yesterdayUsage);
    assert.equal(yesterdayUsage.sessions[sessionKey].totalTokens, 50);
    assert.equal(Object.values(yesterdayUsage.projects).find(row => row.label === projectLabel).tokens, 50);
    const device = stats.devices.find(row => row.deviceId === deviceId);
    assert.ok(device);
    const periods = {};
    for (const [name, expected] of [["today", 120], ["month", monthUsage.totalTokens]]) {
        const period = stats.periods[name];
        const session = period.sessions[sessionKey];
        const project = Object.entries(period.projects).find(([, row]) => row.label === projectLabel);
        assert.ok(session);
        assert.ok(project);
        assert.equal(device.periods[name].totalTokens, expected);
        assert.equal(session.totalTokens, expected);
        assert.equal(project[1].tokens, expected);
        periods[name] = { ...device.periods[name], sessions: { [sessionKey]: session }, projects: Object.fromEntries([project]) };
    }
    const limits = stats.limits.providers.filter(row => row.sourceDeviceId === quotaDeviceId);
    assert.equal(limits.length, 1);
    assert.equal(limits[0].accountLabel, "Starter Quota");
    assert.equal(limits[0].windows[0].remainingPercent, 50);
    assert.doesNotMatch(JSON.stringify({ yesterdayUsage, periods }), /NEVER_EXPORT/);
    return { "v107-headless.json": { periods, limits: { providers: limits } } };
}
