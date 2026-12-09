# Ruang Boga API

Web service REST API untuk aplikasi Android Ruang Boga (Tugas Besar Pengembangan Aplikasi Bergerak).
Dibuat dengan **Python Flask + MySQL**, login memakai **token**, password disimpan dalam bentuk **hash**.

Project ini terpisah dari website ruangboga.vercel.app dan memakai database sendiri (`ruangboga_api`).

## Menjalankan di laptop

1. **Nyalakan MySQL** di XAMPP Control Panel (klik Start pada MySQL).
2. **Import database**: buka http://localhost/phpmyadmin → tab **Import** → pilih `database/ruangboga_api.sql` → **Go**.
   Database `ruangboga_api` dibuat otomatis lengkap dengan 22 menu Ruang Boga.
3. **Siapkan Python** (sekali saja), di PowerShell dari folder `ruangboga-api`:
   ```
   py -m venv .venv
   .venv\Scripts\activate
   pip install -r requirements.txt
   copy .env.example .env
   ```
   Kalau MySQL XAMPP memakai password, isi `DB_PASSWORD` di file `.env`.
   Mode debug Flask default mati (`FLASK_DEBUG=0`). Nyalakan hanya saat mengembangkan di laptop sendiri,
   karena server dibuka ke seluruh WiFi dan debugger Werkzeug bisa menjalankan kode dari browser.
4. **Jalankan API**:
   ```
   .venv\Scripts\activate
   python app.py
   ```
   Buka http://127.0.0.1:5000/ — kalau muncul `"API berjalan"`, API sudah hidup.

Akun admin bawaan: **admin@ruangboga.com** / **admin12345** (ganti lewat `PUT /api/auth/me`).

## Alamat API dari aplikasi Android

| Menjalankan di | Base URL |
|---|---|
| Emulator Android Studio | `http://10.0.2.2:5000/` |
| HP asli (satu WiFi dengan laptop) | `http://<IP laptop>:5000/` — cek IP dengan `ipconfig` (IPv4 Address). Kalau tidak tersambung, izinkan Python di Windows Firewall. |

Karena memakai `http` (bukan `https`), di Android tambahkan `android:usesCleartextTraffic="true"` pada tag `<application>` di `AndroidManifest.xml`.

## Format respons

Semua endpoint mengembalikan format yang sama:

```json
{ "success": true, "message": "Login berhasil", "data": { ... } }
```

Kalau validasi gagal (status 422):

```json
{ "success": false, "message": "Data yang dikirim belum valid", "data": null,
  "errors": { "email": "Format email tidak valid" } }
```

Endpoint bertanda Token/Admin wajib mengirim header `Authorization: Bearer <token>`.

| Kode | Arti |
|---|---|
| 200 / 201 | Berhasil / data baru dibuat |
| 401 | Belum login atau token tidak berlaku |
| 403 | Bukan admin / bukan pemilik pesanan |
| 404 | Data tidak ditemukan |
| 409 | Konflik, misalnya kategori masih berisi menu |
| 422 | Data yang dikirim tidak valid |

## Daftar endpoint (27)

| No | Method | Endpoint | Akses | Keterangan |
|---|---|---|---|---|
| 1 | POST | `/api/auth/register` | Umum | Daftar akun pelanggan, mengembalikan token |
| 2 | POST | `/api/auth/login` | Umum | Login, mengembalikan token |
| 3 | POST | `/api/auth/logout` | Token | Menghapus token |
| 4 | GET | `/api/auth/me` | Token | Data akun yang login |
| 5 | PUT | `/api/auth/me` | Token | Ubah nama, nomor WA, password |
| 6 | GET | `/api/categories` | Umum | Daftar kategori |
| 7 | POST | `/api/categories` | Admin | Tambah kategori |
| 8 | PUT | `/api/categories/{id}` | Admin | Ubah kategori |
| 9 | DELETE | `/api/categories/{id}` | Admin | Hapus kategori (harus kosong) |
| 10 | GET | `/api/products?search=&category_id=&available=1` | Umum | Daftar dan pencarian menu |
| 11 | GET | `/api/products/{id}` | Umum | Detail menu + varian |
| 12 | POST | `/api/products` | Admin | Tambah menu + foto (form-data) |
| 13 | PUT | `/api/products/{id}` | Admin | Ubah menu, foto opsional (form-data) |
| 14 | DELETE | `/api/products/{id}` | Admin | Hapus menu |
| 15 | POST | `/api/orders` | Token | Buat pesanan (+ promo beli 5 gratis 1) |
| 16 | GET | `/api/orders?status=&search=` | Token | Pelanggan: pesanannya; admin: semua |
| 17 | GET | `/api/orders/{id}` | Token | Detail pesanan, bukti bayar, QRIS |
| 18 | PUT | `/api/orders/{id}/status` | Admin | Ubah status pesanan |
| 19 | PUT | `/api/orders/{id}/cancel` | Token | Pelanggan membatalkan (status baru) |
| 20 | DELETE | `/api/orders/{id}` | Admin | Hapus pesanan |
| 21 | POST | `/api/orders/{id}/proof` | Token | Unggah bukti bayar (form-data `image`) |
| 22 | GET | `/api/admin/summary` | Admin | Ringkasan pesanan dan pendapatan |
| 23 | GET | `/api/products/{id}/reviews` | Umum | Rata-rata rating dan daftar ulasan menu |
| 24 | POST | `/api/orders/{id}/reviews` | Token | Beri rating 1–5 + ulasan (pesanan sendiri, status selesai) |
| 25 | DELETE | `/api/reviews/{id}` | Token | Hapus ulasan (penulisnya atau admin) |
| 26 | GET | `/api/admin/report?from=&to=` | Admin | Laporan penjualan per periode (YYYY-MM-DD, maks. 366 hari) |
| 27 | GET | `/api/admin/report/export?from=&to=` | Admin | Isi CSV laporan (dalam JSON) untuk disimpan aplikasi |

Status pesanan: `baru` → `dibayar` → `diproses` → `selesai`, atau `dibatalkan`.

Laporan penjualan hanya menghitung pesanan berstatus `dibayar`, `diproses`, dan `selesai`.
File CSV memakai pemisah titik koma (`;`) supaya langsung terbaca di Excel berbahasa Indonesia.

## Dokumentasi Postman

Import `docs/RuangBoga_API.postman_collection.json` di Postman (File → Import).
Jalankan **Login pelanggan** dan **Login admin** dulu; token tersimpan otomatis di variabel koleksi.
Untuk request **Tambah menu** dan **Unggah bukti bayar**, pilih file gambar pada field `image`.

## Uji otomatis

Dengan API sedang berjalan, di jendela PowerShell lain:

```
pip install requests
python tests/test_api.py
```

Skrip ini mencoba semua endpoint (70 skenario, termasuk kasus gagal seperti token salah dan data tidak valid).
Catatan: skrip menambah data uji ke database; import ulang `ruangboga_api.sql` untuk mengosongkannya.

## Struktur folder

```
ruangboga-api/
├── app.py                 # titik masuk, daftar blueprint, penanganan error JSON
├── config.py              # pengaturan dari .env
├── db.py                  # koneksi MySQL
├── utils.py               # format respons, token, validasi, unggah foto
├── routes/
│   ├── auth.py            # register, login, logout, profil
│   ├── categories.py      # CRUD kategori
│   ├── products.py        # CRUD menu + pencarian
│   ├── orders.py          # pesanan, status, bukti bayar
│   ├── reviews.py         # rating dan ulasan menu
│   └── admin.py           # ringkasan dashboard, laporan penjualan, ekspor CSV
├── database/ruangboga_api.sql
├── docs/RuangBoga_API.postman_collection.json
├── tests/test_api.py
└── uploads/               # foto menu, bukti bayar, QRIS
```

## Database (9 tabel)

`users` → `api_tokens`, `orders` → `order_items`, `payment_proofs`;
`categories` → `products` → `product_variants`;
`reviews` (relasi ke `users`, `products`, `orders`).

Sudah punya database lama? Cukup jalankan `database/migrasi_reviews.sql` untuk menambah tabel `reviews` tanpa import ulang.
