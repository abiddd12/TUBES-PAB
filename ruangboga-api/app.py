"""Web service REST API Ruang Boga.

Jalankan:  python app.py
Lalu buka http://127.0.0.1:5000/  (dari emulator Android: http://10.0.2.2:5000/)
"""
import os

from flask import Flask, send_from_directory
from werkzeug.exceptions import HTTPException

from config import Config
from db import close_db
from routes import admin, auth, categories, orders, products, reviews
from utils import ApiError, fail, ok


def create_app():
    app = Flask(__name__)
    app.config.from_object(Config)
    app.json.sort_keys = False
    app.json.ensure_ascii = False
    app.teardown_appcontext(close_db)

    for folder in ("products", "proofs"):
        os.makedirs(os.path.join(app.config["UPLOAD_DIR"], folder), exist_ok=True)

    for module in (auth, categories, products, orders, admin, reviews):
        app.register_blueprint(module.bp)

    @app.get("/")
    def index():
        return ok({"name": "Ruang Boga API", "version": "1.0"}, "API berjalan")

    # Foto menu, bukti bayar, dan QRIS
    @app.get("/uploads/<path:filename>")
    def uploads(filename):
        return send_from_directory(app.config["UPLOAD_DIR"], filename)

    # Semua error dikembalikan dalam format JSON yang sama
    @app.errorhandler(ApiError)
    def handle_api_error(e):
        return fail(e.message, e.status, e.errors)

    @app.errorhandler(HTTPException)
    def handle_http_error(e):
        messages = {404: "Alamat endpoint tidak ditemukan",
                    405: "Method tidak diizinkan untuk endpoint ini",
                    413: "Ukuran file terlalu besar (maksimal 3 MB)"}
        return fail(messages.get(e.code, e.description), e.code)

    @app.errorhandler(Exception)
    def handle_unexpected(e):
        app.logger.exception(e)
        return fail("Terjadi kesalahan di server", 500)

    return app


app = create_app()

if __name__ == "__main__":
    # host 0.0.0.0 supaya bisa diakses dari HP asli di jaringan WiFi yang sama
    # Debug hanya aktif kalau FLASK_DEBUG=1 di .env (untuk pengembangan di laptop sendiri)
    app.run(host="0.0.0.0", port=5000, debug=app.config["DEBUG"])
