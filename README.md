# NOVA TikTok Box

Minecraft Java **1.21.4** için Fabric modu. Üç katmanlı cam kutu alanı oluşturur, katman bloklarını yönetir ve TikFinity'nin yerel Events WebSocket akışından gelen takip/hediye olaylarını tanımlı görsel eylemlere bağlar.

> Bu README, depodaki mevcut kaynak kodunu esas alır. TikOyun ile birebir komut uyumluluğu henüz bu kaynakta bulunmuyor: mevcut komut kökü `/novabox`. TikOyun'un gerçek komut listesi/kodları sağlanmadan komut adlarının aynı olduğu iddia edilmez.

## Gereksinimler
- Minecraft Java 1.21.4
- Java 21
- Fabric Loader 0.16.10 veya üzeri
- Fabric API 0.119.2+1.21.4
- TikFinity Desktop (TikTok olayları kullanılacaksa)

## Derleme

GitHub Actions, Java 21 ve Gradle 8.12.1 ile derleme yapar:

```bash
gradle build
```

Başarılı derlemede mod JAR dosyası `build/libs/` klasöründe oluşur. Minecraft'a kurulacak dosya normal mod JAR'ıdır.

## Kurulum
1. Derlenen mod JAR'ını Minecraft profilinin veya sunucunun `mods` klasörüne kopyalayın.
2. Fabric Loader ve Fabric API kurulu olsun.
3. Minecraft'ı başlatın.
4. OP/yetkili hesapla `/novabox create 9 9` komutunu çalıştırın.
5. TikFinity Desktop aynı makinede çalışıyorsa mod varsayılan olarak `ws://127.0.0.1:21213/` adresine bağlanmayı dener.

## Mevcut komutlar

Komutların tamamı kaynak kodda permission level 2 (OP) gerektirir.

| Komut | Açıklama |
|---|---|
| `/novabox create <genişlik> <yükseklik>` | Bulunulan konumda kutu oluşturur. Genişlik 3–32, yükseklik 5–32. |
| `/novabox layer <1-3> <blok>` | İlgili iç katmanın bloğunu değiştirir. |
| `/novabox wall <blok>` | Duvar bloğunu değiştirir. |
| `/novabox floor <blok>` | Taban bloğunu değiştirir. |
| `/novabox ceiling <blok>` | Tavan bloğunu değiştirir. |
| `/novabox fill` | Kutuyu seçili katmanlarla yeniden kurar. |
| `/novabox clear` | Kutu alanındaki blokları temizler, kutu kaydını tutar. |
| `/novabox stop` | `clear` ile aynı işlemi yapar. |
| `/novabox delete` | Kutuyu temizler ve kutu kaydını siler. |
| `/novabox reset` | Slime/altın/elmas varsayılan katmanlarını geri yükler. |
| `/novabox status` | Kutu ve TikFinity bağlantı durumunu gösterir. |
| `/novabox autoreplace` | Otomatik katman blok yenilemeyi açar/kapatır. |
| `/novabox glass` | Birinci katmanı cama çevirir. |
| `/novabox wood` | Birinci katmanı meşe tahtasına çevirir. |
| `/novabox rock` | Birinci katmanı taşa çevirir. |
| `/novabox bind <olay> <eylem>` | TikFinity olayını desteklenen bir eyleme bağlar. |
| `/novabox connect` | TikFinity bağlantısını etkinleştirip bağlanmayı dener. |
| `/novabox disconnect` | TikFinity bağlantısını kapatır. |
| `/novabox leaderboard` | Bellekte tutulan takipçi ve hediye gönderen listesini gösterir. |
| `/novabox burst` | Görsel parçacık efekti çalıştırır. |
| `/novabox sparkburst` | Daha yoğun görsel parçacık efekti çalıştırır. |
| `/novabox rainbow` | Katmanları kırmızı/sarı/mavi yün yapar. |
| `/novabox jail` | Kutunun merkezine en yakın oyuncunun çevresinde cam kafes oluşturur. |
| `/novabox tp` | Oyuncuyu kutunun içine ışınlar. |
| `/novabox help` | Komut özetini gösterir. |

## TikFinity olay eşlemesi

Desteklenen eylemler: `layer1`, `layer2`, `layer3`, `fill`, `reset`, `prison`, `burst`, `sparkburst`, `rainbow`.

Örnekler:

```text
/novabox bind follow rainbow
/novabox bind "gift:rose" sparkburst
/novabox bind "giftid:5655" layer1
/novabox bind share layer1
```

Hediye eşlemesi `gift:<hediye-adı>` veya `giftid:<hediye-id>` biçimindedir. İki nokta üst üste içeren olay adı komutta tırnak içine alınmalıdır. Eşleme anahtarları küçük harfe çevrilir. Mod varsayılan olarak TikFinity Desktop'ın yerel Events WebSocket adresi `ws://127.0.0.1:21213/` üzerinden gelen `event` ve `data` JSON alanlarını dinler. Gerçek yayın hediyeleri, Kürşat Abi'nin kendi hesabında çalışan TikFinity tarafından bu yerel akışa aktarılır. Mod hediye adını/ID'sini ve `repeatCount` benzeri adet alanlarını okuyarak sayaçta miktarı artırır ve eşleşen oyun efektini çalıştırır.

Ayarlar `config/nova-tiktok-box.json` dosyasına kaydedilir. Olay eşlemeleri `bindings` alanında tutulur.

## Mevcut sınırlamalar
- Takipçi/hediye sayaçları sunucu belleğinde tutulur; sunucu yeniden başlatıldığında sıfırlanır.
- Hediye olayları gerçek TikFinity Events WebSocket akışından gelir; TikFinity'nin çalışması, doğru yayın/olay ayarları ve payload alanlarının sürümüyle uyumlu olması gerekir. Mod kendi başına TikTok'a giriş yapmaz.
- Mevcut `burst` ve `sparkburst` eylemleri parçacık/görsel efekt üretir; TNT oluşturmaz veya patlatmaz.
- Hapishane eylemi mevcut kodda süreli değildir; cam kafes oluşturur.
- Üst bilgi ekranları, videodaki tam oyun akışı, hediye başına özel TNT modelleri ve TikOyun komutlarıyla birebir uyumluluk henüz mevcut kaynak kodda uygulanmış değildir.
- TikFinity payload alanları sürüme göre değişebilir; canlı yayın üzerinde takip ve farklı hediye türleriyle test edilmelidir.

## Depo temizliği
Derlemeye dahil olmayan referans video depodan kaldırılmıştır. Derleme için gerekli Gradle dosyaları, Fabric metadata ve Java kaynak kodu korunur.
