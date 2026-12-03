# NOVA TikTok Box — Fabric 1.21.4

TikFinity Events API ile Minecraft Java 1.21.4 Fabric dünyasında çalışan üç katmanlı etkileşim kutusu.

## Gereksinimler
- Minecraft Java 1.21.4
- Fabric Loader 0.16.10+
- Fabric API 0.119.2+1.21.4
- Java 21
- TikFinity Desktop aynı bilgisayarda açık olmalı. Varsayılan WebSocket: `ws://127.0.0.1:21213/`.

## Kurulum
1. Mod JAR dosyasını Fabric sunucusunun/istemcisinin `mods` klasörüne koy.
2. Fabric API de kurulu olsun.
3. Minecraft'ı aç ve OP yetkisiyle `/novabox create 9 9` komutunu çalıştır.
4. TikFinity Desktop'ı aynı bilgisayarda aç. Mod otomatik olarak yerel Events API'ye bağlanmayı dener.
5. TikFinity'den gelen olayları bağlamak için `/novabox bind follow rainbow` veya `/novabox bind gift:Rose tnt` kullan.

## Komutlar
- `/novabox create <genişlik> <yükseklik>` — kutuyu kurar (3–32 genişlik, 5–32 yükseklik).
- `/novabox layer <1-3> <blok>` — katman bloğunu seçer. Varsayılan: slime, gold, diamond.
- `/novabox wall <blok>`, `floor <blok>`, `ceiling <blok>` — dış yapıyı değiştirir.
- `/novabox fill`, `clear`, `delete`, `reset`, `status`.
- `/novabox autoreplace` — kutu içindeki yerleştirmeleri o yüksekliğin katman bloğuna çevirir.
- `/novabox bind <olay> <eylem>` — TikFinity olay eşlemesi.
- `/novabox connect`, `disconnect`, `leaderboard`.
- `/novabox tnt`, `supertnt`, `weaktnt`, `faketnt`, `lightning`, `rainbow`, `jail`, `tp`.

## TikFinity eşlemeleri
Desteklenen eylemler: `layer1`, `layer2`, `layer3`, `fill`, `reset`, `prison`, `tnt`, `supertnt`, `weaktnt`, `faketnt`, `lightning`, `rainbow`.

Örnek:
```
/novabox bind follow rainbow
/novabox bind gift:Rose tnt
/novabox bind gift:Galaxy supertnt
/novabox bind share layer1
```

Ayarlar `config/nova-tiktok-box.json` dosyasında saklanır. Olay eşlemeleri `bindings` alanında tutulur.

## Notlar
- TikFinity'nin yerel WebSocket Events API'si `event` ve `data` JSON alanlarıyla olay yayınlar. Mod `follow` ve `gift` olaylarını işler; hediye adına özel eşleme `gift:<GiftName>` biçimindedir.
- Takipçi/hediye tablosu bu sürümde sunucu belleğinde tutulur; sunucu yeniden başlatıldığında sıfırlanır.
- TNT ve diğer oyun efektleri Minecraft dünyasında gerçek oyun etkileri oluşturabilir. Önce test dünyasında dene.
- TikFinity olay payload alanları uygulama sürümüne göre değişebileceğinden, tüm hediyeler için gerçek canlı test yapılmalıdır.
