#!/usr/bin/env python3
"""What a disposable Pi-hole of the lab answers, for the compatibility matrix.

    scripts/limited.py lab-up
    scripts/limited.py watch -- python3 scripts/pihole_probe.py /tmp/answers.json
    scripts/limited.py lab-down

PIHOLE_DEV_PIHOLE_IMAGE chooses the version. The probe only ever talks to the lab's container pihole-control-dev-a,
sets its password itself, and undoes the changes it makes. It records status codes, the names of the fields and
whether a change can be read back, never passwords or sessions.
"""
import json
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

CONTAINER = "pihole-control-dev-a"
PASSWORD = "probe-password"  # for this throwaway container only
GROUP = "probe group /?#"
LIST = "http://probe.invalid/list.txt"
DOMAIN = "probe.example"
CLIENT = "192.0.2.77"
HOST = "192.0.2.78 probe.lab"
CNAME = "alias.probe.lab,probe.lab"


def address():
    template = "{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}"
    return subprocess.check_output(["docker", "inspect", "-f", template, CONTAINER], text=True).strip()


class PiHole:
    def __init__(self, base):
        self.base = base
        self.session = None

    def call(self, method, path, body=None, timeout=60):
        """(status, parsed JSON or text). A refusal is an answer, not an error."""
        headers = {"Content-Type": "application/json"}
        if self.session:
            headers["sid"] = self.session
        data = None if body is None else json.dumps(body).encode()
        request = urllib.request.Request(f"{self.base}{path}", data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                status, text = response.status, response.read()
        except urllib.error.HTTPError as error:
            status, text = error.code, error.read()
        try:
            return status, json.loads(text)
        except ValueError:
            return status, text[:80].decode(errors="replace")


def fields(value):
    """The names in an answer, one level into lists, so that versions can be compared."""
    if not isinstance(value, dict):
        return type(value).__name__
    names = []
    for key, inner in value.items():
        if key == "took":
            continue
        if isinstance(inner, list) and inner and isinstance(inner[0], dict):
            names.append(f"{key}[{','.join(sorted(inner[0]))}]")
        elif isinstance(inner, dict):
            names.append(f"{key}{{{','.join(sorted(inner))}}}")
        else:
            names.append(key)
    return sorted(names)


def q(text):
    return urllib.parse.quote(text, safe="")


def probe(pihole):
    answers = {}

    def ask(name, method, path, body=None, keep=None, **options):
        status, value = pihole.call(method, path, body, **options)
        answers[name] = {"call": f"{method} {path}", "status": status, "fields": fields(value)}
        if isinstance(value, dict):
            if "error" in value:
                answers[name]["error"] = value["error"].get("key")
            if "processed" in value:
                answers[name]["errors"] = [each.get("error") for each in value["processed"].get("errors", [])]
            if keep:
                try:
                    answers[name]["kept"] = keep(value)
                except (KeyError, IndexError, TypeError) as problem:
                    answers[name]["kept"] = f"missing {problem!r}"
        return value

    status, value = pihole.call("POST", "/auth", {"password": PASSWORD})
    pihole.session = value["session"]["sid"]
    answers["sign in"] = {"call": "POST /auth", "status": status, "fields": fields(value)}

    listed = ask("endpoints", "GET", "/endpoints")
    if isinstance(listed, dict) and "endpoints" in listed:
        answers["endpoints"]["kept"] = sorted(
            f"{method.upper()} {entry['uri']}{entry.get('parameters') or ''}"
            for method, entries in listed["endpoints"].items() for entry in entries
        )
    ask("version", "GET", "/info/version", keep=lambda v: {
        part: v["version"][part]["local"]["version"] for part in ("core", "web", "ftl")
    })

    # What the app reads today.
    for name, path in (
        ("blocking", "/dns/blocking"), ("summary", "/stats/summary"), ("history", "/history"),
        ("client history", "/history/clients"), ("top domains", "/stats/top_domains"),
        ("top clients", "/stats/top_clients"), ("query types", "/stats/query_types"),
        ("upstreams used", "/stats/upstreams"), ("suggestions", "/queries/suggestions"),
        ("messages", "/info/messages"),
    ):
        ask(name, "GET", path)
    first = ask("queries", "GET", "/queries?length=2")
    if isinstance(first, dict) and first.get("cursor", -1) != -1:
        ask("queries, next page", "GET", f"/queries?length=2&start=2&cursor={first['cursor']}")
    ask("queries, filtered", "GET", "/queries?length=2&domain=*probe*&status=GRAVITY&type=A&client_ip=127.0.0.1")
    ask("blocking off with a timer", "POST", "/dns/blocking", {"blocking": False, "timer": 30},
        keep=lambda v: [v["blocking"], v["timer"] is not None])
    ask("blocking on", "POST", "/dns/blocking", {"blocking": True}, keep=lambda v: v["blocking"])

    def names(key, field):
        return lambda value: [each[field] for each in value[key]]

    # Groups.
    ask("group add", "POST", "/groups", {"name": GROUP, "comment": "c", "enabled": True})
    ask("group add twice", "POST", "/groups", {"name": GROUP, "comment": "c", "enabled": True})
    ask("group list", "GET", "/groups", keep=names("groups", "name"))
    ask("group change", "PUT", f"/groups/{q(GROUP)}", {"name": GROUP, "comment": "d", "enabled": False},
        keep=lambda v: [[g["name"], g["comment"], g["enabled"]] for g in v["groups"]])
    ask("group rename", "PUT", f"/groups/{q(GROUP)}", {"name": "probe renamed", "comment": "d", "enabled": True})
    value = ask("group after rename", "GET", "/groups", keep=names("groups", "name"))
    group_id = next((g["id"] for g in value["groups"] if g["name"] == "probe renamed"), 0)

    # Adlists.
    for kind in ("block", "allow"):
        address_of_list = f"{LIST}?{kind}"
        ask(f"{kind} list add", "POST", f"/lists?type={kind}",
            {"address": address_of_list, "comment": "c", "groups": [0, group_id], "enabled": True})
        ask(f"{kind} list add twice", "POST", f"/lists?type={kind}", {"address": address_of_list})
        ask(f"{kind} list read", "GET", f"/lists?type={kind}", keep=names("lists", "address"))
        ask(f"{kind} list change", "PUT", f"/lists/{q(address_of_list)}?type={kind}",
            {"comment": "d", "groups": [group_id], "enabled": False},
            keep=lambda v: [[each["comment"], len(each["groups"]), each["enabled"]] for each in v["lists"]])
        ask(f"{kind} list delete", "DELETE", f"/lists/{q(address_of_list)}?type={kind}")
        ask(f"{kind} list after delete", "GET", f"/lists?type={kind}", keep=names("lists", "address"))
    ask("list add", "POST", "/lists?type=block", {"address": LIST})
    ask("lists batch delete", "POST", "/lists:batchDelete", [{"item": LIST, "type": "block"}])
    ask("lists after batch delete", "GET", "/lists?type=block", keep=names("lists", "address"))

    # What a change of something that is not there does, and deleting it.
    ask("group change, missing", "PUT", "/groups/probe%20missing", {"name": "probe missing", "enabled": True})
    ask("groups after it", "GET", "/groups", keep=names("groups", "name"))
    ask("group delete, missing", "DELETE", "/groups/probe%20nothing")
    ask("list change, missing", "PUT", f"/lists/{q(LIST + '?missing')}?type=block", {"enabled": True})
    ask("lists after it", "GET", "/lists?type=block", keep=names("lists", "address"))
    ask("list delete, missing", "DELETE", f"/lists/{q(LIST + '?nothing')}?type=block")
    ask("all lists", "GET", "/lists", keep=names("lists", "type"))
    ask("list delete, again", "DELETE", f"/lists/{q(LIST + '?missing')}?type=block")
    ask("group delete, again", "DELETE", "/groups/probe%20missing")

    # Domains, clients, local records.
    ask("rule add", "POST", "/domains/deny/exact", {"domain": DOMAIN, "groups": [0, group_id]})
    ask("rule read", "GET", "/domains/deny/exact", keep=names("domains", "domain"))
    ask("rules batch delete", "POST", "/domains:batchDelete", [{"item": DOMAIN, "type": "deny", "kind": "exact"}])
    ask("rules after batch delete", "GET", "/domains/deny/exact", keep=names("domains", "domain"))
    ask("why a domain", "GET", f"/search/{DOMAIN}")
    ask("client add", "POST", "/clients", {"client": CLIENT, "comment": "c", "groups": [group_id]})
    ask("client read", "GET", "/clients", keep=names("clients", "client"))
    ask("client change", "PUT", f"/clients/{CLIENT}", {"comment": "d", "groups": [0]})
    ask("client suggestions", "GET", "/clients/_suggestions")
    ask("client delete", "DELETE", f"/clients/{CLIENT}")
    ask("groups batch delete", "POST", "/groups:batchDelete", [{"item": "probe renamed"}])
    ask("default group delete", "DELETE", "/groups/Default")
    ask("groups at the end", "GET", "/groups", keep=names("groups", "name"))
    for element, item in (("hosts", HOST), ("cnameRecords", CNAME), ("upstreams", "192.0.2.53")):
        ask(f"{element} add", "PUT", f"/config/dns/{element}/{q(item)}")
        time.sleep(3)  # the change restarts the resolver
        ask(f"{element} read", "GET", f"/config/dns/{element}", keep=lambda v: v["config"]["dns"])
        ask(f"{element} delete", "DELETE", f"/config/dns/{element}/{q(item)}")
        time.sleep(3)

    # Server, actions, backup.
    for name in ("system", "host", "database", "ftl", "sensors", "messages/count"):
        ask(f"info {name}", "GET", f"/info/{name}")
    ask("configuration", "GET", "/config?detailed=true")
    ask("sessions", "GET", "/auth/sessions")
    ask("application password", "GET", "/auth/app")
    ask("backup", "GET", "/teleporter")
    ask("gravity", "POST", "/action/gravity", timeout=120)
    time.sleep(5)
    ask("restart DNS", "POST", "/action/restartdns")
    time.sleep(5)
    ask("unknown endpoint", "GET", "/no/such/endpoint")
    ask("sign out", "DELETE", "/auth")
    ask("after sign out", "GET", "/groups")
    return answers


def main(target):
    subprocess.run(["docker", "exec", CONTAINER, "pihole", "setpassword", PASSWORD], check=True,
                   stdout=subprocess.DEVNULL)
    pihole = PiHole(f"http://{address()}/api")
    for _ in range(30):
        try:
            if pihole.call("GET", "/auth")[0] in (200, 401):
                break
        except OSError:
            pass
        time.sleep(2)
    for number in range(20):
        subprocess.run(["docker", "exec", CONTAINER, "dig", "+short", "+time=1", "+tries=1",
                        f"seed{number}.example", "@127.0.0.1"], stdout=subprocess.DEVNULL)
    answers = probe(pihole)
    with open(target, "w") as file:
        json.dump(answers, file, indent=1, sort_keys=True)
    print(f"{len(answers)} answers, versions {answers['version'].get('kept')}")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
