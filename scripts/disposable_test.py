"""Checks which containers count as disposable: python3 scripts/disposable_test.py

Nothing here starts a container or loads the machine. Leases are written to a temporary folder and containers are
described by made-up values.
"""
import json
import os
import pathlib
import subprocess
import tempfile
import unittest
from unittest import mock

import disposable
import limited

CONTAINER = "c" * 64
OTHER = "d" * 64


def facts(lease, **changes):
    normal = {
        "id": CONTAINER,
        "labels": {disposable.LABEL_DISPOSABLE: "true", disposable.LABEL_LEASE: lease},
        "restart_policy": "no",
        "publish_all": False,
        "port_bindings": {},
        "network_mode": "bridge",
        "networks": ["bridge"],
        "mounts": [],
    }
    return {**normal, **changes}


class Leases(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.folder = pathlib.Path(directory.name) / "leases"

    def lease(self, *containers, seconds=600, process=None):
        identifier = disposable.take(seconds, process or os.getpid(), self.folder)
        disposable.add(identifier, containers or [CONTAINER], self.folder)
        return identifier

    def covered(self, container):
        return disposable.lease_covering(container, self.folder) is not None


class ProofTest(Leases):
    def test_a_registered_labelled_container_of_a_living_process_is_disposable(self):
        identifier = self.lease()
        self.assertEqual(disposable.lease_covering(facts(identifier), self.folder), identifier)

    def test_a_loopback_port_and_an_anonymous_volume_are_allowed(self):
        identifier = self.lease()
        self.assertTrue(self.covered(facts(
            identifier,
            port_bindings={"5432/tcp": [{"HostIp": "127.0.0.1", "HostPort": "0"}]},
            mounts=[{"Type": "volume", "Name": "a" * 64}, {"Type": "tmpfs"}, {"Type": "bind", "RW": False}],
        )))

    def test_each_missing_label_makes_it_a_service(self):
        identifier = self.lease()
        for labels in (
            {},
            {disposable.LABEL_LEASE: identifier},
            {disposable.LABEL_DISPOSABLE: "true"},
            {disposable.LABEL_DISPOSABLE: "yes", disposable.LABEL_LEASE: identifier},
        ):
            self.assertFalse(self.covered(facts(identifier, labels=labels)), labels)

    def test_a_label_without_its_lease_proves_nothing(self):
        for lease in ("0" * 16, "../../etc/passwd", ""):
            self.assertFalse(self.covered(facts(lease)), lease)

    def test_a_lease_for_another_container_does_not_cover(self):
        identifier = self.lease(OTHER)
        self.assertFalse(self.covered(facts(identifier)))

    def test_only_full_container_identifiers_can_be_registered(self):
        identifier = disposable.take(600, os.getpid(), self.folder)
        for name in ("database", CONTAINER[:12]):
            with self.assertRaises(ValueError):
                disposable.add(identifier, [name], self.folder)

    def test_an_expired_lease_does_not_cover(self):
        identifier = self.lease(seconds=600)
        with mock.patch.object(disposable.time, "time", return_value=disposable.time.time() + 601):
            self.assertFalse(self.covered(facts(identifier)))

    def test_a_lease_cannot_last_longer_than_a_day(self):
        with self.assertRaises(ValueError):
            disposable.take(disposable.MAXIMUM_SECONDS + 1, os.getpid(), self.folder)

    def test_a_lease_of_a_process_that_ended_does_not_cover(self):
        process = subprocess.Popen(["sleep", "30"])
        identifier = self.lease(process=process.pid)
        self.assertTrue(self.covered(facts(identifier)))
        process.kill()
        process.wait()
        self.assertFalse(self.covered(facts(identifier)))

    def test_a_reused_process_number_does_not_cover(self):
        identifier = self.lease()
        with mock.patch.object(disposable, "started_at", return_value=1):
            self.assertFalse(self.covered(facts(identifier)))

    def test_a_lease_is_not_given_for_a_process_of_the_system_or_of_another_account(self):
        with self.assertRaises(ValueError):
            disposable.take(600, 1, self.folder)
        with mock.patch.object(disposable.os, "getuid", return_value=os.getuid() + 1):
            with self.assertRaises(ValueError):
                disposable.take(600, os.getpid(), self.folder)

    def test_a_lease_or_folder_that_others_can_write_does_not_cover(self):
        identifier = self.lease()
        for path, private, open_ in (
            (self.folder, 0o700, 0o770),
            (self.folder / f"{identifier}.json", 0o600, 0o602),
        ):
            path.chmod(open_)
            self.assertFalse(self.covered(facts(identifier)), path)
            path.chmod(private)
        self.assertTrue(self.covered(facts(identifier)))

    def test_a_lease_that_is_a_link_or_unreadable_text_does_not_cover(self):
        identifier = self.lease()
        path = self.folder / f"{identifier}.json"
        moved = self.folder / "elsewhere"
        path.rename(moved)
        path.symlink_to(moved)
        self.assertFalse(self.covered(facts(identifier)))
        path.unlink()
        path.write_text("{")
        path.chmod(0o600)
        self.assertFalse(self.covered(facts(identifier)))

    def test_what_is_built_to_stay_is_a_service_whatever_it_declares(self):
        identifier = self.lease()
        for change in (
            {"restart_policy": "unless-stopped"},
            {"restart_policy": "always"},
            {"publish_all": True},
            {"port_bindings": {"80/tcp": [{"HostIp": "", "HostPort": "80"}]}},
            {"port_bindings": {"80/tcp": [{"HostIp": "0.0.0.0", "HostPort": "80"}]}},
            {"network_mode": "host"},
            {"mounts": [{"Type": "volume", "Name": "database-data"}]},
            {"mounts": [{"Type": "bind", "Source": "/srv/database", "RW": True}]},
            {"network_mode": "container:" + OTHER, "networks": []},
            {"network_mode": "lan", "networks": ["lan"]},
        ):
            self.assertFalse(self.covered(facts(identifier, **change)), change)

    def test_an_ended_lease_does_not_cover(self):
        identifier = self.lease()
        disposable.end(identifier, self.folder)
        self.assertFalse(self.covered(facts(identifier)))


class WatchdogTest(unittest.TestCase):
    def problem(self, containers, lease):
        services = {CONTAINER: {"name": "test-database", "was_unhealthy": False, "lease": lease}}
        self.noted = []
        with mock.patch.object(limited, "running_containers", lambda: containers):
            first = limited.problem_of(services, self.noted.append)
            second = limited.problem_of(services, self.noted.append)
        self.assertEqual(first, second)
        return first

    def test_a_disposable_container_may_disappear_and_that_is_noted_once(self):
        self.assertIsNone(self.problem({}, "lease"))
        self.assertEqual(self.noted, [{"disposable_container_ended": "test-database", "lease": "lease"}])

    def test_the_same_container_without_a_lease_may_not(self):
        self.assertIn("gone", self.problem({}, None))

    def test_a_disposable_container_that_restarts_or_turns_unhealthy_still_stops_work(self):
        for status, expected in (("Up 3 seconds", "restarted"), ("Up 2 hours (unhealthy)", "unhealthy")):
            self.assertIn(expected, self.problem({CONTAINER: ("test-database", status)}, "lease"))

    def test_a_proven_container_gets_its_lease_and_no_other_does(self):
        listing = f"{CONTAINER}|test-database|Up 2 hours|\n{OTHER}|service|Up 2 days (healthy)|"
        with tempfile.TemporaryDirectory() as directory:
            folder = pathlib.Path(directory) / "leases"
            identifier = disposable.take(600, os.getpid(), folder)
            disposable.add(identifier, [CONTAINER], folder)

            def docker(*arguments, **_):
                if arguments[0] == "inspect":
                    return json.dumps(facts(identifier)) + "\n"
                if arguments[0] == "network":
                    return "bridge\n"
                return CONTAINER if "--filter" in arguments else listing

            with mock.patch.object(limited, "docker", docker):
                with mock.patch.object(disposable, "lease_folder", lambda: folder):
                    services = limited.other_services()
        self.assertEqual({key: each["lease"] for key, each in services.items()}, {CONTAINER: identifier, OTHER: None})

    def test_only_declared_containers_are_looked_into_and_a_failure_leaves_them_services(self):
        listing = f"{CONTAINER}|test-database|Up 2 hours|\n{OTHER}|service|Up 2 days (healthy)|"
        asked = []

        def docker(*arguments, **_):
            asked.append(arguments)
            if arguments[0] == "inspect":
                raise OSError("no answer")
            return CONTAINER if "--filter" in arguments else listing

        with mock.patch.object(limited, "docker", docker):
            services = limited.other_services()
        self.assertEqual({each["lease"] for each in services.values()}, {None})
        inspected = [arguments for arguments in asked if arguments[0] == "inspect"]
        self.assertEqual(len(inspected), 1)
        self.assertNotIn(OTHER, inspected[0])


if __name__ == "__main__":
    unittest.main()
