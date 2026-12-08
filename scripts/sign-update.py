"""Sign a release using Proton's repository-scoped RSA PKCS#8 key."""
import base64
import binascii
import datetime
import hashlib
import os
import pathlib
import subprocess
import sys
import tempfile

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.x509.oid import NameOID

def read_private_key(value):
    # Mobile clipboard and secret import tools sometimes flatten or escape PEM lines.
    text = value.strip().lstrip("\ufeff").strip().replace("\\r", "").replace("\\n", "\n").strip()
    if text.startswith("-----BEGIN PRIVATE KEY-----") and text.endswith("-----END PRIVATE KEY-----"):
        text = text[len("-----BEGIN PRIVATE KEY-----"):-len("-----END PRIVATE KEY-----")]
    try:
        data = base64.b64decode("".join(text.split()), validate=True)
        if data.startswith(b"-----BEGIN PRIVATE KEY-----"):
            return serialization.load_pem_private_key(data, password=None)
        return serialization.load_der_private_key(data, password=None)
    except (ValueError, TypeError, binascii.Error):
        raise SystemExit("Signing secret could not be read. Copy the complete private key from the owner backup into the repository secret.") from None


def main():
    key = read_private_key(os.environ.pop("PROTON_SIGNING_KEY"))
    if not isinstance(key, rsa.RSAPrivateKey) or key.key_size < 3072:
        raise ValueError("Expected a Proton RSA key of 3072 bits or larger")
    name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "CORNOL GEXOR Android Updates")])
    pub = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
    serial = int.from_bytes(hashlib.sha256(pub).digest()[:19], "big") or 1
    # Fixed public fields and PKCS#1 v1.5 certificate signature reproduce the same
    # certificate on each clean runner. Android matches the certificate bytes.
    cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key())
            .serial_number(serial).not_valid_before(datetime.datetime(2025, 1, 1))
            .not_valid_after(datetime.datetime(2075, 1, 1)).sign(key, hashes.SHA256()))
    with tempfile.TemporaryDirectory(dir=os.getenv("RUNNER_TEMP")) as tmp:
        pk, crt = pathlib.Path(tmp, "key.der"), pathlib.Path(tmp, "cert.pem")
        pk.write_bytes(key.private_bytes(serialization.Encoding.DER, serialization.PrivateFormat.PKCS8,
                                         serialization.NoEncryption()))
        crt.write_bytes(cert.public_bytes(serialization.Encoding.PEM))
        signer = os.path.join(os.environ["ANDROID_HOME"], "build-tools", "35.0.0", "apksigner")
        subprocess.run([signer, "sign", "--key", str(pk), "--cert", str(crt),
                        "--out", sys.argv[2], sys.argv[1]], check=True)
        subprocess.run([signer, "verify", "--verbose", sys.argv[2]], check=True)
    print(cert.fingerprint(hashes.SHA256()).hex())

if __name__ == "__main__":
    main()
