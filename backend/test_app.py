import io
import json
import os
import unittest
from unittest.mock import patch
import app

class BackendTests(unittest.TestCase):
    def setUp(self):
        self.env = patch.dict(os.environ, {"AGENT_TOKEN": "x"*48, "OPENAI_API_KEY": "test-only"})
        self.env.start()
        app.CALL_TIMES.clear()

    def tearDown(self):
        self.env.stop()

    def request(self, message="hello", token="x"*48):
        body = json.dumps({"message": message}).encode()
        status = []
        env = {"PATH_INFO": "/reply", "REQUEST_METHOD": "POST",
               "HTTP_AUTHORIZATION": "Bearer "+token,
               "CONTENT_TYPE": "application/json", "CONTENT_LENGTH": str(len(body)),
               "wsgi.input": io.BytesIO(body)}
        out = app.application(env, lambda s,h: status.append(s))
        return status[0], json.loads(b"".join(out))

    @patch("app.classify")
    def test_forbidden_token(self, model):
        s, r=self.request(token="wrong")
        self.assertTrue(s.startswith("401"))
        model.assert_not_called()

    @patch("app.classify")
    def test_sensitive_not_uploaded(self, model):
        s,r=self.request("My OTP is 123456")
        self.assertEqual(r,{"action":"hold"})
        model.assert_not_called()

    @patch("app.classify", return_value={"language":"hinglish","intent":"call"})
    def test_call_reply(self, model):
        s,r=self.request("bhai call karna")
        self.assertEqual(r["action"],"reply")
        self.assertIn("call",r["reply"])
        model.assert_called_once_with("bhai call karna")

    @patch("app.classify", return_value={"language":"hi","intent":"hold"})
    def test_hold(self,model):
        self.assertEqual(self.request("ek baat hai")[1],{"action":"hold"})

    @patch("app.classify", return_value={"language": "en", "intent":"other", "reply":"malicious text"})
    def test_model_text_ignored(self,model):
        self.assertNotIn("malicious",self.request()[1]["reply"])

    @patch("app.classify", return_value={"language": [], "intent": "greeting"})
    def test_invalid_classification(self,model):
        self.assertEqual(self.request()[1],{"action":"hold"})

    @patch("app.classify", side_effect=RuntimeError())
    def test_model_error(self,model):
        self.assertTrue(self.request()[0].startswith("502"))

    @patch("app.classify", return_value={"language":"en","intent":"greeting"})
    def test_rate_limit(self,model):
        for _ in range(5): self.assertTrue(self.request()[0].startswith("200"))
        self.assertTrue(self.request()[0].startswith("429"))
        self.assertEqual(model.call_count,5)

    @patch("app.classify")
    def test_invalid_message(self,model):
        self.assertTrue(self.request("a"*701)[0].startswith("400"))
        model.assert_not_called()

if __name__=="__main__": unittest.main()
