import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

const day = 86_400_000;

export async function checkV106Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { fetchAlibabaLimits } = require("./src/shared/providers/alibaba/limits.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const nowMillis = Date.parse(now);
    const resetMillis = nowMillis + 2 * day;
    const renewalMillis = nowMillis + 30 * day;
    const accounts = [];
    for (const variant of ["cn", "intl"]) {
        const actions = [];
        const [account] = await fetchAlibabaLimits({
            alibabaCookie: "sec_token=synthetic-fixture",
            alibabaVariant: variant,
            alibabaLane: "web",
        }, {
            env: {},
            now: () => nowMillis,
            fetch: async (url, init) => {
                if (init?.method !== "POST") return new Response(null, { status: 404 });
                const action = new URL(url).searchParams.get("action");
                actions.push(action);
                if (action === "GetSubscriptionSummary") {
                    return Response.json({ Data: {
                        Uid: variant === "cn" ? 101 : 102, TotalCount: 2, TotalValue: 250000,
                        TotalSurplusValue: 170000, NearestExpireDate: renewalMillis,
                    } });
                }
                assert.equal(action, "GetSeatSubscriptionSummary");
                return Response.json({ code: "200", data: { Success: true, Data: {
                    ProductCode: `sfm_tokenplanteams_dp_${variant}`,
                    EndTime: renewalMillis,
                    SubscriptionGroupList: [
                        { NextCycleFlushTime: resetMillis },
                        { NextCycleFlushTime: resetMillis + (variant === "intl" ? day : 0) },
                    ],
                } } });
            },
        });
        assert.deepEqual(actions, ["GetSubscriptionSummary", "GetSeatSubscriptionSummary"]);
        assert.equal(account.status, "ok");
        accounts.push(account);
    }

    const deviceId = "synthetic-v106-team-desktop";
    const { body } = serializeSyncPayload({
        deviceId, updatedAt: now, limits: { providers: accounts, updatedAt: now },
    });
    const response = await request("ingest", true, {
        method: "POST", headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" }, body,
    });
    assert.equal(response.status, 200);
    await response.text();
    const stats = await request("stats", true);
    assert.equal(stats.status, 200);
    const providers = (await stats.json()).limits.providers.filter(row => row.sourceDeviceId === deviceId);
    assert.equal(providers.length, 2);
    for (const row of providers) {
        assert.equal(row.status, "ok");
        assert.equal(row.windows.length, 1);
        assert.equal(row.windows[0].remaining, 170000);
        assert.equal(row.windows[0].limit, 250000);
    }
    assert.equal(providers.find(row => row.region === "cn").windows[0].resetsAt, new Date(resetMillis).toISOString());
    assert.ok(!providers.find(row => row.region === "intl").windows[0].resetsAt);
    return { "v106-alibaba-team.json": { limits: { updatedAt: now, providers } } };
}
