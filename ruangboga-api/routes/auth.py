"""Endpoint akun: registrasi, login, logout, profil."""
import secrets
from datetime import datetime, timedelta

from flask import Blueprint, current_app, g
from werkzeug.security import check_password_hash, generate_password_hash

from db import execute, get_db, query
from utils import (ApiError, body, check, hash_token, normalize_phone, ok, text,
                   token_required)

bp = Blueprint("auth", __name__, url_prefix="/api/auth")


def user_json(u):
    return {"id": u["id"], "name": u["name"], "email": u["email"],
            "phone": u["phone"], "role": u["role"]}


def issue_token(user_id):
    """Membuat token acak. Token asli dikirim ke aplikasi, yang disimpan hanya hash-nya."""
    token = secrets.token_hex(32)
    expires = datetime.now() + timedelta(days=current_app.config["TOKEN_DAYS"])
    execute("INSERT INTO api_tokens (user_id, token_hash, expires_at) VALUES (%s, %s, %s)",
            (user_id, hash_token(token), expires))
    return token, expires


# POST /api/auth/register  -> daftar akun pelanggan baru
@bp.post("/register")
def register():
    data, errors = body(), {}
    name = text(data, "name", errors, "Nama", min_len=2, max_len=100)
    email = text(data, "email", errors, "Email", max_len=120)
    phone_raw = text(data, "phone", errors, "Nomor WhatsApp", max_len=20)
    password = text(data, "password", errors, "Password", min_len=8, max_len=100)
    if email and ("@" not in email or "." not in email.split("@")[-1]):
        errors["email"] = "Format email tidak valid"
    phone = normalize_phone(phone_raw) if phone_raw else None
    if phone_raw and not phone:
        errors["phone"] = "Nomor WhatsApp tidak valid, contoh 081234567890"
    if email and "email" not in errors and query(
            "SELECT id FROM users WHERE email = %s", (email.lower(),), one=True):
        errors["email"] = "Email sudah terdaftar"
    check(errors)

    user_id = execute(
        "INSERT INTO users (name, email, phone, password_hash, role) VALUES (%s, %s, %s, %s, 'pelanggan')",
        (name, email.lower(), phone, generate_password_hash(password)))
    token, expires = issue_token(user_id)
    get_db().commit()
    user = query("SELECT * FROM users WHERE id = %s", (user_id,), one=True)
    return ok({"token": token, "expires_at": expires.isoformat(timespec="seconds"),
               "user": user_json(user)}, "Registrasi berhasil", 201)


# POST /api/auth/login  -> login, mengembalikan token
@bp.post("/login")
def login():
    data, errors = body(), {}
    email = text(data, "email", errors, "Email")
    password = text(data, "password", errors, "Password")
    check(errors)
    user = query("SELECT * FROM users WHERE email = %s", (email.lower(),), one=True)
    if not user or not check_password_hash(user["password_hash"], password):
        raise ApiError("Email atau password salah", 401)
    token, expires = issue_token(user["id"])
    get_db().commit()
    return ok({"token": token, "expires_at": expires.isoformat(timespec="seconds"),
               "user": user_json(user)}, "Login berhasil")


# POST /api/auth/logout  -> token yang dipakai dihapus, tidak bisa dipakai lagi
@bp.post("/logout")
@token_required
def logout():
    execute("DELETE FROM api_tokens WHERE id = %s", (g.user["token_id"],))
    get_db().commit()
    return ok(None, "Logout berhasil")


# GET /api/auth/me  -> data akun yang sedang login
@bp.get("/me")
@token_required
def me():
    return ok(user_json(g.user))


# PUT /api/auth/me  -> ubah nama, nomor WhatsApp, atau password
@bp.put("/me")
@token_required
def update_me():
    data, errors = body(), {}
    name = text(data, "name", errors, "Nama", required=False, min_len=2, max_len=100)
    phone_raw = text(data, "phone", errors, "Nomor WhatsApp", required=False, max_len=20)
    new_password = text(data, "new_password", errors, "Password baru", required=False,
                        min_len=8, max_len=100)
    phone = normalize_phone(phone_raw) if phone_raw else None
    if phone_raw and not phone:
        errors["phone"] = "Nomor WhatsApp tidak valid, contoh 081234567890"
    if new_password:
        current = text(data, "current_password", errors, "Password lama")
        row = query("SELECT password_hash FROM users WHERE id = %s", (g.user["id"],), one=True)
        if current and not check_password_hash(row["password_hash"], current):
            errors["current_password"] = "Password lama salah"
    if not (name or phone or new_password) and not errors:
        errors["name"] = "Tidak ada data yang diubah"
    check(errors)

    if name:
        execute("UPDATE users SET name = %s WHERE id = %s", (name, g.user["id"]))
    if phone:
        execute("UPDATE users SET phone = %s WHERE id = %s", (phone, g.user["id"]))
    if new_password:
        execute("UPDATE users SET password_hash = %s WHERE id = %s",
                (generate_password_hash(new_password), g.user["id"]))
    get_db().commit()
    user = query("SELECT * FROM users WHERE id = %s", (g.user["id"],), one=True)
    return ok(user_json(user), "Profil diperbarui")
