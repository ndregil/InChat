const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_1";
const ADMIN_EMAIL = "kangndregil@gmail.com";
const USER_UID = "user_uid_2";
const USER_EMAIL = "regular@example.com";
const OTHER_UID = "other_uid_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPostPayload(id, overrides = {}) {
  return {
    id,
    authorJid: "alice@example.com",
    authorName: "Alice",
    text: "Halo semua dari Jelajah!",
    mediaUrl: null,
    mediaType: "TEXT",
    timestamp: Date.now() - 1000,
    likes: [],
    comments: [],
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

test("Public Jelajah users: can read, create valid post, like/comment, but cannot edit post text, wipe comments/likes, post empty, or delete others' posts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const postId = "post-uuid-1001";

  await assertFails(
    unauthDb.collection("jelajah_posts").doc("post-empty").set(
      validPostPayload("post-empty", { text: "", mediaUrl: null })
    )
  );
  await assertSucceeds(
    unauthDb.collection("jelajah_posts").doc(postId).set(validPostPayload(postId))
  );
  await assertSucceeds(
    unauthDb.collection("jelajah_posts").orderBy("timestamp", "desc").limit(100).get()
  );
  await assertSucceeds(
    unauthDb.collection("jelajah_posts").doc(postId).update({
      likes: ["bob@example.com"],
    })
  );
  await assertSucceeds(
    unauthDb.collection("jelajah_posts").doc(postId).update({
      comments: [
        {
          id: "c-valid-1",
          authorJid: "bob@example.com",
          authorName: "Bob",
          senderNickname: "Bob",
          text: "Komentar valid",
          timestamp: Date.now() - 500,
          likes: [],
          mediaType: "TEXT",
        },
      ],
    })
  );
  await assertFails(
    unauthDb.collection("jelajah_posts").doc(postId).update({
      comments: [],
    })
  );
  await assertFails(
    unauthDb.collection("jelajah_posts").doc(postId).update({
      text: "Tampered post text",
    })
  );
  await assertFails(unauthDb.collection("jelajah_posts").doc(postId).delete());
});

test("Email spoofing test: unverified admin email is rejected from moderation and admin actions", async () => {
  const postId = "post-uuid-1002";
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("jelajah_posts").doc(postId).set(validPostPayload(postId));
  });

  const spoofedDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofedDb.collection("jelajah_posts").doc(postId).delete());
  await assertFails(
    spoofedDb.collection("jelajah_banned").doc("alice@example.com").set({
      jid: "alice@example.com",
      reason: "Spam",
      bannedByUid: "spoof_uid",
      bannedByEmail: ADMIN_EMAIL,
      bannedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(spoofedDb.collection("jelajah_reports").get());
});

test("Verified Google Admin: can delete any post, remove comments, ban/unban JIDs, and manage reports", async () => {
  const postId = "post-uuid-1003";
  const reportId = "report-uuid-1003";
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("jelajah_posts").doc(postId).set(
      validPostPayload(postId, {
        comments: [{ id: "c1", authorJid: "bob@example.com", text: "Bad comment" }],
      })
    );
    await context.firestore().collection("jelajah_reports").doc(reportId).set({
      postId,
      postAuthorJid: "alice@example.com",
      postAuthorName: "Alice",
      postSnippet: "Bad content",
      reporterJid: "bob@example.com",
      reason: "Spam",
      status: "OPEN",
      createdAt: new Date(Date.now() - 2000),
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Admin can remove offending comment
  await assertSucceeds(
    adminDb.collection("jelajah_posts").doc(postId).update({ comments: [] })
  );

  // Admin can ban user JID
  await assertSucceeds(
    adminDb.collection("jelajah_banned").doc("alice@example.com").set({
      jid: "alice@example.com",
      reason: "Melanggar aturan komunitas",
      bannedByUid: ADMIN_UID,
      bannedByEmail: ADMIN_EMAIL,
      bannedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(adminDb.collection("jelajah_banned").get());

  // Banned JID is blocked from creating new Jelajah posts and reports at rules level
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("jelajah_posts").doc("post-uuid-banned").set(validPostPayload("post-uuid-banned"))
  );
  await assertFails(
    unauthDb.collection("jelajah_reports").doc("rep-banned").set({
      postId,
      postAuthorJid: "bob@example.com",
      postAuthorName: "Bob",
      postSnippet: "Hi",
      reporterJid: "alice@example.com",
      reason: "Abuse",
      status: "OPEN",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can read and resolve reports, unban user, and delete post
  await assertSucceeds(adminDb.collection("jelajah_reports").get());
  await assertSucceeds(
    adminDb.collection("jelajah_reports").doc(reportId).update({
      status: "RESOLVED",
      resolvedByUid: ADMIN_UID,
    })
  );
  await assertSucceeds(adminDb.collection("jelajah_banned").doc("alice@example.com").delete());
  await assertSucceeds(adminDb.collection("jelajah_posts").doc(postId).delete());
});

test("Regular Google user: can create report and delete own post, cannot read reports, ban users, or escalate to admin", async () => {
  const userDb = testEnv.authenticatedContext(USER_UID, {
    email: USER_EMAIL,
    email_verified: true,
  }).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID, {
    email: "other@example.com",
    email_verified: true,
  }).firestore();

  const postId = "post-uuid-1004";
  await assertSucceeds(
    userDb.collection("jelajah_posts").doc(postId).set(
      validPostPayload(postId, { authorUid: USER_UID })
    )
  );

  // Other user cannot delete USER_UID's post
  await assertFails(otherDb.collection("jelajah_posts").doc(postId).delete());

  // Other user can submit a valid OPEN report, cannot read reports or set RESOLVED
  await assertSucceeds(
    otherDb.collection("jelajah_reports").doc("rep-1").set({
      postId,
      postAuthorJid: "alice@example.com",
      postAuthorName: "Alice",
      postSnippet: "Halo semua",
      reporterJid: "bob@example.com",
      reason: "Konten tidak pantas",
      status: "OPEN",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(otherDb.collection("jelajah_reports").get());
  await assertFails(otherDb.collection("jelajah_banned").get());
  await assertFails(
    otherDb.collection("jelajah_admins").doc(OTHER_UID).set({
      email: "other@example.com",
      displayName: "Hacker",
      addedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner USER_UID can delete own post
  await assertSucceeds(userDb.collection("jelajah_posts").doc(postId).delete());
});

test("Owner vs Admin separation: only verified Owner can manage jelajah_admins; verified additional admins can moderate but cannot manage admins", async () => {
  const ownerDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const modEmail = "moderator1@gmail.com";
  const modUid = "mod_uid_100";
  const modDb = testEnv.authenticatedContext(modUid, {
    email: modEmail,
    email_verified: true,
  }).firestore();

  const uidAdminUid = "mod_uid_200";
  const uidAdminEmail = "moderator2@gmail.com";
  const uidAdminDb = testEnv.authenticatedContext(uidAdminUid, {
    email: uidAdminEmail,
    email_verified: true,
  }).firestore();

  const otherModUid = "other_mod_uid";
  const postId = "post-multiadmin-1";
  const reportId = "rep-multiadmin-1";

  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("jelajah_posts").doc(postId).set(validPostPayload(postId));
    await context.firestore().collection("jelajah_reports").doc(reportId).set({
      postId,
      postAuthorJid: "alice@example.com",
      postAuthorName: "Alice",
      postSnippet: "Spam",
      reporterJid: "bob@example.com",
      reason: "Spam",
      status: "OPEN",
      createdAt: new Date(Date.now() - 2000),
    });
    await context.firestore().collection("jelajah_admins").doc(otherModUid).set({
      email: "othermod@gmail.com",
      displayName: "Other Mod",
      addedByUid: ADMIN_UID,
      addedAt: new Date(Date.now() - 2000),
    });
  });

  // Owner can add admin by lowercase email and by UID, and list jelajah_admins
  await assertSucceeds(
    ownerDb.collection("jelajah_admins").doc(modEmail).set({
      email: modEmail,
      displayName: "Moderator Satu",
      addedByUid: ADMIN_UID,
      addedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    ownerDb.collection("jelajah_admins").doc(uidAdminUid).set({
      email: uidAdminEmail,
      displayName: "Moderator Dua",
      addedByUid: ADMIN_UID,
      addedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(ownerDb.collection("jelajah_admins").get());

  // Negative schema checks on Owner write: ghost field, mismatched email, or adding owner email
  await assertFails(
    ownerDb.collection("jelajah_admins").doc("bad@gmail.com").set({
      email: "bad@gmail.com",
      displayName: "Bad",
      addedByUid: ADMIN_UID,
      addedAt: new Date(Date.now() - 1000),
      extraRole: "owner",
    })
  );
  await assertFails(
    ownerDb.collection("jelajah_admins").doc("mismatch@gmail.com").set({
      email: "other@gmail.com",
      displayName: "Mismatch",
      addedByUid: ADMIN_UID,
      addedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    ownerDb.collection("jelajah_admins").doc(ADMIN_EMAIL).set({
      email: ADMIN_EMAIL,
      displayName: "Owner",
      addedByUid: ADMIN_UID,
      addedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified additional admin (email-keyed & UID-keyed) can get own doc and perform moderation
  await assertSucceeds(modDb.collection("jelajah_admins").doc(modEmail).get());
  await assertSucceeds(uidAdminDb.collection("jelajah_admins").doc(uidAdminUid).get());
  await assertSucceeds(modDb.collection("jelajah_reports").get());
  await assertSucceeds(
    modDb.collection("jelajah_reports").doc(reportId).update({
      status: "RESOLVED",
      resolvedByUid: modUid,
    })
  );
  await assertSucceeds(
    uidAdminDb.collection("jelajah_banned").doc("spammer@example.com").set({
      jid: "spammer@example.com",
      reason: "Spam",
      bannedByUid: uidAdminUid,
      bannedByEmail: uidAdminEmail,
      bannedAt: new Date(Date.now() - 1000),
    })
  );

  // Additional admin CANNOT read other admins' docs, list jelajah_admins, or add/update/delete admins
  await assertFails(modDb.collection("jelajah_admins").doc(otherModUid).get());
  await assertFails(modDb.collection("jelajah_admins").get());
  await assertFails(
    modDb.collection("jelajah_admins").doc("newmod@gmail.com").set({
      email: "newmod@gmail.com",
      displayName: "Rogue",
      addedByUid: modUid,
      addedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(modDb.collection("jelajah_admins").doc(otherModUid).delete());
  await assertFails(uidAdminDb.collection("jelajah_admins").doc(modEmail).delete());

  // Owner can remove an admin, immediately revoking their moderation access
  await assertSucceeds(ownerDb.collection("jelajah_admins").doc(modEmail).delete());
  await assertFails(modDb.collection("jelajah_reports").get());
  await assertFails(modDb.collection("jelajah_posts").doc(postId).delete());
});

test("Unverified additional admin (email_verified: false) is blocked from moderation even if listed in jelajah_admins", async () => {
  const unverifiedModUid = "unverified_mod_uid";
  const unverifiedModEmail = "unverifiedmod@gmail.com";
  const postId = "post-unverified-mod";

  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("jelajah_posts").doc(postId).set(validPostPayload(postId));
    await context.firestore().collection("jelajah_admins").doc(unverifiedModUid).set({
      email: unverifiedModEmail,
      displayName: "Unverified Mod",
      addedByUid: ADMIN_UID,
      addedAt: new Date(Date.now() - 2000),
    });
    await context.firestore().collection("jelajah_admins").doc(unverifiedModEmail).set({
      email: unverifiedModEmail,
      displayName: "Unverified Mod Email",
      addedByUid: ADMIN_UID,
      addedAt: new Date(Date.now() - 2000),
    });
  });

  const unverifiedModDb = testEnv.authenticatedContext(unverifiedModUid, {
    email: unverifiedModEmail,
    email_verified: false,
  }).firestore();

  await assertFails(unverifiedModDb.collection("jelajah_admins").doc(unverifiedModUid).get());
  await assertFails(unverifiedModDb.collection("jelajah_admins").doc(unverifiedModEmail).get());
  await assertFails(unverifiedModDb.collection("jelajah_reports").get());
  await assertFails(unverifiedModDb.collection("jelajah_posts").doc(postId).delete());
  await assertFails(
    unverifiedModDb.collection("jelajah_banned").doc("alice@example.com").set({
      jid: "alice@example.com",
      reason: "Unauthorized",
      bannedByUid: unverifiedModUid,
      bannedByEmail: unverifiedModEmail,
      bannedAt: new Date(Date.now() - 1000),
    })
  );
});

