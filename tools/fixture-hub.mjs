import http from "node:http";
import https from "node:https";
import { existsSync, readdirSync } from "node:fs";
import { readFile } from "node:fs/promises";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { createShowcaseResponses } from "./showcase-data.mjs";

const protocolRoot = join(dirname(fileURLToPath(import.meta.url)), "..", "app", "src", "test", "resources", "protocol");
// Recent versions store only what changed, so use the newest folder that has every read endpoint.
const version = readdirSync(protocolRoot)
    .filter(name => /^v\d+\.\d+\.\d+$/.test(name) && existsSync(join(protocolRoot, name, "health.json")))
    .sort((a, b) => a.localeCompare(b, "en", { numeric: true })).at(-1);
const fixture = name => readFile(join(protocolRoot, version, name), "utf8");
let responses = {
    "/api/health": await fixture("health.json"),
    "/api/stats": await fixture("stats.json"),
    "/api/devices": await fixture("devices.json"),
    "/api/history": await fixture("history.json"),
    "/api/subscriptions": await fixture("subscriptions.json"),
};

const showcaseMode = process.env.TOKEN_MONITOR_SHOWCASE === "1";
if (showcaseMode) {
    const showcase = createShowcaseResponses(process.env.TOKEN_MONITOR_SHOWCASE_DATE);
    responses = Object.fromEntries(Object.entries(showcase).map(([name, value]) => [
        `/api/${name}`,
        JSON.stringify(value),
    ]));
}

const port = Number.parseInt(process.env.TOKEN_MONITOR_FIXTURE_PORT ?? "17321", 10);
const tlsCert = process.env.TOKEN_MONITOR_FIXTURE_TLS_CERT;
const tlsKey = process.env.TOKEN_MONITOR_FIXTURE_TLS_KEY;
if (Boolean(tlsCert) !== Boolean(tlsKey)) throw new Error("Provide both fixture TLS certificate and key paths.");
const secret = process.env.TOKEN_MONITOR_FIXTURE_SECRET || (showcaseMode ? "showcase" : "fixture-secret");
if (tlsCert && (!process.env.TOKEN_MONITOR_FIXTURE_SECRET || secret.length < 32)) {
    throw new Error("HTTPS fixture tests need a disposable TOKEN_MONITOR_FIXTURE_SECRET of at least 32 characters.");
}
if (!Number.isInteger(port) || port < 1 || port > 65535) {
    throw new Error("TOKEN_MONITOR_FIXTURE_PORT must be a valid TCP port.");
}

const handle = (request, response) => {
    const path = request.url.split("?")[0];
    if (request.method !== "GET") {
        response.writeHead(405, { Allow: "GET", "Content-Type": "application/json" });
        response.end('{"error":"method_not_allowed"}');
        return;
    }
    if (path === "/api/health") {
        response.writeHead(200, { "Content-Type": "application/json" });
        response.end(responses[path]);
        return;
    }
    if (request.headers.authorization !== `Bearer ${secret}`) {
        response.writeHead(401, { "Content-Type": "application/json" });
        response.end('{"error":"unauthorized"}');
        return;
    }
    if (path === "/api/stats/stream") {
        response.writeHead(200, {
            "Cache-Control": "no-cache",
            Connection: "keep-alive",
            "Content-Type": "text/event-stream",
        });
        const streamEvent = JSON.stringify({
            at: JSON.parse(responses["/api/stats"]).updatedAt,
            stats: JSON.parse(responses["/api/stats"]),
        });
        response.write(`event: snapshot\ndata: ${streamEvent}\n\n`);
        const heartbeat = setInterval(() => response.write(": hb\n\n"), 30_000);
        request.on("close", () => clearInterval(heartbeat));
        return;
    }
    if (responses[path]) {
        response.writeHead(200, { "Content-Type": "application/json" });
        response.end(responses[path]);
        return;
    }
    response.writeHead(404, { "Content-Type": "application/json" });
    response.end('{"error":"not_found"}');
};
const server = tlsCert
    ? https.createServer({ cert: await readFile(tlsCert), key: await readFile(tlsKey), minVersion: "TLSv1.2" }, handle)
    : http.createServer(handle);

server.listen(port, "127.0.0.1", () => {
    const mode = showcaseMode ? "showcase" : "test fixture";
    console.log(`Sanitized Token Monitor ${mode} Hub listening on ${tlsCert ? "https" : "http"}://127.0.0.1:${port}`);
});
