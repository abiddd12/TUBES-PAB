"""Koneksi database MySQL. Satu koneksi dibuka per request lalu ditutup."""
import pymysql
from flask import current_app, g


def get_db():
    if "db" not in g:
        cfg = current_app.config
        g.db = pymysql.connect(
            host=cfg["DB_HOST"],
            port=cfg["DB_PORT"],
            user=cfg["DB_USER"],
            password=cfg["DB_PASSWORD"],
            database=cfg["DB_NAME"],
            charset="utf8mb4",
            cursorclass=pymysql.cursors.DictCursor,
            autocommit=False,
        )
    return g.db


def close_db(_exc=None):
    db = g.pop("db", None)
    if db is not None:
        db.close()


def query(sql, args=None, one=False):
    """Menjalankan SELECT dan mengembalikan list of dict (atau satu dict)."""
    with get_db().cursor() as cur:
        cur.execute(sql, args or ())
        rows = cur.fetchall()
    return (rows[0] if rows else None) if one else rows


def execute(sql, args=None):
    """Menjalankan INSERT/UPDATE/DELETE. Mengembalikan id baris baru (untuk INSERT)."""
    with get_db().cursor() as cur:
        cur.execute(sql, args or ())
        return cur.lastrowid
