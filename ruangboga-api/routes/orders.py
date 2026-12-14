"""Endpoint pesanan dan bukti bayar.

Pelanggan: membuat pesanan, melihat & membatalkan pesanannya sendiri, unggah bukti bayar.
Admin: melihat semua pesanan, mengubah status, menghapus pesanan.

Contoh isi POST /api/orders (JSON):
{
  "fulfillment": "pickup",            // pickup = ambil sendiri, delivery = diantar
  "address": "",                      // wajib kalau delivery
  "payment_method": "qris",           // qris atau cash
  "note": "Diambil Sabtu jam 10",
  "items":      [{"variant_id": 1, "qty": 5}],
  "free_items": [{"variant_id": 3, "qty": 1}]   // promo beli 5 Soft Cookies gratis 1
}
"""
import random
import string
from datetime import datetime

from flask import Blueprint, current_app, g, request

from db import execute, get_db, query
from utils import (ApiError, admin_required, body, check, delete_image, image_url, ok,
                   save_image, text, token_required)

bp = Blueprint("orders", __name__, url_prefix="/api/orders")
FOLDER = "proofs"
STATUSES = ("baru", "dibayar", "diproses", "selesai", "dibatalkan")
MAX_PROOFS = 3


def new_code():
    """Kode pesanan, contoh RB261208-XYMZHU (sama dengan format website)."""
    suffix = "".join(random.choices(string.ascii_uppercase, k=6))
    return f"RB{datetime.now():%y%m%d}-{suffix}"


def find_order(order_id):
    """Mengambil pesanan. Pelanggan hanya boleh mengakses pesanannya sendiri."""
    order = query("SELECT o.*, u.name AS customer_name, u.phone AS customer_phone "
                  "FROM orders o JOIN users u ON u.id = o.user_id WHERE o.id = %s",
                  (order_id,), one=True)
    if not order or (g.user["role"] != "admin" and order["user_id"] != g.user["id"]):
        raise ApiError("Pesanan tidak ditemukan", 404)
    return order


def order_json(o, items=None, proofs=None):
    data = {
        "id": o["id"],
        "code": o["code"],
        "status": o["status"],
        "customer": {"id": o["user_id"], "name": o["customer_name"], "phone": o["customer_phone"]},
        "fulfillment": o["fulfillment"],
        "address": o["address"],
        "payment_method": o["payment_method"],
        "note": o["note"],
        "subtotal": o["subtotal"],
        "created_at": o["created_at"].isoformat(timespec="seconds"),
        "updated_at": o["updated_at"].isoformat(timespec="seconds"),
    }
    if items is not None:
        data["items"] = [{
            "product_id": i["product_id"], "variant_id": i["variant_id"],
            "product_name": i["product_name"], "variant_label": i["variant_label"],
            "unit_price": i["unit_price"], "qty": i["qty"], "line_total": i["line_total"],
            "is_free": bool(i["is_free"]),
        } for i in items]
    if proofs is not None:
        data["payment_proofs"] = [{"id": p["id"], "image_url": image_url(FOLDER, p["image"]),
                                   "created_at": p["created_at"].isoformat(timespec="seconds")}
                                  for p in proofs]
        data["qris_image_url"] = (f"{request.host_url}uploads/qris.jpg"
                                  if o["payment_method"] == "qris" else None)
    return data


def order_detail(order_id):
    o = find_order(order_id)
    items = query("SELECT * FROM order_items WHERE order_id = %s ORDER BY is_free, id", (order_id,))
    proofs = query("SELECT * FROM payment_proofs WHERE order_id = %s ORDER BY id", (order_id,))
    data = order_json(o, items, proofs)
    # Menandai menu yang sudah diulas, supaya aplikasi tahu tombol "Beri ulasan" mana yang tampil
    reviewed = {r["product_id"] for r in query(
        "SELECT product_id FROM reviews WHERE order_id = %s", (order_id,))}
    for item in data["items"]:
        item["reviewed"] = item["product_id"] in reviewed
    data["can_review"] = o["status"] == "selesai" and o["user_id"] == g.user["id"]
    return data


def load_variants(lines, field, errors):
    """Mengecek daftar {variant_id, qty} dan mengambil data menunya dari database."""
    if not isinstance(lines, list):
        errors[field] = "Harus berupa daftar"
        return []
    result = []
    for line in lines:
        try:
            vid, qty = int(line["variant_id"]), int(line["qty"])
        except (KeyError, TypeError, ValueError):
            errors[field] = "Setiap item wajib punya variant_id dan qty berupa angka"
            return []
        if not 1 <= qty <= 99:
            errors[field] = "Jumlah setiap item harus 1 sampai 99"
            return []
        v = query("SELECT v.id, v.label, v.price, p.id AS product_id, p.name, p.category_id, "
                  "p.is_available FROM product_variants v JOIN products p ON p.id = v.product_id "
                  "WHERE v.id = %s", (vid,), one=True)
        if not v:
            errors[field] = f"Menu dengan variant_id {vid} tidak ditemukan"
            return []
        if not v["is_available"]:
            errors[field] = f"{v['name']} sedang tidak tersedia"
            return []
        result.append((v, qty))
    return result


# POST /api/orders
@bp.post("")
@token_required
def create_order():
    data, errors = body(), {}
    cfg = current_app.config
    fulfillment = data.get("fulfillment")
    payment = data.get("payment_method")
    if fulfillment not in ("pickup", "delivery"):
        errors["fulfillment"] = "Pilih pickup (ambil sendiri) atau delivery (diantar)"
    if payment not in ("qris", "cash"):
        errors["payment_method"] = "Pilih qris atau cash"
    address = text(data, "address", errors, "Alamat", required=fulfillment == "delivery",
                   min_len=10, max_len=500)
    note = text(data, "note", errors, "Catatan", required=False, max_len=500)
    items = load_variants(data.get("items") or [], "items", errors)
    free = load_variants(data.get("free_items") or [], "free_items", errors)
    if not items and "items" not in errors:
        errors["items"] = "Keranjang masih kosong"

    # Promo: setiap PROMO_EVERY Soft Cookies, gratis 1 Soft Cookies seharga PROMO_FREE_PRICE
    promo_qty = sum(q for v, q in items if v["category_id"] == cfg["PROMO_CATEGORY_ID"])
    earned = promo_qty // cfg["PROMO_EVERY"]
    for v, _ in free:
        if v["category_id"] != cfg["PROMO_CATEGORY_ID"] or v["price"] != cfg["PROMO_FREE_PRICE"]:
            errors["free_items"] = "Gratisan harus Soft Cookies seharga Rp17.000"
    if sum(q for _, q in free) > earned:
        errors["free_items"] = (f"Gratisan melebihi jatah: {promo_qty} Soft Cookies "
                                f"memberi {earned} gratis")
    check(errors)

    subtotal = sum(v["price"] * q for v, q in items)
    db = get_db()
    try:
        order_id = execute(
            "INSERT INTO orders (code, user_id, fulfillment, address, note, payment_method, subtotal) "
            "VALUES (%s, %s, %s, %s, %s, %s, %s)",
            (new_code(), g.user["id"], fulfillment, address if fulfillment == "delivery" else None,
             note, payment, subtotal))
        for lines, is_free in ((items, 0), (free, 1)):
            for v, q in lines:
                price = 0 if is_free else v["price"]
                execute("INSERT INTO order_items (order_id, product_id, variant_id, product_name, "
                        "variant_label, unit_price, qty, line_total, is_free) "
                        "VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s)",
                        (order_id, v["product_id"], v["id"], v["name"], v["label"],
                         price, q, price * q, is_free))
        db.commit()
    except Exception:
        db.rollback()
        raise
    return ok(order_detail(order_id), "Pesanan dibuat", 201)


# GET /api/orders?status=baru&search=RB2612
@bp.get("")
@token_required
def list_orders():
    where, args = [], []
    if g.user["role"] != "admin":
        where.append("o.user_id = %s")
        args.append(g.user["id"])
    status = request.args.get("status")
    if status:
        if status not in STATUSES:
            raise ApiError("Status tidak dikenal", 422, {"status": "Pilih: " + ", ".join(STATUSES)})
        where.append("o.status = %s")
        args.append(status)
    search = (request.args.get("search") or "").strip()
    if search:
        where.append("(o.code LIKE %s OR u.name LIKE %s)")
        args += [f"%{search}%", f"%{search}%"]
    rows = query("SELECT o.*, u.name AS customer_name, u.phone AS customer_phone, "
                 "(SELECT COUNT(*) FROM order_items i WHERE i.order_id = o.id) AS item_count, "
                 "(SELECT COUNT(*) FROM payment_proofs p WHERE p.order_id = o.id) AS proof_count "
                 "FROM orders o JOIN users u ON u.id = o.user_id "
                 + ("WHERE " + " AND ".join(where) + " " if where else "")
                 + "ORDER BY o.created_at DESC, o.id DESC", tuple(args))
    data = []
    for o in rows:
        item = order_json(o)
        item["item_count"], item["proof_count"] = o["item_count"], o["proof_count"]
        data.append(item)
    return ok(data, f"{len(data)} pesanan")


# GET /api/orders/<id>
@bp.get("/<int:order_id>")
@token_required
def get_order(order_id):
    return ok(order_detail(order_id))


# PUT /api/orders/<id>/status  (admin)  body: {"status": "diproses"}
@bp.put("/<int:order_id>/status")
@admin_required
def update_status(order_id):
    find_order(order_id)
    status = body().get("status")
    if status not in STATUSES:
        raise ApiError("Status tidak dikenal", 422, {"status": "Pilih: " + ", ".join(STATUSES)})
    execute("UPDATE orders SET status = %s WHERE id = %s", (status, order_id))
    get_db().commit()
    return ok(order_detail(order_id), f"Status pesanan menjadi {status}")


# PUT /api/orders/<id>/cancel  (pelanggan, hanya saat status masih baru)
@bp.put("/<int:order_id>/cancel")
@token_required
def cancel_order(order_id):
    o = find_order(order_id)
    if o["status"] != "baru":
        raise ApiError("Pesanan yang sudah dibayar atau diproses tidak bisa dibatalkan. "
                       "Hubungi admin lewat WhatsApp.", 409)
    execute("UPDATE orders SET status = 'dibatalkan' WHERE id = %s", (order_id,))
    get_db().commit()
    return ok(order_detail(order_id), "Pesanan dibatalkan")


# DELETE /api/orders/<id>  (admin)
@bp.delete("/<int:order_id>")
@admin_required
def delete_order(order_id):
    find_order(order_id)
    proofs = query("SELECT image FROM payment_proofs WHERE order_id = %s", (order_id,))
    execute("DELETE FROM orders WHERE id = %s", (order_id,))
    get_db().commit()
    for p in proofs:
        delete_image(FOLDER, p["image"])
    return ok(None, "Pesanan dihapus")


# POST /api/orders/<id>/proof  (multipart, field "image")
@bp.post("/<int:order_id>/proof")
@token_required
def upload_proof(order_id):
    o = find_order(order_id)
    if o["user_id"] != g.user["id"]:
        raise ApiError("Hanya pemesan yang bisa mengunggah bukti bayar", 403)
    if o["status"] == "dibatalkan":
        raise ApiError("Pesanan sudah dibatalkan", 409)
    count = query("SELECT COUNT(*) AS n FROM payment_proofs WHERE order_id = %s",
                  (order_id,), one=True)["n"]
    if count >= MAX_PROOFS:
        raise ApiError(f"Maksimal {MAX_PROOFS} bukti bayar per pesanan", 409)
    name = save_image(request.files.get("image"), FOLDER)
    execute("INSERT INTO payment_proofs (order_id, image) VALUES (%s, %s)", (order_id, name))
    get_db().commit()
    return ok(order_detail(order_id), "Bukti bayar terkirim", 201)
