#!/usr/bin/env python3
"""按模块成组、按权重装箱，生成单元测试的并行分片计划。

背景
----
仓库的单元测试集中在少数几个模块上，其中 :app 的体量远大于其它模块。全部塞进
同一个 Gradle 调用里串行跑，墙钟时间等于所有模块之和。

分片原则
--------
1. **模块是装箱的最小单位。** 同一模块的多个测试任务共用同一份编译产物
   （主源码 + 测试源码 + 资源）。把它们拆到不同分片，等于让每个分片各自把该模块
   重新编译一遍：既多花 runner 分钟数，也没有任何收益。所以先把同一模块的任务归并
   成一个「组」，再把组装箱进分片。
2. **按权重装箱。** 模块之间用最省装箱（Longest Processing Time）分配：重的组单独
   放一片，轻的组合并到同一片，避免出现「一片很重、其余很空」的失衡。
3. **汇总后再出包。** 所有分片通过后，汇总 job 才构建发行 APK。

用法
----
    python3 scripts/ci/plan-test-shards.py
    python3 scripts/ci/plan-test-shards.py --out dist/test-shards.json
    python3 scripts/ci/plan-test-shards.py --matrix
"""

from __future__ import annotations

import argparse
import json
import math
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
SETTINGS = ROOT / "settings.gradle.kts"
CONFIG = ROOT / "scripts" / "ci" / "test-shards.json"

# 单个测试类的相对成本：Robolectric / Compose UI 测试要起 JVM 与 Android 运行时，
# 比普通 JUnit 单测重得多，权重要更高，装箱才不会被少数用例带偏。
HEAVY_TEST_COST = 3
LIGHT_TEST_COST = 1
# 每个模块的主源码文件数折算成多少「编译成本」权重：一台 runner 编译一个模块的主源码
# 是实打实的固定开销，重的模块理应独占一片。
MAIN_SOURCE_PER_COMPILE_UNIT = 20

HEAVY_TEST_MARKERS = (
    "Robolectric",
    "createComposeRule",
    "androidx.test",
    "ActivityScenario",
    "createAndroidComposeRule",
)


def fail(message):
    print("::error::" + message, file=sys.stderr)
    raise SystemExit(1)


# 计划表是中文文本：Windows 控制台默认 GBK，直接打印会乱码，
# 这里强制 UTF-8，保证本地与 CI（Linux/UTF-8）输出一致。
for _stream in (sys.stdout, sys.stderr):
    if hasattr(_stream, "reconfigure"):
        _stream.reconfigure(encoding="utf-8", errors="replace")


def parse_modules():
    """从 settings.gradle.kts 里读出参与构建的模块。"""
    if not SETTINGS.is_file():
        fail("settings.gradle.kts not found at %s" % SETTINGS)
    text = SETTINGS.read_text(encoding="utf-8")
    modules = re.findall(r'include\(\s*"(:[^"]+)"\s*\)', text)
    if not modules:
        fail("No modules found in settings.gradle.kts")
    return modules


def load_config():
    if not CONFIG.is_file():
        return {}
    try:
        return json.loads(CONFIG.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        fail("%s is not valid JSON: %s" % (CONFIG, exc))


def is_android_module(module_dir):
    build_file = module_dir / "build.gradle.kts"
    if not build_file.is_file():
        return False
    text = build_file.read_text(encoding="utf-8")
    return any(
        marker in text
        for marker in (
            "com.android.application",
            "com.android.library",
            "androidLibrary",
            "androidApplication",
        )
    )


def detect_variants(module_dir):
    """列出该模块存在的变体单元测试任务名（不含模块前缀）。"""
    build_file = module_dir / "build.gradle.kts"
    text = build_file.read_text(encoding="utf-8") if build_file.is_file() else ""
    variants = ["Debug"]
    if 'create("fastRelease")' in text:
        variants.append("FastRelease")
    variants.append("Release")
    return ["test%sUnitTest" % v for v in variants]


def count_test_files(module_dir):
    """返回 (测试源文件, 是否为重测试) 列表。"""
    test_root = module_dir / "src" / "test"
    if not test_root.is_dir():
        return []
    found = []
    for path in sorted(test_root.rglob("*")):
        if not path.is_file() or path.suffix not in {".kt", ".java"}:
            continue
        try:
            content = path.read_text(encoding="utf-8", errors="replace")
        except OSError:
            content = ""
        heavy = any(marker in content for marker in HEAVY_TEST_MARKERS)
        found.append((path, heavy))
    return found


def count_main_sources(module_dir):
    main_root = module_dir / "src" / "main"
    if not main_root.is_dir():
        return 0
    return sum(
        1
        for path in main_root.rglob("*")
        if path.is_file() and path.suffix in {".kt", ".java", ".cc", ".cpp", ".h"}
    )


def build_groups(modules, config):
    default_variants = config.get("variants") or ["testDebugUnitTest"]
    module_overrides = config.get("modules") or {}

    groups = []
    for module in modules:
        module_dir = ROOT / module.lstrip(":")
        if not module_dir.is_dir():
            continue
        test_files = count_test_files(module_dir)
        if not test_files:
            continue
        variants = default_variants
        if module in module_overrides:
            variants = module_overrides[module].get("variants", default_variants)
        if not is_android_module(module_dir):
            # 非 Android 模块只有 JVM 的 test 任务。
            variants = ["test"]

        available = detect_variants(module_dir)
        tasks = []
        for variant in variants:
            if variant not in available and variant != "test":
                fail("%s: requested test task %s does not exist (have %s)" % (module, variant, available))
            tasks.append("%s:%s" % (module, variant))

        heavy = sum(1 for _, is_heavy in test_files if is_heavy)
        light = len(test_files) - heavy
        test_weight = heavy * HEAVY_TEST_COST + light * LIGHT_TEST_COST
        compile_weight = math.ceil(count_main_sources(module_dir) / MAIN_SOURCE_PER_COMPILE_UNIT)
        groups.append(
            {
                "module": module,
                "tasks": tasks,
                "classes": len(test_files),
                "heavyClasses": heavy,
                "lightClasses": light,
                "compileUnits": compile_weight,
                "weight": test_weight + compile_weight,
            }
        )
    return groups


def pack(groups, shards):
    """Longest Processing Time 装箱：重的组先放，依次放进当前最轻的分片。"""
    buckets = [{"index": i, "weight": 0, "groups": []} for i in range(shards)]
    for group in sorted(groups, key=lambda g: (-g["weight"], g["module"])):
        target = min(buckets, key=lambda b: (b["weight"], b["index"]))
        target["groups"].append(group)
        target["weight"] += group["weight"]
    return [b for b in buckets if b["groups"]]


def to_matrix(packed):
    include = []
    for shard_index, bucket in enumerate(packed):
        bucket_groups = sorted(bucket["groups"], key=lambda g: g["module"])
        modules = [g["module"] for g in bucket_groups]
        tasks = []
        for g in bucket_groups:
            tasks.extend(g["tasks"])
        include.append(
            {
                "shard": shard_index,
                "modules": ",".join(modules),
                "tasks": " ".join(tasks),
                "weight": bucket["weight"],
                "classes": sum(g["classes"] for g in bucket_groups),
            }
        )
    return {"include": include}


def render_text(groups, packed, shards_requested):
    lines = ["### 单元测试分片计划", ""]
    if not packed:
        lines.append("没有任何模块包含单元测试，跳过测试分片。")
        return "\n".join(lines)
    lines.append("| 分片 | 模块 | 测试类 | 权重 | 测试任务 |")
    lines.append("| --- | --- | --- | --- | --- |")
    for shard_index, bucket in enumerate(packed):
        bucket_groups = sorted(bucket["groups"], key=lambda g: g["module"])
        modules = "<br>".join(g["module"] for g in bucket_groups)
        classes = sum(g["classes"] for g in bucket_groups)
        tasks = "<br>".join("`" + t + "`" for g in bucket_groups for t in g["tasks"])
        lines.append("| %d | %s | %d | %d | %s |" % (shard_index, modules, classes, bucket["weight"], tasks))
    loads = [b["weight"] for b in packed]
    lines.append("")
    lines.append(
        "共 %d 个含测试的模块，装箱为 %d 片（请求 %s）：最重 %d，最轻 %d。"
        % (len(groups), len(packed), shards_requested, max(loads), min(loads))
    )
    lines.append("")
    lines.append("同一模块的全部测试任务固定落在同一片，模块只编译一次。")
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description="Plan parallel unit-test shards by module.")
    parser.add_argument("--shards", default="auto", help="分片数量，auto 表示每个含测试的模块各占一片")
    parser.add_argument("--out", help="把完整计划写入该 JSON 文件")
    parser.add_argument("--matrix", action="store_true", help="只输出 GitHub Actions 的 matrix JSON")
    parser.add_argument("--text", action="store_true", help="只输出人读的计划文本")
    parser.add_argument("--max-shards", type=int, default=0, help="分片数量上限（0 表示不限制）")
    args = parser.parse_args()

    config = load_config()
    modules = parse_modules()
    groups = build_groups(modules, config)

    if not groups:
        matrix = {"include": []}
        if args.matrix:
            print(json.dumps(matrix, separators=(",", ":")))
            return 0
        if args.text:
            print(render_text(groups, [], args.shards))
            return 0
        if args.out:
            out_path = Path(args.out)
            out_path.parent.mkdir(parents=True, exist_ok=True)
            out_path.write_text(
                json.dumps({"matrix": matrix, "groups": [], "shards": []}, indent=2, ensure_ascii=False),
                encoding="utf-8",
            )
        print("No module contains unit tests; nothing to shard.")
        return 0

    requested = str(args.shards).strip().lower()
    if requested in {"", "auto", "0"}:
        shard_count = len(groups)
    else:
        try:
            shard_count = int(requested)
        except ValueError:
            fail("--shards must be 'auto' or an integer, got %r" % args.shards)
        if shard_count < 1:
            fail("--shards must be >= 1")
        if shard_count > len(groups):
            print(
                "::warning::requested %d shards but only %d module(s) carry tests; "
                "a module cannot be split across shards, so the plan is clamped."
                % (shard_count, len(groups))
            )
            shard_count = len(groups)

    max_shards = args.max_shards or int(config.get("maxShards") or 0)
    if max_shards and shard_count > max_shards:
        shard_count = max_shards

    packed = pack(groups, shard_count)
    matrix = to_matrix(packed)
    text = render_text(groups, packed, str(args.shards))

    if args.out:
        out_path = Path(args.out)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text(
            json.dumps(
                {
                    "matrix": matrix,
                    "groups": groups,
                    "shards": [
                        {
                            "shard": i,
                            "weight": b["weight"],
                            "modules": [g["module"] for g in b["groups"]],
                        }
                        for i, b in enumerate(packed)
                    ],
                },
                indent=2,
                ensure_ascii=False,
            ),
            encoding="utf-8",
        )

    if args.matrix:
        print(json.dumps(matrix, separators=(",", ":")))
    elif args.text:
        print(text)
    else:
        print(text)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
