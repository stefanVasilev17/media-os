<!-- DRAFT for DEV. Educational only, without links to the channel (DEV rules for AI-assisted articles). The author reviews it and keeps the disclosure at the end. -->

# Changing the Password Does Not End the Session

*Description: A stolen session cookie survives a password reset unless you end the sessions too. A small PostgreSQL design, the code, and the test that proves it.*

*Tags: security, webdev, postgres, node*

A user writes to support: "I think someone is in my account." Support tells them to change the password. They do. The attacker keeps working.

Nothing is broken. The password is checked at sign-in. After that, the browser proves itself with a session cookie, and many systems never connect the two. If the cookie was copied before the reset, the copy is still valid.

This is not a rare idea. In December 2026, researchers at iVerify and Report URI described an unfinished iOS exploit kit that tries to read Safari's cookie file. Their advice to organizations was to end active sessions, because a new password and 2FA do not stop a stolen session cookie.

Here is a small design that makes "sign out everywhere" real.

## Store sessions so you can end them

```sql
create table app_user (
  id bigint generated always as identity primary key,
  password_hash text not null
);

create table app_session (
  token_hash   bytea primary key,          -- SHA-256 of the cookie value, never the value itself
  user_id      bigint not null references app_user(id),
  device_label text not null,              -- shown to the user: "Safari on iPhone"
  created_at   timestamptz not null default now(),
  verified_at  timestamptz not null default now(),  -- last time a credential was checked
  expires_at   timestamptz not null,
  revoked_at   timestamptz
);

create index app_session_live on app_session (user_id) where revoked_at is null;
```

Three choices matter here.

- **Only the hash is stored.** Someone who reads this table cannot use what they find. The token is 32 random bytes, so a fast hash is enough. Passwords need a slow one.
- **`revoked_at` instead of a delete.** You keep the record of when a session ended, which helps in an investigation.
- **`device_label` exists for the user.** People can only end a session they can recognize.

## End every session in the same transaction

```js
import { createHash, randomBytes } from 'node:crypto';

const hash = (token) => createHash('sha256').update(token).digest();

export async function startSession(db, userId, deviceLabel) {
  const token = randomBytes(32).toString('base64url');
  await db.query(
    `insert into app_session (token_hash, user_id, device_label, expires_at)
     values ($1, $2, $3, now() + interval '14 days')`,
    [hash(token), userId, deviceLabel]);
  return token; // goes into a Secure, HttpOnly, SameSite cookie
}

export async function findSession(db, token) {
  const { rows } = await db.query(
    `select user_id, verified_at from app_session
      where token_hash = $1 and revoked_at is null and expires_at > now()`,
    [hash(token)]);
  return rows[0] ?? null;
}

export async function changePassword(pool, userId, newPasswordHash, deviceLabel) {
  const db = await pool.connect();
  try {
    await db.query('begin');
    await db.query('update app_user set password_hash = $2 where id = $1', [userId, newPasswordHash]);
    await db.query(
      'update app_session set revoked_at = now() where user_id = $1 and revoked_at is null', [userId]);
    const token = await startSession(db, userId, deviceLabel); // the person in front of us gets a new one
    await db.query('commit');
    return token;
  } catch (error) {
    await db.query('rollback');
    throw error;
  } finally {
    db.release();
  }
}
```

The password update and the revocation share one transaction. If they were two separate calls, a failure between them would leave a new password and a live stolen session, and the user would believe the problem was solved.

Notice that the current session ends too. You cannot tell which of the existing sessions is the copy, because they look identical. So end all of them, and give a new one to the person who just proved the password.

A race remains. A sign-in that checked the old password just before the change can still insert its session just after it. To close it, take a lock on the user row during sign-in as well (`select ... for update`), and check the password inside that transaction.

Use the same function for password reset. That is the path people take when they are already worried.

## The test that matters

```js
import test, { after } from 'node:test';
import assert from 'node:assert/strict';
import pg from 'pg';
import { changePassword, findSession, startSession } from './sessions.mjs';

const pool = new pg.Pool();
after(() => pool.end());

test('a copied session dies when the password changes', async () => {
  const { rows: [user] } = await pool.query(
    `insert into app_user (password_hash) values ('old') returning id`);
  const copied = await startSession(pool, user.id, 'Safari on iPhone');
  assert.ok(await findSession(pool, copied));

  const fresh = await changePassword(pool, user.id, 'new', 'Safari on iPhone');

  assert.equal(await findSession(pool, copied), null);
  assert.ok(await findSession(pool, fresh));
});
```

I would keep this test even if I rewrote everything else. It states the promise in one line.

## What if you use JWTs?

A signed access token stays valid until it expires, and no database row can end it early unless something checks one. You have two honest options:

1. Keep access tokens short, a few minutes, and store the refresh token like the session above. Revoking it stops the next refresh. Decide whether those remaining minutes are acceptable.
2. Put a `session_version` number in the token and on the user row. Raise it on revocation and compare it on sensitive requests. You have added a lookup, which is the cost of being able to say no.

## What cookie flags do, and do not do

Set `HttpOnly`, `Secure` and `SameSite`. `HttpOnly` stops JavaScript in the page from reading the cookie, which removes the simplest theft.

It does not help when something reads the browser's storage from below, such as malware on a laptop or an exploit that left the sandbox. At that point your server cannot prevent the copy. It can only limit what the copy is worth.

Three limits are worth having:

- **Ask again before sensitive actions.** That is what `verified_at` is for. Changing the email address or exporting data should need a recent credential check, not just a live cookie.
- **Expire sessions.** Fourteen days is only the value in this example. Choose yours by the damage a copy could do.
- **Consider device binding.** Device Bound Session Credentials keep a private key on the device and use short-lived cookies that are refreshed with it, so a cookie copied to another machine soon stops working. Google announced public availability in Chrome on Windows in 2026. Browser and hardware support is still limited, so treat it as an extra layer.

## Checklist

- [ ] Password change and password reset both end every existing session.
- [ ] Both happen in one transaction.
- [ ] Users can see their sessions and end all of them with one button.
- [ ] Revocation works on the next request, or you know exactly how many minutes it takes.
- [ ] Sensitive actions ask for a fresh credential check.
- [ ] Single sign-on and mobile apps are included, not only the website.

The last point is where I would look first. How does your system behave: if a user changes their password right now, what still works, and for how long?

## References

- OWASP ASVS 4.0.3, V3 Session Management (3.3.3, ending other sessions after a password change): https://github.com/OWASP/ASVS/blob/v4.0.3/4.0/en/0x12-V3-Session-management.md
- OWASP Session Management Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html
- Chrome for Developers, Device Bound Session Credentials: https://developer.chrome.com/docs/web-platform/device-bound-session-credentials
- iVerify and Report URI, d0wnp0ur research, December 31, 2026: https://www.iverify.com/blog/attackers-build-d0wnp0ur-ios-27-exploit-kit

*This article was prepared with AI assistance. The code was run against PostgreSQL 16 before publishing.*
