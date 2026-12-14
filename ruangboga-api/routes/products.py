"""Endpoint menu (produk). Melihat & mencari: semua orang. Kelola: admin.

Menambah/mengubah menu memakai multipart/form-data karena ada foto:
  name, description, category_id, is_available (1/0), image (file),
  variants = teks JSON, contoh: [{"label": "", "price": 17000}]
             atau [{"label": "Chocochips", "price": 32000}, {"label": "Brookiss", "price": 35000}]
"""
import json

from flask import Blueprint, request

from db import execute, get_db, query
from utils import (ApiError, admin_required, body, check, delete_image, image_url,
                   integer, ok, save_image, text)

bp = Blueprint("products", __name__, url_prefix="/api/products")
FOLDER = "products"


def product_json(p, variants):
    prices = [v["price"] for v in variants] or [0]
    return {
        "id": p["id"],
        "category_id": p["category_id"],
        "category_name": p["category_name"],
        "name": p["name"],
        "description": p["description"],
        "image_url": image_url(FOLDER, p["image"]),
        "is_available": bool(p["is_available"]),
        "price_min": min(prices),
        "price_max": max(prices),
        "variants": [{"id": v["id"], "label": v["label"], "price": v["price"]} for v in variants],
        "rating_avg": float(p["rating_avg"]) if p["rating_avg"] is not None else None,
        "rating_count": p["rating_count"],
    }


SELECT = ("SELECT p.*, c.name AS category_name, "
          "(SELECT ROUND(AVG(r.rating), 1) FROM reviews r WHERE r.product_id = p.id) AS rating_avg, "
          "(SELECT COUNT(*) FROM reviews r WHERE r.product_id = p.id) AS rating_count "
          "FROM products p JOIN categories c ON c.id = p.category_id ")


def variants_of(product_ids):
    if not product_ids:
        return {}
    marks = ",".join(["%s"] * len(product_ids))
    rows = query(f"SELECT id, product_id, label, price FROM product_variants "
                 f"WHERE product_id IN ({marks}) ORDER BY id", tuple(product_ids))
    grouped = {}
    for v in rows:
        grouped.setdefault(v["product_id"], []).append(v)
    return grouped


def find_product(product_id):
    p = query(SELECT + "WHERE p.id = %s", (product_id,), one=True)
    if not p:
        raise ApiError("Menu tidak ditemukan", 404)
    return p


def read_variants(raw, errors):
    """Membaca teks JSON varian dan memeriksa isinya."""
    try:
        items = json.loads(raw) if isinstance(raw, str) else raw
        assert isinstance(items, list) and 1 <= len(items) <= 20
    except (ValueError, AssertionError, TypeError):
        errors["variants"] = "Varian harus berupa daftar JSON berisi 1-20 varian"
        return None
    clean = []
    for v in items:
        label = str((v or {}).get("label", "")).strip()[:80]
        try:
            price = int(v.get("price"))
        except (TypeError, ValueError, AttributeError):
            price = -1
        if not 500 <= price <= 10_000_000:
            errors["variants"] = "Setiap varian wajib punya harga antara Rp500 dan Rp10.000.000"
            return None
        clean.append((label, price))
    if len(clean) > 1 and any(not label for label, _ in clean):
        errors["variants"] = "Kalau lebih dari 1 varian, setiap varian wajib diberi nama"
        return None
    return clean


def read_form(required):
    data, errors = body(), {}
    name = text(data, "name", errors, "Nama menu", required=required, min_len=2, max_len=120)
    description = text(data, "description", errors, "Deskripsi", required=False, max_len=500)
    category_id = integer(data, "category_id", errors, "Kategori", required=required, minimum=1)
    if category_id and not query("SELECT id FROM categories WHERE id = %s", (category_id,), one=True):
        errors["category_id"] = "Kategori tidak ditemukan"
    available = data.get("is_available")
    is_available = None if available in (None, "") else str(available).lower() in ("1", "true", "ya")
    variants = None
    if data.get("variants") not in (None, ""):
        variants = read_variants(data.get("variants"), errors)
    elif required:
        errors["variants"] = "Minimal 1 varian dengan harga"
    return name, description, category_id, is_available, variants, errors


# GET /api/products?search=cookie&category_id=1&available=1
@bp.get("")
def list_products():
    where, args = [], []
    search = (request.args.get("search") or "").strip()
    if search:
        where.append("(p.name LIKE %s OR p.description LIKE %s)")
        args += [f"%{search}%", f"%{search}%"]
    if request.args.get("category_id", "").isdigit():
        where.append("p.category_id = %s")
        args.append(int(request.args["category_id"]))
    if request.args.get("available") == "1":
        where.append("p.is_available = 1")
    sql = SELECT + ("WHERE " + " AND ".join(where) + " " if where else "") + \
        "ORDER BY c.sort_order, p.id"
    rows = query(sql, tuple(args))
    variants = variants_of([p["id"] for p in rows])
    return ok([product_json(p, variants.get(p["id"], [])) for p in rows],
              f"{len(rows)} menu ditemukan")


def load_product(product_id):
    p = find_product(product_id)
    return product_json(p, variants_of([p["id"]]).get(p["id"], []))


# GET /api/products/<id>
@bp.get("/<int:product_id>")
def get_product(product_id):
    return ok(load_product(product_id))


# POST /api/products  (multipart, foto wajib)
@bp.post("")
@admin_required
def create_product():
    name, description, category_id, is_available, variants, errors = read_form(required=True)
    check(errors)
    image = save_image(request.files.get("image"), FOLDER)
    db = get_db()
    try:
        new_id = execute(
            "INSERT INTO products (category_id, name, description, image, is_available) "
            "VALUES (%s, %s, %s, %s, %s)",
            (category_id, name, description, image, 1 if is_available is None else int(is_available)))
        for label, price in variants:
            execute("INSERT INTO product_variants (product_id, label, price) VALUES (%s, %s, %s)",
                    (new_id, label, price))
        db.commit()
    except Exception:
        db.rollback()
        delete_image(FOLDER, image)
        raise
    return ok(load_product(new_id), "Menu ditambahkan", 201)


# PUT /api/products/<id>  (multipart; kirim hanya field yang diubah, foto opsional)
@bp.put("/<int:product_id>")
@admin_required
def update_product(product_id):
    old = find_product(product_id)
    name, description, category_id, is_available, variants, errors = read_form(required=False)
    check(errors)
    new_image = save_image(request.files["image"], FOLDER) if request.files.get("image") else None
    fields = {"name": name, "description": description, "category_id": category_id,
              "image": new_image, "is_available": None if is_available is None else int(is_available)}
    fields = {k: v for k, v in fields.items() if v is not None}
    db = get_db()
    try:
        if fields:
            sets = ", ".join(f"{k} = %s" for k in fields)
            execute(f"UPDATE products SET {sets} WHERE id = %s", (*fields.values(), product_id))
        if variants is not None:
            execute("DELETE FROM product_variants WHERE product_id = %s", (product_id,))
            for label, price in variants:
                execute("INSERT INTO product_variants (product_id, label, price) VALUES (%s, %s, %s)",
                        (product_id, label, price))
        db.commit()
    except Exception:
        db.rollback()
        delete_image(FOLDER, new_image)
        raise
    if new_image:
        delete_image(FOLDER, old["image"])
    return ok(load_product(product_id), "Menu diperbarui")


# DELETE /api/products/<id>  (pesanan lama tetap menyimpan nama & harga menu)
@bp.delete("/<int:product_id>")
@admin_required
def delete_product(product_id):
    p = find_product(product_id)
    execute("DELETE FROM products WHERE id = %s", (product_id,))
    get_db().commit()
    delete_image(FOLDER, p["image"])
    return ok(None, "Menu dihapus")
