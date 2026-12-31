import { checkV111Reads } from "./check-v111-contract.mjs";
import { checkV112Reads } from "./check-v112-contract.mjs";
import { checkV113Reads } from "./check-v113-contract.mjs";
import { checkV114Reads } from "./check-v114-contract.mjs";
import { checkV115Reads } from "./check-v115-contract.mjs";
import { checkV116Reads } from "./check-v116-contract.mjs";
import { checkV117Reads } from "./check-v117-contract.mjs";
import { checkV118Reads } from "./check-v118-contract.mjs";
import { checkV109Reads } from "./check-v109-contract.mjs";
import { checkV110Reads } from "./check-v110-contract.mjs";
import { checkV108Reads } from "./check-v108-contract.mjs";
import { checkV107Reads } from "./check-v107-contract.mjs";
import { checkV106Reads } from "./check-v106-contract.mjs";
import { checkV105MiniMaxStatus } from "./check-v105-status.mjs";
import { checkV104Reads } from "./check-v104-contract.mjs";
import { checkV103Reads } from "./check-v103-contract.mjs";
import { checkV1021Reads } from "./check-v1021-contract.mjs";
import { checkV102Reads } from "./check-v102-contract.mjs";
import { checkV101Reads } from "./check-v101-contract.mjs";
import { checkV100Reads } from "./check-v100-contract.mjs";
import { checkV099Reads } from "./check-v099-contract.mjs";
import { checkV098Reads } from "./check-v098-contract.mjs";
import { checkV097Notion } from "./check-v097-contract.mjs";
import { checkV0951Reads } from "./check-v0951-contract.mjs";
import { checkLimitAccountReads } from "./check-limit-accounts.mjs";
import { checkV0931Projects } from "./check-v0931-contract.mjs";
import { checkV090Data } from "./check-v090-contract.mjs";
import { checkV091Reads } from "./check-v091-contract.mjs";
import { checkV092Limits, checkV092WorkerRecovery } from "./check-v092-contract.mjs";
import { checkV093Qoder, checkV093WorkerReplacement } from "./check-v093-contract.mjs";
import { checkV089Data } from "./check-v089-contract.mjs";
import { checkV088Data } from "./check-v088-contract.mjs";
import { checkModelAliasReads, checkModelAliasResolver } from "./check-model-aliases.mjs";
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { mkdtemp, mkdir, readFile, rm, writeFile } from "node:fs/promises";
import http from "node:http";
import { EventEmitter } from "node:events";
import { createRequire } from "node:module";
import { tmpdir } from "node:os";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { checkWorkerContract } from "./check-worker-contract.mjs";
import { checkV080Limits } from "./check-v080-limits.mjs";

import { checkV081Limits, checkV081Streams } from "./check-v081-contract.mjs";

import { checkV082Usage, usageProjection } from "./check-v082-usage.mjs";
import { checkV083Limits } from "./check-v083-limits.mjs";
import { checkV084Limits } from "./check-v084-limits.mjs";
import { checkV0841Limits } from "./check-v0841-limits.mjs";
import { checkV085Data } from "./check-v085-data.mjs";
import { checkV086Limits } from "./check-v086-limits.mjs";
import { checkV086Status } from "./check-v086-status.mjs";
import { checkV087DeltaReads, checkV087Limits, checkV087Status } from "./check-v087-contract.mjs";

const script = fileURLToPath(import.meta.url);
const root = resolve(dirname(script), "..");
const args = process.argv.slice(2);
const option = name => { const i = args.indexOf(name); return i < 0 ? undefined : args[i + 1]; };

async function isolatedContract(source, output, upstream) {
    const require = createRequire(join(source, "package.json"));
    assert.equal(require("./package.json").version, upstream.version, "Pinned desktop source has another version");
    const { createHub } = require("./src/hub/server.js");
    const now = new Date().toISOString();
    const day = now.slice(0, 10);
    const period = { totalTokens: 1234, costUsd: 0.42, unpricedTokens: 321, clients: { mcode: 1234 },
        clientUnpricedTokens: { mcode: 321 }, modelUnpricedTokens: { "minimax-m2.5": 321 },
        clientModelUnpricedTokens: { mcode: { "minimax-m2.5": 321 } },
        projects: { synthetic: { projectId: "synthetic", label: "Synthetic project", totalTokens: 1234, costUsd: 0.42, unpricedTokens: 321 } },
        sessions: { "mcode:contract-session": { sessionId: "contract-session", client: "mcode",
            title: "Synthetic shared title", totalTokens: 1234, unpricedTokens: 321, costUsd: 0.42, prompt: "NEVER_EXPORT_PROMPT", messages: ["NEVER_EXPORT_MESSAGES"] } },
        clientCosts: { mcode: 0.42 }, models: { "minimax-m2.5": 1234 },
        modelCosts: { "minimax-m2.5": 0.42 }, clientModels: { mcode: { "minimax-m2.5": 1234 } } };
    const device = { deviceId: "contract-desktop", hostname: "Synthetic desktop", platform: "linux",
        agentVersion: upstream.version, updatedAt: now, trackedClients: ["mcode"],
        periods: { today: period, month: period, allTime: period }, historyAvailable: true,
        history: { daily: [{ date: day, tokens: 1234, cost: 0.42, unpricedTokens: 321,
            perClient: { mcode: { tokens: 1234, cost: 0.42, unpricedTokens: 321 } },
            perModel: { "minimax-m2.5": { tokens: 1234, cost: 0.42, unpricedTokens: 321 } } }], monthly: [] } };
    const secret = "isolated-contract-secret";
    const hub = createHub({ port: 0, host: "127.0.0.1", secret, deployment: "app", dataFile: join(source, "synthetic-data.json"), broadcastDelayMs: 5,
        logger: { error: error => { throw error; } } });
    // All requests below target the isolated loopback Hub with synthetic records.
    hub.ingest(device);
    let stream;
    const frames = [], pending = [];
    const nextFrame = () => frames.length ? Promise.resolve(frames.shift()) : new Promise((resolveFrame, reject) => {
        const entry = { resolve: frame => { clearTimeout(timer); resolveFrame(frame); } };
        const timer = setTimeout(() => { pending.splice(pending.indexOf(entry), 1); reject(new Error("Timed out waiting for Hub stream event")); }, 5000);
        pending.push(entry);
    });
    await hub.start();
    try {
        assert.equal(hub.bindHost, "127.0.0.1");
        const base = `http://127.0.0.1:${hub.server.address().port}`;
        const get = async (path, authenticated = true) => fetch(`${base}${path}`, {
            headers: authenticated ? { Authorization: `Bearer ${secret}` } : {},
            redirect: "error", signal: AbortSignal.timeout(5000),
        });
        assert.equal((await get("/api/stats", false)).status, 401, "Hub unexpectedly serves statistics without authentication");
        const responses = {};
        for (const name of ["health", "stats", "devices", "history", "subscriptions"]) {
            const response = await get(`/api/${name}`, name !== "health");
            assert.equal(response.status, 200, `${name} GET failed`);
            responses[`${name}.json`] = await response.json();
        }
        assert.equal(responses["health.json"].role, "hub");
        assert.equal(responses["health.json"].deployment, "app");
        assert.equal(responses["health.json"].secretRequired, true);
        assert.equal(responses["stats.json"].periods.today.totalTokens, 1234);
        assert.equal(responses["stats.json"].periods.today.clients.mcode, 1234);
        assert.equal(responses["stats.json"].periods.today.unpricedTokens, 321);
        assert.equal(responses["stats.json"].periods.today.clientModelUnpricedTokens.mcode["minimax-m2.5"], 321);
        assert.ok(!JSON.stringify(responses["stats.json"]).includes("Synthetic shared title"), "Titles must be absent by default");
        assert.ok(!JSON.stringify(responses["stats.json"]).includes("NEVER_EXPORT"), "Conversation content must never cross the Hub");
        assert.ok(responses["stats.json"].syncSettingsRevisions, "Shared settings revisions must remain additive");
        assert.equal(responses["devices.json"].devices[0].deviceId, device.deviceId);
        assert.ok(responses["history.json"].daily.some(point => point.tokens === 1234));
        assert.ok(Array.isArray(responses["subscriptions.json"].subscriptions));
        stream = http.get(`${base}/api/stats/stream`, { headers: { Authorization: `Bearer ${secret}`, "x-token-monitor-stream": "3" } }, response => {
            assert.equal(response.statusCode, 200);
            let buffered = "";
            response.setEncoding("utf8");
            response.on("data", chunk => {
                buffered += chunk;
                while (buffered.includes("\n\n")) {
                    const boundary = buffered.indexOf("\n\n");
                    const block = buffered.slice(0, boundary);
                    buffered = buffered.slice(boundary + 2);
                    const event = /^event: (.+)$/m.exec(block)?.[1];
                    const data = /^data: (.+)$/m.exec(block)?.[1];
                    if (!event || !data) continue;
                    const frame = { event, data: JSON.parse(data) };
                    if (pending.length) pending.shift().resolve(frame); else frames.push(frame);
                }
            });
        });
        stream.on("error", () => {}); // The bounded frame wait supplies the failure message.
        const snapshot = await nextFrame();
        assert.equal(snapshot.event, "snapshot");
        assert.equal(snapshot.data.stats.periods.today.totalTokens, 1234);
        responses["stream-snapshot.json"] = snapshot.data;
        // A metadata-only ingest must produce v2 freshness, retaining the existing counters.
        hub.ingest({ ...device, updatedAt: new Date().toISOString() });
        const freshness = await nextFrame();
        assert.equal(freshness.event, "freshness");
        assert.equal(freshness.data.stats.periods, undefined);
        responses["freshness.json"] = freshness.data;
        hub.ingest({ ...device, periods: { ...device.periods, today: { ...period, totalTokens: 1235,
            clients: { mcode: 1235 }, models: { "minimax-m2.5": 1235 }, clientModels: { mcode: { "minimax-m2.5": 1235 } } } } });
        const changed = await nextFrame();
        assert.equal(changed.event, "stats");
        assert.equal(changed.data.stats.periods.today.totalTokens, 1235);
        responses["stream-stats.json"] = changed.data;
        // Consent setup is confined to another disposable Hub; Android still makes no writes.
        const titleHub = createHub({ port: 0, host: "127.0.0.1", secret, syncSessionTitles: true,
            dataFile: join(source, "synthetic-titles.json"), broadcastDelayMs: 5 });
        const policy = titleHub.setSyncTitlePolicy(device.deviceId, true);
        titleHub.ingest({ ...device, sessionTitleSyncGeneration: policy.generation });
        responses["titles-enabled.json"] = titleHub.getStats();
        assert.ok(JSON.stringify(responses["titles-enabled.json"]).includes("Synthetic shared title"));
        assert.ok(!JSON.stringify(responses["titles-enabled.json"]).includes("NEVER_EXPORT"));
        titleHub.setSyncTitlePolicy(device.deviceId, false);
        responses["titles-revoked.json"] = titleHub.getStats();
        assert.ok(!JSON.stringify(responses["titles-revoked.json"]).includes("Synthetic shared title"), "Revocation must clear stored titles");
        await titleHub.start();
        try {
            const origin = `http://127.0.0.1:${titleHub.server.address().port}/api`;
            const request = (route, authenticated = true, init = {}) => fetch(`${origin}/${route}`, {
                ...init, redirect: "error", signal: AbortSignal.timeout(5000),
                headers: { ...(authenticated ? { Authorization: `Bearer ${secret}` } : {}), ...init.headers },
            });
            Object.assign(responses, await checkV1021Reads(request, now, source));
        } finally {
            titleHub.server.closeAllConnections();
            await titleHub.stop();
        }
        const dotsHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-dots.json") });
        const dotsPeriod = { totalTokens: 400, costUsd: 0, unpricedTokens: 400, clients: { codex: 400 },
            clientUnpricedTokens: { codex: 400 }, models: { "unpriced-model": 400 },
            modelUnpricedTokens: { "unpriced-model": 400 },
            sessions: { dots: { sessionId: "dots", client: "codex", totalTokens: 400, unpricedTokens: 400,
                usageSource: "codex-dots-local", usageCoverage: "observed-only", codexLocalSessionKeys: ["NEVER_EXPORT_LOCAL_KEY"] } } };
        dotsHub.ingest({ ...device, periods: { today: dotsPeriod } });
        responses["dots.json"] = dotsHub.getStats();
        assert.equal(Object.values(responses["dots.json"].periods.today.sessions)[0].usageCoverage, "observed-only");
        assert.ok(!JSON.stringify(responses["dots.json"]).includes("NEVER_EXPORT_LOCAL_KEY"));
        // Relationships and activity go to another disposable Hub so the single-session checks above stay exact.
        const relationHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-relations.json") });
        const parentNative = "0B8F6C2E-3D41-4A6B-9C0E-5A1D2F7E8B01"; // Upper case on purpose: the Hub lower-cases it.
        const row = (client, sessionId, model, tokens, extra = {}) => ({ sessionId, client, totalTokens: tokens, costUsd: 0.01,
            models: { [model]: tokens }, projectLabel: "Example Project", lastUsedAt: now, ...extra });
        const relationRows = [
            row("codex", "sample-codex-parent", "gpt-5", 600, { nativeSessionId: parentNative, waitingForInput: false }),
            row("codex", "sample-codex-subagent", "gpt-5", 150, { parentSessionId: "sample-codex-parent", parentClient: "codex",
                nativeSessionId: "5E7A91D4-2C3B-4F08-8A6D-1B9C0E4F7A22" }),
            row("codex", "sample-codex-continuation", "gpt-5", 250, { nativeSessionId: parentNative }),
            row("codex", "sample-codex-waiting", "gpt-5", 120, { waitingForInput: true, question: "NEVER_EXPORT_QUESTION" }),
            row("claude", "sample-t3-claude", "claude-sonnet-4-5", 300, { t3ThreadId: "sample-t3-thread-1", waitingForInput: true,
                liveActivity: { state: "running", observedAt: now, prompt: "NEVER_EXPORT_ACTIVITY" } }),
            row("codex", "sample-t3-codex", "gpt-5", 100, { t3ThreadId: "sample-t3-thread-1", parentSessionId: "sample-t3-claude", parentClient: "claude" }),
            row("claude", "sample-claude-live", "claude-sonnet-4-5", 90, { liveActivity: { state: "waiting", observedAt: now } }),
            row("cursor", "sand-subagent-sample-1", "claude-sonnet-4-5", 70, { liveActivity: { state: "running", observedAt: now } }),
            row("cursor", "sample-cursor-bot", "grok-bot-1", 50),
        ];
        const tally = pick => relationRows.reduce((result, entry) => {
            for (const [name, tokens] of Object.entries(pick(entry))) result[name] = (result[name] || 0) + tokens;
            return result;
        }, {});
        const relationPeriod = { totalTokens: relationRows.reduce((total, entry) => total + entry.totalTokens, 0),
            costUsd: relationRows.length * 0.01, clients: tally(entry => ({ [entry.client]: entry.totalTokens })),
            models: tally(entry => entry.models), sessions: Object.fromEntries(relationRows.map(entry => [`${entry.client}:${entry.sessionId}`, entry])) };
        relationHub.ingest({ ...device, trackedClients: ["codex", "claude", "cursor"], periods: { today: relationPeriod, month: relationPeriod } });
        responses["relations.json"] = relationHub.getStats();
        const related = responses["relations.json"].periods.today.sessions;
        // Upstream src/shared/usage.js: applyNativeSessionId, applyT3ThreadId, applyParentLink, normalizeSession and mergeSession.
        assert.equal(related["codex:sample-codex-parent"].nativeSessionId, parentNative.toLowerCase());
        assert.equal(related["codex:sample-codex-continuation"].nativeSessionId, parentNative.toLowerCase());
        assert.equal(related["codex:sample-codex-parent"].waitingForInput, false);
        assert.equal(related["codex:sample-codex-waiting"].waitingForInput, true);
        assert.equal(related["codex:sample-codex-subagent"].parentSessionId, "sample-codex-parent");
        assert.equal(related["codex:sample-codex-subagent"].parentClient, undefined, "A parent in the child's own client needs no parentClient");
        assert.equal(related["codex:sample-t3-codex"].parentSessionId, "sample-t3-claude");
        assert.equal(related["codex:sample-t3-codex"].parentClient, "claude");
        assert.equal(related["codex:sample-t3-codex"].t3ThreadId, "sample-t3-thread-1");
        assert.equal(related["claude:sample-t3-claude"].t3ThreadId, "sample-t3-thread-1");
        assert.deepEqual(related["claude:sample-t3-claude"].liveActivity, { state: "running", observedAt: now }, "Only state and time cross the Hub");
        assert.deepEqual(related["claude:sample-claude-live"].liveActivity, { state: "waiting", observedAt: now });
        assert.equal(related["claude:sample-t3-claude"].waitingForInput, undefined, "Question waiting belongs to Codex");
        assert.equal(related["cursor:sand-subagent-sample-1"].liveActivity, undefined, "Live activity is limited to Claude and Codex");
        assert.equal(related["cursor:sample-cursor-bot"].models["grok-bot-1"], 50);
        assert.ok(!JSON.stringify(responses["relations.json"]).includes("NEVER_EXPORT"), "Question and activity content must never cross the Hub");
        // v0.70.0: the CatPaw client and MiniMax pay-as-you-go balances. The Hub keeps one MiniMax account at a time (it
        // collapses limit providers by name), so each balance goes to its own disposable Hub. The balance windows come
        // from the released MiniMax code fed a stubbed balance response, so no request leaves this process.
        const { fetchMinimaxLimits } = require("./src/shared/providers/minimax/limits.js");
        const minimaxBalance = (region, keyName, amount) => fetchMinimaxLimits(
            { minimaxApiKey: `NEVER_EXPORT_MINIMAX_KEY_${keyName}`, minimaxBillingMode: "api", minimaxApiRegion: region },
            { env: {}, now: () => Date.parse(now), fetchJson: async () => ({ available_amount: amount, cash_balance: 999, base_resp: { status_code: 0, status_msg: "success" } }) });
        const catpawPeriod = { totalTokens: 1200, costUsd: 0, unpricedTokens: 1200, clients: { catpaw: 1200 }, clientCosts: { catpaw: 0 },
            models: { auto: 1200 }, modelCosts: { auto: 0 }, clientModels: { catpaw: { auto: 1200 } },
            clientUnpricedTokens: { catpaw: 1200 }, modelUnpricedTokens: { auto: 1200 }, clientModelUnpricedTokens: { catpaw: { auto: 1200 } },
            sessions: { "catpaw:sample-catpaw": { sessionId: "sample-catpaw", client: "catpaw", totalTokens: 1200, costUsd: 0, unpricedTokens: 1200,
                models: { auto: 1200 }, lastUsedAt: now } } };
        // Upstream src/shared/usage.js (normalizeClientName) and src/shared/providers/minimax/limits.js (parseMinimaxBalance).
        for (const [name, region, amount, currency] of [["balance", "cn", 12.5, "CNY"], ["balance-zero", "en", 0, "USD"], ["balance-negative", "en", -3.2, "USD"]]) {
            const balanceHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, `synthetic-${name}.json`) });
            balanceHub.ingest({ ...device, trackedClients: ["catpaw"], periods: { today: catpawPeriod, month: catpawPeriod },
                limits: { updatedAt: now, providers: [await minimaxBalance(region, `${name}-key`, amount)] } });
            responses[`${name}.json`] = balanceHub.getStats();
            const provider = responses[`${name}.json`].limits.providers.find(entry => entry.provider === "minimax");
            assert.ok(provider, `A ${amount} balance must survive the Hub, zero and negative included`);
            assert.equal(provider.accountLabel, "Pay-as-you-go");
            assert.equal(provider.status, "ok");
            assert.equal(provider.windows.length, 1);
            assert.deepEqual({ kind: provider.windows[0].kind, metric: provider.windows[0].metric, label: provider.windows[0].label,
                remaining: provider.windows[0].remaining, currency: provider.windows[0].currency },
            { kind: "billing", metric: "credits", label: "Balance", remaining: amount, currency });
            assert.equal(provider.windows[0].usedPercent, null, "A balance carries no percentage");
            assert.equal(provider.windows[0].remainingPercent, null);
            assert.equal(provider.windows[0].resetsAt, null, "A balance has no reset time");
            assert.ok(!JSON.stringify(responses[`${name}.json`]).includes("NEVER_EXPORT"), "A MiniMax key must never cross the Hub");
        }
        const catpaw = responses["balance.json"].periods.today;
        assert.equal(catpaw.clients.catpaw, 1200, "catpaw must survive client normalization");
        assert.equal(catpaw.sessions["catpaw:sample-catpaw"].client, "catpaw");
        assert.equal(catpaw.clientUnpricedTokens.catpaw, 1200);
        responses["contract.json"] = { upstream, generatedAt: new Date().toISOString(), synthetic: true,
            expectedTodayTokens: 1234, expectedUpdatedTokens: 1235 };
        // Notion's collector exports only a hashed user/workspace identity and normalized quotas.
        const { fetchNotionLimits } = require("./src/shared/providers/notion/limits.js");
        const userId = "11111111-1111-4111-8111-111111111111";
        const workspaceIds = ["22222222-2222-4222-8222-222222222222", "33333333-3333-4333-8333-333333333333"];
        const notionAccounts = await Promise.all(workspaceIds.map((workspaceId, index) => fetchNotionLimits(
            { notionCookie: "NEVER_EXPORT_NOTION_COOKIE", notionWorkspaceId: workspaceId },
            { env: {}, now: () => Date.parse(now), fetch: async url => ({ status: 200, json: async () =>
                url.endsWith("getSpaces") ? { [userId]: { notion_user: { [userId]: { value: { id: userId } } },
                    space: { [workspaceId]: { value: { id: workspaceId, name: "NEVER_EXPORT_WORKSPACE_NAME",
                        subscription_tier: index ? "enterprise" : "business" } } } } } :
                    { status: "within_limit", resetsInSeconds: 7200,
                        window: { creditType: "basic_ai_credits", scope: "per_user", window: "6h", used: 25, limit: 100 },
                        billingPeriodWindow: { creditType: "basic_ai_credits", scope: "per_user", cadence: "billing_period",
                            used: index ? 10 : 40, limit: 100, periodEndMs: Date.parse(now) + 86400000 } } }) } )));
        const goosePeriod = { totalTokens: 1500, costUsd: 0.05, clients: { goose: 1500 }, clientCosts: { goose: 0.05 },
            models: { "claude-sonnet-4-5": 1500 }, modelCosts: { "claude-sonnet-4-5": 0.05 },
            clientModels: { goose: { "claude-sonnet-4-5": 1500 } },
            sessions: { "goose:sample-goose": { sessionId: "sample-goose", client: "goose", totalTokens: 1500,
                costUsd: 0.05, models: { "claude-sonnet-4-5": 1500 }, lastUsedAt: now } } };
        const workbuddyAccounts = [
            { provider: "workbuddy", accountKey: `sha256:${"a".repeat(64)}`, accountName: "Sample China account",
                source: "oauth", realm: "cn", status: "ok", updatedAt: now,
                windows: [{ kind: "billing", label: "Credits", metric: "credits", currency: "CREDITS", used: 300,
                    remaining: 700, limit: 1000, usedPercent: 30, remainingPercent: 70 }] },
            { provider: "workbuddy", accountKey: `sha256:${"b".repeat(64)}`, accountName: "Sample international account",
                source: "oauth", realm: "intl", status: "unauthorized", updatedAt: now, windows: [] },
        ];
        const allowanceHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-allowances.json") });
        allowanceHub.ingest({ ...device, trackedClients: ["goose"], periods: { today: goosePeriod },
            limits: { updatedAt: now, providers: [...notionAccounts, ...workbuddyAccounts] } });
        responses["allowances.json"] = allowanceHub.getStats();
        const allowances = responses["allowances.json"].limits.providers;
        const notion = allowances.filter(entry => entry.provider === "notion");
        assert.equal(notion.length, 2, "Distinct selected Notion workspaces must remain separate");
        assert.notEqual(notion[0].accountKey, notion[1].accountKey);
        for (const account of notion) {
            assert.equal(account.status, "ok");
            assert.deepEqual(account.windows.map(window => [window.kind, window.label]), [["session", "Rolling"], ["billing", "Monthly"]]);
            assert.equal(account.windows[0].windowMinutes, 360);
        }
        assert.deepEqual(allowances.filter(entry => entry.provider === "workbuddy").map(entry => entry.status).sort(), ["ok", "unauthorized"]);
        assert.equal(responses["allowances.json"].periods.today.clients.goose, 1500);
        const serializedAllowances = JSON.stringify(responses["allowances.json"]);
        for (const sentinel of [userId, ...workspaceIds, "NEVER_EXPORT"]) assert.ok(!serializedAllowances.includes(sentinel));
        // v0.72: use the released Cursor normalizer, with all credentials and probe data synthetic.
        const { fetchCursorLimits } = require("./src/shared/providers/cursor/limits.js");
        const cursorUsage = { planPercent: 37, autoPercent: 12, apiPercent: 50, onDemandUsedUsd: 9,
            billingCycleEnd: "2026-11-01T00:00:00Z", membershipType: "premium",
            grokBot: { usedPercent: 37, isUnified: true, hasNonZeroIncludedLimit: true },
            planInfo: { isMerged: true, includedUsagePeriod: "weekly", includedUsageResetsAt: "2026-10-19T00:00:00.000Z" },
            prepaid: { availableUsd: 14.46 } };
        for (const [name, usage, labels] of [
            ["cursor-weekly", cursorUsage, ["Included usage", "Prepaid balance"]],
            ["cursor-monthly", { ...cursorUsage, membershipType: "unified_ultra", prepaid: { availableUsd: 0 },
                planInfo: { isMerged: true, includedUsagePeriod: "monthly" } }, ["Included usage"]],
            ["cursor-unknown-reset", { ...cursorUsage, membershipType: "plus", prepaid: { availableUsd: -1 },
                planInfo: { isMerged: true } }, ["Included usage"]],
            ["cursor-fallback", { ...cursorUsage, planInfo: undefined, prepaid: undefined }, ["Included usage"]],
            ["cursor-legacy", { ...cursorUsage, planInfo: { isMerged: false } },
                ["Cursor Models", "Other Models", "Grok Bot", "On-demand spend"]],
        ]) {
            const cursor = await fetchCursorLimits({}, { now: () => Date.parse(now),
                readActiveAccount: () => ({ id: `synthetic-${name}`, sessionToken: "NEVER_EXPORT_CURSOR_TOKEN" }),
                probe: async () => ({ ok: true, usage, user: { sub: `synthetic-${name}` } }) });
            assert.deepEqual(cursor.windows.map(window => window.label), labels);
            const cursorHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, `${name}.json`) });
            cursorHub.ingest({ ...device, limits: { updatedAt: now, providers: [cursor] } });
            responses[`${name}.json`] = cursorHub.getStats();
            const exported = responses[`${name}.json`].limits.providers.find(entry => entry.provider === "cursor");
            assert.deepEqual(exported.windows.map(window => window.label), labels);
            if (name === "cursor-weekly") {
                assert.equal(exported.windows[0].windowMinutes, 10080);
                assert.equal(exported.windows[0].resetsAt, "2026-10-19T00:00:00.000Z");
                assert.equal(exported.windows[1].remaining, 14.46);
                assert.equal(exported.windows[1].showMeter, false);
                assert.equal(exported.windows[1].remainingPercent, null);
            }
            if (["cursor-unknown-reset", "cursor-fallback"].includes(name)) assert.equal(exported.windows[0].resetsAt, null);
            if (name === "cursor-monthly") assert.equal(exported.planLabel, "Ultra");
            assert.ok(!JSON.stringify(responses[`${name}.json`]).includes("NEVER_EXPORT"));
        }
        // These raw records exercise weighted Android group metrics after real Hub normalization.
        const metricRows = [
            row("codex", "metric-main", "gpt-5", 1100, { nativeSessionId: parentNative, messageCount: 2,
                inputTokens: 100, cacheReadTokens: 900, outputTokens: 100, timedOutputTokens: 100, timedDurationMs: 1000 }),
            row("codex", "metric-continuation", "gpt-5", 2300, { nativeSessionId: parentNative, messageCount: 3,
                inputTokens: 1900, cacheReadTokens: 100, outputTokens: 300, timedOutputTokens: 999, timedDurationMs: 9000 }),
            row("codex", "metric-child", "gpt-5", 2000, { parentSessionId: "metric-main", messageCount: 5,
                outputTokens: 2000, timedOutputTokens: 2000, timedDurationMs: 0 }),
        ];
        const metricHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-metrics.json") });
        metricHub.ingest({ ...device, trackedClients: ["codex"], periods: { today: { totalTokens: 5400, costUsd: 0.03,
            clients: { codex: 5400 }, models: { "gpt-5": 5400 },
            sessions: Object.fromEntries(metricRows.map(entry => [`codex:${entry.sessionId}`, entry])) } } });
        responses["group-metrics.json"] = metricHub.getStats();
        const metricSessions = responses["group-metrics.json"].periods.today.sessions;
        assert.equal(metricSessions["codex:metric-continuation"].timedOutputTokens, 300);
        assert.equal(metricSessions["codex:metric-child"].timedOutputTokens, 0);
        assert.equal(metricSessions["codex:metric-child"].messageCount, 5);
        // v0.73: run the released Cursor probe too, not just an already-normalized usage stub.
        for (const [name, period, sand, monthly, expected] of [
            ["cursor-period", 13, 40, false, 13], ["cursor-period-zero", 0, 40, false, 0],
            ["cursor-sand-fallback", null, 13, false, 13], ["cursor-weekly-unknown", null, null, false, null],
            ["cursor-monthly-fallback", null, null, true, 30],
        ]) {
            const payloads = {
                "/api/usage-summary": { membershipType: "premium", billingCycleEnd: "2026-11-01T00:00:00Z",
                    individualUsage: { plan: { totalPercentUsed: period === 13 ? 0 : 30 } } },
                "/api/dashboard/get-plan-info": { isMerged: true, planInfo: {
                    includedUsagePeriod: monthly ? "INCLUDED_USAGE_PERIOD_MONTHLY" : "INCLUDED_USAGE_PERIOD_WEEKLY" } },
                "/api/dashboard/get-sand-usage-status": { isUnified: true, ...(sand === null ? {} : { usagePercent: sand }) },
                "/aiserver.v1.DashboardService/GetCurrentPeriodUsage": period === null ? null : { planUsage: { totalPercentUsed: period } },
            };
            const cursor = await fetchCursorLimits({}, { now: () => Date.parse(now),
                readActiveAccount: () => ({ id: "synthetic-account", sessionToken: "user_fixture%3A%3Aaa.bb.cc" }),
                httpsLib: { request(options, callback) {
                    const response = new EventEmitter();
                    response.statusCode = payloads[options.path] === null ? 500 : 200;
                    setImmediate(() => { callback(response); if (response.statusCode === 200) setImmediate(() => {
                        response.emit("data", Buffer.from(JSON.stringify(payloads[options.path] || {}))); response.emit("end");
                    }); });
                    return { on() {}, end() {}, write() {}, setTimeout() {} };
                } } });
            const included = cursor.windows.find(window => window.label === "Included usage");
            assert.equal(included?.usedPercent ?? null, expected, name);
            const probeHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, `${name}.json`) });
            probeHub.ingest({ ...device, limits: { updatedAt: now, providers: [cursor] } });
            responses[`${name}.json`] = probeHub.getStats();
            assert.ok(!JSON.stringify(responses[`${name}.json`]).includes("aa.bb.cc"));
        }
        // Matched output subtotals, including zero, pass from the released collector through the Hub.
        const { extractUsageFromTokscale } = require("./src/shared/usage.js");
        const timingRows = [
            { client: "claude", model: "shared-model", sessionId: "partial", output: 200, cost: 0.25,
                performance: { totalDurationMs: 1000, timedOutputTokens: 100, timedReasoningTokens: 0, tokenCoverage: 0.5 } },
            { client: "claude", model: "shared-model", sessionId: "zero", output: 200,
                performance: { totalDurationMs: 1000, timedOutputTokens: 0 } },
            { client: "codex", model: "gpt-5", sessionId: "reasoning", output: 200, reasoning: 80,
                performance: { totalDurationMs: 1000, timedOutputTokens: 100, timedReasoningTokens: 20 } },
        ];
        const timingPeriod = extractUsageFromTokscale({ entries: timingRows });
        assert.equal(timingPeriod.sessions["claude:partial"].timedOutputTokens, 100);
        assert.equal(timingPeriod.sessions["claude:zero"].timedOutputTokens, 0);
        assert.equal(timingPeriod.sessions["codex:reasoning"].timedOutputTokens, 120);
        assert.equal(timingPeriod.timedOutputTokens, 220);
        const timingHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-matched-timing.json") });
        timingHub.ingest({ ...device, trackedClients: ["claude", "codex"], periods: { today: timingPeriod, month: timingPeriod } });
        responses["matched-timing.json"] = timingHub.getStats();
        const correctedPeriod = extractUsageFromTokscale({ entries: [] });
        timingHub.ingest({ ...device, trackedClients: ["claude", "codex"], updatedAt: new Date(Date.parse(now) + 1000).toISOString(),
            periods: { today: correctedPeriod, month: correctedPeriod } });
        responses["corrected-zero.json"] = timingHub.getStats();
        assert.equal(responses["corrected-zero.json"].periods.today.totalTokens, 0);
        assert.deepEqual(responses["corrected-zero.json"].periods.today.sessions, {});
        // v0.74-v0.76: project model attribution, Antigravity parent links/quotas, and Grok bot activity.
        // All provider I/O is replaced with synthetic responses; no desktop credentials or collectors run.
        const { fetchAntigravityLimits } = require("./src/shared/providers/antigravity/limits.js");
        const antigravityProbe = require("./src/shared/providers/antigravity/probe.js");
        assert.equal(antigravityProbe._poolForModel("Gemini 4 Argon", "gemini-4-argon"), "Gemini 4 Argon");
        const pools = antigravityProbe._collapsePools([
            { label: "Gemini 4 Argon", modelId: "gemini-4-argon", remainingFraction: null },
            { label: "Gemini 4 Argon", modelId: "gemini-4-argon", remainingFraction: 0.65 },
            { label: "Gemini Pro", modelId: "gemini-pro", remainingFraction: null },
            { label: "Gemini Flash", modelId: "gemini-flash", remainingFraction: 0 },
        ]);
        const antigravity = await fetchAntigravityLimits({ antigravityQuotaSource: "auto" }, { now: () => Date.parse(now),
            antigravityCliQuota: async () => null,
            antigravityProbe: async () => ({ accountPlan: "Pro", windows: pools.map(pool => ({
                kind: "weekly", name: pool.name, remainingFraction: pool.remainingFraction,
                showMeter: Number.isFinite(pool.remainingFraction),
            })) }) });
        const modernRows = [
            { client: "antigravity", model: "gemini-4-argon", sessionId: "sample-parent", input: 600, output: 100, project: "NEVER_EXPORT_PATH" },
            { client: "antigravity", model: "gemini-4-argon", sessionId: "sample-child", input: 100, output: 50 },
            { client: "dsh", model: "deepseek-v4", sessionId: "sample-dsh", input: 100, output: 50 },
            { client: "grok", model: "grok-4", sessionId: "sample-grok", input: 100, output: 50, reasoning: 25 },
            { client: "cursor", model: "grok-bot-default", sessionId: "sand-subagent-sample-bot", input: 100, output: 50 },
        ];
        const modern = extractUsageFromTokscale({ entries: modernRows });
        for (const session of Object.values(modern.sessions)) {
            session.lastUsedAt = now;
            session.projectId = "synthetic-project";
            session.projectLabel = "Sample project";
        }
        modern.sessions["antigravity:sample-child"].parentSessionId = "sample-parent";
        delete modern.projects; // Agent uploads omit daily/monthly rollups; the Hub rebuilds them from sessions.
        assert.equal(modern.sessions["grok:sample-grok"].outputTokens, 75, "Grok reasoning is disjoint, folded once");
        const modernHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-modern.json") });
        modernHub.ingest({ ...device, trackedClients: ["antigravity", "dsh", "grok", "cursor"],
            periods: { today: modern, month: modern, allTime: { ...modern, projects: {
                complete: { label: "Complete project", tokens: 100, clients: { dsh: 100 }, models: { "deepseek-v4": 100 } },
                partial: { label: "Partial project", tokens: 100, clients: { grok: 100 }, models: { "grok-4": 60 } },
                legacy: { label: "Legacy project", tokens: 100, clients: { antigravity: 100 } },
            }, sessions: {} } }, limits: { updatedAt: now, providers: [antigravity] } });
        responses["modern.json"] = modernHub.getStats();
        const modernPeriod = responses["modern.json"].periods.today;
        assert.equal(modernPeriod.sessions["antigravity:sample-child"].parentSessionId, "sample-parent");
        assert.equal(Object.values(modernPeriod.projects)[0].models["deepseek-v4"], 150);
        const bot = modernPeriod.sessions["cursor:sand-subagent-sample-bot"];
        const sessionLive = require("./src/shared/sessionLive.js");
        assert.equal(sessionLive.sessionActivityState(bot, Date.parse(now)), "idle");
        assert.equal(sessionLive.sessionActivityState({ ...bot, turnEnded: false }, Date.parse(now)), "running");
        const windows = responses["modern.json"].limits.providers.find(p => p.provider === "antigravity").windows;
        assert.equal(windows.find(w => w.label === "Gemini 4 Argon").remainingPercent, 65);
        assert.equal(windows.find(w => w.label === "Gemini Pro").remainingPercent, null);
        assert.equal(windows.find(w => w.label === "Gemini Pro").showMeter, false);
        assert.equal(windows.find(w => w.label === "Gemini Flash").remainingPercent, 0);
        assert.ok(!JSON.stringify(responses["modern.json"]).includes("NEVER_EXPORT"));
        const historyApi = require("./src/shared/history.js");
        const graph = historyApi.parseGraphResult({ contributions: [{ date: day, clients: [
            { client: "grok", modelId: "grok-4", tokens: { input: 100, output: 50, reasoning: 25, cacheRead: 0, cacheWrite: 0 } },
        ] }] });
        const classified = historyApi.mergeHistories([{ daily: graph.contributions }], { todayKey: day });
        responses["classified-history.json"] = historyApi.mergeHistories([classified], { todayKey: day });
        assert.equal(responses["classified-history.json"].daily[0].perClient.grok.unclassifiedTokens, 0);
        assert.equal(responses["classified-history.json"].daily[0].perModel["grok-4"].outputTokens, 75);
        // v0.77: provider billing periods, unknown Cursor plans, and distinct Cline identities.
        // The released collector sees only stubbed GET responses; no account or vendor network is used.
        const { fetchThirdPartyLimits } = require("./src/shared/providers/thirdparty/limits.js");
        const previousZone = process.env.TZ;
        process.env.TZ = "UTC";
        let newApi;
        try {
            newApi = await fetchThirdPartyLimits({ thirdPartyProfiles: { synthetic: {
                adapter: "newapi-account", baseUrl: "https://synthetic.example", accessToken: "NEVER_EXPORT_NEWAPI", userId: "42"
            } } }, { env: {}, now: () => Date.parse("2026-10-21T12:00:00Z"), fetch: async (url, init) => {
                const parsed = new URL(url);
                assert.equal(parsed.origin, "https://synthetic.example");
                assert.equal(init.method, "GET");
                assert.equal(init.redirect, "error");
                let data;
                if (parsed.pathname === "/api/status") data = { quota_per_unit: 1_000_000 };
                else if (parsed.pathname === "/api/user/self") data = { quota: 25_000_000, used_quota: 5_000_000 };
                else {
                    assert.equal(parsed.pathname, "/api/data/self");
                    const days = (Number(parsed.searchParams.get("end_timestamp")) - Number(parsed.searchParams.get("start_timestamp"))) / 86400;
                    data = [{ quota: days < 2 ? 500_000 : days < 8 ? 750_000 : 2_000_000 }];
                }
                return { ok: true, status: 200, json: async () => ({ success: true, data }), headers: { get: () => null } };
            } });
        } finally {
            if (previousZone === undefined) delete process.env.TZ; else process.env.TZ = previousZone;
        }
        assert.equal(newApi.length, 1);
        assert.equal(newApi[0].balance.todaySpend, 0.5);
        assert.equal(newApi[0].balance.weekSpend, 0.75);
        assert.equal(newApi[0].balance.monthSpend, 2);
        assert.equal(newApi[0].balance.allTimeSpend, 5);
        const unknownCursor = await fetchCursorLimits({}, { now: () => Date.parse(now),
            readActiveAccount: () => ({ id: "synthetic-unknown", sessionToken: "NEVER_EXPORT_CURSOR_TOKEN" }),
            probe: async () => ({ ok: true, usage: { membershipType: "premium", autoPercent: 0, apiPercent: 0 }, user: { sub: "synthetic-unknown" } }) });
        assert.equal(unknownCursor.status, "unavailable");
        assert.deepEqual(unknownCursor.windows, []);
        const billingHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-billing.json") });
        const cline = key => ({ provider: "cline", accountKey: `sha256:${key.repeat(64)}`, accountEmail: "same@example.invalid",
            accountLabel: "Sample Cline", status: "ok", updatedAt: now,
            windows: [{ kind: "billing", label: "Balance", metric: "credits", currency: "USD", remaining: key === "a" ? 10 : 20 }] });
        billingHub.ingest({ ...device, limits: { updatedAt: now, providers: [...newApi, unknownCursor, cline("a")] } });
        billingHub.ingest({ ...device, deviceId: "second-synthetic-desktop", limits: { updatedAt: now, providers: [cline("b")] } });
        responses["billing.json"] = billingHub.getStats();
        const providers = responses["billing.json"].limits.providers;
        assert.equal(providers.filter(p => p.provider === "cline").length, 2);
        assert.equal(providers.find(p => p.provider === "thirdparty").adapterId, "newapi-account");
        assert.ok(!JSON.stringify(responses["billing.json"]).includes("NEVER_EXPORT"));

        // ZCode metadata is collected only inside this disposable home. Android reads the
        // resulting Hub fields; it never opens a CLI database or changes title consent.
        const { DatabaseSync } = require("node:sqlite");
        const zcodeDirectory = join(source, ".zcode", "cli", "db");
        await mkdir(zcodeDirectory, { recursive: true });
        const zcodeDb = new DatabaseSync(join(zcodeDirectory, "db.sqlite"));
        const zcodeRows = [
            ["sample-zcode-parent", "Plan the sample release", "interactive", null, 1000],
            ["sample-zcode-child", "Inspect the sample tests", "subagent_child", "sample-zcode-parent", 200],
            ["sample-zcode-workflow", "Check the sample docs", "workflow_child", "sample-zcode-parent", 300],
            ["sample-zcode-fork", "Sample release alternative", "fork", "sample-zcode-parent", 400],
            ["sample-zcode-side", "Sample release side chat", "selection_side_chat", "sample-zcode-parent", 500],
        ];
        try {
            zcodeDb.exec("CREATE TABLE session (id TEXT PRIMARY KEY, title TEXT NOT NULL, task_type TEXT, parent_id TEXT)");
            const insert = zcodeDb.prepare("INSERT INTO session VALUES (?, ?, ?, ?)");
            for (const [id, title, type, parent] of zcodeRows) insert.run(id, title, type, parent);
        } finally { zcodeDb.close(); }
        const zcodeSessions = Object.fromEntries(zcodeRows.map(([id, , , , tokens]) => [`zcode:${id}`, {
            sessionId: id, client: "zcode", totalTokens: tokens, costUsd: tokens / 10000,
            models: { "glm-5": tokens }, lastUsedAt: now,
            prompt: "NEVER_EXPORT_ZCODE_PROMPT", messages: ["NEVER_EXPORT_ZCODE_MESSAGES"],
        }]));
        const zcodePeriod = { totalTokens: 2400, costUsd: 0.24, clients: { zcode: 2400 },
            models: { "glm-5": 2400 }, sessions: zcodeSessions };
        const zcodePeriods = { today: zcodePeriod, month: structuredClone(zcodePeriod) };
        require("./src/shared/sessionMetadata.js").applySessionMetadata(zcodePeriods, source, {
            sqlite: { DatabaseSync }, zcodeSessionRowCache: new Map(), metadataCache: new Map(),
            resolvedSessionKeys: new Set(), attemptedSessionKeys: new Set(),
        });
        assert.equal(zcodeSessions["zcode:sample-zcode-parent"].title, "Plan the sample release");
        for (const id of ["child", "workflow"]) assert.equal(zcodeSessions[`zcode:sample-zcode-${id}`].parentSessionId, "sample-zcode-parent");
        for (const id of ["parent", "fork", "side"]) assert.ok(!zcodeSessions[`zcode:sample-zcode-${id}`].parentSessionId);
        const zcodeDevice = { ...device, periods: zcodePeriods };
        const privateZcodeHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-zcode-private.json") });
        privateZcodeHub.ingest(zcodeDevice);
        responses["zcode-private.json"] = privateZcodeHub.getStats();
        const sharedZcodeHub = createHub({ port: 0, host: "127.0.0.1", secret, syncSessionTitles: true,
            dataFile: join(source, "synthetic-zcode-shared.json") });
        const zcodePolicy = sharedZcodeHub.setSyncTitlePolicy(device.deviceId, true);
        sharedZcodeHub.ingest({ ...zcodeDevice, sessionTitleSyncGeneration: zcodePolicy.generation });
        responses["zcode-titles.json"] = sharedZcodeHub.getStats();
        sharedZcodeHub.setSyncTitlePolicy(device.deviceId, false);
        responses["zcode-revoked.json"] = sharedZcodeHub.getStats();
        for (const name of ["zcode-private.json", "zcode-titles.json", "zcode-revoked.json"]) {
            const result = responses[name];
            assert.equal(result.periods.today.totalTokens, 2400);
            assert.equal(result.periods.today.sessions["zcode:sample-zcode-child"].parentSessionId, "sample-zcode-parent");
            assert.ok(!JSON.stringify(result).includes("NEVER_EXPORT"));
            assert.equal(JSON.stringify(result).includes("Plan the sample release"), name === "zcode-titles.json");
        }
        // Run the released Console collector only with fake GET responses. No account,
        // browser cookie store, local ledger or provider endpoint is used.
        const { fetchOpenCodeLimits } = require("./src/shared/providers/opencode/limits.js");
        const consoleCase = async (name, { go = "full", balance = "2786781005", goStatus = 200, zenStatus = 200 } = {}) => {
            const calls = [];
            const provider = await fetchOpenCodeLimits({ opencodeCookie: "__Host-console_session=NEVER_EXPORT_COOKIE" }, {
                now: () => Date.parse(now), env: {}, opencodeReadGoApiKey: () => "",
                opencodeCollectGoApi: async () => ({ status: "notConfigured", windows: [] }),
                fetch: async (url, init) => {
                    const parsed = new URL(url);
                    assert.equal(parsed.origin, "https://opencode.ai");
                    assert.equal(init.method, "GET");
                    assert.equal(init.redirect, "manual");
                    assert.equal(init.credentials, "omit");
                    calls.push(parsed.pathname);
                    let body, status = 200;
                    if (parsed.pathname === "/console/api/orgs") {
                        assert.equal(init.headers["x-org-id"], undefined);
                        body = [{ id: "org_SYNTHETIC" }];
                    } else {
                        assert.equal(init.headers["x-org-id"], "org_SYNTHETIC");
                        if (parsed.pathname === "/console/api/go/status") {
                            status = goStatus;
                            const meters = { fiveHour: { usedMicroCents: "25", limitMicroCents: "100" } };
                            if (go === "full") Object.assign(meters, { week: { usedMicroCents: "40", limitMicroCents: "100", resetsAt: "2026-11-01T00:00:00Z" },
                                month: { usedMicroCents: "10", limitMicroCents: "100" } });
                            body = go === "none" ? { access: null } : { access: { endsAt: "2026-11-25T00:00:00Z", meters } };
                        } else {
                            assert.equal(parsed.pathname, "/console/api/billing/status");
                            status = zenStatus;
                            body = { billingMode: "prepaid", mode: "pay-as-you-go", balanceMicroCents: balance, availableMicroCents: "9999999999" };
                        }
                    }
                    return { status, text: async () => JSON.stringify(body) };
                },
            });
            assert.equal(calls.filter(path => path === "/console/api/orgs").length, 1);
            const consoleHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, `synthetic-${name}.json`) });
            consoleHub.ingest({ ...device, limits: { updatedAt: now, providers: [provider] } });
            responses[`${name}.json`] = consoleHub.getStats();
            assert.ok(!JSON.stringify(responses[`${name}.json`]).includes("NEVER_EXPORT"));
            return responses[`${name}.json`].limits.providers[0];
        };
        const combined = await consoleCase("opencode-console");
        assert.deepEqual(combined.windows.filter(window => window.metric !== "credits").map(window => window.remainingPercent), [75, 60, 90]);
        assert.equal(combined.windows.find(window => window.metric === "credits").remaining, 27.86781005);
        for (const [name, balance] of [["zero", "0"], ["negative", "-100000000"]]) {
            const account = await consoleCase(`opencode-${name}`, { go: "none", balance });
            assert.equal(account.windows.length, 1);
            assert.equal(account.windows[0].remaining, Number(balance) / 1e8);
            assert.equal(account.windows[0].showMeter, false);
        }
        const missing = await consoleCase("opencode-missing", { go: "session" });
        assert.equal(missing.windows.filter(window => window.metric !== "credits").length, 1);
        assert.equal(missing.windows[0].resetsAt, null);
        const healthyZen = await consoleCase("opencode-go-unavailable", { goStatus: 403 });
        assert.equal(healthyZen.windows.length, 1);
        assert.equal(healthyZen.windows[0].metric, "credits");
        const healthyGo = await consoleCase("opencode-zen-unauthorized", { zenStatus: 401 });
        assert.equal(healthyGo.windows.length, 3);
        assert.ok(healthyGo.windows.every(window => window.metric !== "credits"));

        const omo = extractUsageFromTokscale({ entries: [
            { client: "Senpi (OmO Native)", model: "claude-sonnet-4-5", sessionId: "sample-omo", input: 100, output: 80, reasoning: 30 },
            { client: "pi", model: "gpt-5", sessionId: "sample-pi", input: 100, output: 20 },
            { client: "omp", model: "gpt-5", sessionId: "sample-omp", input: 100, output: 40 },
        ] });
        assert.equal(omo.clients.senpi, 180, "OmO reasoning is already included in output");
        assert.equal(omo.sessions["senpi:sample-omo"].outputTokens, 80);
        const omoHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-omo.json") });
        omoHub.ingest({ ...device, trackedClients: ["senpi", "pi", "omp"],
            history: { daily: [{ date: day, tokens: omo.totalTokens, cost: omo.costUsd,
                perClient: Object.fromEntries(Object.entries(omo.clients).map(([client, tokens]) => [client, { tokens }])) }], monthly: [] },
            periods: { today: omo, month: omo, allTime: omo } });
        responses["omo-native.json"] = omoHub.getStats();
        assert.equal(responses["omo-native.json"].periods.today.clients.senpi, 180);
        // Exercise the optional payment/provider/throughput shape in the released normalizer.
        // Setup writes are confined to this disposable Hub; the companion contract reads remain GETs.
        const parityHub = createHub({ port: 0, host: "127.0.0.1", secret, dataFile: join(source, "synthetic-parity.json") });
        parityHub.ingest({ ...device, periods: { today: { ...period, outputTokens: 100, timedTokens: 300, timedOutputTokens: 100,
            timedDurationMs: 2000, modelThroughput: { "synthetic-model": { timedTokens: 300, timedOutputTokens: 100, timedDurationMs: 2000 } } } },
            limits: { updatedAt: now, providers: [{ provider: "claude", accountName: "Synthetic account", status: "ok", updatedAt: now,
                windows: [], resetCredits: { availableCount: 0, nextExpiresAt: "2026-12-01T00:00:00Z",
                    grants: [{ id: "g", label: "Synthetic grant", resetsLeft: 0, resetsTotal: 2, usableNow: false, useRequiresLimit: true }] },
                usageSummary: { period: "month", totalTokens: 1200, todayTokens: 0, weekTokens: 300, inputTokens: 800,
                    outputTokens: 400, requests: 4, standardCost: 0.5 } }] } });
        parityHub.setSubscriptions([{ id: "synthetic-topup", provider: "openai", planName: "Synthetic API credit", kind: "topup",
            currency: "USD", startDate: "2026-01-31", binding: { profileName: "Synthetic profile", accountEmail: "sample@example.com" },
            topUps: [{ id: "p", date: "2026-10-01", amountMinor: 1200 }], note: "Synthetic payment note" }], "");
        await parityHub.start();
        try {
            for (const name of ["stats", "subscriptions"]) {
                const response = await fetch(`http://127.0.0.1:${parityHub.server.address().port}/api/${name}`, {
                    headers: { Authorization: `Bearer ${secret}` }, redirect: "error", signal: AbortSignal.timeout(5000),
                });
                assert.equal(response.status, 200);
                responses[`parity-${name}.json`] = await response.json();
            }
            const provider = responses["parity-stats.json"].limits.providers[0];
            assert.equal(provider.resetCredits.availableCount, 0);
            assert.equal(provider.resetCredits.grants[0].usableNow, false);
            assert.equal(provider.usageSummary.requests, 4);
            assert.equal(responses["parity-stats.json"].periods.today.modelThroughput["synthetic-model"].timedOutputTokens, 100);
            assert.equal(responses["parity-subscriptions.json"].subscriptions[0].kind, "topup");
            assert.equal(responses["parity-subscriptions.json"].subscriptions[0].topUps[0].amountMinor, 1200);
        } finally { await parityHub.stop(); }
        const limitChecks = await checkV080Limits(require, { createHub, source, secret, device, now });
        const v081 = await checkV081Limits(require, { createHub, source, secret, device, now });
        const v082 = checkV082Usage(require, { createHub, source, secret, device, now });
        const v083 = await checkV083Limits(require, { createHub, source, secret, device, now });
        const v084 = await checkV084Limits(require, { createHub, source, secret, device, now });
        const v0841 = await checkV0841Limits(require, { createHub, source, secret, device, now });
        const v085 = await checkV085Data(require, { createHub, source, secret, device, now });
        const v086 = await checkV086Limits(require, { createHub, source, secret, device, now });
        responses["deepseek-status.json"] = checkV086Status(require);
        Object.assign(limitChecks.cases, v081.cases, v082.cases, v083.cases, v084.cases, v0841.cases, v085.cases, v086.cases);
        Object.assign(responses, limitChecks.responses, v081.responses, v082.responses, v083.responses, v084.responses, v0841.responses, v085.responses, v086.responses);
        const v087 = await checkV087Limits(require, { createHub, source, secret, device, now });
        Object.assign(limitChecks.cases, v087.cases);
        Object.assign(responses, v087.responses);
        responses["service-status.json"] = checkV087Status(require);
        responses["v105-minimax-status.json"] = checkV105MiniMaxStatus(require);
        const uploadRequest = (name, authenticated = true, init = {}) => fetch(`${base}/api/${name}`, {
            ...init, redirect: "error", signal: AbortSignal.timeout(5000),
            headers: { ...(authenticated ? { Authorization: `Bearer ${secret}` } : {}), ...init.headers },
        });
        Object.assign(responses, await checkV087DeltaReads(uploadRequest, device.deviceId, upstream.version));
        Object.assign(responses, await checkModelAliasReads(hub, uploadRequest));
        responses["model-alias-resolver.json"] = checkModelAliasResolver(require);
        const v088 = await checkV088Data(require, { createHub, source, secret, device, now });
        Object.assign(limitChecks.cases, v088.cases);
        Object.assign(responses, v088.responses);
        const v089 = await checkV089Data(require, { createHub, source, secret, device, now });
        Object.assign(limitChecks.cases, v089.cases);
        Object.assign(responses, v089.responses);
        const v090 = await checkV090Data(require, { createHub, source, secret, device, now });
        Object.assign(limitChecks.cases, v090.cases);
        Object.assign(responses, v090.responses);
        Object.assign(responses, await checkV091Reads(uploadRequest, upstream.version));
        Object.assign(responses, await checkLimitAccountReads(hub, uploadRequest, now));
        Object.assign(responses, await checkV0951Reads(uploadRequest, now));
        const v092 = await checkV092Limits(require, { createHub, source, secret, device, now });
        limitChecks.cases["v092-limits"] = { records: v092.records, providers: v092.stats.limits.providers };
        responses["v092-limits.json"] = v092.stats;
        const v093 = await checkV093Qoder(require, { createHub, source, secret, device, now });
        limitChecks.cases["v093-qoder"] = {
            records: v093.records, providers: v093.stats.limits.providers,
            usage: usageProjection(v093.stats.periods),
        };
        responses["v093-qoder.json"] = v093.stats;
        responses["v093-replacement.json"] = await checkV093WorkerReplacement(source);
        const v0931 = await checkV0931Projects(require, { createHub, source, secret, device, now });
        limitChecks.cases["v0931-projects"] = { records: [v0931.record], providers: [] };
        responses["v0931-projects.json"] = v0931.stats;
        const v097 = await checkV097Notion(require, { createHub, source, secret, now });
        limitChecks.cases["v097-notion"] = { records: [v097.record], providers: v097.stats.limits.providers };
        responses["v097-notion.json"] = v097.stats;
        responses["v097-standalone-health.json"] = v097.health;
        Object.assign(responses, await checkV098Reads(uploadRequest, now));
        Object.assign(responses, await checkV099Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV100Reads(uploadRequest, now, source));
        // Isolate the device so older fixture devices cannot suppress model attribution.
        const projectsHub = createHub({ host: "127.0.0.1", port: 0, secret, deployment: "app",
            dataFile: join(source, "v101-project-store.json") });
        await projectsHub.start();
        try {
            const origin = `http://127.0.0.1:${projectsHub.server.address().port}/api`;
            const request = (route, authenticated = true, init = {}) => fetch(`${origin}/${route}`, {
                ...init, redirect: "error", signal: AbortSignal.timeout(5000),
                headers: { ...(authenticated ? { Authorization: `Bearer ${secret}` } : {}), ...init.headers },
            });
            Object.assign(responses, await checkV101Reads(request, now, source));
            // A live Muse report from another device would hide a signed-out row.
            Object.assign(responses, await checkV113Reads(request, now, source));
        } finally {
            projectsHub.server.closeAllConnections();
            await projectsHub.stop();
        }
        Object.assign(responses, await checkV102Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV103Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV104Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV106Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV107Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV108Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV109Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV110Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV111Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV112Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV114Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV115Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV116Reads(uploadRequest, now, source));
        Object.assign(responses, await checkV117Reads(uploadRequest));
        Object.assign(responses, await checkV118Reads(uploadRequest, now, source));
        await checkV081Streams(require, source, output, upstream);
        await checkV092WorkerRecovery(require, source, output);
        await mkdir(output, { recursive: true });
        for (const [name, value] of Object.entries(responses)) await writeFile(join(output, name), `${JSON.stringify(value, null, 2)}\n`);
        console.log(`Actual ${upstream.tag} Hub passed authenticated reads, snapshot, freshness and changed-stat checks. Synthetic responses: ${output}`);
        return limitChecks.cases;
    } finally {
        stream?.destroy();
        hub.server.closeAllConnections();
        await hub.stop();
    }
}

const workerSource = option("--isolated-source");
if (workerSource) {
    const upstream = JSON.parse(await readFile(join(workerSource, "contract-upstream.json"), "utf8"));
    const limitCases = await isolatedContract(workerSource, resolve(option("--output")), upstream);
    await checkWorkerContract(workerSource, join(resolve(option("--output")), "worker"), upstream, limitCases);
} else {
    const upstream = JSON.parse(await readFile(join(root, "upstream.json"), "utf8"));
    const approved = option("--approved-commit");
    assert.equal(approved, upstream.commit, "Explicit --approved-commit must match the reviewed released upstream commit");
    assert.match(approved, /^[a-f0-9]{40}$/);
    const repository = resolve(option("--upstream-repo") || "");
    assert.ok(option("--upstream-repo"), "Provide the read-only desktop source repository");
    assert.equal(execFileSync("git", ["-C", repository, "rev-parse", `${approved}^{commit}`], { encoding: "utf8" }).trim(), approved);
    const directory = await mkdtemp(join(tmpdir(), "token-monitor-hub-contract-"));
    try {
        // Export committed source only and use synthetic scan input. Never read the working tree, local data, or .env.
        const archive = execFileSync("git", ["-C", repository, "archive", "--format=tar", approved, "package.json", "src/hub", "src/shared", "src/agent", "src/electron/serviceStatus.js", "src/electron/renderer/modelAliases.js", "worker/package.json", "worker/src"], { maxBuffer: 32 * 1024 * 1024 });
        execFileSync("tar", ["-xf", "-", "-C", directory], { input: archive });
        await writeFile(join(directory, "contract-upstream.json"), JSON.stringify(upstream));
        const env = Object.fromEntries(["PATH", "Path", "SystemRoot", "SYSTEMROOT", "WINDIR", "TEMP", "TMP"]
            .filter(key => process.env[key]).map(key => [key, process.env[key]]));
        Object.assign(env, { HOME: directory, USERPROFILE: directory, APPDATA: directory, LOCALAPPDATA: directory,
            XDG_CONFIG_HOME: directory, TOKEN_MONITOR_SHARED_DIR: directory, TZ: "UTC",
            NODE_PATH: join(root, "tools/node_modules") });
        execFileSync(process.execPath, [script, "--isolated-source", directory, "--output", resolve(option("--output") || join(root, "app/build/hub-contract"))],
            { env, cwd: directory, stdio: "inherit", timeout: 30_000 });
    } finally {
        // mkdtemp created this exact directory under the platform temporary directory.
        assert.equal(dirname(directory), resolve(tmpdir()));
        assert.ok(directory.startsWith(join(resolve(tmpdir()), "token-monitor-hub-contract-")));
        await rm(directory, { recursive: true, force: true });
    }
}
