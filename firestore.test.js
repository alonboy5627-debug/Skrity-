const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_1";
const BOB = "bob_uid_2";
const CHARLIE = "charlie_uid_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are blocked from all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("posts").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("profiles").where("discoverable", "==", true).get());
  await assertFails(unauth.collection("profiles").doc(ALICE).get());
  await assertFails(unauth.collection("users").doc(ALICE).collection("private").doc("account").get());
  await assertFails(unauth.collection("conversations").where("participantUids", "array-contains", ALICE).get());
});

test("Profiles: create, read discoverable, reject PII/ghost fields, reject cross-user edit", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const now = pastDate(5000);

  // Valid create
  await assertSucceeds(
    alice.collection("profiles").doc(ALICE).set({
      userId: ALICE,
      displayName: "Alice Rahman",
      handle: "alice.r",
      bio: "Sharing coffee & code",
      accentColorHex: "#E8503A",
      discoverable: true,
      postsCount: 0,
      followersCount: 0,
      followingCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field (email leaked into public profile)
  await assertFails(
    bob.collection("profiles").doc(BOB).set({
      userId: BOB,
      displayName: "Bob",
      handle: "bob_dev",
      email: "bob@example.com",
      discoverable: true,
      postsCount: 0,
      followersCount: 0,
      followingCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId `id` field
  await assertFails(
    bob.collection("profiles").doc(BOB).set({
      id: BOB,
      userId: BOB,
      displayName: "Bob",
      handle: "bob_dev",
      discoverable: true,
      postsCount: 0,
      followersCount: 0,
      followingCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can query discoverable profiles
  await assertSucceeds(
    bob.collection("profiles").where("discoverable", "==", true).get()
  );

  // Unfiltered profiles list fails
  await assertFails(bob.collection("profiles").get());

  // Bob cannot edit Alice's bio
  await assertFails(
    bob.collection("profiles").doc(ALICE).update({
      bio: "Hacked",
      updatedAt: pastDate(1000),
    })
  );

  // Alice can edit own bio while preserving createdAt
  await assertSucceeds(
    alice.collection("profiles").doc(ALICE).update({
      bio: "Building Skrity!",
      updatedAt: pastDate(1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("profiles").doc(ALICE).update({
      bio: "Future edit",
      updatedAt: futureDate(),
    })
  );
});

test("Private account PII is strictly isolated to owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE).collection("private").doc("account").set({
      userId: ALICE,
      email: "alice@example.com",
      themeMode: "system",
      onboardingDone: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE).collection("private").doc("account").get());
  await assertFails(bob.collection("users").doc(ALICE).collection("private").doc("account").get());
  await assertFails(bob.collection("users").doc(ALICE).collection("private").get());
});

test("Posts: create, query public, reject private read by others, atomic like & comment", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    alice.collection("posts").doc("post_1").set({
      authorId: ALICE,
      authorName: "Alice",
      authorHandle: "alice.r",
      content: "Hello Skrity! #launch",
      category: "thought",
      tags: ["launch"],
      visibility: "public",
      likeCount: 0,
      commentCount: 0,
      repostCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("posts").doc("post_priv").set({
      authorId: ALICE,
      authorName: "Alice",
      authorHandle: "alice.r",
      content: "Private draft note",
      category: "life",
      tags: [],
      visibility: "private",
      likeCount: 0,
      commentCount: 0,
      repostCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Public query succeeds; unfiltered query fails
  await assertSucceeds(bob.collection("posts").where("visibility", "==", "public").get());
  await assertFails(bob.collection("posts").get());

  // Private post denied to Bob, allowed to Alice
  await assertFails(bob.collection("posts").doc("post_priv").get());
  await assertSucceeds(alice.collection("posts").doc("post_priv").get());

  // Author can query own posts
  await assertSucceeds(alice.collection("posts").where("authorId", "==", ALICE).get());

  // Non-atomic likeCount tamper fails
  await assertFails(
    bob.collection("posts").doc("post_1").update({
      likeCount: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Atomic like batch succeeds
  const likeBatch = bob.batch();
  likeBatch.set(bob.collection("posts").doc("post_1").collection("likes").doc(BOB), {
    userId: BOB,
    postId: "post_1",
    createdAt: pastDate(1000),
  });
  likeBatch.set(bob.collection("users").doc(BOB).collection("liked_posts").doc("post_1"), {
    actorId: BOB,
    targetId: "post_1",
    createdAt: pastDate(1000),
  });
  likeBatch.update(bob.collection("posts").doc("post_1"), {
    likeCount: 1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(likeBatch.commit());

  // Bob comments on public post
  await assertSucceeds(
    bob.collection("posts").doc("post_1").collection("comments").doc("c_1").set({
      postId: "post_1",
      postVisibility: "public",
      postAuthorId: ALICE,
      authorId: BOB,
      authorName: "Bob",
      authorHandle: "bob_dev",
      content: "Congrats on launching!",
      createdAt: pastDate(800),
    })
  );
  await assertSucceeds(
    alice.collection("posts").doc("post_1").collection("comments").where("postVisibility", "==", "public").get()
  );

  // Spoofed public comment on private post must fail
  await assertFails(
    bob.collection("posts").doc("post_priv").collection("comments").doc("c_evil").set({
      postId: "post_priv",
      postVisibility: "public",
      postAuthorId: ALICE,
      authorId: BOB,
      authorName: "Bob",
      authorHandle: "bob_dev",
      content: "Trying to comment on private post",
      createdAt: pastDate(800),
    })
  );

  // Invalid non-string tag at index 1 must fail
  await assertFails(
    alice.collection("posts").doc("post_bad_tag").set({
      authorId: ALICE,
      authorName: "Alice",
      authorHandle: "alice.r",
      content: "Bad tags",
      category: "thought",
      tags: ["valid", 12345],
      visibility: "public",
      likeCount: 0,
      commentCount: 0,
      repostCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot delete Alice's post
  await assertFails(bob.collection("posts").doc("post_1").delete());
});

test("Follow graph: atomic follow & notification delivery", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const now = pastDate(5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("profiles").doc(ALICE).set({
      userId: ALICE, displayName: "Alice", handle: "alice.r", discoverable: true,
      postsCount: 0, followersCount: 0, followingCount: 0, createdAt: now, updatedAt: now,
    });
    await db.collection("profiles").doc(BOB).set({
      userId: BOB, displayName: "Bob", handle: "bob_dev", discoverable: true,
      postsCount: 0, followersCount: 0, followingCount: 0, createdAt: now, updatedAt: now,
    });
  });

  // Bob follows Alice atomically
  const batch = bob.batch();
  batch.set(bob.collection("users").doc(BOB).collection("following").doc(ALICE), {
    actorId: BOB, targetId: ALICE, createdAt: pastDate(1000),
  });
  batch.set(bob.collection("users").doc(ALICE).collection("followers").doc(BOB), {
    actorId: BOB, targetId: ALICE, createdAt: pastDate(1000),
  });
  batch.update(bob.collection("profiles").doc(BOB), {
    followingCount: 1, updatedAt: pastDate(1000),
  });
  batch.update(bob.collection("profiles").doc(ALICE), {
    followersCount: 1, updatedAt: pastDate(1000),
  });
  await assertSucceeds(batch.commit());

  // Bob sends notification to Alice
  await assertSucceeds(
    bob.collection("users").doc(ALICE).collection("notifications").doc("n_1").set({
      recipientId: ALICE,
      actorId: BOB,
      actorName: "Bob",
      actorHandle: "bob_dev",
      type: "follow",
      previewText: "started following you",
      seen: false,
      createdAt: pastDate(900),
    })
  );

  // Alice marks notification seen; Bob cannot read Alice's notifications
  await assertSucceeds(alice.collection("users").doc(ALICE).collection("notifications").doc("n_1").update({ seen: true }));
  await assertFails(bob.collection("users").doc(ALICE).collection("notifications").get());
});

test("Conversations: participant-only DM threads and batched first message", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE).firestore();
  const convId = `${ALICE}_${BOB}`;
  const now = pastDate(2000);

  // First DM check: participants can get() non-existent doc; Charlie cannot probe it
  await assertSucceeds(alice.collection("conversations").doc(convId).get());
  await assertFails(charlie.collection("conversations").doc(convId).get());

  const batch = alice.batch();
  batch.set(alice.collection("conversations").doc(convId), {
    participantUids: [ALICE, BOB],
    participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
    participantHandles: { [ALICE]: "alice.r", [BOB]: "bob_dev" },
    participantAccents: { [ALICE]: "#E8503A", [BOB]: "#2F4F6F" },
    lastMessageText: "Hey Bob!",
    lastMessageSenderId: ALICE,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(alice.collection("conversations").doc(convId).collection("messages").doc("msg_1"), {
    conversationId: convId,
    participantUids: [ALICE, BOB],
    senderId: ALICE,
    text: "Hey Bob!",
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  // Alice can query her threads & messages
  await assertSucceeds(alice.collection("conversations").where("participantUids", "array-contains", ALICE).get());
  await assertSucceeds(
    alice.collection("conversations").doc(convId).collection("messages").where("participantUids", "array-contains", ALICE).get()
  );

  // Charlie (outsider) is strictly denied direct reads, unfiltered lists, and Alice-scoped queries
  await assertFails(charlie.collection("conversations").doc(convId).get());
  await assertFails(charlie.collection("conversations").doc(convId).collection("messages").doc("msg_1").get());
  await assertFails(charlie.collection("conversations").doc(convId).collection("messages").get());
  await assertFails(
    charlie.collection("conversations").doc(convId).collection("messages").where("participantUids", "array-contains", ALICE).get()
  );
});

test("Reports: write-only by signed-in users", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  await assertSucceeds(
    alice.collection("reports").doc("rep_1").set({
      reporterId: ALICE,
      targetType: "post",
      targetId: "post_1",
      reason: "Spam content",
      createdAt: pastDate(1000),
    })
  );
  await assertFails(alice.collection("reports").doc("rep_1").get());
  await assertFails(alice.collection("reports").get());
});

test("Moments: owner create/update/delete, public query, cross-user write denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE).firestore();
  const bob = testEnv.authenticatedContext(BOB).firestore();
  const now = pastDate(3000);

  await assertSucceeds(
    alice.collection("moments").doc(ALICE).set({
      userId: ALICE,
      authorName: "Alice",
      authorHandle: "alice.r",
      text: "Enjoying morning espresso!",
      moodEmoji: "☕",
      visibility: "public",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can query public moments; unfiltered fails
  await assertSucceeds(bob.collection("moments").where("visibility", "==", "public").get());
  await assertFails(bob.collection("moments").get());

  // Bob cannot overwrite or delete Alice's moment
  await assertFails(
    bob.collection("moments").doc(ALICE).update({
      text: "Hijacked note",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bob.collection("moments").doc(ALICE).delete());

  // Alice updates and deletes her moment
  await assertSucceeds(
    alice.collection("moments").doc(ALICE).update({
      text: "Coding Skrity v2",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(alice.collection("moments").doc(ALICE).delete());
});
