#!/usr/bin/env python3
import argparse
import base64
import glob
import hashlib
import json
import os
import re
import struct
import subprocess
import sys
import zipfile


APK_SIG_BLOCK_MAGIC = b"APK Sig Block 42"
APK_SIGNATURE_SCHEME_V2_ID = 0x7109871A
APK_SIGNATURE_SCHEME_V3_ID = 0xF05368C0
APK_SIGNATURE_SCHEME_V31_ID = 0x1B93AD61


def find_sdk_tool(tool_names):
    android_home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not android_home:
        for p in [
            "/usr/local/android-sdk",
            "/usr/local/lib/android/sdk",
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


def normalize_hex_sha256(raw_value):
    if not raw_value:
        return ""
    cleaned = re.sub(r"[^0-9a-fA-F]", "", raw_value).lower()
    if len(cleaned) == 64:
        return cleaned
    return ""


def parse_apksigner_text(sig_out):
    if not sig_out:
        return "UNKNOWN", ""

    dn_patterns = [
        r"Signer\s*(?:\([^)]*\)\s*)?#1(?:\s*\([^)]*\))?\s+certificate\s+DN:\s*(.+)",
        r"Certificate\s*#1\s+DN:\s*(.+)",
        r"Signer\s+#1\s+DN:\s*(.+)",
    ]
    sha_patterns = [
        r"Signer\s*(?:\([^)]*\)\s*)?#1(?:\s*\([^)]*\))?\s+certificate\s+SHA-256(?:\s+digest)?:\s*([0-9a-fA-F:\s]{64,120})",
        r"Signer\s+#1\s+SHA-256(?:\s+digest)?:\s*([0-9a-fA-F:\s]{64,120})",
        r"certificate\s+SHA-256(?:\s+digest)?:\s*([0-9a-fA-F:\s]{64,120})",
    ]

    signer_dn = "UNKNOWN"
    for pat in dn_patterns:
        m = re.search(pat, sig_out, flags=re.IGNORECASE)
        if m:
            candidate = m.group(1).strip()
            if candidate:
                signer_dn = candidate
                break

    cert_sha256 = ""
    for pat in sha_patterns:
        m = re.search(pat, sig_out, flags=re.IGNORECASE)
        if m:
            candidate = normalize_hex_sha256(m.group(1))
            if candidate:
                cert_sha256 = candidate
                break

    return signer_dn, cert_sha256


def subject_dn_from_der(cert_der):
    if not cert_der:
        return "UNKNOWN"
    try:
        res = subprocess.run(
            ["openssl", "x509", "-inform", "DER", "-noout", "-subject", "-nameopt", "RFC2253"],
            input=cert_der,
            capture_output=True,
            check=False,
        )
        if res.returncode == 0:
            raw = res.stdout.decode("utf-8", errors="replace").strip()
            raw = re.sub(r"^subject\s*=\s*", "", raw).strip()
            if raw:
                return re.sub(r",(?!\s)", ", ", raw)
    except FileNotFoundError:
        pass

    try:
        pem = (
            "-----BEGIN CERTIFICATE-----\n"
            + base64.encodebytes(cert_der).decode("ascii")
            + "-----END CERTIFICATE-----\n"
        )
        res = subprocess.run(
            ["keytool", "-printcert"],
            input=pem,
            capture_output=True,
            text=True,
            check=False,
        )
        if res.returncode == 0:
            m = re.search(r"Owner:\s*(.+)", res.stdout)
            if m:
                return m.group(1).strip()
    except FileNotFoundError:
        pass

    return "UNKNOWN"


def extract_first_pem_cert_info(pem_text):
    if not pem_text:
        return "UNKNOWN", ""
    m = re.search(
        r"-----BEGIN CERTIFICATE-----\s*([A-Za-z0-9+/=\s]+?)\s*-----END CERTIFICATE-----",
        pem_text,
    )
    if not m:
        return "UNKNOWN", ""
    b64_body = re.sub(r"\s+", "", m.group(1))
    try:
        cert_der = base64.b64decode(b64_body, validate=True)
    except Exception:
        return "UNKNOWN", ""
    cert_sha256 = hashlib.sha256(cert_der).hexdigest().lower()
    signer_dn = subject_dn_from_der(cert_der)
    return signer_dn, cert_sha256


def _parse_v2_v3_signers(block_bytes):
    certs = []
    if len(block_bytes) < 4:
        return certs
    signers_len = struct.unpack_from("<I", block_bytes, 0)[0]
    s_pos = 4
    s_end = min(len(block_bytes), s_pos + signers_len)
    while s_pos + 4 <= s_end:
        signer_len = struct.unpack_from("<I", block_bytes, s_pos)[0]
        signer_start = s_pos + 4
        signer_end = signer_start + signer_len
        if signer_end > s_end or signer_len < 4:
            break
        signed_data_len = struct.unpack_from("<I", block_bytes, signer_start)[0]
        sd_pos = signer_start + 4
        sd_end = min(signer_end, sd_pos + signed_data_len)
        if sd_pos + 4 <= sd_end:
            digests_len = struct.unpack_from("<I", block_bytes, sd_pos)[0]
            certs_len_pos = sd_pos + 4 + digests_len
            if certs_len_pos + 4 <= sd_end:
                certs_len = struct.unpack_from("<I", block_bytes, certs_len_pos)[0]
                c_pos = certs_len_pos + 4
                c_end = min(sd_end, c_pos + certs_len)
                if c_pos + 4 <= c_end:
                    c_len = struct.unpack_from("<I", block_bytes, c_pos)[0]
                    if c_pos + 4 + c_len <= c_end:
                        certs.append(block_bytes[c_pos + 4 : c_pos + 4 + c_len])
        s_pos = signer_end
    return certs


def extract_apk_signing_block_cert_info(apk_path):
    """
    Pure-Python fallback reading X.509 DER certificates directly from APK Signature Scheme
    v2/v3/v3.1 (APK Sig Block 42) or v1 JAR PKCS#7 blocks.
    """
    try:
        with open(apk_path, "rb") as f:
            file_size = os.fstat(f.fileno()).st_size
            tail_len = min(file_size, 65536 + 22)
            f.seek(file_size - tail_len)
            tail = f.read(tail_len)
            eocd_rel = tail.rfind(b"PK\x05\x06")
            if eocd_rel != -1 and eocd_rel + 20 <= len(tail):
                cd_offset = struct.unpack_from("<I", tail, eocd_rel + 16)[0]
                if 32 <= cd_offset <= file_size:
                    f.seek(cd_offset - 24)
                    footer_bytes = f.read(24)
                    if len(footer_bytes) == 24 and footer_bytes[8:24] == APK_SIG_BLOCK_MAGIC:
                        footer_size = struct.unpack_from("<Q", footer_bytes, 0)[0]
                        block_start = cd_offset - footer_size - 8
                        if block_start >= 0 and footer_size >= 32:
                            f.seek(block_start)
                            header_size = struct.unpack_from("<Q", f.read(8), 0)[0]
                            if header_size == footer_size:
                                pairs_len = footer_size - 24
                                pairs_data = f.read(pairs_len)
                                pos = 0
                                by_scheme = {}
                                while pos + 12 <= len(pairs_data):
                                    pair_len = struct.unpack_from("<Q", pairs_data, pos)[0]
                                    pair_id = struct.unpack_from("<I", pairs_data, pos + 8)[0]
                                    val_start = pos + 12
                                    val_end = pos + 8 + pair_len
                                    if pair_len < 4 or val_end > len(pairs_data):
                                        break
                                    if pair_id in (
                                        APK_SIGNATURE_SCHEME_V2_ID,
                                        APK_SIGNATURE_SCHEME_V3_ID,
                                        APK_SIGNATURE_SCHEME_V31_ID,
                                    ):
                                        certs = _parse_v2_v3_signers(pairs_data[val_start:val_end])
                                        if certs:
                                            by_scheme[pair_id] = certs
                                    pos = val_end
                                for scheme_id in (
                                    APK_SIGNATURE_SCHEME_V2_ID,
                                    APK_SIGNATURE_SCHEME_V3_ID,
                                    APK_SIGNATURE_SCHEME_V31_ID,
                                ):
                                    certs = by_scheme.get(scheme_id)
                                    if certs:
                                        cert_der = certs[-1] if scheme_id != APK_SIGNATURE_SCHEME_V2_ID else certs[0]
                                        return (
                                            subject_dn_from_der(cert_der),
                                            hashlib.sha256(cert_der).hexdigest().lower(),
                                        )
    except Exception:
        pass

    # v1 JAR signature block fallback
    try:
        with zipfile.ZipFile(apk_path, "r") as zf:
            sig_files = [
                n
                for n in zf.namelist()
                if n.upper().startswith("META-INF/")
                and n.upper().endswith((".RSA", ".DSA", ".EC"))
            ]
            for sf in sorted(sig_files):
                pkcs7_der = zf.read(sf)
                res = subprocess.run(
                    ["openssl", "pkcs7", "-inform", "DER", "-print_certs"],
                    input=pkcs7_der,
                    capture_output=True,
                    check=False,
                )
                if res.returncode == 0:
                    dn, sha = extract_first_pem_cert_info(
                        res.stdout.decode("utf-8", errors="replace")
                    )
                    if sha:
                        return dn, sha
    except Exception:
        pass

    return "UNKNOWN", ""


def extract_signer_info(apksigner, apk):
    """
    Verifies APK cryptographically using apksigner, then extracts Signer #1 DN and
    SHA-256 certificate digest robustly across all Android SDK build-tools versions.
    """
    sig_res = subprocess.run(
        [apksigner, "verify", "--verbose", "--print-certs", apk],
        capture_output=True,
        text=True,
        check=False,
    )
    combined_out = "\n".join(part for part in (sig_res.stdout, sig_res.stderr) if part)
    if sig_res.returncode != 0:
        return False, "UNKNOWN", "", combined_out, "apksigner verify failed"

    signer_dn, cert_sha256 = parse_apksigner_text(combined_out)
    note = ""

    if not cert_sha256 or signer_dn == "UNKNOWN":
        pem_res = subprocess.run(
            [apksigner, "verify", "--print-certs-pem", apk],
            capture_output=True,
            text=True,
            check=False,
        )
        pem_out = "\n".join(part for part in (pem_res.stdout, pem_res.stderr) if part)
        if pem_res.returncode == 0:
            pem_dn, pem_sha = extract_first_pem_cert_info(pem_out)
            if not cert_sha256 and pem_sha:
                cert_sha256 = pem_sha
                note = "extracted via apksigner --print-certs-pem"
            if signer_dn == "UNKNOWN" and pem_dn != "UNKNOWN":
                signer_dn = pem_dn

    if not cert_sha256 or signer_dn == "UNKNOWN":
        blk_dn, blk_sha = extract_apk_signing_block_cert_info(apk)
        if not cert_sha256 and blk_sha:
            cert_sha256 = blk_sha
            note = "extracted via APK Signing Block parser"
        if signer_dn == "UNKNOWN" and blk_dn != "UNKNOWN":
            signer_dn = blk_dn

    return True, signer_dn, cert_sha256, combined_out, note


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
    parser.add_argument(
        "--print-cert-sha256",
        metavar="APK_PATH",
        default="",
        help="Verify a single APK and print only Signer #1 SHA-256 certificate digest.",
    )
    parser.add_argument("apk_dir", nargs="?", default="", help="Directory containing APK files")
    parser.add_argument("expected_version_name", nargs="?", default="", help="Expected Android versionName")
    parser.add_argument("expected_version_code", nargs="?", default="", help="Expected Android versionCode")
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

    apksigner = find_sdk_tool(["apksigner"])
    if not apksigner:
        print("Error: Could not find apksigner tool in Android SDK build-tools.", file=sys.stderr)
        sys.exit(1)

    if args.print_cert_sha256:
        apk_path = args.print_cert_sha256
        if not os.path.isfile(apk_path):
            print(f"Error: APK file not found: {apk_path}", file=sys.stderr)
            sys.exit(1)
        verified, _, cert_sha256, combined_out, _ = extract_signer_info(apksigner, apk_path)
        if not verified or not cert_sha256:
            print(
                f"Error: Could not verify or extract Signer #1 SHA-256 from {apk_path}.\n{combined_out}",
                file=sys.stderr,
            )
            sys.exit(1)
        print(cert_sha256)
        sys.exit(0)

    if not args.apk_dir or not args.expected_version_name or not args.expected_version_code:
        parser.error("apk_dir, expected_version_name, and expected_version_code are required unless --print-cert-sha256 is used.")

    aapt = find_sdk_tool(["aapt", "aapt2"])
    if not aapt:
        print("Error: Could not find aapt/aapt2 tool in Android SDK build-tools.")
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

        verified, signer_dn, cert_sha256, combined_out, note = extract_signer_info(apksigner, apk)
        if not verified:
            print(f"  => SIGNATURE ERROR: apksigner verify failed:\n{combined_out}")
            failed = True
            continue

        if note:
            print(f"  - Cert extraction note: {note}")
        print(f"  - Signer #1 DN: {signer_dn}")
        print(f"  - Signer #1 SHA-256: {cert_sha256}")

        if not cert_sha256:
            print("  => SIGNATURE ERROR: Could not extract Signer #1 SHA-256 digest.")
            if combined_out.strip():
                print("  => Raw apksigner output:\n" + "\n".join("     " + line for line in combined_out.splitlines()[:40]))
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
