import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { join } from "node:path";

export async function checkV113Reads(request, now, source) {
    const require = createRequire(join(source, "package.json"));
    const { fetchMuseWebLimits } = require("./src/shared/providers/muse/webLimits.js");
    const { serializeSyncPayload } = require("./src/shared/syncPayload.js");
    const action = "a".repeat(40);
    const expires = Date.parse(now) + 86_400_000;
    const deviceId = "synthetic-v113-muse";
    let expired = false;
    let sampledAt = Date.parse(now) + 1000;
    const collect = () => fetchMuseWebLimits({ museWebCookie: "hatch_sess=fixture" }, {
        env: {},
        now: () => sampledAt,
        fetch: async (url, init) => {
            const path = new URL(url).pathname;
            if (path === "/_next/static/immutable/chunks/usage.js") {
                return new Response(`"${action}", 1, "fetchSubscriptionAction"`);
            }
            assert.equal(path, "/");
            if (expired) return new Response("Sign in", { headers: { "x-matched-path": "/oidc/logged-out" } });
            if (!init.method) return new Response('<script src="/_next/static/immutable/chunks/usage.js"></script>');
            assert.equal(init.method, "POST");
            assert.equal(init.headers["Next-Action"], action);
            return new Response("1:" + JSON.stringify({ success: true, subscription: {
                tier: { name: "Maximum" },
                usage: { percentUsed: 24, resetsAt: expires / 1000 },
            } }));
        },
    });
    async function publishAndRead(expectedStatus) {
        const reading = await collect();
        assert.equal(reading.status, expectedStatus);
        const { updatedAt } = reading;
        const upload = await request("ingest", true, {
            method: "POST",
            headers: { "content-type": "application/json", "x-token-monitor-response": "minimal" },
            body: serializeSyncPayload({ deviceId, updatedAt, limits: { updatedAt, providers: [reading] } }).body,
        });
        assert.equal(upload.status, 200);
        await upload.text();
        const response = await request("stats", true);
        assert.equal(response.status, 200);
        const providers = (await response.json()).limits.providers.filter(row =>
            row.provider === "muse" && row.source === "web" && row.sourceDeviceId === deviceId);
        assert.equal(providers.length, 1);
        assert.equal(providers[0].status, expectedStatus);
        return { limits: { updatedAt, providers } };
    }

    const live = await publishAndRead("ok");
    assert.equal(live.limits.providers[0].windows[0].remainingPercent, 76);
    expired = true;
    sampledAt += 1000;
    const signedOut = await publishAndRead("unauthorized");
    return { "v113-muse-web.json": live, "v113-muse-signed-out.json": signedOut };
}
