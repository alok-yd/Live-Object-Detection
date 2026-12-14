import unittest

from fastapi.testclient import TestClient

from backend.app.main import app

client = TestClient(app)


class WebApiTests(unittest.TestCase):
    def test_health_reports_web_application(self):
        response = client.get("/health")
        self.assertEqual(response.status_code, 200)
        payload = response.json()
        self.assertEqual(payload["status"], "ok")
        self.assertEqual(payload["app_mode"], "web")
        self.assertTrue(payload["web_ready"])
        self.assertEqual(payload["video_processing"], "browser")
        self.assertEqual(response.headers["x-content-type-options"], "nosniff")

    def test_homepage_is_served(self):
        response = client.get("/")
        self.assertEqual(response.status_code, 200)
        self.assertIn("Object Detection Machine - a vision guide", response.text)
        self.assertIn("Start camera", response.text)
        self.assertEqual(response.headers["cache-control"], "no-cache, no-store, must-revalidate")
        self.assertNotIn("<strong>VisionGuide</strong>", response.text)

    def test_manifest_uses_requested_application_name(self):
        response = client.get("/manifest.webmanifest")
        self.assertEqual(response.status_code, 200)
        self.assertIn('"name": "Object Detection Machine - a vision guide"', response.text)
        self.assertIn('"short_name": "Object Detection Machine - a vision guide"', response.text)

    def test_service_worker_uses_new_cache_version(self):
        response = client.get("/sw.js")
        self.assertEqual(response.status_code, 200)
        self.assertIn("object-detection-machine-web-v2", response.text)

    def test_static_javascript_is_served(self):
        response = client.get("/app.js")
        self.assertEqual(response.status_code, 200)
        self.assertIn("detectForVideo", response.text)

    def test_describe_requires_scene_context(self):
        response = client.post("/v1/describe", json={"scene_context": ""})
        self.assertEqual(response.status_code, 422)

    def test_describe_rejects_oversized_context(self):
        response = client.post("/v1/describe", json={"scene_context": "x" * 6001})
        self.assertEqual(response.status_code, 422)

    def test_describe_rejects_unsupported_language(self):
        response = client.post("/v1/describe", json={"scene_context": "{}", "language": "fr"})
        self.assertEqual(response.status_code, 422)


if __name__ == "__main__":
    unittest.main()
