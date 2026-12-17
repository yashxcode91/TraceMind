import os
import tempfile
import unittest
from unittest.mock import patch

os.environ["JWT_SECRET"] = "rca-test-jwt-secret-0123456789abcdef"
os.environ["SERVICE_API_KEY"] = "rca-test-service-key-0123456789ab"
os.environ["ADMIN_USERNAME"] = "admin"
os.environ["ADMIN_PASSWORD"] = "test-password-123"

from fastapi import HTTPException

from app import config, security, trigger, users_db


class UserDatabaseTests(unittest.TestCase):
    def setUp(self):
        self.tempdir = tempfile.TemporaryDirectory()
        self.original_db_path = config.USERS_DB_PATH
        config.USERS_DB_PATH = os.path.join(self.tempdir.name, "users.db")
        users_db.init_db()

    def tearDown(self):
        config.USERS_DB_PATH = self.original_db_path
        self.tempdir.cleanup()

    def test_seeded_admin_can_be_loaded_and_verified(self):
        self.assertEqual(config.ADMIN_USERNAME, "admin")
        admin = users_db.get_user("admin")
        self.assertEqual(admin["role"], "ADMIN")
        self.assertTrue(users_db.verify_password("test-password-123", admin["password_hash"]))

    def test_user_creation_enforces_identifier_password_and_role_rules(self):
        created = users_db.create_user("engineer.1", "safe-password", "ENGINEER")
        self.assertEqual(created["role"], "ENGINEER")
        self.assertTrue(users_db.verify_password("safe-password", users_db.get_user("engineer.1")["password_hash"]))

        for username, password, role in (
            ("bad name", "safe-password", "VIEWER"),
            ("valid-user", "short", "VIEWER"),
            ("valid-user", "safe-password", "ROOT"),
            ("x" * 65, "safe-password", "VIEWER"),
        ):
            with self.subTest(username=username, role=role):
                with self.assertRaises(users_db.UserError):
                    users_db.create_user(username, password, role)

    def test_last_admin_cannot_be_demoted(self):
        with self.assertRaises(users_db.UserError):
            users_db.set_role("admin", "VIEWER")


class AuthorizationTests(unittest.TestCase):
    def test_capability_dependency_rejects_viewer_admin_action(self):
        dependency = security.require("manageUsers")
        with self.assertRaises(HTTPException) as raised:
            dependency({"username": "viewer", "role": "VIEWER"})
        self.assertEqual(raised.exception.status_code, 403)

    def test_capability_dependency_allows_admin_action(self):
        dependency = security.require("manageUsers")
        result = dependency({"username": "admin", "role": "ADMIN"})
        self.assertEqual(result["role"], "ADMIN")

    def test_login_limiter_blocks_after_limit_and_can_reset(self):
        limiter = security.LoginRateLimiter(attempts=2, window_seconds=30)
        limiter.record_failure("client|name")
        limiter.record_failure("client|name")
        self.assertGreater(limiter.check("client|name"), 0)
        limiter.reset("client|name")
        self.assertEqual(limiter.check("client|name"), 0)


class TriggerInputTests(unittest.TestCase):
    @patch("app.trigger.requests.post")
    def test_trigger_sanitizes_legacy_usernames_for_order_customer_id(self, post):
        response = post.return_value
        response.status_code = 200
        response.json.return_value = {"status": "COMPLETED", "traceId": "trace"}

        result = trigger.place_test_order("normal", "legacy user/name")

        sent_payload = post.call_args.kwargs["json"]
        self.assertEqual(sent_payload["customerId"], "dashboard-legacy_user_name")
        self.assertEqual(result["status"], "COMPLETED")


if __name__ == "__main__":
    unittest.main()
