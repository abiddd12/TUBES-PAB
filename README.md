# Ruang Boga Mobile – Tugas Besar Pengembangan Aplikasi Bergerak

Aplikasi pemesanan untuk UMKM **Ruang Boga** (soft cookies, brownies, sandwich & salad).
Website pelanggan yang sudah berjalan: https://ruangboga.vercel.app (tidak diubah oleh tugas ini).

## Isi repository

| Folder | Isi |
|---|---|
| `ruangboga-api/` | REST API (Python Flask + MySQL), token auth, 27 endpoint, koleksi Postman di `docs/` |
| `ruangboga-android/` | Aplikasi Android (Kotlin, MVVM, Retrofit, ViewBinding) |

## Fitur aplikasi

**Pelanggan:** daftar & login, lihat menu (cari + filter kategori), detail menu & varian,
keranjang dengan promo *beli 5 Soft Cookies gratis 1*, checkout (ambil sendiri / diantar, QRIS / tunai),
riwayat pesanan, unggah bukti bayar QRIS, batalkan pesanan, hubungi admin lewat WhatsApp,
rating & ulasan menu setelah pesanan selesai, notifikasi saat status pesanan berubah.

**Admin:** dashboard ringkasan penjualan, kelola pesanan (ubah status, hapus),
kelola menu (tambah/ubah/hapus + unggah foto + varian harga + stok habis), kelola kategori,
laporan penjualan per periode + ekspor CSV, notifikasi pesanan baru.

## Menjalankan

1. **Database** – impor `ruangboga-api/database/ruangboga_api.sql` ke MySQL (phpMyAdmin/XAMPP).
2. **API** – di folder `ruangboga-api`:
   ```bash
   python -m venv .venv
   .venv\Scripts\activate        # Windows
   pip install -r requirements.txt
   copy .env.example .env        # lalu isi koneksi database
   python app.py                 # berjalan di http://0.0.0.0:5000
   ```
3. **Android** – buka folder `ruangboga-android` di Android Studio, ubah `BASE_URL`
   di `app/build.gradle.kts` menjadi IP laptop (contoh `http://192.168.1.13:5000/`),
   lalu Sync dan Run. HP dan laptop harus di jaringan yang sama.

Akun admin bawaan: `admin@ruangboga.com` / `admin12345`
