"""Checks the guards of limited.py without starting a container: python3 scripts/limited_test.py"""
import pathlib
import tempfile
import threading
import unittest
from unittest import mock

import limited

SERVICE = {"id1": {"name": "service", "was_unhealthy": False}}


def host(**changes):
    normal = {
        "available_memory": 20 * limited.GIB, "free_disk": 80 * limited.GIB, "load": 5.0, "swap_pages": 0,
        "processors": {number: [10, 0, 0, 90, 0, 0, 0, 0] for number in range(20)},
    }
    return {**normal, **changes}


class OtherServicesTest(unittest.TestCase):
    def problem_when_running(self, containers):
        with mock.patch.object(limited, "running_containers", lambda: containers):
            return limited.problem_of(SERVICE)

    def test_healthy_service_is_no_problem(self):
        self.assertIsNone(self.problem_when_running({"id1": ("service", "Up 4 days (healthy)")}))

    def test_restart_stops_the_workload(self):
        for status in ("Up Less than a second", "Up 1 second", "Up 12 seconds (health: starting)"):
            self.assertIn("restarted", self.problem_when_running({"id1": ("service", status)}))

    def test_failed_health_check_stops_the_workload(self):
        self.assertIn("unhealthy", self.problem_when_running({"id1": ("service", "Up 4 days (unhealthy)")}))

    def test_service_that_is_gone_stops_the_workload(self):
        self.assertIn("gone", self.problem_when_running({}))

    def test_deployment_of_a_new_container_is_no_problem(self):
        self.assertIsNone(self.problem_when_running({"id2": ("service", "Up 3 seconds")}))


class LimitsTest(unittest.TestCase):
    def test_little_memory_or_disk_stops_the_workload(self):
        self.assertIsNone(limited.immediate_problem(host()))
        self.assertIn("memory", limited.immediate_problem(host(available_memory=4 * limited.GIB)))
        self.assertIn("disk", limited.immediate_problem(host(free_disk=10 * limited.GIB)))

    def test_only_a_lasting_high_load_stops_the_workload(self):
        counts = {}
        high = {"load": 300, "other_processors_used": 0, "swap_pages_per_second": 0}
        for _ in range(limited.SAMPLES_BEFORE_STOPPING - 1):
            self.assertIsNone(limited.lasting_problem(high, counts))
        self.assertIn("load", limited.lasting_problem(high, counts))

    def test_nothing_starts_without_room(self):
        with mock.patch.object(limited, "read_host", lambda: host(available_memory=11 * limited.GIB)):
            with self.assertRaises(SystemExit):
                limited.require_room_for(limited.MEMORY["gradle"])

    def test_own_processors_do_not_count_as_used_by_others(self):
        later = host(processors={
            number: [110, 0, 0, 90, 0, 0, 0, 0] if number in range(16, 20) else [10, 0, 0, 190, 0, 0, 0, 0]
            for number in range(20)
        })
        self.assertEqual(limited.use_of_other_processors(host(), later), 0)


class WatchdogTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        state = pathlib.Path(directory.name)
        for name, value in {"STATE": state, "TRIP_REPORT": state / "report", "SAMPLE_SECONDS": 0.01}.items():
            patch = mock.patch.object(limited, name, value)
            patch.start()
            self.addCleanup(patch.stop)

    def test_a_watchdog_that_cannot_see_stops_the_workload_and_blocks_the_next(self):
        with mock.patch.object(limited, "running_containers", side_effect=OSError), \
                mock.patch.object(limited, "own_memory", lambda: 0):
            self.assertIn("could not read", limited.watch_host(SERVICE, threading.Event(), "test"))
        with self.assertRaises(SystemExit), limited.only_workload():
            pass

    def test_two_workloads_cannot_run_together(self):
        with limited.only_workload(), self.assertRaises(SystemExit), limited.only_workload():
            pass


if __name__ == "__main__":
    unittest.main()
