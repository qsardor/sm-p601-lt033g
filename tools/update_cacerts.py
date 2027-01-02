#!/usr/bin/env python3
"""Refresh Android system/ca-certificates/files from Mozilla's CA bundle safely."""
import re
import shutil
import subprocess
import sys
from pathlib import Path


def main() -> int:
    if len(sys.argv) != 3:
        print(f"Usage: {sys.argv[0]} <cacert.pem> <target_cacerts_dir>")
        return 1

    pem_path = Path(sys.argv[1])
    target_dir = Path(sys.argv[2])
    if not pem_path.is_file() or not target_dir.is_dir():
        print("Missing input pem or target directory")
        return 1

    pem_text = pem_path.read_text(encoding="utf-8", errors="replace")
    certs = re.findall(
        r"-----BEGIN CERTIFICATE-----.*?-----END CERTIFICATE-----", pem_text, re.S
    )
    tmp_dir = Path("/tmp/cacerts_new")
    shutil.rmtree(tmp_dir, ignore_errors=True)
    tmp_dir.mkdir(parents=True, exist_ok=True)

    counts = {}
    for cert in certs:
        h = (
            subprocess.check_output(
                ["openssl", "x509", "-inform", "PEM", "-subject_hash_old", "-noout"],
                input=cert.encode(),
            )
            .decode()
            .strip()
        )
        idx = counts.get(h, 0)
        counts[h] = idx + 1
        meta = subprocess.check_output(
            ["openssl", "x509", "-inform", "PEM", "-noout", "-text", "-fingerprint"],
            input=cert.encode(),
        ).decode()
        # Android Conscrypt OpenSSLX509CertificateFactory requires PEM header on line 1
        # (anything before -----BEGIN CERTIFICATE----- is misparsed as binary DER -> WRONG_TAG)
        (tmp_dir / f"{h}.{idx}").write_text(cert.strip() + "\n" + meta, encoding="utf-8")

    generated = list(tmp_dir.glob("*"))
    print(f"Generated {len(generated)} Mozilla root CAs")
    if len(generated) < 80:
        print("Too few certificates generated; keeping existing cacerts untouched")
        return 0

    for old in target_dir.glob("*"):
        if old.is_file():
            old.unlink()
    for f in generated:
        shutil.copy2(f, target_dir / f.name)
    print(f"Swapped {len(generated)} fresh Mozilla root CAs into {target_dir}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
