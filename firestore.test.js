const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validIrRemotePayload(overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    name: "Living Room Samsung TV",
    transportType: "IR",
    subtitle: "Samsung Smart TV · 38 kHz",
    presetId: "tv_samsung",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validWifiRemotePayload(overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    name: "Bedroom Tasmota Switch",
    transportType: "WIFI",
    subtitle: "192.168.1.105:80 · POST /cm?cmnd=Power%20TOGGLE",
    wifiHost: "192.168.1.105",
    wifiPort: 80,
    wifiProtocol: "TASMOTA_IOT",
    wifiEndpoint: "/cm?cmnd=Power%20TOGGLE",
    wifiMethod: "POST",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validBleRemotePayload(overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    name: "Desk Smart Bulb",
    transportType: "BLUETOOTH",
    subtitle: "AA:BB:CC:11:22:33 · ffe9",
    bleMac: "AA:BB:CC:11:22:33",
    bleServiceUuid: "0000ffe5-0000-1000-8000-00805f9b34fb",
    bleCharUuid: "0000ffe9-0000-1000-8000-00805f9b34fb",
    blePayload: "CC 23 33",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read, list, or write saved_remotes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ref = unauthDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("saved_remotes")
    .doc("remote_1");

  await assertFails(ref.get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("saved_remotes").get()
  );
  await assertFails(ref.set(validIrRemotePayload()));
});

test("Default deny: unknown top-level collections are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("public_remotes").doc("any").get());
  await assertFails(
    aliceDb.collection("public_remotes").doc("any").set({ name: "leak" })
  );
});

test("Authenticated owner: valid Kotlin IR, Wi-Fi, and BLE create, get, list, update, delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("saved_remotes");

  const irRef = col.doc("remote_ir_1");
  const wifiRef = col.doc("remote_wifi_1");
  const bleRef = col.doc("remote_ble_1");

  await assertSucceeds(irRef.set(validIrRemotePayload()));
  await assertSucceeds(wifiRef.set(validWifiRemotePayload()));
  await assertSucceeds(bleRef.set(validBleRemotePayload()));

  const docSnap = await assertSucceeds(irRef.get());
  assert.equal(docSnap.exists, true);
  assert.equal(docSnap.data().name, "Living Room Samsung TV");

  // Matches Kotlin repository query: collection("users").document(uid).collection("saved_remotes").orderBy("updatedAt", DESC)
  const listSnap = await assertSucceeds(
    col.orderBy("updatedAt", "desc").get()
  );
  assert.equal(listSnap.size, 3);

  // Partial update mirroring CloudRemoteRepository.updateRemoteName
  await assertSucceeds(
    wifiRef.update({
      name: "Office Smart Plug",
      wifiHost: "192.168.1.200",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(bleRef.delete());
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's saved_remotes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("saved_remotes")
      .doc("remote_1")
      .set(validIrRemotePayload())
  );

  const bobTargetCol = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("saved_remotes");

  await assertFails(bobTargetCol.doc("remote_1").get());
  await assertFails(bobTargetCol.get());
  await assertFails(bobTargetCol.doc("remote_2").set(validIrRemotePayload()));
  await assertFails(
    bobTargetCol.doc("remote_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobTargetCol.doc("remote_1").delete());
});

test("Schema validation: rejects shadow fields, client-supplied id key, invalid enums, oversized strings, bad ports, and bad IDs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("saved_remotes");

  await assertFails(
    col.doc("remote_shadow").set(validIrRemotePayload({ admin: true }))
  );
  await assertFails(
    col.doc("remote_with_id").set(validIrRemotePayload({ id: "remote_with_id" }))
  );
  await assertFails(
    col.doc("bad_transport").set(validIrRemotePayload({ transportType: "ZIGBEE" }))
  );
  await assertFails(
    col.doc("empty_name").set(validIrRemotePayload({ name: "" }))
  );
  await assertFails(
    col.doc("long_name").set(validIrRemotePayload({ name: "A".repeat(81) }))
  );
  await assertFails(
    col.doc("bad_port").set(validWifiRemotePayload({ wifiPort: 70000 }))
  );
  await assertFails(
    col.doc("bad_method").set(validWifiRemotePayload({ wifiMethod: "DELETE" }))
  );
  await assertFails(
    col.doc("invalid.id!").set(validIrRemotePayload())
  );
});

test("Timestamp & immutability: rejects future timestamps and createdAt mutation on update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("saved_remotes");
  const ref = col.doc("remote_ts");
  const futureDate = new Date(Date.now() + 60000);

  await assertFails(ref.set(validIrRemotePayload({ createdAt: futureDate })));
  await assertFails(ref.set(validIrRemotePayload({ updatedAt: futureDate })));

  await assertSucceeds(ref.set(validIrRemotePayload()));
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 20000),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

function validCloudIrCatalogPayload(authorUid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    brand: "Samsung",
    deviceName: "Samsung QLED TV",
    category: "TV",
    protocol: "SAMSUNG32",
    frequency: 38000,
    buttons: {
      POWER: [4500, 4500, 560, 1690, 560, 1690],
      MUTE: [4500, 4500, 560, 560, 560, 1690],
      VOL_UP: [4500, 4500, 560, 1690, 560, 560],
      OK: [4500, 4500, 560, 560, 560, 560],
    },
    authorUid,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("ir_remotes: unauthenticated reads and writes are denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("ir_remotes").get());
  await assertFails(
    unauthDb
      .collection("ir_remotes")
      .doc("samsung_tv_1")
      .set(validCloudIrCatalogPayload(ALICE_UID))
  );
});

test("ir_remotes: signed-in users can list/get all remotes, author can publish/update/delete, non-author cannot hijack", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const aliceDoc = aliceDb.collection("ir_remotes").doc("samsung_tv_1");
  await assertSucceeds(aliceDoc.set(validCloudIrCatalogPayload(ALICE_UID)));

  // Matches getAllRemotes(): db.collection("ir_remotes").get()
  const bobList = await assertSucceeds(bobDb.collection("ir_remotes").get());
  assert.equal(bobList.size, 1);

  const bobRead = await assertSucceeds(
    bobDb.collection("ir_remotes").doc("samsung_tv_1").get()
  );
  assert.equal(bobRead.data().brand, "Samsung");
  assert.equal(bobRead.data().frequency, 38000);
  assert.ok(Array.isArray(bobRead.data().buttons.POWER));

  // Bob cannot spoof Alice's authorUid, edit, or delete Alice's remote
  await assertFails(
    bobDb
      .collection("ir_remotes")
      .doc("spoofed")
      .set(validCloudIrCatalogPayload(ALICE_UID))
  );
  await assertFails(
    bobDb.collection("ir_remotes").doc("samsung_tv_1").update({
      deviceName: "Hijacked TV",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("ir_remotes").doc("samsung_tv_1").delete()
  );

  // Author update and delete succeed; bad frequency, non-map buttons, or client id rejected
  await assertFails(
    aliceDb
      .collection("ir_remotes")
      .doc("bad_freq")
      .set(validCloudIrCatalogPayload(ALICE_UID, { frequency: 1000 }))
  );
  await assertFails(
    aliceDb
      .collection("ir_remotes")
      .doc("bad_buttons")
      .set(validCloudIrCatalogPayload(ALICE_UID, { buttons: "invalid" }))
  );
  await assertFails(
    aliceDb
      .collection("ir_remotes")
      .doc("with_id")
      .set(validCloudIrCatalogPayload(ALICE_UID, { id: "with_id" }))
  );
  await assertSucceeds(
    aliceDoc.update({
      deviceName: "Samsung Neo QLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(aliceDoc.delete());
});

