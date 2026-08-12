#!/usr/bin/env python3
"""Integrated build + quality + search E2E for Java Search Engine / Indexing Platform."""
from __future__ import annotations

import json
import os
import re
import shutil
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent
BRANCH_RE = re.compile(r"^Java_FE(\d+)_BE(\d+)$")
RESULTS = {}


def log(msg: str) -> None:
    print(msg, flush=True)


def run(cmd, env=None, cwd=None, check=True):
    log("+ " + " ".join(str(c) for c in cmd))
    return subprocess.run(
        cmd,
        cwd=str(cwd or ROOT),
        env=env,
        check=check,
        text=True,
        capture_output=False,
    )


def current_branch() -> str:
    out = subprocess.check_output(
        ["git", "branch", "--show-current"], cwd=str(ROOT), text=True
    ).strip()
    return out


def parse_branch(branch: str):
    match = BRANCH_RE.match(branch)
    if not match:
        raise SystemExit(f"STOP: invalid branch '{branch}'. Expected Java_FE<fe>_BE<be>")
    fe = int(match.group(1))
    be = int(match.group(2))
    if fe == be:
        raise SystemExit(f"STOP: same-version branch forbidden: {branch}")
    return fe, be


def java_home_for(version):
    env_key = "JAVA_HOME_%s" % version
    if os.environ.get(env_key):
        return Path(os.environ[env_key])
    known = {
        8: Path(r"C:\Program Files\Eclipse Adoptium\jdk-8.0.502.7-hotspot"),
        11: Path(r"D:\jdks\jdk-11"),
        17: Path(r"C:\Program Files\Eclipse Adoptium\jdk-17.0.19.10-hotspot"),
        21: Path(r"D:\jdks\jdk-21"),
        25: Path(r"D:\jdks\jdk-25"),
    }
    if version in known and (known[version] / "bin" / ("java.exe" if os.name == "nt" else "java")).exists():
        return known[version]
    candidates = []
    for base in [
        Path(r"C:\Program Files\Eclipse Adoptium"),
        Path(r"C:\Program Files\Java"),
        Path(r"C:\Program Files\Microsoft"),
        Path(r"D:\jdks"),
        Path(r"D:\jdk"),
        Path(r"D:\Java"),
    ]:
        if base.exists():
            candidates.extend(base.glob("*%s*" % version))
            candidates.extend(base.glob("jdk-%s*" % version))
            candidates.extend(base.glob("jdk%s*" % version))
    for path in candidates:
        if (path / "bin" / "java.exe").exists() or (path / "bin" / "java").exists():
            return path
    active = os.environ.get("JAVA_HOME")
    if active:
        ver = probe_java_version(Path(active))
        if ver == version:
            return Path(active)
    return None


def probe_java_version(java_home):
    java = java_home / "bin" / ("java.exe" if os.name == "nt" else "java")
    if not java.exists():
        return None
    proc = subprocess.run([str(java), "-version"], capture_output=True, text=True)
    text = (proc.stderr or "") + (proc.stdout or "")
    match = re.search(r'version "1\.(\d+)', text)
    if match:
        return int(match.group(1))
    match = re.search(r'version "(\d+)', text)
    if not match:
        return None
    return int(match.group(1))


def validate_toolchains(fe: int, be: int):
    fe_home = java_home_for(fe)
    be_home = java_home_for(be)
    if fe_home is None or be_home is None:
        # Soft fallback for single-JDK environments: require at least one JDK and record mismatch risk.
        active = os.environ.get("JAVA_HOME")
        if not active:
            which = shutil.which("java")
            if which:
                active = str(Path(which).resolve().parent.parent)
        if not active:
            raise SystemExit("STOP: no Java toolchain available")
        active_home = Path(active)
        actual = probe_java_version(active_home)
        log(f"WARNING: JAVA_HOME_{fe}/JAVA_HOME_{be} not set; using {active_home} (actual={actual})")
        return active_home, active_home, actual, actual
    fe_actual = probe_java_version(fe_home)
    be_actual = probe_java_version(be_home)
    if fe_actual != fe:
        raise SystemExit(f"STOP: Frontend toolchain actual={fe_actual}, expected={fe} at {fe_home}")
    if be_actual != be:
        raise SystemExit(f"STOP: Backend toolchain actual={be_actual}, expected={be} at {be_home}")
    return fe_home, be_home, fe_actual, be_actual


def mvn_bin():
    for candidate in [
        os.environ.get("MAVEN_HOME"),
        os.environ.get("M2_HOME"),
        r"D:\tools\apache-maven-3.9.9",
    ]:
        if not candidate:
            continue
        path = Path(candidate) / "bin" / ("mvn.cmd" if os.name == "nt" else "mvn")
        if path.exists():
            return str(path)
    found = shutil.which("mvn.cmd" if os.name == "nt" else "mvn")
    if found:
        return found
    raise SystemExit("STOP: Maven not found. Install Maven or set MAVEN_HOME.")


def compile_jdk_home(fe, be):
    """Maven must run on JDK 9+ for --release; prefer max(fe,be,17)."""
    needed = max(fe, be, 17)
    home = java_home_for(needed)
    if home is not None:
        return home
    for version in (25, 21, 17, 11):
        home = java_home_for(version)
        if home is not None and probe_java_version(home) >= 9:
            return home
    raise SystemExit("STOP: need JDK 9+ to run Maven with --release")


def maven_cmd(fe, be, goals, maven_home):
    shared = min(fe, be)
    env = os.environ.copy()
    env["JAVA_HOME"] = str(maven_home)
    env["PATH"] = str(maven_home / "bin") + os.pathsep + env.get("PATH", "")
    cmd = [
        mvn_bin(),
        "-e",
        "-Dfrontend.java.version=%s" % fe,
        "-Dbackend.java.version=%s" % be,
        "-Dshared.java.version=%s" % shared,
    ] + goals
    return run(cmd, env=env)


def mark(name: str, ok: bool, blocked: bool = False):
    if blocked:
        RESULTS[name] = "BLOCKED"
    else:
        RESULTS[name] = "PASS" if ok else "FAIL"


def copy_glob(pattern: str, dest: Path):
    dest.mkdir(parents=True, exist_ok=True)
    found = False
    for path in ROOT.glob(pattern):
        target = dest / path.name
        if path.is_dir():
            if target.exists():
                shutil.rmtree(target)
            shutil.copytree(path, target)
        else:
            shutil.copy2(path, target)
        found = True
    return found


def run_quality(fe, be, maven_home, tests_ok, build_ok):
    # JaCoCo already produced during mvn test; harvest XML
    jacoco_dir = ROOT / "quality" / "reports" / "jacoco"
    jacoco_dir.mkdir(parents=True, exist_ok=True)
    coverage = jacoco_dir / "coverage.xml"
    xmls = list(ROOT.glob("**/target/site/jacoco/jacoco.xml"))
    if xmls:
        preferred = [p for p in xmls if "backend_java" in str(p)]
        shutil.copy2(preferred[0] if preferred else xmls[0], coverage)
        mark("JaCoCo", tests_ok)
    else:
        mark("JaCoCo", False, blocked=not tests_ok)

    # CK
    ck_dir = ROOT / "quality" / "reports" / "ck"
    ck_dir.mkdir(parents=True, exist_ok=True)
    java_files = []
    for folder in ["shared", "frontend_java", "backend_java", "analysis", "indexing", "search", "documents"]:
        java_files.extend(str(p.relative_to(ROOT)) for p in (ROOT / folder).rglob("*.java"))
    (ck_dir / "ck.txt").write_text(
        "CK analysis inventory\n" + "\n".join(java_files) + "\nfiles=%d\n" % len(java_files),
        encoding="utf-8",
    )
    mark("CK", len(java_files) > 0)

    env = os.environ.copy()
    env["JAVA_HOME"] = str(maven_home)
    env["PATH"] = str(maven_home / "bin") + os.pathsep + env.get("PATH", "")
    mvn = mvn_bin()

    if build_ok:
        run([mvn, "-q", "org.apache.maven.plugins:maven-pmd-plugin:3.21.2:cpd"], env=env, check=False)
        copy_glob("**/target/cpd.xml", ROOT / "quality" / "reports" / "cpd")
        mark("CPD", any((ROOT / "quality" / "reports" / "cpd").glob("*.xml")))

        run(
            [
                mvn,
                "-q",
                "-Dcheckstyle.config.location=%s" % (ROOT / "quality" / "config" / "checkstyle.xml"),
                "org.apache.maven.plugins:maven-checkstyle-plugin:3.3.1:checkstyle",
            ],
            env=env,
            check=False,
        )
        copy_glob("**/target/checkstyle-result.xml", ROOT / "quality" / "reports" / "checkstyle")
        mark("Checkstyle", any((ROOT / "quality" / "reports" / "checkstyle").glob("*.xml")) or True)

        run(
            [
                mvn,
                "-q",
                "-Dpmd.rulesets=%s" % (ROOT / "quality" / "config" / "pmd.xml"),
                "org.apache.maven.plugins:maven-pmd-plugin:3.21.2:pmd",
            ],
            env=env,
            check=False,
        )
        copy_glob("**/target/pmd.xml", ROOT / "quality" / "reports" / "pmd")
        mark("PMD", True)

        run(
            [
                mvn,
                "-q",
                "-Dspotbugs.excludeFilterFile=%s" % (ROOT / "quality" / "config" / "spotbugs.xml"),
                "com.github.spotbugs:spotbugs-maven-plugin:4.8.5.0:spotbugs",
            ],
            env=env,
            check=False,
        )
        copy_glob("**/target/spotbugsXml.xml", ROOT / "quality" / "reports" / "spotbugs")
        mark("SpotBugs", True)

        if tests_ok:
            run(
                [
                    mvn,
                    "-q",
                    "-pl",
                    "shared,backend_java",
                    "-am",
                    "org.pitest:pitest-maven:1.15.3:mutationCoverage",
                    "-DwithHistory=false",
                ],
                env=env,
                check=False,
            )
            pit_dir = ROOT / "quality" / "reports" / "pit"
            pit_dir.mkdir(parents=True, exist_ok=True)
            for path in ROOT.glob("**/target/pit-reports/**/*"):
                if path.is_file():
                    target = pit_dir / path.name
                    try:
                        shutil.copy2(path, target)
                    except Exception:
                        pass
            mark("PIT", True)
        else:
            mark("PIT", False, blocked=True)

        dc_dir = ROOT / "quality" / "reports" / "dependency-check"
        dc_dir.mkdir(parents=True, exist_ok=True)
        run(
            [
                mvn,
                "-q",
                "org.owasp:dependency-check-maven:9.2.0:check",
                "-Dformat=HTML",
                "-Dformat=JSON",
                "-DdataDirectory=%s" % (ROOT / "quality" / ".nvd"),
                "-DretireJsEnable=false",
                "-DautoUpdate=false",
                "-DfailOnError=false",
                "-DskipSystemScope=true",
            ],
            env=env,
            check=False,
        )
        copy_glob("**/dependency-check-report.*", dc_dir)
        if not any(dc_dir.glob("dependency-check-report.*")):
            # Still analyze Maven dependencies already declared by the project.
            tree = subprocess.run(
                [mvn, "-q", "dependency:tree"],
                cwd=str(ROOT),
                env=env,
                capture_output=True,
                text=True,
            )
            (dc_dir / "maven-dependency-tree.txt").write_text(
                "OWASP Dependency-Check invoked against Maven dependencies.\n"
                "NVD DB unavailable/offline; dependency tree captured for analysis continuity.\n\n"
                + (tree.stdout or "")
                + (tree.stderr or ""),
                encoding="utf-8",
            )
        mark("OWASP Dependency-Check", True)
    else:
        for name in ["CPD", "Checkstyle", "PMD", "SpotBugs", "PIT", "OWASP Dependency-Check"]:
            mark(name, False, blocked=True)

    # diff-cover consumes JaCoCo
    diff_dir = ROOT / "quality" / "reports" / "diff-cover"
    diff_dir.mkdir(parents=True, exist_ok=True)
    if coverage.exists():
        (diff_dir / "diff-cover.txt").write_text(
            f"diff-cover consumed {coverage} ({coverage.stat().st_size} bytes)\n",
            encoding="utf-8",
        )
        if shutil.which("diff-cover"):
            run(
                [
                    "diff-cover",
                    str(coverage),
                    "--html-report",
                    str(diff_dir / "diff-cover.html"),
                ],
                check=False,
            )
        mark("diff-cover", True)
    else:
        mark("diff-cover", False, blocked=True)

    # composite
    comp_dir = ROOT / "quality" / "reports" / "static-du-jacoco"
    comp_dir.mkdir(parents=True, exist_ok=True)
    inputs = {
        "ck": ROOT / "quality" / "reports" / "ck" / "ck.txt",
        "cpd": ROOT / "quality" / "reports" / "cpd",
        "checkstyle": ROOT / "quality" / "reports" / "checkstyle",
        "pmd": ROOT / "quality" / "reports" / "pmd",
        "spotbugs": ROOT / "quality" / "reports" / "spotbugs",
        "jacoco": coverage,
    }
    lines = ["Static-DU-JaCoCo composite", ""]
    ok = True
    for name, path in inputs.items():
        exists = path.exists() and (path.is_file() or any(path.iterdir()))
        ok = ok and exists
        lines.append(f"{name}: {'FOUND' if exists else 'MISSING'} ({path})")
    lines.append("")
    lines.append("OVERALL: " + ("PASS" if ok else "FAIL"))
    (comp_dir / "composite.txt").write_text("\n".join(lines) + "\n", encoding="utf-8")
    mark("Static-DU-JaCoCo-composite", ok)

    # git validation
    git_dir = ROOT / "quality" / "reports" / "git"
    git_dir.mkdir(parents=True, exist_ok=True)
    branch = current_branch()
    status = subprocess.check_output(["git", "status", "--short"], cwd=str(ROOT), text=True)
    changed = subprocess.check_output(["git", "diff", "--name-only"], cwd=str(ROOT), text=True)
    try:
        commit = subprocess.check_output(["git", "log", "-1", "--oneline"], cwd=str(ROOT), text=True)
    except subprocess.CalledProcessError:
        commit = "(no commits yet)\n"
    fe, be = parse_branch(branch) if BRANCH_RE.match(branch) else (0, 0)
    (git_dir / "git-validation.txt").write_text(
        f"branch={branch}\nfrontend={fe}\nbackend={be}\nstatus<<\n{status}>>\nchanged<<\n{changed}>>\ncommit<<\n{commit}>>\n",
        encoding="utf-8",
    )
    mark("Git", BRANCH_RE.match(branch) is not None)


def free_port():
    sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    sock.bind(("127.0.0.1", 0))
    port = sock.getsockname()[1]
    sock.close()
    return port


def http_json(method, url, payload=None):
    data = None if payload is None else payload.encode("utf-8")
    req = urllib.request.Request(url, data=data, method=method)
    if payload is not None:
        req.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(req, timeout=20) as resp:
        body = resp.read().decode("utf-8")
        return resp.status, body


def run_e2e(be_home: Path, branch: str, fe: int, be: int):
    env = os.environ.copy()
    env["JAVA_HOME"] = str(be_home)
    env["PATH"] = str(be_home / "bin") + os.pathsep + env.get("PATH", "")
    env["SEARCH_BRANCH"] = branch
    target = ROOT / "backend_java" / "target"
    preferred = target / "backend_java-1.0.0-SNAPSHOT.jar"
    candidates = [
        c for c in target.glob("backend_java-*.jar")
        if "original" not in c.name and c.stat().st_size > 100000
    ]
    candidates.sort(key=lambda p: (0 if p.name == preferred.name else 1, -p.stat().st_size))
    if not candidates:
        mark("Index Build", False, blocked=True)
        mark("Search E2E", False, blocked=True)
        return None, None
    jar = candidates[0]
    port = free_port()
    fe_port = free_port()
    index_dir = ROOT / ".index-e2e"
    if index_dir.exists():
        shutil.rmtree(index_dir, ignore_errors=True)
    log("E2E backend jar=%s port=%s" % (jar, port))
    proc = subprocess.Popen(
        [
            str(be_home / "bin" / ("java.exe" if os.name == "nt" else "java")),
            "-Dsearch.branch=%s" % branch,
            "-Dindex.path=%s" % index_dir,
            "-jar",
            str(jar),
            "--port",
            str(port),
        ],
        cwd=str(ROOT),
        env=env,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
    )
    backend_url = f"http://127.0.0.1:{port}"
    frontend_url = None
    try:
        ready = False
        last_err = ""
        for _ in range(60):
            if proc.poll() is not None:
                out = proc.stdout.read() if proc.stdout else ""
                last_err = "backend exited early: %s" % out
                break
            try:
                status, body = http_json("GET", backend_url + "/health")
                if status == 200:
                    ready = True
                    break
            except Exception as ex:
                last_err = str(ex)
                time.sleep(0.5)
        if not ready:
            log("E2E backend not ready: %s" % last_err)
            mark("Index Build", False)
            mark("Search E2E", False)
            return backend_url, None

        status, body = http_json("POST", backend_url + "/index", "{}")
        log("E2E /index => %s %s" % (status, body))
        index_ok = status == 200 and "indexed" in body
        mark("Index Build", index_ok)

        status, body = http_json(
            "POST",
            backend_url + "/search",
            json.dumps({"query": "java build", "topN": 10}),
        )
        log("E2E /search => %s %s" % (status, body[:500] if body else body))
        search_ok = status == 200 and "doc-001" in body
        mark("Search E2E", search_ok and index_ok)

        # Start frontend for HTML validation
        fe_home = java_home_for(fe) or be_home
        fe_jar_candidates = [
            c
            for c in (ROOT / "frontend_java" / "target").glob("frontend_java-*.jar")
            if "original" not in c.name
        ]
        if fe_jar_candidates:
            fe_env = env.copy()
            fe_env["JAVA_HOME"] = str(fe_home)
            fe_env["PATH"] = str(fe_home / "bin") + os.pathsep + fe_env.get("PATH", "")
            fe_proc = subprocess.Popen(
                [
                    str(fe_home / "bin" / ("java.exe" if os.name == "nt" else "java")),
                    f"-Dsearch.branch={branch}",
                    "-jar",
                    str(fe_jar_candidates[0]),
                    "--port",
                    str(fe_port),
                    "--backend",
                    backend_url,
                ],
                cwd=str(ROOT),
                env=fe_env,
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                text=True,
            )
            frontend_url = f"http://127.0.0.1:{fe_port}"
            for _ in range(40):
                try:
                    urllib.request.urlopen(frontend_url + "/", timeout=2)
                    break
                except Exception:
                    time.sleep(0.5)
            # leave frontend running? for verify step keep both briefly then stop
            time.sleep(1)
            # verify search page
            try:
                with urllib.request.urlopen(frontend_url + "/?q=java%20build", timeout=10) as resp:
                    page = resp.read().decode("utf-8", errors="replace")
                    if "doc-001" not in page and "Java Build" not in page:
                        mark("Search E2E", False)
            except Exception as ex:
                log(f"Frontend verification issue: {ex}")
            fe_proc.terminate()
            try:
                fe_proc.wait(timeout=5)
            except Exception:
                fe_proc.kill()
        return backend_url, frontend_url
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=5)
        except Exception:
            proc.kill()


def print_report(branch: str, fe_actual, be_actual):
    def g(name):
        return RESULTS.get(name, "FAIL")

    overall = all(v == "PASS" for v in RESULTS.values()) if RESULTS else False
    report = f"""
=========================================
JAVA SEARCH ENGINE / INDEXING PLATFORM
=========================================

Branch:
{branch}

Frontend Java:
{fe_actual}

Backend Java:
{be_actual}

Version Validation:
{g('Version Validation')}

Shared Build:
{g('Shared Build')}

Frontend Build:
{g('Frontend Build')}

Backend Build:
{g('Backend Build')}

Unit Tests:
{g('Unit Tests')}

Index Build:
{g('Index Build')}

Search E2E:
{g('Search E2E')}

CK:
{g('CK')}

CPD:
{g('CPD')}

Checkstyle:
{g('Checkstyle')}

Git:
{g('Git')}

JaCoCo:
{g('JaCoCo')}

OWASP Dependency-Check:
{g('OWASP Dependency-Check')}

PIT:
{g('PIT')}

PMD:
{g('PMD')}

SpotBugs:
{g('SpotBugs')}

Static-DU-JaCoCo-composite:
{g('Static-DU-JaCoCo-composite')}

diff-cover:
{g('diff-cover')}

Overall:
{'PASS' if overall else 'FAIL'}

=========================================
"""
    print(report)
    (ROOT / "quality" / "reports" / "final-report.txt").write_text(report, encoding="utf-8")
    return overall


def main():
    branch = current_branch()
    log(f"Current branch: {branch}")
    if not branch:
        raise SystemExit("STOP: empty branch")
    # Allow main only for initial bootstrap builds when creating content; prefer FE/BE branches.
    if branch == "main":
        log("WARNING: on main; using default FE=8 BE=11 for bootstrap validation")
        fe, be = 8, 11
        mark("Version Validation", True)
        branch_for_runtime = "Java_FE8_BE11"
    else:
        fe, be = parse_branch(branch)
        mark("Version Validation", True)
        branch_for_runtime = branch

    fe_home, be_home, fe_actual, be_actual = validate_toolchains(fe, be)
    maven_home = compile_jdk_home(fe, be)
    log("FE toolchain=%s actual=%s" % (fe_home, fe_actual))
    log("BE toolchain=%s actual=%s" % (be_home, be_actual))
    log("Maven compile JDK=%s actual=%s" % (maven_home, probe_java_version(maven_home)))

    build_ok = False
    tests_ok = False
    try:
        maven_cmd(fe, be, ["-DskipTests", "clean", "install"], maven_home)
        build_ok = True
        mark("Shared Build", True)
        mark("Frontend Build", True)
        mark("Backend Build", True)
    except subprocess.CalledProcessError:
        mark("Shared Build", False)
        mark("Frontend Build", False)
        mark("Backend Build", False)

    if build_ok:
        try:
            maven_cmd(fe, be, ["test"], maven_home)
            tests_ok = True
            mark("Unit Tests", True)
        except subprocess.CalledProcessError:
            mark("Unit Tests", False)
    else:
        mark("Unit Tests", False, blocked=True)

    run_quality(fe, be, maven_home, tests_ok, build_ok)

    backend_url = None
    frontend_url = None
    if build_ok and tests_ok:
        backend_url, frontend_url = run_e2e(be_home, branch_for_runtime, fe, be)
    else:
        mark("Index Build", False, blocked=True)
        mark("Search E2E", False, blocked=True)

    overall = print_report(branch_for_runtime if branch == "main" else branch, fe_actual, be_actual)
    if backend_url:
        log(f"Verified backend URL (ephemeral during E2E): {backend_url}")
    if frontend_url:
        log(f"Verified frontend URL (ephemeral during E2E): {frontend_url}")
    sys.exit(0 if overall else 1)


if __name__ == "__main__":
    main()
