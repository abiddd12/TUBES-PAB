"""Uji otomatis semua endpoint. Jalankan saat API hidup:  python tests/test_api.py
Memakai database ruangboga_api yang baru diimport (akan menambah data uji)."""
import io
import json
import sys
import time

import requests

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:5000"
passed = failed = 0


def check(name, resp, status, cond=True):
    global passed, failed
    try:
        body = resp.json()
        same_shape = {"success", "message", "data"} <= body.keys()
    except ValueError:
        body, same_shape = resp.text[:200], False
    good = resp.status_code == status and same_shape and cond
    passed += good
    failed += not good
    print(("OK  " if good else "GAGAL"), resp.request.method, resp.request.path_url, "->",
          resp.status_code, "" if good else body)
    return body


def auth(token):
    return {"Authorization": f"Bearer {token}"}


# 1x1 piksel PNG untuk uji unggah foto
PNG = bytes.fromhex("89504e470d0a1a0a0000000d4948445200000001000000010806000000"
                    "1f15c4890000000d49444154789c6360000002000154a24f5d0000000049454e44ae426082")
email = f"pelanggan{int(time.time())}@mail.com"

# ---- Auth
check("register invalid", requests.post(f"{BASE}/api/auth/register", json={"email": "x"}), 422)
r = check("register", requests.post(f"{BASE}/api/auth/register", json={
    "name": "Pelanggan Uji", "email": email, "phone": "081234567890", "password": "rahasia123"}), 201)
check("register dobel", requests.post(f"{BASE}/api/auth/register", json={
    "name": "Pelanggan Uji", "email": email, "phone": "081234567890", "password": "rahasia123"}), 422)
check("login salah", requests.post(f"{BASE}/api/auth/login",
                                   json={"email": email, "password": "salah"}), 401)
r = check("login pelanggan", requests.post(f"{BASE}/api/auth/login",
                                           json={"email": email, "password": "rahasia123"}), 200)
cust = r["data"]["token"]
r = check("login admin", requests.post(f"{BASE}/api/auth/login",
                                       json={"email": "admin@ruangboga.com", "password": "admin12345"}), 200)
admin = r["data"]["token"]
check("me tanpa token", requests.get(f"{BASE}/api/auth/me"), 401)
check("me", requests.get(f"{BASE}/api/auth/me", headers=auth(cust)), 200)
check("ubah profil", requests.put(f"{BASE}/api/auth/me", headers=auth(cust),
                                  json={"name": "Pelanggan Baru"}), 200)

# ---- Kategori
r = check("list kategori", requests.get(f"{BASE}/api/categories"), 200)
check("tambah kategori oleh pelanggan", requests.post(f"{BASE}/api/categories", headers=auth(cust),
                                                      json={"name": "Minuman"}), 403)
r = check("tambah kategori", requests.post(f"{BASE}/api/categories", headers=auth(admin),
                                           json={"name": "Minuman", "sort_order": 7}), 201)
cat_id = r["data"]["id"]
check("ubah kategori", requests.put(f"{BASE}/api/categories/{cat_id}", headers=auth(admin),
                                    json={"name": "Minuman Dingin"}), 200)
check("hapus kategori berisi menu", requests.delete(f"{BASE}/api/categories/1", headers=auth(admin)), 409)

# ---- Produk
r = check("list menu", requests.get(f"{BASE}/api/products"), 200, )
check("cari menu", requests.get(f"{BASE}/api/products", params={"search": "brownies"}), 200)
r = check("filter kategori", requests.get(f"{BASE}/api/products", params={"category_id": 1}), 200)
check("detail menu", requests.get(f"{BASE}/api/products/14"), 200)
check("menu tidak ada", requests.get(f"{BASE}/api/products/9999"), 404)
check("tambah menu tanpa foto", requests.post(f"{BASE}/api/products", headers=auth(admin), data={
    "name": "Es Teh", "category_id": cat_id, "variants": json.dumps([{"label": "", "price": 8000}])}), 422)
r = check("tambah menu", requests.post(f"{BASE}/api/products", headers=auth(admin), data={
    "name": "Es Teh", "category_id": cat_id, "description": "Teh manis dingin",
    "variants": json.dumps([{"label": "Regular", "price": 8000}, {"label": "Large", "price": 12000}])},
    files={"image": ("teh.png", io.BytesIO(PNG), "image/png")}), 201)
prod_id = r["data"]["id"]
check("ubah menu", requests.put(f"{BASE}/api/products/{prod_id}", headers=auth(admin), data={
    "is_available": "0", "variants": json.dumps([{"label": "", "price": 9000}])}), 200,
    True)
check("hapus menu", requests.delete(f"{BASE}/api/products/{prod_id}", headers=auth(admin)), 200)
check("hapus kategori kosong", requests.delete(f"{BASE}/api/categories/{cat_id}", headers=auth(admin)), 200)

# ---- Pesanan (variant_id 1 = Classic Cookies 17rb, 3 = Oh So-Chocolatey 17rb, 7 = Midnight 18rb)
check("pesan tanpa token", requests.post(f"{BASE}/api/orders", json={}), 401)
check("gratis tanpa jatah", requests.post(f"{BASE}/api/orders", headers=auth(cust), json={
    "fulfillment": "pickup", "payment_method": "qris",
    "items": [{"variant_id": 1, "qty": 4}], "free_items": [{"variant_id": 3, "qty": 1}]}), 422)
check("gratis 18rb ditolak", requests.post(f"{BASE}/api/orders", headers=auth(cust), json={
    "fulfillment": "pickup", "payment_method": "qris",
    "items": [{"variant_id": 1, "qty": 5}], "free_items": [{"variant_id": 7, "qty": 1}]}), 422)
check("diantar tanpa alamat", requests.post(f"{BASE}/api/orders", headers=auth(cust), json={
    "fulfillment": "delivery", "payment_method": "qris", "items": [{"variant_id": 1, "qty": 1}]}), 422)
r = check("buat pesanan + promo", requests.post(f"{BASE}/api/orders", headers=auth(cust), json={
    "fulfillment": "pickup", "payment_method": "qris", "note": "Ambil Sabtu",
    "items": [{"variant_id": 1, "qty": 5}, {"variant_id": 30, "qty": 1}],
    "free_items": [{"variant_id": 3, "qty": 1}]}), 201)
order = r["data"]
assert order["subtotal"] == 5 * 17000 + 32000, order["subtotal"]
check("list pesanan saya", requests.get(f"{BASE}/api/orders", headers=auth(cust)), 200)
check("detail pesanan", requests.get(f"{BASE}/api/orders/{order['id']}", headers=auth(cust)), 200)
check("unggah bukti", requests.post(f"{BASE}/api/orders/{order['id']}/proof", headers=auth(cust),
                                    files={"image": ("bukti.png", io.BytesIO(PNG), "image/png")}), 201)
check("unggah bukan gambar", requests.post(f"{BASE}/api/orders/{order['id']}/proof", headers=auth(cust),
                                           files={"image": ("x.txt", io.BytesIO(b"halo"), "text/plain")}), 422)
check("pelanggan ubah status", requests.put(f"{BASE}/api/orders/{order['id']}/status",
                                            headers=auth(cust), json={"status": "selesai"}), 403)
check("admin list + filter", requests.get(f"{BASE}/api/orders", headers=auth(admin),
                                          params={"status": "baru", "search": "RB"}), 200)
check("admin ubah status", requests.put(f"{BASE}/api/orders/{order['id']}/status",
                                        headers=auth(admin), json={"status": "dibayar"}), 200)
check("batal setelah dibayar", requests.put(f"{BASE}/api/orders/{order['id']}/cancel", headers=auth(cust)), 409)
r = check("pesanan kedua", requests.post(f"{BASE}/api/orders", headers=auth(cust), json={
    "fulfillment": "delivery", "address": "Jl. Mawar No. 10, Bogor", "payment_method": "cash",
    "items": [{"variant_id": 7, "qty": 2}]}), 201)
check("batalkan pesanan", requests.put(f"{BASE}/api/orders/{r['data']['id']}/cancel", headers=auth(cust)), 200)
check("admin hapus pesanan", requests.delete(f"{BASE}/api/orders/{r['data']['id']}", headers=auth(admin)), 200)
check("ringkasan admin", requests.get(f"{BASE}/api/admin/summary", headers=auth(admin)), 200)
check("endpoint salah", requests.get(f"{BASE}/api/tidak-ada"), 404)

# ---- Rating & ulasan (pesanan pertama: Classic Cookies, menu variant 30, gratis Oh So-Chocolatey)
oid = order["id"]
reviewed_pid = order["items"][0]["product_id"]
second_pid = next(i["product_id"] for i in order["items"] if i["product_id"] != reviewed_pid)
outside_pid = next(p["id"] for p in requests.get(f"{BASE}/api/products").json()["data"]
                   if p["id"] not in {i["product_id"] for i in order["items"]})
check("ulasan sebelum selesai", requests.post(f"{BASE}/api/orders/{oid}/reviews", headers=auth(cust),
                                              json={"product_id": reviewed_pid, "rating": 5}), 409)
check("admin selesaikan pesanan", requests.put(f"{BASE}/api/orders/{oid}/status", headers=auth(admin),
                                               json={"status": "selesai"}), 200)
check("ulasan tanpa token", requests.post(f"{BASE}/api/orders/{oid}/reviews",
                                          json={"product_id": reviewed_pid, "rating": 5}), 401)
check("ulasan pesanan orang lain", requests.post(f"{BASE}/api/orders/{oid}/reviews", headers=auth(admin),
                                                 json={"product_id": reviewed_pid, "rating": 5}), 404)
check("ulasan rating 6", requests.post(f"{BASE}/api/orders/{oid}/reviews", headers=auth(cust),
                                       json={"product_id": reviewed_pid, "rating": 6}), 422)
check("ulasan menu di luar pesanan", requests.post(f"{BASE}/api/orders/{oid}/reviews", headers=auth(cust),
                                                   json={"product_id": outside_pid, "rating": 4}), 422)
r = check("beri ulasan", requests.post(f"{BASE}/api/orders/{oid}/reviews", headers=auth(cust), json={
    "product_id": reviewed_pid, "rating": 5, "comment": "Lembut, cokelatnya lumer"}), 201)
review_id = r["data"]["id"]
check("ulasan dobel", requests.post(f"{BASE}/api/orders/{oid}/reviews", headers=auth(cust),
                                    json={"product_id": reviewed_pid, "rating": 4}), 409)
check("daftar ulasan menu", requests.get(f"{BASE}/api/products/{reviewed_pid}/reviews"), 200,
      requests.get(f"{BASE}/api/products/{reviewed_pid}/reviews").json()["data"]["rating_count"] == 1)
check("ulasan menu tidak ada", requests.get(f"{BASE}/api/products/9999/reviews"), 404)
check("rating di detail menu", requests.get(f"{BASE}/api/products/{reviewed_pid}"), 200,
      requests.get(f"{BASE}/api/products/{reviewed_pid}").json()["data"]["rating_avg"] == 5.0)
detail = requests.get(f"{BASE}/api/orders/{oid}", headers=auth(cust)).json()["data"]
check("tanda sudah diulas", requests.get(f"{BASE}/api/orders/{oid}", headers=auth(cust)), 200,
      detail["can_review"] and any(i["reviewed"] for i in detail["items"]))
r = requests.post(f"{BASE}/api/auth/register", json={"name": "Pelanggan Lain", "email": "lain" + email,
                                                     "phone": "081298765432", "password": "rahasia123"})
other = r.json()["data"]["token"]
check("hapus ulasan orang lain", requests.delete(f"{BASE}/api/reviews/{review_id}", headers=auth(other)), 403)
r = check("ulasan menu kedua", requests.post(f"{BASE}/api/orders/{oid}/reviews", headers=auth(cust),
                                             json={"product_id": second_pid, "rating": 3}), 201)
check("pemilik hapus ulasan", requests.delete(f"{BASE}/api/reviews/{r['data']['id']}", headers=auth(cust)), 200)
check("admin hapus ulasan", requests.delete(f"{BASE}/api/reviews/{review_id}", headers=auth(admin)), 200)
check("hapus ulasan tidak ada", requests.delete(f"{BASE}/api/reviews/{review_id}", headers=auth(admin)), 404)

# ---- Laporan penjualan (pesanan pertama sudah selesai -> terhitung penjualan)
today = time.strftime("%Y-%m-%d")
check("laporan default bulan ini", requests.get(f"{BASE}/api/admin/report", headers=auth(admin)), 200)
r = check("laporan hari ini", requests.get(f"{BASE}/api/admin/report", headers=auth(admin),
                                           params={"from": today, "to": today}), 200)
check("laporan berisi pesanan selesai", requests.get(f"{BASE}/api/admin/report", headers=auth(admin),
                                                     params={"from": today, "to": today}), 200,
      r["data"]["orders"] >= 1 and r["data"]["revenue"] >= order["subtotal"]
      and len(r["data"]["daily"]) == 1 and len(r["data"]["top_products"]) > 0)
check("laporan oleh pelanggan", requests.get(f"{BASE}/api/admin/report", headers=auth(other)), 403)
check("laporan format tanggal salah", requests.get(f"{BASE}/api/admin/report", headers=auth(admin),
                                                   params={"from": "10-12-2026"}), 422)
check("laporan tanggal terbalik", requests.get(f"{BASE}/api/admin/report", headers=auth(admin),
                                               params={"from": "2026-12-10", "to": "2026-12-01"}), 422)
check("laporan lebih dari 366 hari", requests.get(f"{BASE}/api/admin/report", headers=auth(admin),
                                                  params={"from": "2024-01-01", "to": "2026-01-01"}), 422)
r = check("ekspor CSV", requests.get(f"{BASE}/api/admin/report/export", headers=auth(admin),
                                     params={"from": today, "to": today}), 200)
check("isi CSV", requests.get(f"{BASE}/api/admin/report/export", headers=auth(admin),
                              params={"from": today, "to": today}), 200,
      r["data"]["rows"] >= 1 and r["data"]["csv"].startswith("﻿Kode;Tanggal")
      and order["code"] in r["data"]["csv"])

# ---- Logout
check("logout", requests.post(f"{BASE}/api/auth/logout", headers=auth(cust)), 200)
check("token setelah logout", requests.get(f"{BASE}/api/auth/me", headers=auth(cust)), 401)

print(f"\n{passed} lulus, {failed} gagal")
sys.exit(1 if failed else 0)
