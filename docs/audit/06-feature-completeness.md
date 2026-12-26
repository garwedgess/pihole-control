# 6. Feature completeness

Compared with the endpoint list served by Pi-hole FTL 6.9 (Web 6.6.1). The app supports Pi-hole **v6 only**. "API" means v6 offers the endpoint. Endpoints the app does not use were listed but not called.

Status values: Complete, Partially implemented, Missing, Broken, Unsupported by API, Not applicable.

| Feature | Status | API | What is missing or limited | User value | Effort | Priority |
|---|---|---|---|---|---|---|
| **Servers** | | | | | | |
| Add, edit, remove, switch | Partially implemented | Yes | Valid hosts rejected, edits unchecked (PHC-013, 023) | High | S | Now |
| Self-signed HTTPS | Partially implemented | Yes | Trust-all only (PHC-017) | High | M | Now |
| Two-factor login | Missing | Yes | App password untested (PHC-040) | Medium | M | PA-5 |
| Manage sessions | Missing | Yes | No logout (PHC-040) | Low | S | PA-5 |
| Combined view of all instances | Missing | Per instance | One at a time | Medium | L | PA-7 |
| **Blocking** | | | | | | |
| Enable and disable | Partially implemented | Yes | Unsafe default (PHC-005) | High | S | Now |
| Time left | Missing | Yes | Value is received but not shown | High | S | PA-1 with PHC-008 |
| All instances at once | Broken | Yes | PHC-002, 009 | High | M | Now |
| **Query log** | | | | | | |
| View, search, filter | Broken by some queries | Yes | PHC-006 | High | M | Now |
| Paging and history | Missing | Yes | PHC-025 | High | M | PA-5 |
| Allow or deny from a query | Complete | Yes | Read, not run. Uses the default group | High | None | None |
| **Domains** | | | | | | |
| Exact and regex, allow and deny | Partially implemented | Yes | `+` fault, empty groups (PHC-004, 014) | High | S | Now |
| Bulk delete | Partially implemented | Yes | One by one (PHC-028) | Medium | S | PA-1 |
| Bulk enable or disable | Missing | Per item | None | Medium | S | PA-5 |
| **Lists and gravity** | | | | | | |
| View, add, edit, remove lists | Missing | Yes | None | **High** | M | PA-5 |
| Update gravity | Missing | Yes, streamed | Needs progress view | **High** | M | PA-5 |
| Search which list blocks a domain | Missing | Yes | None | High | S | PA-5 |
| **Groups and clients** | | | | | | |
| Assign a rule to groups | Partially implemented | Yes | PHC-014 | Medium | S | Now |
| Manage groups | Missing | Yes | Unused, faulty code exists (PHC-030) | Medium | M | PA-5 |
| Manage clients | Missing | Yes | None | Medium | M | PA-5 |
| **DNS** | | | | | | |
| Local A and AAAA records | Complete | Yes | Add and edit were read, not run. Partial-failure message (PHC-028) | High | S | PA-1 |
| CNAME records | Missing | Yes, config | None | Medium | S | PA-5 |
| Upstream servers | Missing | Yes, config | Risky remotely | Medium | M | PA-7 |
| Conditional forwarding, cache | Missing | Yes, config | Rarely changed | Low | M | Leave to web UI |
| **DHCP** | | | | | | |
| View leases | Missing | Yes | None | Medium | S | PA-7 |
| Settings | Missing | Yes, config | Can cut off the network | Low | M | Leave to web UI |
| **System** | | | | | | |
| Diagnosis messages | Complete | Yes | Not tested with messages | Medium | None | None |
| Versions, load, temperature | Missing | Yes | None | Medium | S | PA-5 |
| Restart DNS | Missing | Yes | Needs confirmation | Medium | S | PA-5 |
| Flush logs, ARP or network table | Missing | Yes | Destructive | Low | S | Leave to web UI |
| Service logs | Missing | Yes | None | Low | M | Later |
| Teleporter export and import | Missing | Yes | Contains secrets | Medium | M | PA-7, export first |
| Update Pi-hole | Unsupported by API | No | Command line only | None | None | None |
| **Statistics** | | | | | | |
| 24-hour summary, types, upstreams, top lists | Partially implemented | Yes | PHC-010, 027 | High | S | Now |
| Long-term statistics | Missing | Yes | Heavy queries on a small device | Medium | M | PA-7 |
| Network devices | Missing | Yes | None | Medium | S | PA-7 |
| **Android** | | | | | | |
| Quick Settings tile | Missing | Not needed | Needs PHC-002 and 008 first | High | S | PA-7 |
| Widget | Missing | Not needed | Same | High | M | PA-7 |
| App shortcuts | Missing | Not needed | None | Medium | S | PA-7 |
| Biometric lock | Missing | Not needed | After PHC-016 | Medium | S | PA-7 |
| Notifications | Missing | Not needed | Needs background work; no push in Pi-hole | Low | L | Only on demand |
| Themes and dynamic colour | Complete | Not needed | PHC-036 | Medium | S | PA-4 |

**Reading.** The app covers daily monitoring and domain rules. The largest gap against the web UI is lists and gravity. The best Android-only addition is the Quick Settings tile. Do not copy the entire web UI: DHCP and network settings can cut the user off from the server being changed.
