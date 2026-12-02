#!/usr/bin/env bash
# 将刚构建出的单个 ABI 的 APK 归档到 dist/，并校验其内部 native-code。
#
# 背景：Gradle 的 splits.abi 会把每个 ABI 的包写到同一个 variant 输出目录，
# 而同一 variant 的下一次构建会清掉上一次的产物。三个 ABI 分三次构建时，
# 只有最后构建的那个 APK 还留在 app/build/outputs/apk 下，前面的包会被删除。
# 因此必须在每个 ABI 构建完成后立刻归档，并且按 APK 内部 lib/<abi>/ 目录
# 二次确认，杜绝「文件名是 arm64、内容其实是 v7a」的张冠李戴。
#
# 用法：bash scripts/ci/stage-apk.sh <abi>
set -euo pipefail

abi="${1:-}"
if [ -z "$abi" ]; then
  echo "usage: $0 <abi>" >&2
  exit 2
fi

root="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$root"

PY=python3
if ! command -v "$PY" > /dev/null 2>&1; then
  PY=python
fi
if ! command -v "$PY" > /dev/null 2>&1; then
  echo "::error::python is required to inspect APK native libraries" >&2
  exit 1
fi

version=$(grep -m1 'val appVersionName' app/build.gradle.kts | sed -E 's/.*"([^"]+)".*/\1/')
if [ -z "$version" ]; then
  echo "::error::Cannot determine app version from app/build.gradle.kts" >&2
  exit 1
fi

mkdir -p dist

found=""
while IFS= read -r candidate; do
  [ -n "$candidate" ] || continue
  abis=$("$PY" -c 'import sys,zipfile;print(",".join(sorted({n.split("/")[1] for n in zipfile.ZipFile(sys.argv[1]).namelist() if n.startswith("lib/") and n.count("/")>=2})))' "$candidate" 2>/dev/null || echo "")
  echo "  candidate: $candidate  native ABIs: ${abis:-none}"
  case ",$abis," in
    *",$abi,"*)
      found="$candidate"
      break
      ;;
  esac
done < <(find app/build/outputs/apk -type f -name '*.apk' ! -name '*universal*')

if [ -z "$found" ]; then
  echo "::error::No APK carrying native libraries for $abi was produced" >&2
  exit 1
fi

out="dist/HalcyonCar-${version}-${abi}.apk"
cp "$found" "$out"
echo "Staged $out (from $found)"
