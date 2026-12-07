"""Sign a release using Proton's repository-scoped RSA PKCS#8 key."""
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

def main():
    pem = os.environ.pop("PROTON_SIGNING_KEY").strip().encode()
    key = serialization.load_pem_private_key(pem, password=None)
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
