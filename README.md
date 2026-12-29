# BrainToon: iklan (AdMob) + pembayaran (Google Play Billing)

## 1. Coba dulu (iklan tes)
- Android Studio: Open folder ini, tunggu sync, tekan Run.
- Tanpa PC: unggah isi folder ke repo GitHub (termasuk folder .github), buka tab Actions, unduh BrainToon-debug.
- Hapus versi lama di HP sebelum memasang.

## 2. Iklan
1. Daftar di admob.google.com, buat aplikasi dan unit iklan **Rewarded**.
2. Isi ADMOB_APP_ID (pakai ~) dan ADMOB_REWARDED_ID (pakai /) di gradle.properties.
3. Jangan klik iklan asli sendiri; akun bisa diblokir.

## 3. Pembayaran
1. Daftar Google Play Console (berbayar, sekali) dan siapkan profil pembayaran.
2. Taruh braintoon.keystore di folder utama, buat keystore.properties:
       storeFile=braintoon.keystore
       password=ISI_PASSWORD
3. Build > Generate Signed App Bundle (release), unggah ke Internal testing.
4. Buat produk sekali beli: lampu_15, lampu_50, lampu_150, atur harga, aktifkan.
5. Tambahkan email Anda sebagai penguji dan license tester, pasang lewat link tes.

## Sebelum rilis publik
- Kebijakan privasi, formulir Data safety, dan centang "berisi iklan".
- Pengguna Eropa/Inggris: perlu form persetujuan iklan (Google UMP), belum dipasang.
- Kalau target pengguna anak-anak, iklan harus diatur sesuai kebijakan Families.
- Pembelian diverifikasi di HP saja (tanpa server), jadi masih bisa diakali.
