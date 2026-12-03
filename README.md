# NOVA TikTok Box — Fabric 1.21.4

Minecraft Java 1.21.4 için Fabric modudur. TikFinity'deki Minecraft komut eylemlerinden tetiklenebilecek `/novabox` komutlarını sağlar.

## Build

- Java 21
- Minecraft 1.21.4
- Fabric Loader 0.16.10+
- Fabric API 0.119.2+1.21.4
- Gradle 8.12.1

GitHub Actions, her `main` push işleminde mod JAR'ını derlemeyi dener. Başarılı derlemenin dosyası Actions > ilgili workflow run > Artifacts altında `NOVA-TIKTOK-BOX-1.21.4` adıyla çıkar.

## Komutlar

Komutlar sunucuda operatör yetkisi ister.

| Komut | İşlev |
|---|---|
| `/novabox create <genişlik> <yükseklik>` | Oyuncunun önünde cam kabuklu, üç iç katmanlı kutu oluşturur. Genişlik 3–64, yükseklik 5–64. |
| `/novabox layer <1-3> <blok>` | Seçilen katmanı verilen blokla tamamen doldurur. |
| `/novabox fill` | Kutunun tamamını mevcut üç katman ayarıyla yeniden doldurur. |
| `/novabox fillblock <1-3> <blok>` | Katman bloğunu değiştirir. |
| `/novabox glass`, `wood`, `rock` | Birinci katmanı cam, meşe tahta veya taş yapar. |
| `/novabox clear` | Kutu alanını temizler. |
| `/novabox delete` | Kutu alanını temizler ve aktif kutu kaydını kaldırır. |
| `/novabox reset` | Üç katmanı slime, altın ve elmas bloklarına döndürür. |
| `/novabox status` | Kutu ve katman durumunu gösterir. |
| `/novabox autoreplace` | Otomatik yenileme anahtarını açıp kapatır. |
| `/novabox tp` | Oyuncuyu kutunun içine ışınlar. |
| `/novabox jail` | Oyuncunun çevresinde cam kafes oluşturur. |
| `/novabox tnt`, `weaktnt`, `supertnt` | Oyuncunun önünde normal TNT varlığı çağırır. Bu ilk sürümde güç seviyeleri farklı değildir. |
| `/novabox faketnt` | Patlamayan TNT bloğu yerleştirir. |
| `/novabox lightning` | Yıldırım çağırır. |
| `/novabox fireworks` | Havai fişek çağırır. |
| `/novabox timer <saniye>` | İstenen süreyi onaylar; oyun içi geri sayım bu ilk sürümde henüz uygulanmadı. |
| `/novabox stop` | Kutu alanını temizler. |

## TikFinity bağlantısı

TikFinity'de her hediye/etkinlik için Minecraft komut eylemi oluşturup ilgili `/novabox ...` komutunu bağlayabilirsin. Bu komutlar sunucuya yetkili bir Minecraft komut bağlantısı üzerinden gönderilmelidir.

RCON kullanıyorsan RCON'u internete açık bırakma; güçlü parola kullan ve erişimi güvenilir yerel ağla sınırla. RCON parolasını GitHub'a, bu depoya veya TikFinity dışa aktarma dosyasına herkese açık biçimde ekleme.

## Önemli geliştirme notu

Bu commit, kutu/katman komutlarının ilk kaynak kodu sürümüdür. Katmanlar üç yatay bölgeye ayrılır ve her bölge kendi seçili bloğuyla doldurulur. TikFinity'nin şifreli `.tfc` profil dosyasının iç yapısı doğrulanmadığı için mevcut profil dosyası değiştirilmemiştir; bu mod JAR'ı ile TikFinity profil dışa aktarımı farklı dosyalardır. Takipçi sıralaması, hediye puan tablosu, gerçek zamanlı TikFinity WebSocket dinleyicisi, animasyonlu gökkuşağı ve tam geri sayım sonraki geliştirme adımlarıdır.
