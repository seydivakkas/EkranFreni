# EkranFreni

![License](https://img.shields.io/badge/license-All%20Rights%20Reserved-red?style=flat-square)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square)
![Offline](https://img.shields.io/badge/100%25%20Çevrimdışı-Cihaz%20İçi%20OCR-1E88E5?style=flat-square)

**Paylaşmadan önce kişisel bilgilerini gizle.**  
EkranFreni, ekran görüntülerini WhatsApp, sosyal medya veya e-posta üzerinden paylaşmadan önce içindeki hassas kişisel verileri **%100 cihaz üzerinde (çevrimdışı)** otomatik olarak tespit edip kalıcı biçimde sansürleyen Android gizlilik aracıdır.

---

## Uygulama Demosu

<p align="center">
  <img src="docs/demo.gif" alt="EkranFreni Sayfa Sayfa Kullanım Demosu" width="320" />
</p>

## Ekran Görüntüleri (Sayfa Sayfa)

| 1. Karşılama Ekranı | 2. Otomatik OCR Sansürleme | 3. Orijinal / Sansürlü Görünüm |
| :---: | :---: | :---: |
| <img src="docs/screenshots/01-ana-ekran.png" alt="Karşılama Ekranı" width="230" /> | <img src="docs/screenshots/02-otomatik-sansur.png" alt="Otomatik OCR Sansürleme" width="230" /> | <img src="docs/screenshots/03-orijinal-karsilastirma.png" alt="Orijinal ve Sansürlü Karşılaştırma" width="230" /> |
| Galeri izni istemeden Photo Picker veya Paylaş menüsünden görsel seçimi. | TCKN, IBAN, telefon, e-posta, kart no, IP ve ad soyad alanları cihaz içinde anında gizlenir. | Tespit edilen riskli bölgeler **Orijinal** görünümde kırmızı çerçeveyle incelenebilir. |

| 4. Elle Sansür & Düzenleme | 5. Gizlilik Kontrolü Uyarısı | 6. Güvenli Paylaşım |
| :---: | :---: | :---: |
| <img src="docs/screenshots/04-manuel-duzenleme.png" alt="Elle Sansür ve Geri Al" width="230" /> | <img src="docs/screenshots/05-gizlilik-uyarisi.png" alt="Gizlilik Kontrolü Uyarısı" width="230" /> | <img src="docs/screenshots/06-paylasim-menusu.png" alt="Güvenli Paylaşım Menüsü" width="230" /> |
| Sürükleyerek ek kutu çizme, alt çiplerle alan aç/kapat ve **Geri Al / İleri Al** geçmişi. | Paylaşmadan önce 2. OCR taraması açık kalan hassas veriyi yakalayıp tek dokunuşla kapatır. | Kalan alanlar otomatik kapatılır ve EXIF'siz temiz PNG olarak paylaşılır. |

---

## Özellikler

- **Tamamen Çevrimdışı Cihaz İçi OCR:** Google ML Kit Text Recognition (Latin) modeli APK içine gömülüdür; internet izni veya harici sunucu kullanmaz.
- **Türkiye Odaklı Hassas Veri Kural Motoru:**
  - **T.C. Kimlik Numarası (TCKN):** 11 hane + 10. ve 11. hane sağlama toplamı doğrulaması.
  - **TR IBAN:** Boşluklu veya bitişik 26 karakterlik IBAN + ISO 13616 **mod-97** doğrulaması.
  - **Türk Cep Telefonu:** `+90`, `0`, parantezli ve tireli tüm yaygın biçimler.
  - **Kredi / Banka Kartı Numarası:** **Luhn** algoritması doğrulaması (maskeli kartları ve tekrarlayan sıfırları eler).
  - **E-posta ve IPv4 Adresleri:** Biçim ve aralık doğrulamalı tespit.
  - **Etiket Tabanlı Ad Soyad & Çok Satırlı Adres:** Tek sütunlu (`Ad Soyad: ...`), alt alta ve iki sütunlu (Sol: Etiket, Sağ: Değer) ekran düzenlerinde otomatik tespit.
- **Etkileşimli Sansür Düzenleyici:**
  - Tespit edilen kutulara dokunarak veya alt çiplerden tek dokunuşla aç/kapat.
  - Parmağınla sürükleyerek istediğin ek bölgeyi elle kapat.
  - **Geri Al / İleri Al** geçmişi ve **Orijinal / Sansürlü** anlık karşılaştırma görünümü.
- **Paylaşım Öncesi İkinci Doğrulama (PrivacyVerifier):**
  - Kaydetmeden veya paylaşmadan önce sansürlü çıktı ikinci kez OCR taramasından geçer; hâlâ okunabilen hassas alan kalmışsa kullanıcıyı uyarır ve tek dokunuşla kapatma seçeneği sunar.
- **İzinsiz & Temiz Dışa Aktarma:**
  - Galeri okuma izni istemez (Android Photo Picker & Sistem Paylaşım Menüsü entegrasyonu).
  - PNG dışa aktarımıyla EXIF/GPS üst verilerini otomatik temizler; orijinal dosyaya dokunmaz.

---

## APK İndirme ve Kurulum

1. [GitHub Releases](https://github.com/seydivakkas/EkranFreni/releases) sayfasından en güncel **`EkranFreni-vX.Y.Z-release.apk`** dosyasını indirin.
2. Android cihazınızda dosyayı açıp kurulumu onaylayın (Android 8.0 / API 26 ve üzeri).
3. İsteğe bağlı olarak indirilen APK'nın bütünlüğünü `SHA256SUMS.txt` ile doğrulayabilirsiniz.

---

## Yerel Geliştirme ve Derleme

### Gereksinimler
- **JDK 17** veya **JDK 21**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)

### Test ve Derleme Komutları

```bash
# Birim testlerini çalıştır
./gradlew testDebugUnitTest

# Android Lint kontrolü
./gradlew lintDebug

# Debug APK oluştur
./gradlew assembleDebug

# Release APK oluştur (R8 shrink + optimize)
./gradlew assembleRelease
```

### Üretim (Release) İmzalaması

Kendi imza anahtarınızla (`*.jks`) imzalı Release APK üretmek için `keystore.properties.example` dosyasını proje köküne `keystore.properties` adıyla kopyalayıp doldurun (bu dosya `.gitignore` ile korunur):

```properties
storeFile=keystore/ekranfreni-release.jks
storePassword=...
keyAlias=ekranfreni
keyPassword=...
```

#### GitHub Actions ile Otomatik APK Yayını

`.github/workflows/android-apk.yml` iş akışı her `push` / `pull_request` işleminde test, lint ve APK derlemesi yapar; `v*` biçiminde etiket (`git tag v0.2.1 && git push origin v0.2.1`) gönderildiğinde Release APK ve SHA-256 özet dosyasını otomatik olarak GitHub Release'e ekler.

İsteğe bağlı olarak depo **Settings → Secrets and variables → Actions** altına aşağıdaki gizli anahtarları eklerseniz GitHub Actions kendi üretim anahtarınızla imzalar:
- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

---

## Gizlilik Politikası

Uygulama hiçbir kişisel veri, telemetri veya analitik toplamaz. Ayrıntılar için [PRIVACY.md](PRIVACY.md) dosyasına bakın.

---

## Lisans

Bu proje **Özel Lisans — Tüm Hakları Saklıdır** kapsamında paylaşılmıştır. Ayrıntılar için [LICENSE](LICENSE) dosyasını inceleyin.
