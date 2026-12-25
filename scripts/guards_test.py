"""Checks the stops, the acknowledgement and the locks: python3 scripts/guards_test.py

Nothing here starts a container or loads the machine. Docker is replaced by a list, the watchdog is given made-up
readings, and the processes that are started only sleep. State and lock are in temporary folders.
"""
import fcntl
import os
import pathlib
import signal
import subprocess
import sys
import tempfile
import textwrap
import threading
import time
import unittest
from unittest import mock

import limited
import shared_lock
import watchdog_incidents

SCRIPTS = pathlib.Path(__file__).resolve().parent


class Temporary(unittest.TestCase):
    """A state folder and a lock of its own, and a machine without containers."""

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.folder = pathlib.Path(directory.name)
        self.state = self.folder / "state"
        self.state.mkdir()
        self.lock = self.folder / "shared" / "lock"
        self.containers = []
        self.replace(limited, "STATE", self.state)
        self.replace(limited, "RECORDS", self.state)
        self.replace(limited, "EARLIER_MARKER", self.state / "STOPPED-read-me.json")
        self.replace(limited, "labelled_containers", lambda: list(self.containers))
        self.replace(limited, "running_container_names", lambda: [name for name, _ in self.containers])
        self.replace(limited, "unit_is_active", lambda unit: False)
        self.replace(watchdog_incidents, "OWNER_ACKNOWLEDGEMENTS", self.folder / "only-root")
        environment = mock.patch.dict(os.environ, {"DEV_WORKLOAD_LOCK": str(self.lock), "DEV_WORKLOAD_WAIT": "0"})
        environment.start()
        self.addCleanup(environment.stop)

    def replace(self, module, name, value):
        patch = mock.patch.object(module, name, value)
        patch.start()
        self.addCleanup(patch.stop)

    def stop(self, reason="little memory available"):
        return watchdog_incidents.record(self.state, reason, [{"available_memory_gib": 3.8}])

    def acknowledge(self, identifier, typed=None, terminal=True):
        watchdog_incidents.acknowledge(
            self.state, identifier, ask=lambda _: identifier if typed is None else typed, is_terminal=lambda: terminal
        )

    def refusal(self):
        """The status with which a new workload is refused, or None when it may start."""
        with mock.patch("sys.stderr"):
            try:
                with limited.only_workload("test"):
                    return None
            except SystemExit as exit_:
                return exit_.code


class StopTest(Temporary):
    def test_a_stop_refuses_every_later_workload(self):
        self.assertIsNone(self.refusal())
        self.stop()
        self.assertEqual(self.refusal(), limited.BLOCKED)
        self.assertEqual(self.refusal(), limited.BLOCKED, "asking again, later, changes nothing")

    def test_the_watchdog_records_the_stop_that_blocks(self):
        readings = {"available_memory": 4 * limited.GIB, "free_disk": 80 * limited.GIB, "load": 5.0, "swap_pages": 0,
                    "processors": {}}
        self.replace(limited, "SAMPLE_SECONDS", 0.01)
        self.replace(limited, "read_host", lambda: readings)
        self.replace(limited, "own_memory", lambda: 0)
        self.replace(limited, "problem_of", lambda services: None)

        reason = limited.watch_host({}, threading.Event(), "synthetic")

        self.assertIn("memory", reason)
        self.assertEqual(len(watchdog_incidents.unacknowledged(self.state)), 1)
        readings["available_memory"] = 25 * limited.GIB
        self.assertEqual(self.refusal(), limited.BLOCKED, "a machine that has recovered does not allow more")

    def test_wrong_acknowledgements_leave_the_stop_in_place(self):
        identifier = self.stop()
        attempts = [
            dict(identifier="20000101T000000-000000"),
            dict(identifier=identifier, typed="yes"),
            dict(identifier=identifier, typed=""),
            dict(identifier=identifier, terminal=False),
        ]
        for attempt in attempts:
            with self.subTest(attempt), mock.patch("builtins.print"), self.assertRaises(SystemExit):
                self.acknowledge(**attempt)
        self.assertEqual(self.refusal(), limited.BLOCKED)

    def test_the_command_refuses_without_a_terminal(self):
        environment = {**os.environ, "HOME": str(self.folder)}
        state = self.folder / ".local" / "state" / "pihole-control-dev"
        state.mkdir(parents=True)
        identifier = watchdog_incidents.record(state, "test", [])

        result = subprocess.run(
            [sys.executable, str(SCRIPTS / "limited.py"), "acknowledge", identifier],
            env=environment, input=identifier + "\n", capture_output=True, text=True,
        )

        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(watchdog_incidents.unacknowledged(state), [identifier])

    def test_the_owner_allows_work_again_and_the_record_stays(self):
        identifier = self.stop()
        record = self.state / "incidents" / f"{identifier}.json"
        before = record.read_bytes()

        with mock.patch("builtins.print"):
            self.acknowledge(identifier)

        self.assertIsNone(self.refusal())
        self.assertEqual(record.read_bytes(), before)
        self.assertEqual(record.stat().st_mode & 0o222, 0, "the record is read-only")

    def test_each_stop_needs_its_own_acknowledgement_and_the_history_stays(self):
        first, second = self.stop("one"), self.stop("two")
        with mock.patch("builtins.print"):
            self.acknowledge(first)
        self.assertEqual(watchdog_incidents.unacknowledged(self.state), [second])
        with mock.patch("builtins.print"):
            self.acknowledge(second)
        self.assertEqual(len(list((self.state / "incidents").iterdir())), 2)
        self.assertEqual(len((self.state / "incidents.jsonl").read_text().splitlines()), 2)

    def test_removing_or_changing_a_record_does_not_allow_work(self):
        removed, changed = self.stop("one"), self.stop("two")
        (self.state / "incidents" / f"{removed}.json").unlink()
        record = self.state / "incidents" / f"{changed}.json"
        record.chmod(0o600)
        record.write_text("{}")

        self.assertEqual(sorted(watchdog_incidents.unacknowledged(self.state)), sorted([removed, changed]))
        self.assertIn("missing", watchdog_incidents.describe(self.state, removed))
        self.assertIn("the record was changed", watchdog_incidents.describe(self.state, changed))

    def test_a_damaged_ledger_blocks(self):
        (self.state / "incidents.jsonl").write_text("half a li")
        self.assertEqual(self.refusal(), limited.BLOCKED)

    def test_an_acknowledgement_of_something_else_does_not_count(self):
        identifier = self.stop()
        directory = self.state / "acknowledgements"
        directory.mkdir()
        for content in ("", "{}", "[]", f'{{"incident": "{identifier}", "sha256": "0"}}'):
            (directory / f"{identifier}.json").write_text(content)
            self.assertEqual(self.refusal(), limited.BLOCKED, content)

    def test_where_only_root_acknowledges_other_acknowledgements_do_not_count(self):
        identifier = self.stop()
        with mock.patch("builtins.print"):
            self.acknowledge(identifier)
        watchdog_incidents.OWNER_ACKNOWLEDGEMENTS.mkdir()
        self.assertEqual(self.refusal(), limited.BLOCKED)
        # A file made by anybody but root, in a folder that is not root's, is not enough.
        (watchdog_incidents.OWNER_ACKNOWLEDGEMENTS / identifier).touch()
        self.assertEqual(self.refusal(), None if os.getuid() == 0 else limited.BLOCKED)

    def test_the_marker_of_the_earlier_script_still_blocks_and_is_kept(self):
        marker = self.state / "STOPPED-read-me.json"
        marker.write_text('{"reason": "old", "last_samples": []}')

        self.assertEqual(self.refusal(), limited.BLOCKED)
        with mock.patch("builtins.print"):
            self.acknowledge(watchdog_incidents.unacknowledged(self.state)[0])

        self.assertIsNone(self.refusal())
        self.assertTrue(marker.exists())

    def test_a_new_marker_of_the_earlier_script_blocks_again(self):
        marker = self.state / "STOPPED-read-me.json"
        for reason in ("first", "second"):
            marker.write_text(f'{{"reason": "{reason}", "last_samples": []}}')
            self.assertEqual(self.refusal(), limited.BLOCKED, reason)
            with mock.patch("builtins.print"):
                self.acknowledge(watchdog_incidents.unacknowledged(self.state)[0])


class SharedLockTest(Temporary):
    def hold_elsewhere(self):
        """Another program that holds the shared lock until it is killed."""
        program = textwrap.dedent(f"""
            import sys, time
            sys.path.insert(0, {str(SCRIPTS)!r})
            import shared_lock
            with shared_lock.held("another-project", "a long build", lambda: []):
                print("held", flush=True)
                time.sleep(60)
        """)
        process = subprocess.Popen([sys.executable, "-c", program], stdout=subprocess.PIPE, text=True)
        self.addCleanup(process.stdout.close)
        self.addCleanup(process.wait)
        self.addCleanup(process.kill)
        self.assertEqual(process.stdout.readline(), "held\n")
        return process

    def test_a_taken_lock_refuses_and_says_who_has_it(self):
        self.hold_elsewhere()
        with mock.patch("sys.stderr") as errors:
            with self.assertRaises(SystemExit) as refused, limited.only_workload("test"):
                pass
        self.assertEqual(refused.exception.code, shared_lock.TAKEN)
        self.assertIn("another-project", "".join(str(call) for call in errors.write.call_args_list))

    def test_a_killed_holder_releases_the_lock_and_its_text_is_ignored(self):
        holder = self.hold_elsewhere()
        holder.kill()
        holder.wait()
        self.assertIn("another-project", self.lock.read_text())
        self.assertIsNone(self.refusal())

    def test_who_wants_to_wait_gets_the_lock_when_it_is_free(self):
        holder = self.hold_elsewhere()
        threading.Timer(0.3, holder.kill).start()
        self.replace(shared_lock, "SECONDS_BETWEEN_TRIES", 0.05)
        with shared_lock.held("pihole-control", "test", lambda: [], wait_seconds=20):
            self.assertIsNotNone(holder.wait())

    def test_containers_of_another_project_mean_taken_and_are_left_alone(self):
        self.containers = [("their-database", "another-project")]
        self.assertEqual(self.refusal(), shared_lock.TAKEN)
        self.containers = [("pihole-control-dev-a", "pihole-control")]
        self.assertIsNone(self.refusal(), "the own lab is not in the way")

    def test_a_lock_file_that_cannot_be_opened_refuses(self):
        self.lock.parent.mkdir()
        self.lock.mkdir()
        self.assertEqual(self.refusal(), shared_lock.TAKEN)

    def test_child_processes_do_not_keep_the_lock(self):
        with shared_lock.held("pihole-control", "test", lambda: []):
            child = subprocess.Popen(["sleep", "30"], close_fds=False)
        self.addCleanup(child.wait)
        self.addCleanup(child.kill)
        self.assertIsNone(self.refusal())

    def test_the_folder_of_the_lock_is_private_and_the_file_stays(self):
        self.assertIsNone(self.refusal())
        self.assertEqual(self.lock.parent.stat().st_mode & 0o777, 0o700)
        self.assertTrue(self.lock.exists())


class LeftoverTest(Temporary):
    def test_a_build_left_behind_by_a_killed_launcher_refuses_the_next(self):
        self.containers = [(limited.GRADLE_CONTAINER, "pihole-control")]
        self.assertEqual(self.refusal(), shared_lock.TAKEN)

    def test_processes_left_behind_refuse_the_next(self):
        self.replace(limited, "unit_is_active", lambda unit: True)
        self.assertEqual(self.refusal(), shared_lock.TAKEN)


def is_running(process_id):
    try:
        status = pathlib.Path(f"/proc/{process_id}/stat").read_text()
    except FileNotFoundError:
        return False
    return status.rsplit(")", 1)[1].split()[0] != "Z"


def has_user_manager():
    return subprocess.run(["systemctl", "--user", "show-environment"], capture_output=True).returncode == 0


@unittest.skipUnless(has_user_manager(), "needs systemd for the user")
class ScopeTest(unittest.TestCase):
    """The watched command runs in a systemd scope. A process that leaves the process group stays in it."""

    UNIT = f"pihole-control-guards-test-{os.getpid()}.scope"

    def test_a_process_that_left_the_group_is_ended_too(self):
        self.addCleanup(subprocess.run, ["systemctl", "--user", "stop", self.UNIT], capture_output=True)
        command = [
            "systemd-run", "--user", "--scope", "--quiet", "--collect", f"--unit={self.UNIT}", "--",
            "sh", "-c", "setsid sleep 60 </dev/null >/dev/null 2>&1 &",
        ]
        ignore = mock.patch.object(limited, "watch_host", lambda *_: None)
        with ignore, mock.patch.object(limited, "other_services", dict):
            with mock.patch.object(limited, "SECONDS_TO_END_BEFORE_KILLING", 2):
                for attempt in range(2):  # the name is free again afterwards
                    self.assertEqual(limited.run_with_watchdog(command, "test", unit=self.UNIT), 0, attempt)
                    self.assertFalse(limited.unit_is_active(self.UNIT))


class ProcessTest(Temporary):
    """A workload that starts a child of its own, which ignores the request to end."""

    def setUp(self):
        super().setUp()
        self.stopped_containers = []
        self.replace(limited, "stop_own_containers", lambda: self.stopped_containers.append(True))
        self.replace(limited, "other_services", lambda: {})
        self.replace(limited, "SECONDS_TO_END_BEFORE_KILLING", 0.5)
        self.ids = self.folder / "ids"
        self.command = ["sh", "-c", f"(trap '' TERM; exec sleep 60) & echo $$ $! > {self.ids}; wait"]

    def started(self):
        deadline = time.monotonic() + 10
        while not (self.ids.exists() and self.ids.read_text().endswith("\n")):
            self.assertLess(time.monotonic(), deadline)
            time.sleep(0.02)
        return [int(number) for number in self.ids.read_text().split()]

    def test_a_watchdog_stop_ends_the_workload_with_its_children_and_containers(self):
        def stops_at_once(services, finished, title):
            self.started()
            return "synthetic"

        self.replace(limited, "watch_host", stops_at_once)
        with mock.patch("sys.stderr"):
            status = limited.run_with_watchdog(self.command, "test")

        self.assertEqual(status, limited.BLOCKED)
        self.assertEqual([each for each in self.started() if is_running(each)], [])
        self.assertTrue(self.stopped_containers)

    def test_a_child_left_behind_by_a_finished_workload_is_ended(self):
        self.replace(limited, "watch_host", lambda *_: None)
        command = ["sh", "-c", f"sleep 60 & echo $$ $! > {self.ids}"]

        self.assertEqual(limited.run_with_watchdog(command, "test"), 0)

        self.assertEqual([each for each in self.started() if is_running(each)], [])
        self.assertFalse(self.stopped_containers, "a finished command does not take the lab down")

    def test_ending_the_launcher_ends_the_workload_before_the_lock_is_free(self):
        program = textwrap.dedent(f"""
            import pathlib, sys
            sys.path.insert(0, {str(SCRIPTS)!r})
            import limited
            limited.STATE = limited.RECORDS = pathlib.Path({str(self.state)!r})
            limited.EARLIER_MARKER = limited.STATE / "none"
            limited.labelled_containers = lambda: []
            limited.running_container_names = lambda: []
            limited.unit_is_active = lambda unit: False
            limited.other_services = lambda: {{}}
            limited.watch_host = lambda *_: None
            limited.stop_own_containers = lambda: pathlib.Path({str(self.folder / "stopped")!r}).touch()
            limited.SECONDS_TO_END_BEFORE_KILLING = 0.5
            with limited.only_workload("test"), limited.stopping_on_signals():
                limited.run_with_watchdog({self.command!r}, "test")
        """)
        for number in (signal.SIGTERM, signal.SIGINT, signal.SIGHUP):
            with self.subTest(number.name):
                self.ids.unlink(missing_ok=True)
                launcher = subprocess.Popen([sys.executable, "-c", program])
                workload = self.started()
                launcher.send_signal(number)
                self.assertEqual(launcher.wait(timeout=20), 128 + number)
                self.assertEqual([each for each in workload if is_running(each)], [])
                self.assertTrue((self.folder / "stopped").exists())
                self.assertIsNone(self.refusal())


if __name__ == "__main__":
    unittest.main()
