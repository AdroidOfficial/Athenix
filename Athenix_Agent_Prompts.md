# Athenix: Prompt untuk Agent (Kotlin + XML)

Berkas ini berisi **Konteks Tetap** dan **Prompt 0 sampai 12** untuk membangun aplikasi Android Athenix di proyek yang sudah ada.

Cara memakai:
1. Letakkan berkas `DESIGN.md` di root proyek agar agent bisa membacanya sebagai acuan visual lengkap. Jika ada pertentangan, Konteks Tetap di bawah yang menang.
2. Tempel **Konteks Tetap** sekali di awal sesi agent.
3. Tempel **satu prompt per giliran**, mulai Prompt 0. Lanjut ke prompt berikutnya hanya setelah build berhasil.

---

# KONTEKS TETAP (tempel sekali di awal sesi)

Kamu adalah engineer Android yang membangun aplikasi **Athenix**: pemindai dokumen yang mengubah foto dokumen menjadi gambar bergaya hasil scan lalu mengekspornya sebagai PDF. Proyek Android Studio sudah ada. Kerjakan satu prompt dalam satu waktu, berurutan, dan berhenti setelah selesai.

## Aturan proyek

Nama proyek: Athenix_apps. Package: `com.example.athenix_apps` (persis, dengan garis bawah). Bahasa: Kotlin. UI: layout XML dengan View Binding, **bukan** Jetpack Compose. Kode berada di `app/src/main/java/com/example/athenix_apps/` (foldernya bernama java, isinya Kotlin).

Struktur yang sudah ada: `build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, `MainActivity.kt`, `res/layout/activity_main.xml`, `res/values/{colors,strings,themes}.xml`, `res/values-night/themes.xml`, ikon launcher, `ExampleUnitTest`, dan `ExampleInstrumentedTest`.

1. Sebelum mengubah apa pun, baca: `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, `MainActivity.kt`, `activity_main.xml`, `colors.xml`, `themes.xml`, `values-night/themes.xml`. Ikuti konvensi yang sudah ada.
2. Tambahkan dependensi lewat version catalog `libs.versions.toml`, lalu rujuk dari `app/build.gradle.kts`. Pilih versi stabil terbaru yang kompatibel dengan AGP, Kotlin, dan Gradle proyek. Jangan mengubah versi AGP, Kotlin, atau Gradle kecuali build memaksanya, dan laporkan jika itu terjadi. Compiler Room memakai KSP dengan versi yang cocok dengan Kotlin proyek.
3. `minSdk`: periksa nilainya. Jika di bawah 29, naikkan ke 29 dan laporkan (penyimpanan PDF ke Downloads lewat MediaStore memerlukannya).
4. Aktifkan `viewBinding = true`. Jangan memakai `findViewById`.
5. Isi bawaan template diganti sesuai prompt. `ExampleUnitTest` dan `ExampleInstrumentedTest` boleh dibiarkan atau diganti dengan test yang berguna.
6. Aplikasi hanya mode terang: tangani `res/values-night/themes.xml` (hapus atau samakan dengan tema terang) dan panggil `AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)`. Jangan memakai dynamic color.
7. Jangan membuat ikon launcher baru. Biarkan `mipmap-*` dan `ic_launcher_*`.
8. Layout XML harus tampil di Layout Editor tanpa error. Data contoh untuk pratinjau desain hanya lewat atribut `tools:` dan tidak boleh ikut ke runtime.

## Aturan kerja

- Setelah setiap prompt: jalankan build, perbaiki semua error, lalu laporkan file yang dibuat atau diubah. Jangan lanjut ke prompt berikutnya sebelum diminta.
- Jangan membuat logo, avatar, statistik, ulasan, nama orang, atau data contoh yang dibuat-buat. Placeholder harus jelas (contoh `[LOGO]`).
- Jangan menambah fitur, layar, atau warna di luar yang ditulis.
- Tidak boleh ada tombol atau tautan yang tidak melakukan apa pun.
- Jangan memakai em dash di teks UI maupun komentar. Komentar kode hanya untuk alasan, bukan mengulang kode.
- Jika sesuatu tidak bisa diuji di lingkungan ini, tulis "tidak diuji" beserta alasannya. Jangan menulis LULUS tanpa bukti.

## Kontrak Desain (berlaku di semua prompt)

Gaya: **flat, bersih, modern**, palet cerah untuk mahasiswa. Semua teks UI berbahasa Indonesia.

| Nama | Hex | Pemakaian |
| --- | --- | --- |
| SunnyYellow | #FFC93C | warna utama, tombol utama, kartu hero Beranda |
| FreshTeal | #19B5A5 | app bar, chip dan segmen terpilih, indikator langkah, label PDF |
| Coral | #FF6B57 | aksen: garis scan, tanda sukses, status error (satu atau dua tempat per layar) |
| Cream | #FFF8E7 | latar semua layar |
| Ink | #231F20 | semua teks dan ikon |
| Putih | #FFFFFF | hanya permukaan kartu |
| OutlineVariant | #E2D5BE | garis tepi 1dp dan pemisah |

Larangan mutlak:
- **Tanpa gradien.** Semua isian satu warna solid.
- **Tanpa emoji** di mana pun (teks UI, label, status, nama berkas, komentar, ilustrasi). Ikon hanya Material (Filled, Rounded), tanpa ikon sparkle, bintang, atau robot.
- **Tanpa bayangan.** Elevation selalu 0dp (kartu, tombol, app bar, bottom bar, pratinjau kertas). Kedalaman dari kontras warna, garis tepi 1dp OutlineVariant, dan garis teal 2dp atau 3dp untuk item terpilih.
- Tanpa glow, blur, 3D, tekstur, biru, ungu, atau neon.
- Teks di atas kuning, teal, dan koral **selalu Ink**, tidak pernah putih. Kontras teks minimal 4.5:1. Jangan memakai teks kuning atau koral di atas krem.
- Status terpilih tidak boleh hanya mengandalkan warna: tambahkan ikon centang atau garis lebih tebal.

Tipografi: Nunito (Regular 400, SemiBold 600, Bold 700, ExtraBold 800) dari `res/font`. headlineLarge 28sp ExtraBold, headlineMedium 22sp Bold, titleMedium 16sp SemiBold, bodyLarge 16sp, bodyMedium 14sp, labelLarge 14sp SemiBold. Sentence case, tanpa huruf kapital semua.

Bentuk (jangan semua pil): kartu utama 20dp, tombol dan input 12dp, chip 8dp, thumbnail 6dp. Bulat penuh hanya untuk penanda lingkaran.

Motif identitas: **scan line**, bar koral 3dp berujung membulat. Hanya di Beranda (statis), Memproses (animasi naik turun sekitar 1,8 detik), penanda sukses Hasil PDF (statis), dan ilustrasi status kosong (statis). Tidak dipakai di tempat lain. Jika animasi sistem dimatikan, tampil statis.

Alur UX:
- Jalur tercepat empat ketukan tanpa mengetik: "Pilih Gambar dari Galeri", pilih foto lalu "Lanjutkan", "Buat PDF", "Buka PDF". Hal lain bersifat opsional.
- Satu aksi utama per layar: tombol kuning di bawah, berlabel kata kerja dan hasilnya.
- Tidak ada jalan buntu dan tidak ada dialog modal selain izin sistem. Hapus riwayat memakai Snackbar "Urungkan".
- Riwayat tersimpan otomatis saat PDF berhasil.
- Indikator langkah tiga segmen ("Langkah N dari 3") di Pilih Gambar (1), Pratinjau dan Edit (2), Memproses (3), dan Hasil PDF (3). Tidak di Beranda dan Riwayat.
- Tombol kembali: Pilih Gambar ke Beranda. Pratinjau ke Pilih Gambar dengan foto tetap terpilih. Memproses diblokir saat loading. Hasil PDF ke Beranda, tidak pernah ke Memproses. Riwayat ke Beranda.
- Setiap layar yang menampilkan data punya status kosong, loading, dan error di mana relevan.

Aksesibilitas: target sentuh minimal 48dp, ikon fungsional punya `contentDescription` (dekoratif `importantForAccessibility="no"`), indikator fokus terlihat, tidak overflow di lebar 320dp sampai 600dp, terbaca pada ukuran font sistem 130%.

Fitur wajib dosen: akses gambar dari perangkat, ubah tampilan menjadi hasil scan, hasilkan PDF, simpan riwayat (nama berkas gambar asli dan waktu akses). Skenario uji: S1 akses berkas gambar lewat aplikasi, S2 aplikasi memuat berkas gambar, S3 aplikasi mengubah gambar menjadi PDF, S4 PDF bisa dibuka dan tampak seperti hasil scan.

---

# PROMPT 0: Penyesuaian Proyek yang Sudah Ada

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Kerjakan sesuai Konteks Tetap (Aturan proyek). Jangan membuat proyek baru.

1. Baca semua berkas yang disebut di Aturan proyek butir 1.
2. Tambahkan dependensi lewat `libs.versions.toml` dan `app/build.gradle.kts`: Material Components (`com.google.android.material:material`), appcompat, constraintlayout, recyclerview, fragment-ktx, activity-ktx, navigation-fragment-ktx, navigation-ui-ktx, lifecycle-viewmodel-ktx, lifecycle-runtime-ktx, Room (runtime, ktx, compiler via KSP), Coil untuk View (pustaka `coil`, bukan `coil-compose`, dipakai lewat `ImageView.load`), kotlinx-coroutines-android. Tambahkan plugin KSP. Aktifkan `viewBinding`.
3. Struktur paket di `com.example.athenix_apps`:
   - `ui/beranda`, `ui/pilih`, `ui/edit`, `ui/proses`, `ui/hasil`, `ui/riwayat` (satu Fragment per layar)
   - `ui/adapter` (PhotoAdapter, HistoryAdapter)
   - `ui/view` (custom view: ScanLineView, StepIndicatorView, DocumentIllustrationView, CropOverlayView)
   - `data` (Room: entity, dao, database, repository)
   - `scan` (ImageProcessor, PdfExporter)
   - `ScanViewModel` di paket utama, dipakai bersama semua Fragment lewat `activityViewModels()`
4. `AndroidManifest.xml`: izin `READ_MEDIA_IMAGES` (API 33 ke atas) dan `READ_EXTERNAL_STORAGE` dengan `maxSdkVersion="32"`. Tambahkan `<queries>` untuk intent `ACTION_VIEW` dengan mimeType `application/pdf`. Tetap satu `MainActivity` sebagai launcher. Pasang tema `Theme.Athenix` (dibuat di Prompt 1).
5. `strings.xml`: `app_name` diisi "Athenix".
6. Tangani mode gelap sesuai Aturan proyek butir 6.
7. `activity_main.xml` sementara berisi satu teks "Athenix" agar build berhasil. Layout sebenarnya dibuat di Prompt 11.

Kriteria selesai: proyek ter-build dan terpasang di emulator, dependensi dan view binding aktif, struktur paket ada, package tetap `com.example.athenix_apps`.

---

# PROMPT 1: Tema, Resource, dan Komponen Bersama

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat tema dan komponen bersama dalam XML dan Kotlin, mengikuti Kontrak Desain di Konteks Tetap.

### Warna dan tema
- `colors.xml`: `sunny_yellow` #FFC93C, `fresh_teal` #19B5A5, `coral` #FF6B57, `cream` #FFF8E7, `ink` #231F20, `white` #FFFFFF, `outline_variant` #E2D5BE. Jangan menambah warna lain.
- `themes.xml`: tema `Theme.Athenix` dengan parent `Theme.Material3.Light.NoActionBar`. Petakan: `colorPrimary` = sunny_yellow, `colorOnPrimary` = ink, `colorSecondary` = fresh_teal, `colorOnSecondary` = ink, `colorTertiary` = coral, `colorOnTertiary` = ink, `colorSurface` = white, `colorOnSurface` = ink, `android:colorBackground` = cream, `colorError` = coral, `colorOnError` = ink, `colorOutline` dan `colorOutlineVariant` sesuai palet. Status bar dan navigation bar berwarna cream dengan ikon gelap. Jangan memakai dynamic color.
- Teks di atas kuning, teal, dan koral selalu ink, tidak pernah putih. Kontras teks minimal 4.5:1.

### Tipografi dan bentuk
- Font Nunito di `res/font` (Regular 400, SemiBold 600, Bold 700, ExtraBold 800), diterapkan lewat `android:fontFamily` pada tema.
- TextAppearance: `Headline.Large` 28sp ExtraBold, `Headline.Medium` 22sp Bold, `Title.Medium` 16sp SemiBold, `Body.Large` 16sp, `Body.Medium` 14sp, `Label.Large` 14sp SemiBold.
- ShapeAppearance: `Card` 20dp, `Button` 12dp, `Chip` 8dp, `Thumbnail` 6dp. Bentuk bulat penuh hanya untuk penanda lingkaran.

### Style widget (semua datar: elevation 0dp, tanpa bayangan, tanpa gradien)
- `Widget.Athenix.Button.Primary`: MaterialButton, backgroundTint sunny_yellow, teks ink, minHeight 52dp, cornerRadius 12dp, `android:stateListAnimator="@null"`, keadaan nonaktif redup namun teks tetap terbaca.
- `Widget.Athenix.Button.Secondary`: outlined, latar putih, strokeColor fresh_teal 2dp, teks ink, minHeight 52dp.
- `Widget.Athenix.Button.Text`: teks ink, area sentuh minimal 48dp.
- `Widget.Athenix.Card`: MaterialCardView, `cardElevation="0dp"`, radius 20dp, strokeWidth 1dp, strokeColor outline_variant, latar putih.
- `Widget.Athenix.Chip`: filter chip, radius 8dp, latar putih dengan garis tipis, saat terpilih latar fresh_teal dengan ikon centang.
- `Widget.Athenix.Toolbar`: latar fresh_teal, judul dan ikon ink, tanpa bayangan.
- `Widget.Athenix.BottomNav`: latar cream, garis atas 1dp outline_variant, indikator aktif fresh_teal, ikon dan label ink.
- `Widget.Athenix.Slider`: track aktif fresh_teal, track nonaktif outline_variant, thumb ink.
- `Widget.Athenix.Segmented`: MaterialButtonToggleGroup, segmen aktif fresh_teal, nonaktif putih, radius 12dp.

### Ikon
Tulis sebagai vector drawable XML (bentuk Filled, Rounded, tint ink): `ic_image`, `ic_crop`, `ic_rotate_right`, `ic_share`, `ic_history`, `ic_picture_as_pdf`, `ic_home`, `ic_arrow_back`, `ic_search`, `ic_delete`, `ic_check`, `ic_error`. Tanpa emoji, tanpa ikon sparkle, bintang, atau robot. Ikon fungsional punya `contentDescription`, ikon dekoratif memakai `importantForAccessibility="no"`.

### Custom view di `ui/view`
1. `ScanLineView`: garis horizontal koral setinggi 3dp berujung membulat. Atribut `animate` (boolean). Jika true, garis bergerak naik turun di atas konten induknya dengan `ValueAnimator` (RepeatMode.REVERSE, 1800 ms). Jika skala animasi sistem 0, tampilkan statis.
2. `StepIndicatorView`: tiga segmen datar setinggi 4dp berujung membulat dan teks "Langkah N dari 3". Segmen selesai dan aktif fresh_teal, segmen berikutnya outline_variant. Properti `current` (1 sampai 3).
3. `DocumentIllustrationView`: menggambar dokumen sederhana dengan Canvas (persegi panjang putih, sudut atas kanan terlipat, beberapa garis abu sebagai teks), opsional dengan ScanLine koral di tengah. Tanpa gradien dan bayangan.

### Layout bersama
- `layout_empty_state.xml` (gambar dokumen kosong dengan ScanLine statis, judul, pesan, tombol aksi opsional).
- `layout_error_state.xml` (lingkaran koral dengan tanda seru ink, pesan, tombol utama, tombol kedua opsional).
- `layout_loading_state.xml` (ScanLineView animated dan satu baris teks).
- `item_history.xml` dan varian besar untuk item terbaru di Beranda, `item_photo.xml`.

Semua kontrol punya `minHeight` dan `minWidth` 48dp. Semua layout tampil di Layout Editor (pakai atribut `tools:`).

Kriteria selesai: build berhasil, tema terpasang, semua style dan custom view ada, tidak ada warna di luar palet, tidak ada gradien, bayangan, atau emoji.

---

# PROMPT 2: Lapisan Data (Room, Riwayat)

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat lapisan data dengan Room di paket data.

Entity HistoryEntity (tabel "history"):
- id: Long, primary key autoGenerate
- originalFileName: String (nama berkas gambar asli, diambil dari OpenableColumns.DISPLAY_NAME)
- accessedAt: Long (epoch millis saat pengguna memilih gambar)
- pdfFileName: String
- pdfUri: String (Uri hasil MediaStore sebagai teks)
- thumbnailPath: String (path berkas JPEG kecil di filesDir)

Dao HistoryDao:
- `@Insert suspend fun insert(item: HistoryEntity): Long`
- `@Query("SELECT * FROM history ORDER BY accessedAt DESC") fun observeAll(): Flow<List<HistoryEntity>>`
- `@Query("SELECT * FROM history WHERE originalFileName LIKE '%' || :q || '%' OR pdfFileName LIKE '%' || :q || '%' ORDER BY accessedAt DESC") fun search(q: String): Flow<List<HistoryEntity>>`
- `@Delete suspend fun delete(item: HistoryEntity)`

AppDatabase (abstract, singleton), version 1. HistoryRepository membungkus dao dan menyediakan fungsi untuk ViewModel.

Data class HistoryItem (model UI) dengan mapper dari HistoryEntity, termasuk properti accessedLabel berformat "d MMM yyyy, HH:mm" memakai Locale("id", "ID"), contoh "26 Nov 2026, 14:32".

Jangan menyisipkan data contoh ke database. Riwayat hanya berisi data nyata dari penggunaan aplikasi.

Kriteria selesai: build berhasil, entity, dao, database, repository, dan mapper ada.

---

# PROMPT 3: Pemrosesan Gambar dan Pembuat PDF

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat paket scan dengan dua kelas.

### 3a. ImageProcessor

Object dengan fungsi suspend yang berjalan di Dispatchers.Default:
- `loadBitmap(context, uri, maxSide: Int): Bitmap`: memakai ImageDecoder atau BitmapFactory dengan inSampleSize, perbaiki orientasi EXIF, sisi terpanjang dibatasi maxSide (1280 untuk pratinjau, 3000 untuk ekspor PDF).
- `flattenDocument(src: Bitmap, corners: List<PointF>): Bitmap`: empat sudut (kiri atas, kanan atas, kanan bawah, kiri bawah) dalam koordinat bitmap. Ratakan perspektif dengan Matrix.setPolyToPoly ke persegi panjang berukuran rata-rata sisi atas-bawah dan kiri-kanan.
- `rotate(src, degrees): Bitmap`.
- `applyFilter(src, filter: ScanFilter, brightness: Float, contrast: Float): Bitmap`.
  - `enum class ScanFilter { HITAM_PUTIH, GRAYSCALE, WARNA_TAJAM, ASLI }`
  - ASLI: bitmap asli dengan kecerahan dan kontras dari slider.
  - GRAYSCALE: ColorMatrix saturasi 0.
  - WARNA_TAJAM: kontras dinaikkan sekitar 1.3 dan saturasi 1.2, mirip hasil scan berwarna.
  - HITAM_PUTIH: grayscale lalu ambang adaptif (hitung rata-rata lokal dengan versi blur kecil dari gambar, piksel lebih terang dari rata-rata lokal dikurangi konstanta kecil jadi putih, selain itu hitam) agar bayangan pada foto dokumen hilang dan kertas tampak putih bersih. Jika implementasi adaptif terlalu berat, pakai ambang Otsu global.
  - Kecerahan (0.5 sampai 1.5, default 1.0) dan kontras (0.5 sampai 2.0, default 1.0) diterapkan lewat ColorMatrix.
- `makeThumbnail(src, size = 200): Bitmap`, dan `saveThumbnail(context, bitmap): String` untuk menyimpan JPEG kualitas 80 ke filesDir/thumbs dan mengembalikan path.
- `queryDisplayName(context, uri): String` lewat ContentResolver dan OpenableColumns.DISPLAY_NAME, fallback "gambar.jpg".

### 3b. PdfExporter

- `suspend fun export(context, bitmap: Bitmap, fileName: String): Uri`
  - Pakai android.graphics.pdf.PdfDocument. Satu halaman A4 (595 x 842 poin), latar putih, gambar diletakkan di tengah dengan margin 24 poin dan rasio aspek terjaga (fit center).
  - Simpan ke Downloads/Athenix lewat MediaStore.Downloads (RELATIVE_PATH = "Download/Athenix", MIME application/pdf, IS_PENDING 1 saat menulis lalu 0 setelah selesai). Kembalikan Uri hasilnya.
  - Lempar exception yang jelas jika gagal agar UI bisa menampilkan status error.
- Nama berkas otomatis: "scan_" + tanggal format ddMMyyyy_HHmm + ".pdf". Pastikan berakhiran .pdf dan bersihkan karakter ilegal.

Tulis unit test sederhana untuk pembuatan nama berkas dan pembersihan karakter ilegal.

Kriteria selesai: build berhasil, unit test lulus.

---

# PROMPT 4: ScanViewModel

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat ScanViewModel (AndroidViewModel) di paket utama, satu instance untuk seluruh Activity.

State (StateFlow, data class terpisah):
- selectedUri: Uri?
- originalFileName: String
- accessedAt: Long (diisi System.currentTimeMillis() saat pengguna menekan "Lanjutkan")
- previewBitmap: Bitmap?
- corners: List<PointF> (4 sudut, default sedikit di dalam tepi gambar)
- rotation: Int
- filter: ScanFilter (default HITAM_PUTIH)
- brightness: Float, contrast: Float
- showOriginal: Boolean
- processedPreview: Bitmap?
- exportState: `sealed interface ExportState { Idle, Loading, Success(pdfUri: Uri, pdfFileName: String, pagePreview: Bitmap), Error(message: String) }`
- pdfFileName: String (bisa diedit di layar Hasil)
- history: Flow dari repository, dan searchQuery untuk pencarian.

Fungsi:
- onImageChosen(uri): ambil nama berkas, muat bitmap pratinjau, reset semua pengaturan.
- onContinueFromPicker(): catat accessedAt.
- updateCorners, rotate, setFilter, setBrightness, setContrast, toggleOriginal. Setiap perubahan menjalankan pipeline pratinjau (flatten, rotate, filter) di coroutine dan membatalkan job sebelumnya (debounce 150 ms untuk slider).
- exportPdf(): ubah exportState ke Loading, muat bitmap ukuran penuh (3000), jalankan pipeline yang sama dengan pengaturan yang sama, panggil PdfExporter, buat thumbnail, simpan HistoryEntity (originalFileName, accessedAt, pdfFileName, pdfUri, thumbnailPath), lalu Success. Tangkap semua exception menjadi Error dengan pesan bahasa Indonesia.
- renamePdf(newName): ganti nama berkas hasil lewat ContentResolver update pada Uri MediaStore (DISPLAY_NAME), lalu perbarui entri riwayat.
- resetForNewScan().

Semua kerja berat berjalan di Dispatchers.Default atau IO. Bitmap lama dilepas saat tidak dipakai.

Fragment mengamati state dengan `viewLifecycleOwner.lifecycleScope` dan `repeatOnLifecycle(Lifecycle.State.STARTED)`, serta memakai ViewModel yang sama lewat `activityViewModels()`.

Kriteria selesai: build berhasil, semua state dan fungsi di atas ada.

---

# PROMPT 5: Layar 1, Beranda

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat `BerandaFragment` dan `fragment_beranda.xml` dengan View Binding. Latar cream. Satu titik fokus yaitu kartu besar kuning (isian solid, tanpa bayangan, tanpa gradien). Layout berupa `NestedScrollView` agar bisa di-scroll.

Susunan dari atas ke bawah:
1. Bar atas: teks "Athenix" (Headline.Medium) di kiri, tombol ikon riwayat di kanan (contentDescription "Buka riwayat"). Tanpa ikon profil, tanpa logo, hanya teks nama aplikasi.
2. Judul besar: "Ubah foto dokumen jadi hasil scan" (Headline.Large).
3. Kartu utama (MaterialCardView) latar sunny_yellow solid, radius 20dp, elevation 0dp. Isi: `DocumentIllustrationView` dengan ScanLine statis, lalu tombol putih berteks ink "Pilih Gambar dari Galeri" dengan ikon galeri. Tombol menavigasi ke Pilih Gambar.
4. Bagian "Riwayat Terbaru" (Title.Medium) dengan tautan "Lihat Semua" di kanan yang menavigasi ke Riwayat. `RecyclerView` dengan `HistoryAdapter` (ListAdapter + DiffUtil) menampilkan maksimal 3 item nyata dari riwayat. Item pertama memakai varian besar, sisanya normal. Tekan item membuka PDF-nya dengan Intent implisit.
5. Jika riwayat kosong: sertakan `layout_empty_state` dengan judul "Belum ada riwayat" dan pesan "Hasil scanmu akan muncul di sini". Sembunyikan tautan "Lihat Semua".

Navigasi bawah (Beranda, Riwayat) berada di `activity_main.xml` (Prompt 11), bukan di fragment ini.

Layar tidak overflow di lebar 320dp sampai 600dp. Tanpa angka atau statistik karangan. Data contoh hanya lewat atribut `tools:`.

---

# PROMPT 6: Layar 2, Pilih Gambar

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat `PilihGambarFragment` dan `fragment_pilih_gambar.xml`.

Fungsi: menampilkan grid foto dari galeri perangkat dan membiarkan pengguna memilih satu.

Susunan:
- `MaterialToolbar` teal berjudul "Pilih Gambar" dengan tombol kembali (contentDescription "Kembali"), lalu `StepIndicatorView` dengan current = 1.
- `RecyclerView` dengan `GridLayoutManager` 3 kolom, jarak 4dp, memakai `PhotoAdapter` (ListAdapter + DiffUtil). Thumbnail dimuat dengan Coil (`ImageView.load`, crop, sudut 6dp).
- Foto terpilih: garis tepi teal 3dp dan tanda centang di pojok (lingkaran teal dengan ikon centang ink). Hanya satu foto bisa dipilih, menekan foto lain memindahkan pilihan.
- Bar bawah menempel: tombol primer "Lanjutkan" (nonaktif sampai ada foto terpilih) dan tombol teks "Buka galeri sistem".

Perilaku:
- Minta izin dengan `registerForActivityResult(ActivityResultContracts.RequestPermission())`: `READ_MEDIA_IMAGES` untuk API 33 ke atas, `READ_EXTERNAL_STORAGE` untuk di bawahnya.
- Jika izin diberikan: kueri `MediaStore.Images` (urut DATE_ADDED menurun, batasi 300 item pertama) di `Dispatchers.IO`, lalu `submitList`.
- "Lanjutkan": panggil `viewModel.onImageChosen(uri)` dan `onContinueFromPicker()`, lalu navigasi ke Edit.
- "Buka galeri sistem": `registerForActivityResult(ActivityResultContracts.PickVisualMedia())` sebagai cadangan. Jika berhasil, panggil `onImageChosen` dan langsung lanjut ke Edit.

Status layar:
- Loading: `layout_loading_state` dengan teks "Memuat foto..." saat kueri berjalan.
- Izin ditolak: `layout_error_state` dengan pesan "Izinkan akses galeri agar Athenix bisa menampilkan fotomu", tombol utama "Izinkan Akses" (minta izin lagi) dan tombol kedua "Buka Pengaturan" (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`).
- Galeri kosong: `layout_empty_state` "Belum ada foto" dengan tombol "Buka galeri sistem".

Setiap sel foto bisa difokus dengan keyboard dan punya contentDescription "Foto <nama berkas>".

---

# PROMPT 7: Layar 3, Pratinjau dan Edit

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat `EditFragment` dan `fragment_edit.xml` yang memakai `ScanViewModel` (activityViewModels).

Bar atas: `MaterialToolbar` berjudul "Pratinjau dan Edit" (tanpa nomor) dengan tombol kembali, lalu `StepIndicatorView` current = 2. Nilai bawaan harus sudah bagus agar pengguna bisa langsung menekan "Buat PDF" (filter Hitam Putih, sudut sudah terpasang, kecerahan dan kontras 100%).

Susunan (bisa di-scroll, tombol aksi menempel di bawah):
1. Sakelar segmen `MaterialButtonToggleGroup` (singleSelection) "Asli" | "Hasil Scan". Terhubung ke `showOriginal`.
2. Kartu pratinjau (MaterialCardView putih, radius 20dp, garis 1dp) berisi `FrameLayout`:
   - `ImageView` (fitCenter) menampilkan `previewBitmap` pada mode "Asli" dan `processedPreview` pada mode "Hasil Scan".
   - `CropOverlayView` (hanya terlihat pada mode "Asli").
   - `CircularProgressIndicator` kecil teal di pojok saat pipeline berjalan, tanpa menutup gambar.
3. `CropOverlayView` (custom view di `ui/view`): menggambar garis putus-putus teal yang menghubungkan empat sudut dan empat gagang (lingkaran teal 28dp dengan tepi ink 2dp, area sentuh 48dp). Gagang bisa diseret lewat `onTouchEvent`. Konversi koordinat antara view dan bitmap harus memperhitungkan posisi gambar pada `ImageView` (fitCenter). Sudut dibatasi agar tidak keluar dari gambar. Setiap geseran memanggil `viewModel.updateCorners`.
4. Dua tombol alat sejajar (style Secondary): "Putar" (memutar 90 derajat searah jarum jam) dan "Potong" (mengembalikan sudut ke posisi default).
5. Label "Filter Dokumen" dan `ChipGroup` (singleSelection, di dalam `HorizontalScrollView`) berisi "Hitam Putih", "Grayscale", "Warna Tajam", "Asli". Chip terpilih berlatar teal dan menampilkan ikon centang.
6. Kartu putih berisi dua `Slider` Material: "Kecerahan" (0.5 sampai 1.5, bawaan 1.0) dan "Kontras" (0.5 sampai 2.0, bawaan 1.0), masing-masing dengan nilai persentase di kanan (contoh 100%). Tombol teks "Atur ulang".
7. Bar bawah menempel: tombol primer "Buat PDF". Saat ditekan: `viewModel.exportPdf()` lalu navigasi ke Proses.

Status:
- Jika `previewBitmap` null: `layout_error_state` "Gambar tidak bisa dibuka" dengan tombol "Pilih Gambar Lain".
- Slider dan chip tetap responsif, pipeline di-debounce.

Semua kontrol punya contentDescription, mudah dijangkau keyboard, minimal 48dp, tidak overflow di lebar 320dp.

---

# PROMPT 8: Layar 4, Memproses

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat `ProsesFragment` dan `fragment_proses.xml` yang mengamati `exportState` dari `ScanViewModel`.

- `StepIndicatorView` current = 3 di bagian atas. Layar ini tidak ditampilkan jika proses selesai dalam kurang dari sekitar 300 ms (langsung ke Hasil).
- Loading: di tengah layar, `FrameLayout` berisi `ImageView` thumbnail dokumen (`processedPreview`, lebar 160dp, sudut 6dp, garis tipis) dengan `ScanLineView` animated menyapu di atasnya. Di bawahnya teks "Sedang mengubah gambar menjadi PDF..." (Body.Large, rata tengah). Tanpa tombol kembali saat proses berjalan: pasang `OnBackPressedCallback` yang menampilkan Snackbar "Tunggu sebentar, PDF sedang dibuat".
- Success: navigasi otomatis ke Hasil dengan aksi nav yang memakai `popUpTo` Proses `inclusive`, supaya tombol kembali tidak mengulang proses.
- Error: `layout_error_state` dengan judul "PDF gagal dibuat", pesan dari `ExportState.Error`, tombol utama "Coba Lagi" (panggil `exportPdf` lagi) dan tombol kedua "Kembali ke Pratinjau".
- Jika animasi sistem dimatikan, ScanLine statis dan teks tetap muncul.

---

# PROMPT 9: Layar 5, Hasil PDF

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat `HasilFragment` dan `fragment_hasil.xml` yang menampilkan `ExportState.Success` dari `ScanViewModel`. Layout di dalam `ScrollView`.

Susunan:
0. `StepIndicatorView` current = 3.
1. Penanda sukses: lingkaran koral berdiameter 72dp berisi ikon centang ink, dengan `ScanLineView` koral tipis statis di bawahnya. Lalu teks "PDF berhasil dibuat" (Headline.Medium).
2. Kartu pratinjau satu halaman PDF: `ImageView` dari `pagePreview` di dalam MaterialCardView putih dengan rasio A4 (`app:layout_constraintDimensionRatio` 1:1.414), garis 1dp, tanpa bayangan, tampak seperti kertas hasil scan.
3. `TextInputLayout` (OutlinedBox, radius 12dp, label "Nama berkas") berisi `pdfFileName` yang bisa diedit, akhiran ".pdf" dijaga otomatis. Validasi: tidak boleh kosong dan tidak boleh berisi karakter `/ \ : * ? " < > |`. Pesan galat tampil di bawah kolom. Saat fokus hilang atau saat menekan tombol "Simpan Nama", panggil `viewModel.renamePdf`.
4. Tombol:
   - Primer "Buka PDF": Intent implisit `ACTION_VIEW` dengan data `pdfUri`, type `application/pdf`, `FLAG_GRANT_READ_URI_PERMISSION`, dibungkus try/catch `ActivityNotFoundException`. Jika tidak ada aplikasi pembuka PDF, tampilkan Snackbar "Tidak ada aplikasi pembuka PDF di perangkat ini".
   - Secondary "Bagikan": Intent `ACTION_SEND` dengan `EXTRA_STREAM` = `pdfUri`, type `application/pdf`, `FLAG_GRANT_READ_URI_PERMISSION`, dibungkus `Intent.createChooser` berjudul "Bagikan PDF".
   - Text "Scan Gambar Lain": panggil `resetForNewScan` lalu navigasi ke Beranda dengan membersihkan back stack.
5. Teks kecil: "Tersimpan di Download/Athenix".

Tombol kembali sistem (`OnBackPressedCallback`) membawa ke Beranda, bukan ke Proses. Semua kontrol punya contentDescription dan target sentuh minimal 48dp.

---

# PROMPT 10: Layar 6, Riwayat

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Buat `RiwayatFragment` dan `fragment_riwayat.xml` yang membaca riwayat dari `ScanViewModel` (Flow dari Room).

- `MaterialToolbar` teal berjudul "Riwayat Perubahan" dengan menu ikon pencarian (`SearchView` pada action view, petunjuk "Cari nama berkas"). Pencarian memfilter lewat `dao.search(q)` dengan debounce 250 ms.
- `RecyclerView` dengan `HistoryAdapter` (ListAdapter + DiffUtil). Setiap kartu menampilkan: thumbnail dari `thumbnailPath` (Coil), nama berkas gambar asli (contoh tampilan "IMG_2043.jpg"), waktu akses berformat "26 Nov 2026, 14:32", dan label kecil "PDF" (kotak radius 6dp berlatar teal, teks ink). Semua kartu berukuran sama di layar ini.
- Tekan kartu: buka PDF dengan Intent implisit `ACTION_VIEW` (sama seperti Hasil). Jika berkas sudah tidak ada, tampilkan Snackbar "Berkas PDF tidak ditemukan" dengan aksi "Hapus dari riwayat".
- Hapus dari riwayat: geser ke kiri (`ItemTouchHelper`) atau tombol ikon sampah pada kartu, lalu Snackbar "Dihapus" dengan aksi "Urungkan". Tanpa dialog konfirmasi.
- Status:
  - Loading singkat saat data pertama dimuat (`layout_loading_state`).
  - Kosong: `layout_empty_state` "Belum ada riwayat", pesan "Mulai scan dokumen pertamamu", tombol "Pilih Gambar Pertama" menuju Pilih Gambar.
  - Pencarian tanpa hasil: `layout_empty_state` "Tidak ada hasil" tanpa tombol.

Tidak ada data contoh di dalam kode, hanya atribut `tools:` untuk pratinjau desain.

---

# PROMPT 11: Navigasi dan Penyambungan Akhir

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Sambungkan semua layar dengan Navigation Component dan satu `MainActivity`.

### activity_main.xml
`ConstraintLayout` berisi `FragmentContainerView` (NavHostFragment, `app:navGraph="@navigation/nav_graph"`) dan `BottomNavigationView` (menu "Beranda" dan "Riwayat", style `Widget.Athenix.BottomNav`). Tangani window insets agar konten tidak tertutup status bar dan navigation bar.

### nav_graph.xml
Destinasi: `berandaFragment` (start), `pilihGambarFragment`, `editFragment`, `prosesFragment`, `hasilFragment`, `riwayatFragment`.
Alur: beranda -> pilih -> edit -> proses -> hasil -> beranda (atau riwayat dari navigasi bawah).
- Dari proses ke hasil: aksi dengan `popUpTo="@id/prosesFragment"` dan `popUpToInclusive="true"`.
- Dari hasil, "Scan Gambar Lain" kembali ke beranda dengan `popUpTo="@id/berandaFragment"` dan memanggil `resetForNewScan`.
- Tombol "Pilih Gambar dari Galeri" di Beranda dan tombol di status kosong Riwayat menuju pilih.
- Transisi antar layar: fade singkat 150 ms (`res/anim`), tanpa kombinasi animasi berlebihan.

### MainActivity
- Pasang `NavController` dan `addOnDestinationChangedListener`: `BottomNavigationView` hanya terlihat di beranda dan riwayat.
- Item navigasi bawah menavigasi dengan `launchSingleTop` dan `saveState` / `restoreState`.
- `AppCompatDelegate.setDefaultNightMode(MODE_NIGHT_NO)` sesuai Aturan proyek butir 6.

Setelah itu lakukan pemeriksaan menyeluruh:
1. Proyek build tanpa error dan tanpa warning serius, terpasang di emulator.
2. Daftar setiap tombol dan tautan di semua layar beserta tujuannya, pastikan tidak ada kontrol yang tidak melakukan apa pun.
3. Setiap layar punya status kosong, loading, dan error di mana relevan.
4. Tidak ada angka, ulasan, atau data karangan yang tampil di UI.
5. Hanya palet yang ditetapkan yang dipakai dan teks di atas warna selalu ink.
6. Tidak ada gradien, bayangan (elevation selalu 0dp), atau emoji di UI maupun kode.
7. Jalur tercepat empat ketukan berfungsi dan setiap aturan perilaku tombol kembali terpenuhi.

---

# PROMPT 12: Audit Akhir

Gunakan Konteks Tetap. Kerjakan hanya prompt ini, lalu build, laporkan file yang dibuat atau diubah, dan berhenti.

Audit seluruh proyek terhadap daftar berikut dan perbaiki yang gagal. Laporkan satu baris per butir dengan status LULUS atau GAGAL beserta bukti.

1. Skenario penilaian dosen: S1 (akses berkas gambar dari perangkat lewat aplikasi), S2 (aplikasi memuat berkas gambar), S3 (aplikasi mengubah gambar menjadi .pdf), S4 (PDF bisa dibuka dan tampak seperti hasil scan).
2. Riwayat menyimpan nama berkas gambar asli dan waktu akses, dan tampil di layar Riwayat setelah aplikasi ditutup lalu dibuka lagi.
3. Tidak ada crash saat: izin ditolak, galeri kosong, gambar rusak, penyimpanan penuh, tidak ada aplikasi pembuka PDF, layar diputar (state tidak hilang).
4. Tampilan tidak overflow di lebar 320dp, 360dp, dan 411dp, dan teks tetap terbaca pada ukuran font sistem 130%.
5. Semua kontrol punya contentDescription, target sentuh minimal 48dp, dan kontras teks minimal 4.5:1.
6. Tidak ada kode mati, tidak ada TODO tersisa, tidak ada komentar yang hanya mengulang kode.
7. Tidak ada em dash, emoji, statistik karangan, atau data contoh di UI dan kode.
8. Tidak ada gradien dan bayangan di mana pun, semua isian solid dan elevation 0dp.
9. Alur UX: jalur tercepat empat ketukan, tidak ada jalan buntu, tidak ada dialog modal selain izin sistem, StepIndicator tampil di layar yang benar.
10. Proyek: package tetap `com.example.athenix_apps`, tidak ada Jetpack Compose, tidak ada `findViewById` (semua pakai View Binding), `values-night` sudah ditangani, dependensi masuk lewat `libs.versions.toml`, dan `minSdk` minimal 29.
11. Semua layout XML tampil di Layout Editor tanpa error, dan data contoh hanya lewat atribut `tools:`.

Jika ada butir yang tidak bisa diverifikasi karena aplikasi tidak bisa dijalankan di lingkungan ini, tulis "tidak diuji" beserta alasannya. Jangan menulis LULUS tanpa bukti.
