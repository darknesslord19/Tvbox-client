# TV Yonetim

**APK indirme:** reponun *Releases* bolumu.

- `TV-Sunucu.apk`: yonetici telefona kurulur. Baslat > panelini ac.
- `TV-Client.apk`: TV box'a kurulur. Sunucu adresi + cihaz anahtari girilir, izinler verilir.

## Sinirlar
- Onaysiz kurma/silme icin: `adb shell dpm set-device-owner com.tvyonet.client/.AdminReceiver`
- Yon tuslari ve OK: Android 13+ veya root gerekir.
- Tek parca .apk kurulur.

## Guvenlik
Duz HTTP kullanilir. Yalnizca yerel ag veya VPN icinde kullanin. Sadece yetkili oldugunuz cihazlara kurun.
