"""Pengaturan aplikasi, dibaca dari file .env (lihat .env.example)."""
import os

from dotenv import load_dotenv

load_dotenv()

BASE_DIR = os.path.dirname(os.path.abspath(__file__))


class Config:
    DB_HOST = os.getenv("DB_HOST", "127.0.0.1")
    DB_PORT = int(os.getenv("DB_PORT", "3306"))
    DB_USER = os.getenv("DB_USER", "root")
    DB_PASSWORD = os.getenv("DB_PASSWORD", "")
    DB_NAME = os.getenv("DB_NAME", "ruangboga_api")

    # Mode debug Flask. Default mati: debugger interaktif Werkzeug bisa menjalankan
    # kode Python dari browser, dan server ini dibuka ke seluruh WiFi (host 0.0.0.0).
    DEBUG = os.getenv("FLASK_DEBUG", "0").strip().lower() in ("1", "true", "yes")

    # Lama token login berlaku (hari)
    TOKEN_DAYS = int(os.getenv("TOKEN_DAYS", "30"))

    # Folder foto menu dan bukti bayar
    UPLOAD_DIR = os.path.join(BASE_DIR, "uploads")
    MAX_IMAGE_BYTES = 3 * 1024 * 1024          # 3 MB per foto
    MAX_CONTENT_LENGTH = 4 * 1024 * 1024       # batas ukuran satu request

    # Promo: setiap beli 5 Soft Cookies, gratis 1 Soft Cookies seharga Rp17.000
    PROMO_CATEGORY_ID = 1
    PROMO_EVERY = 5
    PROMO_FREE_PRICE = 17000
