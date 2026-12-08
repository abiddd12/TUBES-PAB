"""Fungsi bantu yang dipakai semua endpoint: format respons, token, validasi, unggah foto."""
import hashlib
import os
import uuid
from functools import wraps

from flask import current_app, g, jsonify, request

from db import query


# ---------------------------------------------------------------------
# Format respons JSON yang seragam untuk SEMUA endpoint:
#   {"success": true|false, "message": "...", "data": ... }
# Kalau validasi gagal, ditambah "errors": {"nama_field": "pesan"}
# ---------------------------------------------------------------------
def ok(data=None, message="Berhasil", status=200):
    return jsonify({"success": True, "message": message, "data": data}), status


def fail(message, status=400, errors=None):
    body = {"success": False, "message": message, "data": None}
    if errors:
        body["errors"] = errors
    return jsonify(body), status


class ApiError(Exception):
    """Dilempar dari mana saja, lalu diubah menjadi respons fail() oleh error handler."""

    def __init__(self, message, status=400, errors=None):
        super().__init__(message)
        self.message, self.status, self.errors = message, status, errors


# ---------------------------------------------------------------------
# Token login
# ---------------------------------------------------------------------
def hash_token(token):
    return hashlib.sha256(token.encode()).hexdigest()


def current_user_from_token():
    """Membaca header 'Authorization: Bearer <token>' dan mencari pemiliknya."""
    header = request.headers.get("Authorization", "")
    if not header.startswith("Bearer "):
        return None
    token = header[7:].strip()
    if not token:
        return None
    return query(
        "SELECT u.id, u.name, u.email, u.phone, u.role, t.id AS token_id "
        "FROM api_tokens t JOIN users u ON u.id = t.user_id "
        "WHERE t.token_hash = %s AND t.expires_at > NOW()",
        (hash_token(token),), one=True)


def token_required(fn):
    """Endpoint hanya bisa diakses kalau mengirim token yang valid."""
    @wraps(fn)
    def wrapper(*args, **kwargs):
        user = current_user_from_token()
        if not user:
            raise ApiError("Silakan login terlebih dahulu", 401)
        g.user = user
        return fn(*args, **kwargs)
    return wrapper


def admin_required(fn):
    """Endpoint hanya untuk akun dengan role admin."""
    @wraps(fn)
    @token_required
    def wrapper(*args, **kwargs):
        if g.user["role"] != "admin":
            raise ApiError("Hanya admin yang boleh melakukan ini", 403)
        return fn(*args, **kwargs)
    return wrapper


# ---------------------------------------------------------------------
# Validasi input
# ---------------------------------------------------------------------
def body():
    """Mengambil isi request: JSON atau form (multipart untuk unggah foto)."""
    if request.is_json:
        return request.get_json(silent=True) or {}
    return request.form.to_dict()


def text(data, field, errors, label, required=True, min_len=1, max_len=255):
    value = str(data.get(field) or "").strip()
    if not value:
        if required:
            errors[field] = f"{label} wajib diisi"
        return None
    if len(value) < min_len:
        errors[field] = f"{label} minimal {min_len} karakter"
    elif len(value) > max_len:
        errors[field] = f"{label} maksimal {max_len} karakter"
    return value


def integer(data, field, errors, label, required=True, minimum=None, maximum=None):
    raw = data.get(field)
    if raw is None or str(raw).strip() == "":
        if required:
            errors[field] = f"{label} wajib diisi"
        return None
    try:
        value = int(str(raw).strip())
    except ValueError:
        errors[field] = f"{label} harus berupa angka"
        return None
    if minimum is not None and value < minimum:
        errors[field] = f"{label} minimal {minimum}"
    elif maximum is not None and value > maximum:
        errors[field] = f"{label} maksimal {maximum}"
    return value


def normalize_phone(raw):
    """08xxxx atau +628xxxx menjadi 628xxxx. Mengembalikan None kalau tidak valid."""
    digits = "".join(c for c in str(raw or "") if c.isdigit())
    if digits.startswith("0"):
        digits = "62" + digits[1:]
    if not digits.startswith("62") or not 10 <= len(digits) <= 15:
        return None
    return digits


def check(errors):
    if errors:
        raise ApiError("Data yang dikirim belum valid", 422, errors)


# ---------------------------------------------------------------------
# Unggah foto (menu dan bukti bayar)
# ---------------------------------------------------------------------
IMAGE_TYPES = {b"\xff\xd8\xff": ".jpg", b"\x89PNG": ".png", b"RIFF": ".webp"}


def save_image(file, folder):
    """Menyimpan foto ke uploads/<folder>/ dengan nama acak. Mengembalikan nama file."""
    if file is None or not file.filename:
        raise ApiError("Foto wajib dipilih", 422, {"image": "Foto wajib dipilih"})
    data = file.read()
    if len(data) > current_app.config["MAX_IMAGE_BYTES"]:
        raise ApiError("Ukuran foto maksimal 3 MB", 422, {"image": "Ukuran foto maksimal 3 MB"})
    ext = next((e for sig, e in IMAGE_TYPES.items() if data.startswith(sig)), None)
    if ext == ".webp" and data[8:12] != b"WEBP":
        ext = None
    if not ext:
        raise ApiError("Format foto harus JPG, PNG, atau WEBP", 422,
                       {"image": "Format foto harus JPG, PNG, atau WEBP"})
    name = uuid.uuid4().hex + ext
    path = os.path.join(current_app.config["UPLOAD_DIR"], folder, name)
    with open(path, "wb") as f:
        f.write(data)
    return name


def delete_image(folder, name):
    if name:
        path = os.path.join(current_app.config["UPLOAD_DIR"], folder, os.path.basename(name))
        if os.path.isfile(path):
            os.remove(path)


def image_url(folder, name):
    """URL lengkap foto, mengikuti alamat yang dipakai aplikasi (mis. 10.0.2.2 di emulator)."""
    return f"{request.host_url}uploads/{folder}/{name}" if name else None
