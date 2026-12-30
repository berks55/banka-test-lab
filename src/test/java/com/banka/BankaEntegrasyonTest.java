package com.banka;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BankaEntegrasyonTest {

    @Test
    @DisplayName("Entegrasyon: Gerçek/yerel DovizServisi ile uçtan uca döviz çekimi ve hareket kaydı")
    void gercekServisIleEntegrasyonAkisi() {
        List<String> loglar = new ArrayList<>();
        DovizServisi yerelKurServisi = paraBirimi -> {
            loglar.add("KUR_SORGU:" + paraBirimi);
            return Map.of("USD", 35.0, "EUR", 38.0).getOrDefault(paraBirimi, -1.0);
        };

        BankaHesabi hesap = new BankaHesabi(5000, true, yerelKurServisi);
        hesap.paraYatir(1000);
        double usd = hesap.dovizKarsiligiCek(1000, true, "USD");

        assertEquals(1000.0 / 35.0, usd, 0.0001);
        assertEquals(5000, hesap.getBakiye());
        assertEquals(List.of("KUR_SORGU:USD"), loglar);
    }

    @Test
    @DisplayName("Regresyon: paraCek başarısız olunca dış kur servisi tetiklenmemeli")
    void regresyonBasarisizCekimdeServisCagrilmaz() {
        int[] cagrilmaSayisi = {0};
        DovizServisi sayanServis = paraBirimi -> {
            cagrilmaSayisi[0]++;
            return 35.0;
        };

        BankaHesabi hesap = new BankaHesabi(100, false, sayanServis);
        assertThrows(IllegalStateException.class,
                () -> hesap.dovizKarsiligiCek(500, false, "USD"));
        assertEquals(0, cagrilmaSayisi[0]);
        assertEquals(100, hesap.getBakiye());
    }

    @Test
    @DisplayName("Onay (Acceptance): Müşteri senaryosu - hesap aç, yatır, blokeyi kontrol et, çek")
    void onaySenaryosuMusteriAkisi() {
        DovizServisi sabitServis = paraBirimi -> 35.0;
        BankaHesabi hesap = new BankaHesabi(1000, false, sabitServis);

        hesap.paraYatir(1000); // 2000
        int cekilen = hesap.paraCek(1000, true); // %2 komisyon -> 1020

        assertEquals(1020, cekilen);
        assertEquals(980, hesap.getBakiye());
        assertEquals(HesapDurumu.AKTIF, hesap.getDurum());
    }
}