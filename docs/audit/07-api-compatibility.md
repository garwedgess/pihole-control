# 7. Networking and API compatibility

Tested against Core 6.6, Web 6.6.1, FTL 6.9 in two disposable containers over HTTP. Pi-hole v5 is not supported by design. Older v6 releases were not tested.

## Endpoints used

| Endpoint | Use | Result |
|---|---|---|
| `POST /auth` | Log in | Works; renewal uses the wrong instance (PHC-002) |
| `GET, POST /dns/blocking` | Status, enable, disable | Works; a timer of 0 or less means no timer (PHC-005) |
| `GET /stats/summary, query_types, upstreams, top_domains, top_clients` | Statistics | Works; percentage base is wrong (PHC-027) |
| `GET /history, /history/clients` | Charts | Works; time unit fault in the app (PHC-010) |
| `GET /queries, /queries/suggestions` | Logs | Fails on unknown values (PHC-006); `cursor` ignored (PHC-025) |
| `GET, POST, PUT, DELETE /domains` | Rules | `+` addressed wrongly (PHC-004) |
| `GET /groups` | Rule groups | No renewal (PHC-030) |
| `GET, PUT, DELETE /config/dns/hosts` | Local DNS | Reading works; writes were not run. Replacement is two calls (PHC-028) |
| `GET, DELETE /info/messages` | Diagnosis | Only an empty list was seen |

## Server behaviour worth recording

- Sessions last 30 minutes after last use. The default is 16 seats, and sessions survive an FTL restart.
- When seats are full, login returns `429 api_seats_exceeded`. The app shows this with no advice.
- PUT on a missing domain **creates** it, so a badly encoded edit looks successful.
- Rules with no group are accepted and apply to nobody.
- `processed.errors` can appear in a successful response. The app ignores it, so a partial failure may be shown as success (inspection).

## Session renewal: measured

| Case | Result |
|---|---|
| Active instance, one 401 | Works |
| Other instance, one 401 | 21 logins to the active instance, then "Too many follow-up requests: 21" |
| 5 parallel 401s, 50 ms login | 4 logins, 1 request failed |
| 5 parallel 401s, 400 ms login | 3 of 5 requests failed |

## Required design

1. Each request is tagged with its connection id.
2. A lock per connection. After taking it, compare the failed SID with the stored SID; if it already changed, just retry.
3. One retry only, then a typed `Unauthorised` error.
4. Save only the SID column.
5. Explicit timeouts, for example 5 s to connect and 15 s to read. Today OkHttp's 10 s defaults apply.
6. Log out when a connection is deleted.

## Compatibility matrix

| Case | State |
|---|---|
| IPv4 and HTTP | Tested, works |
| IPv4 ending .250 to .255, single-label name | Flagged invalid by the form (PHC-013) |
| IPv6 | Flagged invalid; connection not tested |
| HTTPS with public or self-signed certificate | Not tested |
| Reverse proxy, basic auth, other API path | Not tested |
| VPN, or LAN without internet | Not tested (PHC-049) |
| Android 17 local network permission | Tested in earlier work on this branch, not repeated |
| TOTP, app password | Not tested (PHC-040) |
| Other v6 releases | Not tested |
