# Claude chat to Wristlore Lite

Design only. No cloud service has been built or deployed. Lite 1.5 still has
no internet permission. The phone would initiate all network requests. No adb,
USB, inbound port, remote shell or public phone address is needed.

## One handoff

1. In Claude, ask for a face. The remote MCP tool lists compatible templates
   for an explicitly selected linked phone. Claude submits a draft specifying
   a template revision and clock color, or requests an image upload.
2. The Worker validates the request and shows the user a preview link. The
   user chooses **Send to phone** there. A queued job cannot install anything.
3. Lite fetches the pending item over HTTPS, verifies its owner, target, length,
   expiry and SHA-256 digest, then stores it privately. For a catalog face it
   checks the downloaded bytes against a digest allowlist bundled with Lite.
   For a recipe it applies the choices to a pinned local template. A version
   mismatch requires an app update. No fallback to an arbitrary binary.
4. Lite builds or validates the exact package locally. Show author, job age,
   preview, name, size, free-slot requirement, animation limits and restart
   history. Require a fresh foreground confirmation and device authentication
   for every transfer. Bind approval to the final digest and the local watch.
   Discard approval on backgrounding, process death, changed bytes or timeout.
   No notification action, deep link, API or chat tool can approve.
5. Only after approval does Lite check watch access and send through its
   existing Bluetooth path. Never change binding, clock, health settings or
   remove a face. On busy, missing key, full gallery, or uncertain transfer,
   stop. Require a new review for any retry. Return only a coarse status
   such as declined, expired, installed or unconfirmed. Never report success
   from download alone.

## Identity and phone linking

Reuse the OAuth provider, verified Google login, ALLOWED_EMAILS checks and
Streamable HTTP endpoint pattern from [connector](../connector/README.md),
[handler](../connector/src/google-handler.ts) and [MCP server](../connector/src/index.ts).
Run a separate face-only Worker, OAuth audience, secrets, KV and database.
The old server exposes health tools and accepts health uploads. Do not copy
those routes or share their tokens. Bind every record to the verified issuer
and immutable Google subject. Email is an allowlist check, never a tenant key.

Lite opens a system browser login with authorization code and PKCE, checks
state and returns via verified HTTPS App Link. Show the Google account and
phone nickname and require consent to link. Register a random device ID and
a device public key. Keep its private key in Android Keystore. Scope short-lived
tokens to that phone's inbox and acknowledgments. Rotate refresh credentials.
Claude gets separate face list, submit and status scopes. Neither login pairs
a watch. Allow revocation from web and phone, invalidate outstanding jobs,
delete local downloads and retain the independent watch binding.

## Inputs and limits

* A template submission contains a catalog ID, revision, supported color,
  optional display label and idempotency token. Validate a closed schema up
  to 4 KiB. Reject executable content, commands, arbitrary URLs and user
  supplied .bin files. Only operator-reviewed catalog binaries are eligible.
* For a chat image, use a capability-tested attachment handoff where supported.
  Otherwise Claude returns a one-use, five-minute link to an authenticated
  upload page. The user chooses the image there. Do not assume the connector
  can access chat attachments. Never fetch a model-supplied URL. In the
  browser normalize orientation, crop to 466 × 466, flatten transparency,
  strip metadata and preview before submission. Accept single-frame JPEG or
  PNG input up to 8 MiB and 16 MP. Upload only the normalized image up to
  1 MiB. Validate the actual decoded dimensions again on the phone. A future
  Lite build would need the static builder ported from the main app.
* Cap face packages at 4 MiB including an enforced streaming limit. Check
  lengths, CRCs, TLV depth, offsets, decoded pixel budget, widget allowlist,
  resource count at most 535 and template identity before rendering. CRCs
  alone cannot establish trust or firmware stability. Reject unknown formats.
* Use private R2 objects and indexed D1 rows. Gate reads by owner and device.
  Keep objects inaccessible by public URL. Conditional state transitions
  prevent two devices claiming one job. Enforce one pending item per device,
  five submissions per hour and twenty per day per account. Rate limit by IP,
  require confirmation to replace a pending draft and deduplicate retries.
  Expire after 24 hours. Delete on completion, refusal, revocation or expiry,
  with scheduled cleanup of abandoned objects. Keep status only for 24 hours.

## Notification and privacy

Add android.permission.INTERNET in a future opt-in Lite release. This is a
change to the current offline trust model. Prefer a separate network-only
companion package with no Bluetooth or health permissions if process isolation
is required. For an integrated Lite build, use an allowlisted HTTPS client,
closed request types and tests rejecting any other outbound fields. No health
queries in this flow. Never send readings, report files, GPS, Bluetooth
addresses, watch keys, pairing captures, fingerprints or device logs. Do not
include image contents, download URLs, user labels or tokens in telemetry.
Explain that chat attachments may remain with the chat provider and private
uploads are visible to the hosting operator during retention.

Refresh when Lite opens or on manual request. Optionally schedule a connected
[WorkManager job](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)
every 30 minutes, subject to battery policies. Back off on errors. Post a
generic local notification only if permission was granted. A tap opens review.
With notifications disabled use an inbox badge. No instant delivery guarantee.

## Cost and setup for Danesh

At two polls per hour, one phone makes about 1,440 polls per 30 days. At the
proposed daily cap, twenty 4 MiB objects would occupy 80 MiB for a day before
cleanup. For personal use estimate $0/month infrastructure within the free
allowances, excluding chat subscription, domain and any overages. The
[Workers plan](https://developers.cloudflare.com/workers/platform/pricing/)
lists 100,000 daily free requests and a 10 ms free CPU allowance per invocation.
Benchmark OAuth and MCP overhead. Budget a $5 monthly Workers base if needed.
[R2 Standard](https://developers.cloudflare.com/r2/pricing/) includes 10 GB-month
and [D1](https://developers.cloudflare.com/d1/platform/pricing/) includes 5 GB
and 100,000 row writes a day on Free. Recheck rates, account-wide usage and
billing requirements before signing up. Set usage alerts and hard quotas.

Danesh would need a Cloudflare account, isolated Worker and HTTPS hostname,
private bucket, database, OAuth KV, cleanup schedule, Google OAuth credentials,
exact callback URLs, verified Android App Links, account allowlist and Claude
custom connector registration at /mcp. Configure secrets outside Git. Review
the privacy notice, Lite signing and catalog approval process. Before rollout,
test cross-account denial, expired links, offline retries, malicious images,
digest changes, double taps and revocation with a simulated watch.
