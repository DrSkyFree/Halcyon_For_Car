import argparse, hashlib, json, os, sys

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MANIFEST_PATH = os.path.join(REPO_ROOT, 'gradle', 'native-prebuilt.json')


def sha256_file(path, normalize_text=False):
    """算文件哈希。normalize_text=True 时先把 CRLF 归一成 LF。

    仓库在 Windows 上以 core.autocrlf=true 检出，工作区是 CRLF；
    CI 的 Linux 检出是 LF。同一份源码在两边算出的字节哈希不同，
    直接比哈希会误报「源码已变化」。因此对文本输入统一做换行归一化，
    二进制文件（.a / .so，含 NUL 字节）按原样计算。
    """
    digest = hashlib.sha256()
    with open(path, 'rb') as handle:
        data = handle.read()
    if normalize_text and b'\x00' not in data:
        data = data.replace(b'\r\n', b'\n')
    digest.update(data)
    return digest.hexdigest()


def collect_files(module_dir, roots):
    collected = []
    for root in roots:
        absolute = os.path.join(module_dir, root)
        if os.path.isfile(absolute):
            collected.append((root.replace(os.sep, '/'), absolute))
        elif os.path.isdir(absolute):
            for current, _dirs, files in os.walk(absolute):
                for name in files:
                    full = os.path.join(current, name)
                    relative = os.path.relpath(full, module_dir).replace(os.sep, '/')
                    collected.append((relative, full))
        else:
            raise FileNotFoundError('清单里的原生输入不存在: ' + root)
    return sorted(collected)


def read_version_keys(repo_root, entries):
    toml_path = os.path.join(repo_root, 'gradle', 'libs.versions.toml')
    versions = {}
    if not os.path.isfile(toml_path):
        return versions
    wanted = set(entries)
    in_versions = False
    with open(toml_path, encoding='utf-8') as handle:
        for line in handle:
            stripped = line.strip()
            if stripped.startswith('['):
                in_versions = stripped == '[versions]'
                continue
            if not in_versions or '=' not in stripped:
                continue
            key, _, value = stripped.partition('=')
            key = key.strip()
            if key in wanted:
                versions[key] = value.strip().strip(chr(34))
    return versions


def compute_source_hash(module_dir, repo_root, module):
    entries = []
    for relative, absolute in collect_files(module_dir, module.get('sourceRoots', [])):
        entries.append('%s:%s\n' % (relative, sha256_file(absolute, normalize_text=True)))
    for key, value in sorted(read_version_keys(repo_root, module.get('versionKeys', [])).items()):
        entries.append('version:%s=%s\n' % (key, value))
    entries.sort()
    return hashlib.sha256(''.join(entries).encode('utf-8')).hexdigest()


def libs_of(entry):
    libs = entry.get('libs')
    if libs is None and entry.get('lib'):
        libs = [entry['lib']]
    return libs or []


def main():
    parser = argparse.ArgumentParser(description='校验预编译原生产物')
    parser.add_argument('--update', action='store_true', help='重算哈希并写回清单')
    parser.add_argument('--skip-source-check', action='store_true',
                        help='只校验产物是否存在与哈希，跳过源码一致性校验')
    args = parser.parse_args()

    with open(MANIFEST_PATH, encoding='utf-8') as handle:
        manifest = json.load(handle)
    modules = manifest.get('modules', {})

    problems = []
    updates = []

    for name, module in sorted(modules.items()):
        directory = os.path.join(REPO_ROOT, name)
        prebuilt = module.get('prebuilt', {})

        for abi, entry in sorted(prebuilt.items()):
            for lib_name in libs_of(entry):
                relative = 'src/main/jniLibs/%s/%s' % (abi, lib_name)
                absolute = os.path.join(directory, relative.replace('/', os.sep))
                if not os.path.isfile(absolute):
                    problems.append('%s: 缺少预编译产物 %s' % (name, relative))
                    continue
                actual = sha256_file(absolute)
                recorded = entry.get('sha256', {}).get(lib_name)
                if recorded is None:
                    updates.append('%s: %s 登记哈希 %s' % (name, relative, actual[:16]))
                    entry.setdefault('sha256', {})[lib_name] = actual
                elif recorded != actual:
                    if args.update:
                        updates.append('%s: %s 哈希更新 %s -> %s'
                                       % (name, relative, recorded[:16], actual[:16]))
                        entry['sha256'][lib_name] = actual
                    else:
                        problems.append('%s: 预编译产物哈希不符 %s\n  清单: %s\n  实际: %s'
                                        % (name, relative, recorded, actual))

        jni_root = os.path.join(directory, 'src', 'main', 'jniLibs')
        if os.path.isdir(jni_root):
            for current, _dirs, files in os.walk(jni_root):
                for lib_name in files:
                    relative = os.path.relpath(os.path.join(current, lib_name),
                                               directory).replace(os.sep, '/')
                    parts = relative.split('/')
                    abi = parts[3] if len(parts) > 3 else ''
                    known = prebuilt.get(abi)
                    if known is None or lib_name not in libs_of(known):
                        problems.append('%s: 预编译产物未登记到清单: %s' % (name, relative))

        if args.skip_source_check:
            continue
        actual_source = compute_source_hash(directory, REPO_ROOT, module)
        recorded_source = module.get('sourceSha256')
        if recorded_source is None:
            updates.append('%s: 源码哈希 %s' % (name, actual_source[:16]))
            module['sourceSha256'] = actual_source
        elif recorded_source != actual_source:
            if args.update:
                updates.append('%s: 源码哈希更新 %s -> %s'
                               % (name, recorded_source[:16], actual_source[:16]))
                module['sourceSha256'] = actual_source
            else:
                problems.append('%s: 原生输入已变化，预编译产物与源码不一致\n'
                                '  请用 -PellaBuildNative=true 重新编译，'
                                '并执行 python tools/verify_native_prebuilts.py --update 更新清单' % name)

    if args.update:
        with open(MANIFEST_PATH, 'w', encoding='utf-8', newline='\n') as handle:
            json.dump(manifest, handle, ensure_ascii=False, indent=2)
            handle.write('\n')
        for line in updates:
            print('已更新 ' + line)
        if not updates:
            print('预编译原生产物清单无需更新')
        return 1 if problems else 0

    if problems:
        print('预编译原生产物校验失败：')
        for problem in problems:
            print('  - ' + problem)
        return 1

    print('预编译原生产物校验通过：%d 个模块' % len(modules))
    return 0


if __name__ == '__main__':
    sys.exit(main())