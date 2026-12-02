#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Dimple 的 GitHub 发布工具（Windows / 中文路径 / 无 git HTTPS 的环境下可用）。

它做两件事：

  1. push     把本地 git 提交通过 GitHub REST API 推上去（不依赖 git 的网络栈）
  2. release  把打好的 APK 发成 GitHub Release，写 sha256，并替换同名旧资产

用法（在仓库根目录执行）：

    python tools/publish_github.py push -m "说明这一版改了什么"
    python tools/publish_github.py release --version 1.1.0 --code 12 \
        --apk android/app/build/outputs/apk/debug/app-debug.apk --notes "变更说明"

token 读取顺序：
  1. 环境变量 GITHUB_TOKEN
  2. Windows 凭据管理器里的 git:https://github.com（git 平时存的那个）

依赖：Python 3.9+ 标准库，无第三方包。
"""

from __future__ import annotations

import argparse
import base64
import ctypes
import hashlib
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
API = "https://api.github.com"
DEFAULT_REPO = "Chenyuuh/Dimple"


# --------------------------------------------------------------------------- #
# 基础
# --------------------------------------------------------------------------- #

def repo_slug() -> str:
    return os.environ.get("DIMPLE_REPO", DEFAULT_REPO)


def git(*args: str, binary: bool = False):
    result = subprocess.run(
        ["git", "-c", "core.quotepath=false", *args],
        cwd=str(ROOT),
        capture_output=True,
    )
    if result.returncode != 0:
        sys.exit(result.stderr.decode("utf-8", "replace").strip())
    return result.stdout if binary else result.stdout.decode("utf-8", "replace")


def load_token() -> str:
    token = os.environ.get("GITHUB_TOKEN", "").strip()
    if token:
        return token

    if os.name != "nt":
        sys.exit("没有 GITHUB_TOKEN，且当前不是 Windows，无法读取凭据管理器。")

    class Credential(ctypes.Structure):
        _fields_ = [
            ("Flags", ctypes.c_ulong),
            ("Type", ctypes.c_ulong),
            ("TargetName", ctypes.c_wchar_p),
            ("Comment", ctypes.c_wchar_p),
            ("LastWritten", ctypes.c_ulonglong),
            ("CredentialBlobSize", ctypes.c_ulong),
            ("CredentialBlob", ctypes.POINTER(ctypes.c_byte)),
            ("Persist", ctypes.c_ulong),
            ("AttributeCount", ctypes.c_ulong),
            ("Attributes", ctypes.c_void_p),
            ("TargetAlias", ctypes.c_wchar_p),
            ("UserName", ctypes.c_wchar_p),
        ]

    advapi32 = ctypes.windll.advapi32
    pointer = ctypes.POINTER(Credential)()
    ok = advapi32.CredReadW("git:https://github.com", 1, 0, ctypes.byref(pointer))
    if not ok or not pointer:
        sys.exit("读不到 git:https://github.com 凭据，请设置 GITHUB_TOKEN。")
    raw = ctypes.string_at(pointer.contents.CredentialBlob, pointer.contents.CredentialBlobSize)
    advapi32.CredFree(pointer)
    token = raw.decode("utf-16-le").strip()
    if not token:
        sys.exit("凭据里的 token 为空。")
    return token


TOKEN = ""


def request(method: str, path: str, payload=None, raw: bytes | None = None,
            content_type: str = "application/json", retries: int = 6):
    """所有网络请求都走这里：自动重试、打印可读错误。"""
    url = path if path.startswith("http") else API + path
    data = raw if raw is not None else (
        json.dumps(payload).encode("utf-8") if payload is not None else None
    )
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("Authorization", "Bearer " + TOKEN)
    req.add_header("Accept", "application/vnd.github+json")
    req.add_header("User-Agent", "Dimple-Publisher")
    if data is not None:
        req.add_header("Content-Type", content_type)
        req.add_header("Content-Length", str(len(data)))

    last = None
    for attempt in range(retries):
        try:
            with urllib.request.urlopen(req, timeout=180) as response:
                body = response.read()
                return json.loads(body) if body else None
        except urllib.error.HTTPError as error:
            message = error.read().decode("utf-8", "replace")
            if error.code in (401, 403):
                sys.exit(f"HTTP {error.code}：token 无效或没有权限。\n{message}")
            if 400 <= error.code < 500 and error.code not in (409, 422):
                sys.exit(f"HTTP {error.code} {method} {url}\n{message}")
            last = (error.code, message)
        except Exception as error:  # SSL EOF、超时、连接重置
            last = (0, f"{type(error).__name__}: {error}")
        time.sleep(2 + attempt * 3)

    sys.exit(f"网络失败（已重试 {retries} 次）：{last}")


# --------------------------------------------------------------------------- #
# push
# --------------------------------------------------------------------------- #

def parse_commit(raw: str):
    header, _, message = raw.partition("\n\n")
    lines = header.splitlines()
    tree = next(line.split(" ", 1)[1] for line in lines if line.startswith("tree "))
    parents = [line.split(" ", 1)[1] for line in lines if line.startswith("parent ")]
    author = next(line for line in lines if line.startswith("author "))
    committer = next(line for line in lines if line.startswith("committer "))

    def signature(line: str, prefix: str):
        name = line[len(prefix):line.index(" <")]
        email = line[line.index("<") + 1:line.index(">")]
        epoch = int(line[line.index(">") + 2:].split()[0])
        zone = line[line.index(">") + 2:].split()[1]
        sign = 1 if zone[0] == "+" else -1
        offset = timedelta(hours=int(zone[1:3]), minutes=int(zone[3:5])) * sign
        return {
            "name": name,
            "email": email,
            "date": datetime.fromtimestamp(epoch, timezone(offset)).isoformat(),
        }

    return {
        "tree": tree,
        "parents": parents,
        "message": message.rstrip("\n"),
        "author_line": author,
        "committer_line": committer,
        "author": signature(author, "author "),
        "committer": signature(committer, "committer "),
    }


def remote_main(repo: str):
    try:
        return request("GET", f"/repos/{repo}/git/ref/heads/main")["object"]["sha"]
    except SystemExit:
        sys.exit(
            "远程没有 main 分支。空仓库请先在网页上勾选 README 初始化，"
            "或手动上传一个 .gitattributes 占位。"
        )


def push(repo: str, message: str | None):
    if git("status", "--porcelain").strip():
        if not message:
            sys.exit("工作区有未提交的改动，请加 -m 自动提交，或先自己 git commit。")
        git("add", "-A")
        git("commit", "-q", "-m", message)
        print("已提交", git("rev-parse", "--short", "HEAD").strip())

    head = git("rev-parse", "HEAD").strip()
    sha = remote_main(repo)

    if sha == head:
        print("远程已经是这个提交，无需推送。")
        return

    remote = request("GET", f"/repos/{repo}/git/commits/{sha}")
    commit = parse_commit(git("cat-file", "-p", "HEAD"))
    if not commit["parents"] or commit["parents"][0] != sha:
        sys.exit(
            "本地 HEAD 的父提交不是远程 main，先 git pull / rebase，不要强行覆盖。"
        )

    entries = []
    status = git("diff-tree", "--no-commit-id", "--name-status", "-r", "HEAD")
    for line in status.splitlines():
        state, path = line.split("\t")[0], line.split("\t")[-1]
        if state.startswith("D"):
            entries.append({"path": path, "mode": "100644", "type": "blob", "sha": None})
            continue
        # 关键：用 git 里的规范化字节（LF），不要读工作区文件（可能是 CRLF）
        blob_sha = git("rev-parse", f"HEAD:{path}").strip()
        content = git("cat-file", "blob", blob_sha, binary=True)
        blob = request("POST", f"/repos/{repo}/git/blobs", {
            "content": base64.b64encode(content).decode("ascii"),
            "encoding": "base64",
        })
        entries.append({"path": path, "mode": "100644", "type": "blob", "sha": blob["sha"]})

    tree = request("POST", f"/repos/{repo}/git/trees", {
        "base_tree": remote["tree"]["sha"],
        "tree": entries,
    })
    new_commit = request("POST", f"/repos/{repo}/git/commits", {
        "message": commit["message"],
        "tree": tree["sha"],
        "parents": [sha],
        "author": commit["author"],
        "committer": commit["committer"],
    })
    request("PATCH", f"/repos/{repo}/git/refs/heads/main", {
        "sha": new_commit["sha"],
        "force": False,
    })
    print("已推送", new_commit["sha"])

    # GitHub 会去掉 commit message 末尾的换行，生成的 SHA 因此和本地不同。
    # 用同样的字节重建本地对象，把本地 ref 指过去，两端 SHA 就一致了。
    raw = (
        f"tree {commit['tree']}\n"
        + "".join(f"parent {parent}\n" for parent in commit["parents"])
        + f"{commit['author_line']}\n{commit['committer_line']}\n\n{commit['message']}"
    ).encode("utf-8")
    rebuilt = subprocess.run(
        ["git", "hash-object", "-t", "commit", "-w", "--stdin"],
        cwd=str(ROOT), input=raw, capture_output=True,
    ).stdout.decode().strip()
    if rebuilt == new_commit["sha"]:
        git("update-ref", "refs/heads/main", rebuilt)
        git("reset", "--mixed", rebuilt)
        print("本地已对齐到", rebuilt)
    else:
        print("提示：本地 SHA 与远程不同（内容一致），不影响发布。")


# --------------------------------------------------------------------------- #
# release
# --------------------------------------------------------------------------- #

def sha256_of(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def release(repo: str, version: str, code: int, apk: Path, notes: str,
            prerelease: bool):
    if not apk.is_file():
        sys.exit(f"找不到 APK：{apk}")

    sha = git("rev-parse", "HEAD").strip()
    tag = f"v{version}-{code}"
    asset_name = f"dimple-{version}-{code}.apk"
    digest = sha256_of(apk)
    body = notes.strip() + f"\n\nsha256: {digest}\n"
    size = apk.stat().st_size

    existing = None
    try:
        existing = request("GET", f"/repos/{repo}/releases/tags/{tag}")
    except SystemExit:
        existing = None

    if existing:
        print("更新已有 Release", tag)
        request("PATCH", f"/repos/{repo}/releases/{existing['id']}", {
            "name": tag,
            "body": body,
        })
        for asset in existing.get("assets", []):
            if asset["name"] == asset_name:
                request("DELETE", f"/repos/{repo}/releases/assets/{asset['id']}")
        upload_url = existing["upload_url"].split("{")[0]
        release_id = existing["id"]
    else:
        print("创建 Release", tag)
        created = request("POST", f"/repos/{repo}/releases", {
            "tag_name": tag,
            "target_commitish": sha,
            "name": tag,
            "body": body,
            "draft": False,
            "prerelease": prerelease,
        })
        upload_url = created["upload_url"].split("{")[0]
        release_id = created["id"]

    asset = request(
        "POST",
        upload_url + "?name=" + asset_name,
        raw=apk.read_bytes(),
        content_type="application/vnd.android.package-archive",
    )
    print(f"已上传 {asset['name']}（{size} 字节）")
    print("sha256:", digest)
    print(f"https://github.com/{repo}/releases/tag/{tag}")
    print(f"https://github.com/{repo}/releases/download/{tag}/{asset_name}")
    print("release id:", release_id)


# --------------------------------------------------------------------------- #
# main
# --------------------------------------------------------------------------- #

def main():
    global TOKEN
    parser = argparse.ArgumentParser(description="Dimple 发布工具")
    sub = parser.add_subparsers(dest="command", required=True)

    push_parser = sub.add_parser("push", help="把本地提交推到 GitHub main")
    push_parser.add_argument("-m", "--message", help="有未提交改动时，用这句话提交")
    push_parser.add_argument("--repo", default=repo_slug())

    release_parser = sub.add_parser("release", help="创建/更新 GitHub Release 并上传 APK")
    release_parser.add_argument("--version", required=True, help="1.1.0")
    release_parser.add_argument("--code", required=True, type=int, help="11")
    release_parser.add_argument("--apk", required=True, type=Path)
    release_parser.add_argument("--notes", default="")
    release_parser.add_argument("--prerelease", action="store_true")
    release_parser.add_argument("--repo", default=repo_slug())

    args = parser.parse_args()
    TOKEN = load_token()

    if args.command == "push":
        push(args.repo, args.message)
    else:
        release(args.repo, args.version, args.code, args.apk.resolve(), args.notes,
                args.prerelease)


if __name__ == "__main__":
    main()
