import os
import unittest
from unittest.mock import Mock

from fastapi.testclient import TestClient

import main


class RagEndpointTests(unittest.TestCase):
    def setUp(self):
        self.previous_secret = os.environ.get("GENAI_INTERNAL_SECRET")
        os.environ["GENAI_INTERNAL_SECRET"] = "test-internal-secret"
        self.original_client = main.gemini_client

    def tearDown(self):
        main.gemini_client = self.original_client
        if self.previous_secret is None:
            os.environ.pop("GENAI_INTERNAL_SECRET", None)
        else:
            os.environ["GENAI_INTERNAL_SECRET"] = self.previous_secret

    def test_without_gemini_key_uses_existing_mock_response(self):
        main.gemini_client = None

        response = main.rag(
            main.PythonRagRequest(
                sessionId="session-1",
                query="List out all the tasks!",
                userId=1001,
            ),
            x_internal_key="test-internal-secret",
        )

        self.assertIn("all five synthetic demo tasks", response.answer)
        self.assertIn("TASK-101", response.answer)
        self.assertIn("TASK-105", response.answer)
        self.assertEqual(len(response.citations), 5)
        self.assertGreater(response.tokensUsed, 0)

    def test_http_endpoint_lists_all_sample_tasks(self):
        main.gemini_client = None

        response = TestClient(main.app).post(
            "/ai/rag",
            headers={"X-Internal-Key": "test-internal-secret"},
            json={
                "sessionId": "session-http",
                "query": "List out all the tasks!",
                "userId": 1001,
            },
        )

        self.assertEqual(response.status_code, 200)
        body = response.json()
        self.assertIn("TASK-101", body["answer"])
        self.assertIn("TASK-105", body["answer"])
        self.assertEqual(len(body["citations"]), 5)

    def test_gemini_response_uses_sample_data_and_real_usage(self):
        interaction = Mock()
        interaction.output_text = "Break the project into smaller next steps."
        interaction.usage.total_tokens = 37
        client = Mock()
        client.interactions.create.return_value = interaction
        main.gemini_client = client

        response = main.rag(
            main.PythonRagRequest(
                sessionId="session-2",
                query="How should I plan this project?",
                userId=1002,
            ),
            x_internal_key="test-internal-secret",
        )

        self.assertEqual(response.answer, interaction.output_text)
        self.assertEqual(response.tokensUsed, 37)
        self.assertEqual(len(response.citations), 5)
        client.interactions.create.assert_called_once()
        call_args = client.interactions.create.call_args.kwargs
        self.assertFalse(call_args["store"])
        self.assertIn("How should I plan this project?", call_args["input"])
        self.assertIn("TASK-101", call_args["input"])
        self.assertNotIn("session-2", call_args["input"])
        self.assertNotIn("1002", call_args["input"])

    def test_invalid_internal_secret_still_fails_before_generation(self):
        client = Mock()
        main.gemini_client = client

        with self.assertRaises(main.HTTPException) as raised:
            main.rag(
                main.PythonRagRequest(
                    sessionId="session-3",
                    query="What should I do?",
                    userId=1003,
                ),
                x_internal_key="incorrect",
            )

        self.assertEqual(raised.exception.status_code, 403)
        client.interactions.create.assert_not_called()


if __name__ == "__main__":
    unittest.main()
