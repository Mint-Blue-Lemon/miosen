import base64
import contextlib
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import nacos_config as tool


class FakeNacos:
    def __init__(self, configs=None):
        self.configs = dict(configs or {})
        self.writes = []

    def request(self, method, path, params=None, **kwargs):
        if path.endswith("/namespace/list"):
            return [{"namespace": "core-test"}]
        name = params["dataId"]
        if path.endswith("/config/list"):
            return {"pageItems": [{"dataId": name, "groupName": "CORE"}] if name in self.configs else []}
        if method == "GET":
            return {"content": self.configs[name]}
        checksum = kwargs.get("cas_md5")
        if name in self.configs and checksum != tool.hashlib.md5(self.configs[name].encode()).hexdigest():
            return False
        self.writes.append((name, checksum))
        self.configs[name] = params["content"]
        return True


class NacosConfigTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.directory = Path(self.temp.name)
        self.values = {"CORE_DB_PASSWORD": '特殊:"\\\n$ password',
                       "CORE_JWT_SECRET": base64.b64encode(b"a" * 32).decode()}
        output = contextlib.redirect_stdout(io.StringIO())
        output.__enter__()
        self.addCleanup(output.__exit__, None, None, None)

    def test_render_escapes_password_without_changing_yaml_structure(self):
        tool.render(self.directory, self.values)
        content = tool.read_configs(self.directory)
        self.assertEqual(len(content), 6)
        line = next(line for line in content[tool.FILES[0]].splitlines() if line.strip().startswith("password:"))
        self.assertEqual(json.loads(line.split(":", 1)[1]), self.values["CORE_DB_PASSWORD"])
        self.assertIsNone(tool.TOKEN.search("".join(content.values())))

    def test_render_does_not_rotate_existing_configuration(self):
        tool.render(self.directory, self.values)
        original = tool.read_configs(self.directory)
        with self.assertRaisesRegex(ValueError, "拒绝"):
            tool.render(self.directory, self.values)
        self.assertEqual(tool.read_configs(self.directory), original)

    def test_invalid_key_or_boolean_does_not_write_files(self):
        for invalid in ({"CORE_JWT_SECRET": "short"}, {"CORE_TENANCY_ENABLED": "yes"}):
            with self.assertRaises(ValueError):
                tool.render(self.directory, {**self.values, **invalid})
        self.assertEqual(list(self.directory.iterdir()), [])

    def test_unrendered_templates_are_rejected(self):
        with self.assertRaisesRegex(ValueError, "尚未渲染"):
            tool.read_configs(tool.ROOT / "deploy/nacos/templates")

    def test_conflict_aborts_before_any_config_write(self):
        client = FakeNacos({"existing.yml": "old"})
        with self.assertRaisesRegex(ValueError, "尚未写入"):
            tool.sync(client, {"new.yml": "new", "existing.yml": "new"}, "core-test", "CORE", apply=True)
        self.assertEqual(client.writes, [])

    def test_check_is_read_only_and_repeat_apply_is_idempotent(self):
        client = FakeNacos()
        self.assertEqual(tool.sync(client, {"config.yml": "content"}, "core-test", "CORE"), 1)
        self.assertEqual(client.writes, [])
        tool.sync(client, {"config.yml": "content"}, "core-test", "CORE", apply=True)
        tool.sync(client, {"config.yml": "content"}, "core-test", "CORE", apply=True)
        self.assertEqual(client.writes, [("config.yml", tool.CREATE_ONLY_MD5)])

    def test_new_config_cannot_overwrite_a_concurrent_insert(self):
        class RacingNacos(FakeNacos):
            def request(self, method, path, params=None, **kwargs):
                if method == "POST" and path.endswith("/config"):
                    self.configs[params["dataId"]] = "other deploy"
                return super().request(method, path, params, **kwargs)

        client = RacingNacos()
        with self.assertRaisesRegex(ValueError, "发布失败"):
            tool.sync(client, {"config.yml": "new"}, "core-test", "CORE", apply=True)
        self.assertEqual(client.configs, {"config.yml": "other deploy"})
        self.assertEqual(client.writes, [])

    def test_inconsistent_list_and_detail_abort_before_any_config_write(self):
        class InvalidDetailNacos(FakeNacos):
            def request(self, method, path, params=None, **kwargs):
                if method == "GET" and path.endswith("/config"):
                    return None
                return super().request(method, path, params, **kwargs)

        client = InvalidDetailNacos({"existing.yml": "old"})
        with self.assertRaisesRegex(ValueError, "现有内容不可读取"):
            tool.sync(client, {"new.yml": "new", "existing.yml": "new"}, "core-test", "CORE", apply=True)
        self.assertEqual(client.writes, [])

    def test_overwrite_backs_up_original_and_uses_compare_and_set(self):
        client = FakeNacos({"config.yml": "old"})
        tool.sync(client, {"config.yml": "new"}, "core-test", "CORE", apply=True,
                  overwrite=True, backup_root=self.directory)
        self.assertEqual(next(self.directory.glob("*/config.yml")).read_text(), "old")
        self.assertEqual(client.writes[0][1], tool.hashlib.md5(b"old").hexdigest())

    def test_public_namespace_rejected_before_contacting_server(self):
        with self.assertRaisesRegex(ValueError, "public"):
            tool.sync(None, {}, "public", "CORE", apply=True)


if __name__ == "__main__":
    unittest.main()
