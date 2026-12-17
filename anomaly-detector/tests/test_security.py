import os
import time
import unittest

os.environ["JWT_SECRET"] = "anomaly-test-jwt-secret-0123456789abcdef"
os.environ["SERVICE_API_KEY"] = "anomaly-test-service-key-0123456789"

import jwt
from fastapi import HTTPException

from app import security


class ReaderAuthorizationTests(unittest.TestCase):
    def token(self, role="VIEWER"):
        now = int(time.time())
        return jwt.encode(
            {
                "sub": "tester",
                "role": role,
                "iss": security.JWT_ISSUER,
                "iat": now,
                "exp": now + 60,
            },
            security.JWT_SECRET,
            algorithm=security.JWT_ALGORITHM,
        )

    def test_valid_viewer_session_can_read(self):
        result = security.require_reader(session=self.token(), x_service_key=None)
        self.assertEqual(result, {"username": "tester", "role": "VIEWER"})

    def test_valid_service_key_can_read_without_session(self):
        result = security.require_reader(session=None, x_service_key=security.SERVICE_API_KEY)
        self.assertEqual(result, {"username": "service", "role": "SERVICE"})

    def test_invalid_key_and_missing_session_are_rejected(self):
        with self.assertRaises(HTTPException) as raised:
            security.require_reader(session=None, x_service_key="wrong")
        self.assertEqual(raised.exception.status_code, 401)

    def test_unknown_role_is_rejected(self):
        with self.assertRaises(HTTPException) as raised:
            security.require_reader(session=self.token("SERVICE"), x_service_key=None)
        self.assertEqual(raised.exception.status_code, 403)


if __name__ == "__main__":
    unittest.main()
