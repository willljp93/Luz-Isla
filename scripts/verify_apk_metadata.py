#!/usr/bin/env python3
import argparse
import glob
import hashlib
import json
import os
import re
import subprocess
import sys


def find_sdk_tool(tool_names):
    android_home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not android_home:
        for p in [
            "/usr/local/android-sdk",
            "/opt/android/sdk",
            "/opt/android-sdk",
            "/root/android/sdk",
            os.path.expanduser("~/Android/Sdk"),
        ]:
            if os.path.exists(p):
                android_home = p
                break
    if not android_home:
        return None

    build_tools_dir = os.path.join(android_home, "build-tools")
    if not os.path.exists(build_tools_dir):
        return None

    versions = sorted(os.listdir(build_tools_dir), reverse=True)
    for v in versions:
        for tool in tool_names:
            candidate = os.path.join(build_tools_dir, v, tool)
            if os.path.exists(candidate):
                return candidate
    return None


def sha256_file(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest().lower()


def verify_sha256_manifest(manifest_path, apks):
    if not os.path.exists(manifest_path):
        print(f"Error: SHA-256 manifest file not found: {manifest_path}")
        return False

    expected_by_name = {}
    with open(manifest_path, "r", encoding="utf-8") as f:
        for raw in f:
            line = raw.strip()
            if not line:
                continue
            m = re.match(r"^([0-9a-fA-F]{64})\s+\*?(.+)$", line)
            if not m:
                print(f"Error: Invalid line in {manifest_path}: {line}")
                return False
            digest, fname = m.groups()
            expected_by_name[os.path.basename(fname.strip())] = digest.lower()

    ok = True
    for apk in apks:
        base = os.path.basename(apk)
        actual = sha256_file(apk)
        expected = expected_by_name.get(base)
        if not expected:
            print(f"  => SHA-256 MISMATCH: {base} missing from {manifest_path}")
            ok = False
        elif actual != expected:
            print(f"  => SHA-256 MISMATCH for {base}: actual={actual}, manifest={expected}")
            ok = False
        else:
            print(f"  => OK SHA-256 manifest matches {base}: {actual}")
    return ok


def detect_variant(apk_path):
    name = os.path.basename(apk_path).lower()
    for variant in ("arm64-v8a", "armeabi-v7a", "universal", "x86_64", "x86"):
        if variant in name:
            return variant
    return "unknown"


def main():
    parser = argparse.ArgumentParser(
        description="Verify Android APK metadata (aapt), cryptographic signature (apksigner), ABI variants, and SHA-256 manifests."
    )
    parser.add_argument("apk_dir", help="Directory containing APK files")
    parser.add_argument("expected_version_name", help="Expected Android versionName")
    parser.add_argument("expected_version_code", help="Expected Android versionCode")
    parser.add_argument(
        "expected_app_id",
        nargs="?",
        default="com.aistudio.luzisla.ijvapp",
        help="Expected Android package / applicationId",
    )
    parser.add_argument(
        "--require-variants",
        default="",
        help="Comma-separated list of required APK filename variants (e.g. arm64-v8a,armeabi-v7a,universal)",
    )
    parser.add_argument(
        "--expected-cert-sha256",
        default="",
        help="Expected Signer #1 certificate SHA-256 hex fingerprint (64 hex chars)",
    )
    parser.add_argument(
        "--require-non-debug-cert",
        action="store_true",
        help="Fail if Signer #1 DN indicates Android Debug certificate",
    )
    parser.add_argument(
        "--check-sha256-file",
        default="",
        help="Path to sha256sum manifest file to verify against APKs",
    )
    parser.add_argument(
        "--summary-json",
        default="",
        help="Optional output path to write verification summary JSON",
    )

    args = parser.parse_args()

    aapt = find_sdk_tool(["aapt", "aapt2"])
    if not aapt:
        print("Error: Could not find aapt/aapt2 tool in Android SDK build-tools.")
        sys.exit(1)

    apksigner = find_sdk_tool(["apksigner"])
    if not apksigner:
        print("Error: Could not find apksigner tool in Android SDK build-tools.")
        sys.exit(1)

    print(f"Using aapt tool: {aapt}")
    print(f"Using apksigner tool: {apksigner}")

    apks = sorted(
        set(
            glob.glob(os.path.join(args.apk_dir, "**/*.apk"), recursive=True)
            + glob.glob(os.path.join(args.apk_dir, "*.apk"))
        )
    )
    if not apks:
        print(f"Error: No APK files found in directory {args.apk_dir}")
        sys.exit(1)

    required_variants = [
        v.strip().lower() for v in args.require_variants.split(",") if v.strip()
    ]
    found_variants = {detect_variant(apk) for apk in apks}
    failed = False

    if required_variants:
        missing_variants = [v for v in required_variants if v not in found_variants]
        if missing_variants:
            print(
                f"Error: Missing required APK ABI variants: {', '.join(missing_variants)} "
                f"(found: {', '.join(sorted(found_variants))})"
            )
            failed = True

    expected_cert = re.sub(r"[:\s]", "", args.expected_cert_sha256).lower()
    if expected_cert and not re.fullmatch(r"[0-9a-f]{64}", expected_cert):
        print(f"Error: Invalid --expected-cert-sha256 format: {args.expected_cert_sha256}")
        sys.exit(1)

    observed_certs = set()
    observed_dns = set()
    apk_reports = []

    for apk in apks:
        print(f"\nInspecting APK: {apk}")
        res = subprocess.run([aapt, "dump", "badging", apk], capture_output=True, text=True, check=False)
        if res.returncode != 0:
            print(f"Error running aapt on {apk}: {res.stderr}")
            failed = True
            continue

        output = res.stdout
        pkg_match = re.search(
            r"package:\s+name='([^']+)'\s+versionCode='([^']+)'\s+versionName='([^']+)'",
            output,
        )
        if not pkg_match:
            name_m = re.search(r"package:\s+name='([^']+)'", output)
            code_m = re.search(r"versionCode='([^']+)'", output)
            vname_m = re.search(r"versionName='([^']+)'", output)
            pkg_name = name_m.group(1) if name_m else "UNKNOWN"
            v_code = code_m.group(1) if code_m else "UNKNOWN"
            v_name = vname_m.group(1) if vname_m else "UNKNOWN"
        else:
            pkg_name, v_code, v_name = pkg_match.groups()

        print(f"  - Package Name: {pkg_name} (Expected: {args.expected_app_id})")
        print(f"  - Version Code: {v_code} (Expected: {args.expected_version_code})")
        print(f"  - Version Name: {v_name} (Expected: {args.expected_version_name})")

        if pkg_name != args.expected_app_id:
            print("  => MISMATCH: Package name mismatch!")
            failed = True
        if str(v_code) != str(args.expected_version_code):
            print("  => MISMATCH: Version code mismatch!")
            failed = True
        if str(v_name) != str(args.expected_version_name):
            print("  => MISMATCH: Version name mismatch!")
            failed = True

        sig_res = subprocess.run(
            [apksigner, "verify", "--verbose", "--print-certs", apk],
            capture_output=True,
            text=True,
            check=False,
        )
        if sig_res.returncode != 0:
            print(f"  => SIGNATURE ERROR: apksigner verify failed:\n{sig_res.stderr or sig_res.stdout}")
            failed = True
            continue

        sig_out = sig_res.stdout
        dn_m = re.search(r"Signer #1 certificate DN:\s*(.+)", sig_out)
        sha256_m = re.search(r"Signer #1 certificate SHA-256 digest:\s*([0-9a-fA-F]{64})", sig_out)
        signer_dn = dn_m.group(1).strip() if dn_m else "UNKNOWN"
        cert_sha256 = sha256_m.group(1).lower() if sha256_m else ""

        print(f"  - Signer #1 DN: {signer_dn}")
        print(f"  - Signer #1 SHA-256: {cert_sha256}")

        if not cert_sha256:
            print("  => SIGNATURE ERROR: Could not extract Signer #1 SHA-256 digest.")
            failed = True
        else:
            observed_certs.add(cert_sha256)
            observed_dns.add(signer_dn)
            if expected_cert and cert_sha256 != expected_cert:
                print(f"  => SIGNATURE MISMATCH: expected {expected_cert}, got {cert_sha256}")
                failed = True

        if args.require_non_debug_cert and ("CN=Android Debug" in signer_dn or "O=Android" in signer_dn):
            print("  => SIGNATURE ERROR: Debug certificate is prohibited for official Release APKs.")
            failed = True

        apk_reports.append(
            {
                "file": os.path.basename(apk),
                "variant": detect_variant(apk),
                "package_name": pkg_name,
                "version_code": v_code,
                "version_name": v_name,
                "signer_dn": signer_dn,
                "cert_sha256": cert_sha256,
                "file_sha256": sha256_file(apk),
            }
        )

    if len(observed_certs) > 1:
        print(f"\nVerification FAILED: APKs do not share a single consistent signing certificate: {sorted(observed_certs)}")
        failed = True

    if args.check_sha256_file:
        print(f"\nChecking SHA-256 manifest: {args.check_sha256_file}")
        if not verify_sha256_manifest(args.check_sha256_file, apks):
            failed = True

    if args.summary_json:
        summary = {
            "verified": not failed,
            "expected_app_id": args.expected_app_id,
            "expected_version_name": args.expected_version_name,
            "expected_version_code": args.expected_version_code,
            "cert_sha256": next(iter(observed_certs), ""),
            "signer_dn": next(iter(observed_dns), ""),
            "apks": apk_reports,
        }
        with open(args.summary_json, "w", encoding="utf-8") as f:
            json.dump(summary, f, indent=2)

    if failed:
        print("\nVerification FAILED.")
        sys.exit(1)

    print("\nVerification SUCCESSFUL: All APKs passed metadata and cryptographic signature inspection.")
    sys.exit(0)


if __name__ == "__main__":
    main()
