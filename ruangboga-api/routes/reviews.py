"""Endpoint rating dan ulasan menu.

Aturan:
- Siapa saja boleh melihat ulasan sebuah menu.
- Pelanggan hanya boleh mengulas menu yang ada di pesanannya sendiri, dan pesanan itu
  harus sudah berstatus 'selesai'. Satu menu hanya bisa diulas satu kali per pesanan.
- Ulasan bisa dihapus oleh penulisnya sendiri atau oleh admin (moderasi).

Contoh isi POST /api/orders/<id>/reviews (JSON):
{ "product_id": 3, "rating": 5, "comment": "Cookies-nya lembut, cokelatnya lumer" }
"""
from flask import Blueprint, g

from db import execute, get_db, query
from utils import ApiError, body, check, integer, ok, text, token_required

bp = Blueprint("reviews", __name__, url_prefix="/api")


def review_json(r):
    return {
        "id": r["id"],
        "product_id": r["product_id"],
        "order_id": r["order_id"],
        "user_id": r["user_id"],
        "user_name": r["user_name"],
        "rating": r["rating"],
        "comment": r["comment"],
        "created_at": r["created_at"].isoformat(timespec="seconds"),
    }


SELECT = ("SELECT r.*, u.name AS user_name FROM reviews r "
          "JOIN users u ON u.id = r.user_id ")


def rating_summary(product_id):
    row = query("SELECT ROUND(AVG(rating), 1) AS avg_rating, COUNT(*) AS n "
                "FROM reviews WHERE product_id = %s", (product_id,), one=True)
    return (float(row["avg_rating"]) if row["avg_rating"] is not None else None), row["n"]


# GET /api/products/<id>/reviews  (umum)
@bp.get("/products/<int:product_id>/reviews")
def list_reviews(product_id):
    if not query("SELECT id FROM products WHERE id = %s", (product_id,), one=True):
        raise ApiError("Menu tidak ditemukan", 404)
    rows = query(SELECT + "WHERE r.product_id = %s ORDER BY r.created_at DESC, r.id DESC",
                 (product_id,))
    avg, count = rating_summary(product_id)
    return ok({"product_id": product_id, "rating_avg": avg, "rating_count": count,
               "reviews": [review_json(r) for r in rows]}, f"{count} ulasan")


# POST /api/orders/<id>/reviews  (pemesan, pesanan harus selesai)
@bp.post("/orders/<int:order_id>/reviews")
@token_required
def create_review(order_id):
    order = query("SELECT id, user_id, status FROM orders WHERE id = %s", (order_id,), one=True)
    # Pesanan milik orang lain dianggap tidak ada, sama seperti endpoint pesanan lain.
    if not order or order["user_id"] != g.user["id"]:
        raise ApiError("Pesanan tidak ditemukan", 404)
    if order["status"] != "selesai":
        raise ApiError("Ulasan hanya bisa diberikan setelah pesanan selesai", 409)

    data, errors = body(), {}
    product_id = integer(data, "product_id", errors, "Menu", minimum=1)
    rating = integer(data, "rating", errors, "Rating", minimum=1, maximum=5)
    comment = text(data, "comment", errors, "Ulasan", required=False, max_len=500)
    if product_id and "product_id" not in errors:
        in_order = query("SELECT id FROM order_items WHERE order_id = %s AND product_id = %s LIMIT 1",
                         (order_id, product_id), one=True)
        if not in_order:
            errors["product_id"] = "Menu ini tidak ada di pesanan tersebut"
    check(errors)

    if query("SELECT id FROM reviews WHERE order_id = %s AND product_id = %s",
             (order_id, product_id), one=True):
        raise ApiError("Menu ini sudah kamu ulas untuk pesanan ini", 409)

    new_id = execute("INSERT INTO reviews (user_id, product_id, order_id, rating, comment) "
                     "VALUES (%s, %s, %s, %s, %s)",
                     (g.user["id"], product_id, order_id, rating, comment))
    get_db().commit()
    return ok(review_json(query(SELECT + "WHERE r.id = %s", (new_id,), one=True)),
              "Terima kasih, ulasan tersimpan", 201)


# DELETE /api/reviews/<id>  (penulis ulasan atau admin)
@bp.delete("/reviews/<int:review_id>")
@token_required
def delete_review(review_id):
    r = query("SELECT id, user_id FROM reviews WHERE id = %s", (review_id,), one=True)
    if not r:
        raise ApiError("Ulasan tidak ditemukan", 404)
    if g.user["role"] != "admin" and r["user_id"] != g.user["id"]:
        raise ApiError("Hanya penulis ulasan atau admin yang boleh menghapus", 403)
    execute("DELETE FROM reviews WHERE id = %s", (review_id,))
    get_db().commit()
    return ok(None, "Ulasan dihapus")
