"""Endpoint kategori menu. Melihat: semua orang. Menambah/mengubah/menghapus: admin."""
from flask import Blueprint

from db import execute, get_db, query
from utils import ApiError, admin_required, body, check, integer, ok, text

bp = Blueprint("categories", __name__, url_prefix="/api/categories")


def find_category(category_id):
    cat = query("SELECT c.id, c.name, c.sort_order, COUNT(p.id) AS product_count "
                "FROM categories c LEFT JOIN products p ON p.category_id = c.id "
                "WHERE c.id = %s GROUP BY c.id", (category_id,), one=True)
    if not cat:
        raise ApiError("Kategori tidak ditemukan", 404)
    return cat


def read_form(required):
    data, errors = body(), {}
    name = text(data, "name", errors, "Nama kategori", required=required, min_len=2, max_len=80)
    sort_order = integer(data, "sort_order", errors, "Urutan", required=False, minimum=0, maximum=999)
    return name, sort_order, errors


def name_taken(name, exclude_id=0):
    return query("SELECT id FROM categories WHERE name = %s AND id <> %s",
                 (name, exclude_id), one=True) is not None


# GET /api/categories
@bp.get("")
def list_categories():
    rows = query("SELECT c.id, c.name, c.sort_order, COUNT(p.id) AS product_count "
                 "FROM categories c LEFT JOIN products p ON p.category_id = c.id "
                 "GROUP BY c.id ORDER BY c.sort_order, c.name")
    return ok(rows)


# POST /api/categories
@bp.post("")
@admin_required
def create_category():
    name, sort_order, errors = read_form(required=True)
    if name and name_taken(name):
        errors["name"] = "Nama kategori sudah dipakai"
    check(errors)
    new_id = execute("INSERT INTO categories (name, sort_order) VALUES (%s, %s)",
                     (name, sort_order or 0))
    get_db().commit()
    return ok(find_category(new_id), "Kategori ditambahkan", 201)


# PUT /api/categories/<id>
@bp.put("/<int:category_id>")
@admin_required
def update_category(category_id):
    find_category(category_id)
    name, sort_order, errors = read_form(required=False)
    if name and name_taken(name, category_id):
        errors["name"] = "Nama kategori sudah dipakai"
    check(errors)
    if name:
        execute("UPDATE categories SET name = %s WHERE id = %s", (name, category_id))
    if sort_order is not None:
        execute("UPDATE categories SET sort_order = %s WHERE id = %s", (sort_order, category_id))
    get_db().commit()
    return ok(find_category(category_id), "Kategori diperbarui")


# DELETE /api/categories/<id>  -> ditolak kalau masih ada menu di dalamnya
@bp.delete("/<int:category_id>")
@admin_required
def delete_category(category_id):
    cat = find_category(category_id)
    if cat["product_count"]:
        raise ApiError(f"Kategori masih berisi {cat['product_count']} menu. "
                       "Pindahkan atau hapus menunya dulu.", 409)
    execute("DELETE FROM categories WHERE id = %s", (category_id,))
    get_db().commit()
    return ok(None, "Kategori dihapus")
