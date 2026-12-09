-- =====================================================================
-- Database web service Ruang Boga (Tugas Besar Pengembangan Aplikasi Bergerak)
-- Import file ini di phpMyAdmin (tab Import) atau lewat:
--   mysql -u root < database/ruangboga_api.sql
-- Database ini TERPISAH dari database website ruangboga.vercel.app.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS ruangboga_api CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE ruangboga_api;
SET NAMES utf8mb4;

DROP TABLE IF EXISTS reviews, payment_proofs, order_items, orders, product_variants, products, categories, api_tokens, users;

-- ---------------------------------------------------------------------
-- 1. users: akun pelanggan dan admin. Password disimpan dalam bentuk hash.
-- ---------------------------------------------------------------------
CREATE TABLE users (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  name          VARCHAR(100) NOT NULL,
  email         VARCHAR(120) NOT NULL UNIQUE,
  phone         VARCHAR(20)  NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role          ENUM('admin','pelanggan') NOT NULL DEFAULT 'pelanggan',
  created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 2. api_tokens: token login. Yang disimpan hanya hash SHA-256 dari token,
--    jadi kalau database bocor, token aslinya tetap tidak diketahui.
-- ---------------------------------------------------------------------
CREATE TABLE api_tokens (
  id          INT AUTO_INCREMENT PRIMARY KEY,
  user_id     INT NOT NULL,
  token_hash  CHAR(64) NOT NULL UNIQUE,
  created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expires_at  DATETIME NOT NULL,
  CONSTRAINT fk_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 3. categories: kategori menu (Soft Cookies, Brownies, dst.)
-- ---------------------------------------------------------------------
CREATE TABLE categories (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  name       VARCHAR(80) NOT NULL UNIQUE,
  sort_order INT NOT NULL DEFAULT 0
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 4. products: menu. Harga ada di tabel product_variants.
-- ---------------------------------------------------------------------
CREATE TABLE products (
  id           INT AUTO_INCREMENT PRIMARY KEY,
  category_id  INT NOT NULL,
  name         VARCHAR(120) NOT NULL,
  description  VARCHAR(500) NULL,
  image        VARCHAR(255) NULL,
  is_available TINYINT(1) NOT NULL DEFAULT 1,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories(id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 5. product_variants: ukuran/rasa beserta harganya. Menu tanpa varian
--    tetap punya 1 baris dengan label kosong.
-- ---------------------------------------------------------------------
CREATE TABLE product_variants (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  product_id INT NOT NULL,
  label      VARCHAR(80) NOT NULL DEFAULT '',
  price      INT NOT NULL,
  CONSTRAINT fk_variants_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 6. orders: pesanan milik pelanggan
-- ---------------------------------------------------------------------
CREATE TABLE orders (
  id             INT AUTO_INCREMENT PRIMARY KEY,
  code           VARCHAR(20) NOT NULL UNIQUE,
  user_id        INT NOT NULL,
  fulfillment    ENUM('pickup','delivery') NOT NULL,
  address        VARCHAR(500) NULL,
  note           VARCHAR(500) NULL,
  payment_method ENUM('qris','cash') NOT NULL,
  subtotal       INT NOT NULL,
  status         ENUM('baru','dibayar','diproses','selesai','dibatalkan') NOT NULL DEFAULT 'baru',
  created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users(id),
  INDEX idx_orders_status (status)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 7. order_items: isi pesanan. Nama dan harga disalin saat pesanan dibuat,
--    supaya pesanan lama tidak berubah kalau menu diubah atau dihapus.
-- ---------------------------------------------------------------------
CREATE TABLE order_items (
  id            INT AUTO_INCREMENT PRIMARY KEY,
  order_id      INT NOT NULL,
  product_id    INT NULL,
  variant_id    INT NULL,
  product_name  VARCHAR(120) NOT NULL,
  variant_label VARCHAR(80) NOT NULL DEFAULT '',
  unit_price    INT NOT NULL,
  qty           INT NOT NULL,
  line_total    INT NOT NULL,
  is_free       TINYINT(1) NOT NULL DEFAULT 0,
  CONSTRAINT fk_items_order   FOREIGN KEY (order_id)   REFERENCES orders(id) ON DELETE CASCADE,
  CONSTRAINT fk_items_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE SET NULL,
  CONSTRAINT fk_items_variant FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 8. payment_proofs: foto bukti bayar QRIS yang diunggah pelanggan
-- ---------------------------------------------------------------------
CREATE TABLE payment_proofs (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  order_id   INT NOT NULL,
  image      VARCHAR(255) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_proofs_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 9. reviews: rating (1-5) dan ulasan menu dari pelanggan.
--    Hanya untuk menu yang ada di pesanan berstatus 'selesai', dan
--    satu menu hanya bisa diulas satu kali per pesanan.
-- ---------------------------------------------------------------------
CREATE TABLE reviews (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  user_id    INT NOT NULL,
  product_id INT NOT NULL,
  order_id   INT NOT NULL,
  rating     TINYINT NOT NULL,
  comment    VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_reviews_user    FOREIGN KEY (user_id)    REFERENCES users(id)    ON DELETE CASCADE,
  CONSTRAINT fk_reviews_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE,
  CONSTRAINT fk_reviews_order   FOREIGN KEY (order_id)   REFERENCES orders(id)   ON DELETE CASCADE,
  CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
  UNIQUE KEY uq_reviews_order_product (order_id, product_id),
  INDEX idx_reviews_product (product_id)
) ENGINE=InnoDB;

-- =====================================================================
-- DATA AWAL
-- =====================================================================

-- Akun admin awal: admin@ruangboga.com / admin12345  (segera ganti setelah login)
INSERT INTO users (name, email, phone, password_hash, role) VALUES
('Admin Ruang Boga', 'admin@ruangboga.com', '6285811646294',
 'pbkdf2:sha256:1000000$kiZug0Ham03T1vjg$09ec7d551dc5c863f1b6a3910b0a0d35f8a99a60a8386665c289e9718213bcde', 'admin');

INSERT INTO categories (id, name, sort_order) VALUES
(1, 'Soft Cookies', 1), (2, 'Scopable Cookie', 2), (3, 'Mini Cookies', 3),
(4, 'Fudgy Brownies', 4), (5, 'Sandwich', 5), (6, 'Salad', 6);

INSERT INTO products (id, category_id, name, description, image) VALUES
(1, 1, 'Classic Cookies', 'Cookie butter yang lembut di tengah, dengan potongan cokelat di setiap gigitan.', 'classic.webp'),
(2, 1, 'Smores', 'Cookie chocolate chip dengan marshmallow panggang dan sepotong cokelat di atasnya.', 'smores.webp'),
(3, 1, 'Oh So-Chocolatey', 'Cookie cokelat pekat untuk pencinta cokelat, bagian tengahnya lembut dan fudgy.', 'oh-so-chocolatey.webp'),
(4, 1, 'Matcha Mond', 'Cookie matcha dengan taburan almond slice dan potongan cheese.', 'matcha-mond.webp'),
(5, 1, 'Redvelvet Cheese', 'Cookie red velvet yang lembut dengan potongan cheese.', 'smores-redvelvet.webp'),
(6, 1, 'Birthday Softie', 'Cookie vanila dengan sprinkles warna-warni dan cheese, manis seperti kue ulang tahun.', 'birthday-softie.webp'),
(7, 1, 'Midnight Monster', 'Cookie biru dengan potongan Oreo di atas adonan yang lembut.', 'midnight-monster.webp'),
(8, 1, 'Biscoff Bloom', 'Cookie dengan Biscoff dan topping biskuit karamel di atasnya.', 'biscoff-bloom.webp'),
(9, 1, 'Strawberry Cheesecake', 'Cookie dengan potongan stroberi dan cheese, manis-asam seperti cheesecake.', 'strawberry-cheesecake.webp'),
(10, 2, 'Scopable Mini', 'Cookie panggang dalam loyang kecil, lembut dan lumer, dimakan pakai sendok. Pas untuk 1-2 orang.', 'scopable-mini.webp'),
(11, 2, 'Scopable Large', 'Scopable cookie loyang besar untuk dimakan bareng.', 'scopable-large.webp'),
(12, 3, 'Mini Cookies 55 gr', 'Cookie mini seukuran sekali gigit, 55 gram per kemasan.', 'mini-cookies-55.webp'),
(13, 3, 'Mini Cookies 150 gr', 'Cookie mini dalam kemasan 150 gram, cocok untuk camilan bareng.', 'mini-cookies-150.webp'),
(14, 4, 'Brownies 10x10', 'Fudgy brownies ukuran 10x10, padat dan nyokelat.', 'brownie-10x10.webp'),
(15, 4, 'Brownies 20x10', 'Fudgy brownies ukuran 20x10, pas untuk dibagi di rumah atau kantor.', 'brownie-20x10.webp'),
(16, 4, 'Brownies 20x20', 'Fudgy brownies loyang 20x20 untuk acara, arisan, atau hampers.', 'brownie-20x20.webp'),
(17, 4, 'Brownie Bites', 'Potongan brownies dalam cup dengan saus cokelat atau karamel dan topping pilihan.', 'brownie-bites.webp'),
(18, 4, 'Mini Pie Brownie', 'Brownies dalam kulit pie yang renyah. Isi 3 pcs.', 'mini-pie-brownie.webp'),
(19, 4, 'Mini Cup Brownie', 'Brownies mini dalam cup kertas dengan topping almond.', 'mini-cup-brownie.webp'),
(20, 5, 'Chicken Katsu', 'Roti isi chicken katsu, tomat, timun, selada, romaine, dan mayo.', 'sandwich-katsu.webp'),
(21, 5, 'Beef', 'Roti isi beef, telur, tomat, timun, selada, romaine, dan mayo.', 'sandwich-beef.webp'),
(22, 6, 'Salad Sayur', 'Sayuran segar seperti wortel, kol ungu, dan jagung dengan pilihan dressing.', 'salad.webp');

INSERT INTO product_variants (product_id, label, price) VALUES
(1, '', 17000), (2, '', 17000), (3, '', 17000), (4, '', 17000), (5, '', 17000), (6, '', 17000),
(7, '', 18000), (8, '', 18000), (9, '', 18000),
(10, 'Classic', 25000), (10, 'Double Choco', 27000), (10, 'Matcha Cheese', 27000), (10, 'Red Velvet', 27000), (10, 'Strawberry Cheesecake', 28000),
(11, 'Classic', 115000), (11, 'Double Choco', 120000), (11, 'Matcha Cheese', 125000), (11, 'Red Velvet', 125000), (11, 'Strawberry Cheesecake', 125000),
(12, 'Classic', 12000), (12, 'Choco', 12000), (12, 'Matcha', 12000), (12, 'RedVelvet', 12000), (12, 'Mix', 14000),
(13, 'Classic', 25000), (13, 'Choco', 25000), (13, 'Matcha', 25000), (13, 'RedVelvet', 25000), (13, 'Mix', 27000),
(14, 'Chocochips', 32000), (14, 'Brookiss', 35000), (14, 'Broochiz', 37000), (14, 'Broocoff', 52000),
(15, 'Chocochips', 65000), (15, 'Brookiss', 70000), (15, 'Broochiz', 67000), (15, 'Broocoff', 75000),
(16, 'Chocochips', 102000), (16, 'Brookiss', 110000), (16, 'Broochiz', 107000), (16, 'Broocoff', 145000),
(17, 'Ori', 25000), (17, 'Brookiss', 27000),
(18, '', 10000), (19, '', 5000),
(20, '', 18000), (21, '', 17000),
(22, 'Telur', 15000), (22, 'Roasted Chicken', 20000), (22, 'Roasted Chicken + Telur', 22000);
