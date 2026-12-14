"""Ringkasan dashboard dan laporan penjualan untuk admin."""
import csv
import io
from datetime import date, datetime, timedelta

from flask import Blueprint, request

from db import query
from utils import admin_required, check, ok

bp = Blueprint("admin", __name__, url_prefix="/api/admin")

PAID = "('dibayar','diproses','selesai')"


# GET /api/admin/summary
@bp.get("/summary")
@admin_required
def summary():
    counts = {r["status"]: r["n"] for r in query(
        "SELECT status, COUNT(*) AS n FROM orders GROUP BY status")}
    today = query(f"SELECT COUNT(*) AS orders, COALESCE(SUM(subtotal), 0) AS revenue "
                  f"FROM orders WHERE DATE(created_at) = CURDATE() AND status IN {PAID}", one=True)
    month = query(f"SELECT COUNT(*) AS orders, COALESCE(SUM(subtotal), 0) AS revenue "
                  f"FROM orders WHERE YEAR(created_at) = YEAR(CURDATE()) "
                  f"AND MONTH(created_at) = MONTH(CURDATE()) AND status IN {PAID}", one=True)
    top = query(f"SELECT i.product_name, SUM(i.qty) AS qty FROM order_items i "
                f"JOIN orders o ON o.id = i.order_id WHERE o.status IN {PAID} "
                f"GROUP BY i.product_name ORDER BY qty DESC LIMIT 5")
    return ok({
        "orders_by_status": {s: counts.get(s, 0) for s in
                             ("baru", "dibayar", "diproses", "selesai", "dibatalkan")},
        "today": {"orders": today["orders"], "revenue": int(today["revenue"])},
        "this_month": {"orders": month["orders"], "revenue": int(month["revenue"])},
        "top_products": [{"name": t["product_name"], "qty": int(t["qty"])} for t in top],
    })


# ---------------------------------------------------------------------
# Laporan penjualan per periode
# Yang dihitung sebagai penjualan: pesanan berstatus dibayar, diproses, atau selesai.
# ---------------------------------------------------------------------
MAX_DAYS = 366


def read_period():
    """Membaca ?from=YYYY-MM-DD&to=YYYY-MM-DD. Default: awal bulan ini sampai hari ini."""
    errors, today = {}, date.today()

    def parse(field, default):
        raw = (request.args.get(field) or "").strip()
        if not raw:
            return default
        try:
            return datetime.strptime(raw, "%Y-%m-%d").date()
        except ValueError:
            errors[field] = "Format tanggal harus YYYY-MM-DD"
            return None

    start = parse("from", today.replace(day=1))
    end = parse("to", today)
    if start and end:
        if start > end:
            errors["to"] = "Tanggal akhir tidak boleh sebelum tanggal awal"
        elif (end - start).days + 1 > MAX_DAYS:
            errors["to"] = f"Rentang laporan maksimal {MAX_DAYS} hari"
    check(errors)
    # Batas atas memakai "< hari berikutnya" supaya pesanan jam 23:59 tetap terhitung
    return start, end, (start, end + timedelta(days=1))


# GET /api/admin/report?from=2026-12-01&to=2026-12-31
@bp.get("/report")
@admin_required
def report():
    start, end, span = read_period()
    where = f"o.created_at >= %s AND o.created_at < %s AND o.status IN {PAID}"
    total = query(f"SELECT COUNT(*) AS orders, COALESCE(SUM(o.subtotal), 0) AS revenue "
                  f"FROM orders o WHERE {where}", span, one=True)
    days = {r["day"]: r for r in query(
        f"SELECT DATE(o.created_at) AS day, COUNT(*) AS orders, SUM(o.subtotal) AS revenue "
        f"FROM orders o WHERE {where} GROUP BY DATE(o.created_at)", span)}
    daily = []
    d = start
    while d <= end:  # hari tanpa penjualan tetap ditampilkan dengan nilai 0
        r = days.get(d)
        daily.append({"date": d.isoformat(), "orders": r["orders"] if r else 0,
                      "revenue": int(r["revenue"]) if r else 0})
        d += timedelta(days=1)
    top = query(f"SELECT i.product_name, SUM(i.qty) AS qty, SUM(i.line_total) AS revenue "
                f"FROM order_items i JOIN orders o ON o.id = i.order_id WHERE {where} "
                f"GROUP BY i.product_name ORDER BY qty DESC, revenue DESC LIMIT 10", span)
    pay = {r["payment_method"]: r for r in query(
        f"SELECT o.payment_method, COUNT(*) AS orders, SUM(o.subtotal) AS revenue "
        f"FROM orders o WHERE {where} GROUP BY o.payment_method", span)}
    orders, revenue = total["orders"], int(total["revenue"])
    return ok({
        "from": start.isoformat(),
        "to": end.isoformat(),
        "orders": orders,
        "revenue": revenue,
        "average_order": round(revenue / orders) if orders else 0,
        "daily": daily,
        "top_products": [{"name": t["product_name"], "qty": int(t["qty"]),
                          "revenue": int(t["revenue"])} for t in top],
        "by_payment": {m: {"orders": pay[m]["orders"] if m in pay else 0,
                           "revenue": int(pay[m]["revenue"]) if m in pay else 0}
                       for m in ("qris", "cash")},
    }, f"Laporan {start:%d-%m-%Y} s.d. {end:%d-%m-%Y}")


# GET /api/admin/report/export?from=...&to=...
# Isi CSV dikirim di dalam respons JSON yang seragam; aplikasi yang menyimpannya menjadi file.
@bp.get("/report/export")
@admin_required
def export_report():
    start, end, span = read_period()
    rows = query(
        f"SELECT o.code, o.created_at, u.name AS customer, u.phone, o.fulfillment, "
        f"o.payment_method, o.status, o.subtotal, "
        f"(SELECT COALESCE(SUM(i.qty), 0) FROM order_items i WHERE i.order_id = o.id) AS qty "
        f"FROM orders o JOIN users u ON u.id = o.user_id "
        f"WHERE o.created_at >= %s AND o.created_at < %s AND o.status IN {PAID} "
        f"ORDER BY o.created_at, o.id", span)
    buf = io.StringIO()
    # Pemisah titik koma: Excel dengan pengaturan wilayah Indonesia membaca koma sebagai desimal
    writer = csv.writer(buf, delimiter=";", lineterminator="\r\n")
    writer.writerow(["Kode", "Tanggal", "Pelanggan", "No WA", "Cara ambil",
                     "Pembayaran", "Status", "Jumlah item", "Total (Rp)"])
    for r in rows:
        writer.writerow([r["code"], r["created_at"].strftime("%Y-%m-%d %H:%M"), r["customer"],
                         r["phone"], "Diantar" if r["fulfillment"] == "delivery" else "Ambil sendiri",
                         "QRIS" if r["payment_method"] == "qris" else "Tunai", r["status"],
                         int(r["qty"]), r["subtotal"]])
    writer.writerow([])
    writer.writerow(["TOTAL", "", "", "", "", "", "", sum(int(r["qty"]) for r in rows),
                     sum(r["subtotal"] for r in rows)])
    filename = f"laporan-ruangboga-{start:%Y%m%d}-{end:%Y%m%d}.csv"
    # \ufeff (BOM) di awal supaya Excel membaca huruf UTF-8 dengan benar
    return ok({"filename": filename, "rows": len(rows), "csv": "\ufeff" + buf.getvalue()},
              f"{len(rows)} pesanan diekspor")
