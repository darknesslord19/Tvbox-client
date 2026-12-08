package com.tvyonet.ui;

import com.tvyonet.client.BuildConfig;

/** Varsayilan sunucu bilgileri, derleme sirasinda GitHub Actions gizli degerlerinden
 * (repository secrets) enjekte edilir - kaynak kodda acik yazmaz. Kullanici hicbir sey
 * yazmadan "Kaydet ve baglan"a basabilsin diye alanlar bu degerlerle onceden doldurulur;
 * istenirse elle degistirilebilir. */
public final class Config {
    public static final String DEFAULT_URL = BuildConfig.SERVER_URL;
    public static final String DEFAULT_DEVICE_KEY = BuildConfig.DEVICE_KEY;
    private Config() { }
}
