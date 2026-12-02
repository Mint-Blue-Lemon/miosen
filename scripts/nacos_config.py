#!/usr/bin/env python3
"""渲染、检查和导入 Core 的 Nacos 3 配置，仅使用 Python 标准库。"""

import argparse
import base64
import getpass
import hashlib
import json
import os
from pathlib import Path
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone

ROOT = Path(__file__).resolve().parents[1]
FILES = tuple(f"miosen-core-{name}.yml" for name in
              ("common", "system", "auth", "gateway", "messaging", "miosen-standalone"))
TOKEN = re.compile(r"@@(CORE_[A-Z0-9_]+)@@")
# Nacos 3.1.1 的 CAS 在配置不存在时新增，存在时要求匹配 MD5。
CREATE_ONLY_MD5 = "miosen-create-only"
DEFAULTS = {
    "CORE_DB_URL": "jdbc:mysql://127.0.0.1:3306/miosen_core?serverTimezone=UTC&characterEncoding=utf8",
    "CORE_DB_USER": "miosen_core", "CORE_REDIS_HOST": "127.0.0.1",
    "CORE_REDIS_PORT": "6379", "CORE_REDIS_PASSWORD": "", "CORE_REDIS_DATABASE": "1",
    "CORE_TENANCY_ENABLED": "false", "CORE_REGISTRATION_ENABLED": "false",
    "CORE_TENANT_SELF_SERVICE_ENABLED": "false",
    "CORE_ALLOWED_ORIGINS": "http://127.0.0.1:5186,http://localhost:5186",
    "CORE_FRONTEND_URL": "http://127.0.0.1:5186",
    "CORE_SYSTEM_PORT": "18093", "CORE_AUTH_PORT": "18092",
    "CORE_GATEWAY_PORT": "18091", "CORE_MESSAGING_PORT": "18094", "CORE_STANDALONE_PORT": "18091",
    "CORE_UPLOAD_DIR": "./data/uploads", "CORE_UPLOAD_CHUNK_DIR": "./data/chunks",
    "CORE_MAIL_HOST": "localhost", "CORE_MAIL_PORT": "25", "CORE_MAIL_USERNAME": "",
    "CORE_MAIL_PASSWORD": "", "CORE_MAIL_FROM": "", "CORE_MAIL_AUTH": "false",
    "CORE_MAIL_TLS": "false", "CORE_NOTIFY_MASTER_KEY": "",
}


def validate_values(values):
    for name in ("CORE_DB_PASSWORD", "CORE_JWT_SECRET"):
        if not values.get(name):
            raise ValueError(f"缺少 {name}，请在当前进程环境设置后再执行。")
    try:
        key = base64.b64decode(values["CORE_JWT_SECRET"], validate=True)
    except ValueError:
        raise ValueError("CORE_JWT_SECRET 必须是 Base64 编码。") from None
    if len(key) < 32:
        raise ValueError("CORE_JWT_SECRET 解码后必须至少 32 字节。")
    for name, value in values.items():
        if name.endswith(("_ENABLED", "_AUTH", "_TLS")) and value not in ("true", "false"):
            raise ValueError(f"{name} 只能为 true 或 false。")
        if name.endswith("_PORT") and (not value.isdigit() or not 1 <= int(value) <= 65535):
            raise ValueError(f"{name} 必须是有效端口。")
    if not values["CORE_REDIS_DATABASE"].isdigit():
        raise ValueError("CORE_REDIS_DATABASE 必须是非负整数。")


def write_private(path, content):
    # POSIX 从创建起限制权限，Windows 沿用父目录 ACL。
    descriptor = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(descriptor, "w", encoding="utf-8", newline="\n") as output:
        output.write(content)


def render(directory, environ):
    values = {key: environ.get(key, default) for key, default in DEFAULTS.items()}
    values.update({key: environ.get(key, "") for key in ("CORE_DB_PASSWORD", "CORE_JWT_SECRET")})
    validate_values(values)
    content = {}
    for name in FILES:
        template = (ROOT / "deploy/nacos/templates" / name).read_text(encoding="utf-8")
        # JSON 字符串也是合法 YAML 标量；密码中的引号、冒号、反斜线不改变配置结构。
        content[name] = TOKEN.sub(lambda match: json.dumps(values[match[1]], ensure_ascii=False), template)
    if any((directory / name).exists() for name in FILES):
        raise ValueError("目标已有配置，拒绝重新生成覆盖；请使用一个新目录或编辑已有配置。")
    directory.mkdir(parents=True, exist_ok=True, mode=0o700)
    for name, body in content.items():
        write_private(directory / name, body)
    print(f"已生成 {len(content)} 个配置文件：{directory}（含密钥，请勿提交 Git）")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, response, code, message, headers, new_url):
        raise ValueError("Nacos 接口发生重定向，已停止；请检查控制台地址及上下文路径。")


class Nacos:
    def __init__(self, base_url, username, password):
        parsed = urllib.parse.urlsplit(base_url)
        if (parsed.scheme not in ("http", "https") or not parsed.hostname or parsed.username is not None
                or parsed.query or parsed.fragment):
            raise ValueError("控制台地址必须为 HTTP(S) URL，不得包含用户信息、查询串或片段。")
        self.base_url = base_url.rstrip("/")
        self.opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
        self.token = None
        data = self.request("POST", "/v3/auth/user/login", {"username": username, "password": password}, login=True)
        self.token = data.get("accessToken") if isinstance(data, dict) else None
        if not self.token:
            raise ValueError("Nacos 登录未返回访问令牌。")

    def request(self, method, path, params=None, *, login=False, cas_md5=None):
        fields = dict(params or {})
        headers = {"Content-Type": "application/x-www-form-urlencoded; charset=UTF-8"}
        if self.token:
            headers["accessToken"] = self.token
        if cas_md5:
            headers["casMd5"] = cas_md5
        encoded = urllib.parse.urlencode(fields).encode("utf-8")
        url = self.base_url + path
        if method == "GET":
            url += "?" + encoded.decode("utf-8")
        request = urllib.request.Request(url, data=None if method == "GET" else encoded, method=method, headers=headers)
        try:
            with self.opener.open(request, timeout=20) as response:
                result = json.load(response)
        except urllib.error.HTTPError as error:
            raise ValueError(f"Nacos {path} 返回 HTTP {error.code}；请检查地址、凭据和权限。") from None
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError):
            raise ValueError(f"无法读取 Nacos {path}，请检查连接或响应格式。") from None
        if login and isinstance(result, dict) and "accessToken" in result:
            return result
        if not isinstance(result, dict) or result.get("code") != 0:
            code = result.get("code", "unknown") if isinstance(result, dict) else "unknown"
            raise ValueError(f"Nacos {path} 拒绝请求，错误码 {code}。")
        return result.get("data")


def read_configs(directory):
    result = {}
    for name in FILES:
        path = directory / name
        if not path.is_file():
            raise ValueError(f"缺少配置文件：{name}")
        body = path.read_text(encoding="utf-8-sig")
        if not body.strip() or TOKEN.search(body):
            raise ValueError(f"{name} 为空或尚未渲染，请先执行 render。")
        result[name] = body
    return result


def sync(client, configs, namespace, group, *, apply=False, create_namespace=False, overwrite=False, backup_root=None):
    if not namespace or namespace == "public" or not re.fullmatch(r"[A-Za-z0-9_-]+", namespace):
        raise ValueError("请使用 Core 专属的非 public 命名空间 ID（字母、数字、下划线或连字符）。")
    if not re.fullmatch(r"[A-Za-z0-9_-]+", group):
        raise ValueError("配置分组只能含字母、数字、下划线或连字符。")
    namespaces = client.request("GET", "/v3/console/core/namespace/list")
    if not isinstance(namespaces, list) or any(not isinstance(item, dict) for item in namespaces):
        raise ValueError("无法读取 Nacos 命名空间列表，拒绝写入。")
    exists = any(item.get("namespace") == namespace for item in namespaces)
    if not exists:
        if not (apply and create_namespace):
            raise ValueError("命名空间不存在；先创建，或在 apply 时指定 --create-namespace。")
        if client.request("POST", "/v3/console/core/namespace", {
            "customNamespaceId": namespace, "namespaceName": namespace,
            "namespaceDesc": "Miosen Core 独立环境",
        }) is not True:
            raise ValueError("命名空间创建未成功。")

    changes = []
    for name, content in configs.items():
        fields = {"namespaceId": namespace, "groupName": group, "dataId": name}
        listing = client.request("GET", "/v3/console/cs/config/list", {
            **fields, "pageNo": 1, "pageSize": 200, "search": "accurate",
        })
        items = listing.get("pageItems") if isinstance(listing, dict) else None
        if not isinstance(items, list) or any(not isinstance(item, dict) for item in items):
            raise ValueError(f"{name} 的配置列表不可读取，拒绝写入。")
        matches = [item for item in items
                   if item.get("dataId") == name and item.get("groupName") == group]
        old = client.request("GET", "/v3/console/cs/config", fields) if matches else None
        previous = old.get("content") if isinstance(old, dict) else None
        if matches and not isinstance(previous, str):
            raise ValueError(f"{name} 的现有内容不可读取，拒绝写入。")
        state = "相同" if previous == content else "更新" if old else "新增"
        print(f"{state}: {name}")
        if previous != content:
            changes.append((fields, content, old))
    if not apply:
        return len(changes)
    if any(old for _, _, old in changes) and not overwrite:
        raise ValueError("发现内容不同的现有配置，尚未写入；确认后使用 --overwrite，并保留自动备份。")
    if any(old for _, _, old in changes):
        backup = backup_root / datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
        backup.mkdir(parents=True, mode=0o700)
        for fields, _, old in changes:
            if old:
                write_private(backup / fields["dataId"], old["content"])
        write_private(backup / "target.json", json.dumps({"namespace": namespace, "group": group}, ensure_ascii=False))
        print(f"原配置已备份：{backup}")
    for fields, content, old in changes:
        md5 = hashlib.md5(old["content"].encode("utf-8"), usedforsecurity=False).hexdigest() if old else CREATE_ONLY_MD5
        if client.request("POST", "/v3/console/cs/config", {**fields, "content": content, "type": "yaml"}, cas_md5=md5) is not True:
            raise ValueError(f"{fields['dataId']} 发布失败；已停止，请运行 check 检查部分完成状态。")
        saved = client.request("GET", "/v3/console/cs/config", fields)
        if not isinstance(saved, dict) or saved.get("content") != content:
            raise ValueError(f"{fields['dataId']} 发布后回读不一致；已停止。")
    print(f"完成，发布 {len(changes)} 个配置；应用重启后生效。")
    return 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("render", "check", "apply"))
    parser.add_argument("--directory", type=Path, default=ROOT / "secrets/nacos")
    parser.add_argument("--console", default=os.environ.get("CORE_NACOS_CONSOLE_ADDR", "http://127.0.0.1:8080"))
    parser.add_argument("--namespace", default=os.environ.get("CORE_NACOS_NAMESPACE", "miosen-core-dev"))
    parser.add_argument("--group", default=os.environ.get("CORE_NACOS_GROUP", "MIOSEN_CORE"))
    parser.add_argument("--create-namespace", action="store_true")
    parser.add_argument("--overwrite", action="store_true")
    args = parser.parse_args()
    try:
        if args.command == "render":
            render(args.directory, os.environ)
            return 0
        configs = read_configs(args.directory)
        username = os.environ.get("CORE_NACOS_USERNAME") or input("Nacos username: ")
        password = os.environ.get("CORE_NACOS_PASSWORD") or getpass.getpass("Nacos password: ")
        client = Nacos(args.console, username, password)
        changes = sync(client, configs, args.namespace, args.group, apply=args.command == "apply",
                       create_namespace=args.create_namespace, overwrite=args.overwrite,
                       backup_root=args.directory / "backups")
        return 1 if changes else 0
    except (ValueError, OSError) as error:
        print(str(error), file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
