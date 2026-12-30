import assert from "node:assert/strict";

const FULL = "synthetic-v117-desk";
const PARTIAL = "synthetic-v117-laptop";

/** Computers put their readings on the Hub, and the phone only reads them back. */
export async function checkV117Reads(request) {
    const put = body => request("system", true, { method: "PUT", headers: { "content-type": "application/json" }, body: JSON.stringify(body) });
    for (const reading of [
        { deviceId: FULL, cpu: 41.5, ram: 8_589_934_592, gpu: 12, rx: 250_000, tx: 12_000, read: 4_000_000, write: 900_000, total: 17_179_869_184 },
        // This computer can't measure its graphics card or its disk.
        { deviceId: PARTIAL, cpu: 5, ram: 4_294_967_296, gpu: null, rx: 100, tx: 50, read: null, write: null, total: 8_589_934_592 },
    ]) {
        const response = await put(reading);
        assert.equal(response.status, 200, await response.text());
    }
    assert.equal((await request("system", false)).status, 401, "Readings must need the secret");
    const response = await request("system", true);
    assert.equal(response.status, 200);
    const devices = (await response.json()).devices.filter(row => row.deviceId.startsWith("synthetic-v117-"));
    assert.equal(devices.length, 2);
    for (const row of devices) assert.ok(row.ageMs >= 0 && row.ageMs < 45_000);
    return { "v117-system.json": { devices: devices.map(row => ({ ...row, ageMs: 1_000 })) } };
}
