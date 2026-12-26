# 15. Production readiness

## Verdict: HOLD

Do not distribute the app until the conditions below are met.

| Use | Verdict | Blocks |
|---|---|---|
| Personal, by someone who knows the limits | Possible with care | See cautions |
| Private beta | HOLD | PHC-001 to 008, 012, 013 |
| Public beta | HOLD | All P0 and P1, plus PHC-034, 038, 045 |
| General release | HOLD | Also PA-2 to PA-4, PA-6 and PA-8 |

**HOLD becomes CONDITIONAL GO for a private beta** when:

1. PHC-001 to 008, 012 and 013 meet their acceptance criteria.
2. The two-instance and outage journeys pass on disposable Pi-holes.
3. The release APK writes no password, session id or domain to the log.
4. Coverage in CI is correct (PHC-018).

It becomes **GO** when no P0 or P1 is open, the PA-3 journeys run in CI, one TalkBack pass is done, and the checklist is complete.

## Cautions for personal use today

- In rule details, **Confirm deletes the rule**. Use Cancel to close.
- Keep "Multi-status Change" off. It is off by default.
- In the Disable dialog, choose a time before Confirm, and do not type a custom time first.
- Do not share bug reports or logs from the phone.
- After a network drop, reopen the app before trusting the shield.
- Do not edit regex rules that contain `+` in the app.

## Checklist for general release

- [ ] No P0 or P1 open
- [ ] Upgrade keeps connections and encrypts them
- [ ] Shrunk release build tested on API 24, 35 and 37
- [ ] HTTPS with approved certificate tested, including a changed certificate
- [ ] TalkBack pass on a phone
- [ ] Privacy policy and data safety form
- [ ] Project licence and third-party notices
- [ ] README states Pi-hole v6 only
- [ ] Rising version code and changelog
- [ ] Signing key backed up offline
