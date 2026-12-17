import unittest
from pathlib import Path

import yaml


ROOT = Path(__file__).resolve().parents[1]


class ComposeSecurityTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with (ROOT / "docker-compose.yml").open() as compose_file:
            cls.compose = yaml.safe_load(compose_file)

    def test_all_published_ports_are_bound_to_loopback(self):
        for service_name, service in self.compose["services"].items():
            for port in service.get("ports", []):
                mapping = port if isinstance(port, str) else port.get("published", "")
                with self.subTest(service=service_name, mapping=mapping):
                    self.assertTrue(str(mapping).startswith("127.0.0.1:"))

    def test_payment_and_notification_are_internal_only(self):
        services = self.compose["services"]
        self.assertNotIn("ports", services["payment-service"])
        self.assertNotIn("ports", services["notification-service"])
        self.assertEqual(
            services["payment-service"]["environment"]["NOTIFICATION_SERVICE_URL"],
            "http://notification-service:8084",
        )

    def test_internal_service_endpoints_receive_the_shared_key(self):
        services = self.compose["services"]
        for service_name in ("order-service", "inventory-service", "payment-service", "notification-service"):
            with self.subTest(service=service_name):
                self.assertIn("SERVICE_API_KEY", services[service_name]["environment"])


if __name__ == "__main__":
    unittest.main()
