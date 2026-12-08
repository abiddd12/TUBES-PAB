"""Ringkasan untuk dashboard admin di aplikasi."""
from flask import Blueprint

from db import query
from utils import admin_required, ok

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
