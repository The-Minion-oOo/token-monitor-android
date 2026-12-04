import assert from "node:assert/strict";

export function checkV105MiniMaxStatus(require) {
    const { SERVICE_STATUS_PROVIDERS, summarizeAtomFeedProvider, summarizeStatuspageProvider } =
        require("./src/electron/serviceStatus.js");
    const international = SERVICE_STATUS_PROVIDERS.find(provider => provider.id === "minimax-intl");
    const china = SERVICE_STATUS_PROVIDERS.find(provider => provider.id === "minimax");
    assert.equal(international.summaryUrl, "https://status.minimax.io/feed.atom");
    assert.equal(international.summaryFormat, "atom-feed");
    assert.equal(china.summaryUrl, "https://status.minimaxi.com/api/v2/summary.json");

    const entry = (title, status, day) => `<entry><title>${title}</title><updated>2026-12-${day}T10:00:00+08:00</updated><summary type="html">&lt;p&gt;&lt;strong&gt;Status:&lt;/strong&gt; ${status}&lt;/p&gt;&lt;p&gt;&lt;strong&gt;Affected components:&lt;/strong&gt; API&lt;/p&gt;</summary></entry>`;
    const feed = (...entries) => `<feed xmlns="http://www.w3.org/2005/Atom">${entries.join("")}</feed>`;
    const resolved = entry("Earlier issue", "resolved", "03");
    const cases = [
        [international, summarizeAtomFeedProvider, feed(resolved, entry("International API outage", "monitoring", "04")), "outage"],
        [international, summarizeAtomFeedProvider, feed(resolved), "ok"],
        [international, summarizeAtomFeedProvider, "<html>Unavailable</html>", "unknown"],
        [china, summarizeStatuspageProvider, { status: { indicator: "none" }, components: [], incidents: [] }, "ok"],
    ];
    return cases.map(([provider, summarize, body, health]) => {
        const value = summarize(provider, body, { checkedAt: "2026-12-04T12:00:00Z" });
        assert.equal(value.status, health, provider.id);
        return {
            id: provider.id, summaryUrl: provider.summaryUrl, format: provider.summaryFormat ?? "statuspage",
            body: typeof body === "string" ? body : JSON.stringify(body), health,
            description: value.incidentTitle || value.description, affectedComponents: value.componentIssues.length,
            incidentCount: value.incidentCount, maintenanceCount: value.maintenanceCount,
        };
    });
}
