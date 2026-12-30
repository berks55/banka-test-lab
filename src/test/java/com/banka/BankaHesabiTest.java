package com.banka;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankaHesabiTest {

    @Mock
    private DovizServisi dovizServisi;

    @Test
    @DisplayName("Negatif başlangıç bakiyesi hata fırlatır")
    void negatifBaslangicBakiyesiHataVerir() {
        assertThrows(IllegalArgumentException.class,
                () -> new BankaHesabi(-1, false, dovizServisi));
    }

    @Test
    @DisplayName("Sıfır başlangıç bakiyesi geçerlidir (sınır değer)")
    void sifirBaslangicBakiyesiGecerlidir() {
        BankaHesabi hesap = new BankaHesabi(0, false, dovizServisi);
        assertEquals(0, hesap.getBakiye());
        assertEquals(HesapDurumu.AKTIF, hesap.getDurum());
    }

    @Test
    @DisplayName("AKTIF -> BLOKE -> KAPALI geçişi ve kapalı hesabı bloke etme kuralı")
    void durumGecisTablosu() {
        BankaHesabi hesap = new BankaHesabi(500, false, dovizServisi);

        hesap.blokeEt();
        assertEquals(HesapDurumu.BLOKE, hesap.getDurum());
        assertThrows(IllegalStateException.class, () -> hesap.paraYatir(100));

        hesap.kapat();
        assertEquals(HesapDurumu.KAPALI, hesap.getDurum());
        assertThrows(IllegalStateException.class, hesap::blokeEt);
    }

    @ParameterizedTest(name = "vip={0}, acil={1}, tutar={2} -> beklenenToplam={3}")
    @CsvSource({
        "true,  true,  1000, 1000",
        "true,  false, 1000, 1020",
        "false, true,  1000, 1020",
        "false, false, 1000, 1050"
    })
    void kararTablosuKomisyonVeParaCekme(boolean vip, boolean acilOnay, int tutar, int beklenenToplam) {
        BankaHesabi hesap = new BankaHesabi(2000, vip, dovizServisi);

        int cekilen = hesap.paraCek(tutar, acilOnay);

        assertEquals(beklenenToplam, cekilen);
        assertEquals(2000 - beklenenToplam, hesap.getBakiye());
    }

    @Test
    @DisplayName("Tutar sınır değeri (0) para çekmede hata fırlatır")
    void sifirTutarParaCekmedeHataVerir() {
        BankaHesabi hesap = new BankaHesabi(1000, false, dovizServisi);
        assertThrows(IllegalArgumentException.class, () -> hesap.paraCek(0, false));
    }

    @Test
    @DisplayName("Bakiye sınırında çekim başarılı, 1 TL üstünde yetersiz bakiye")
    void bakiyeSinirTesti() {
        BankaHesabi hesap = new BankaHesabi(1050, false, dovizServisi);
        assertEquals(1050, hesap.paraCek(1000, false));
        assertEquals(0, hesap.getBakiye());
        assertThrows(IllegalStateException.class, () -> hesap.paraCek(1, false));
    }

    @Test
    @DisplayName("Para yatırma pozitif tutar ve sınır kontrolü")
    void paraYatirmaTesti() {
        BankaHesabi hesap = new BankaHesabi(100, false, dovizServisi);
        hesap.paraYatir(250);
        assertEquals(350, hesap.getBakiye());
        assertThrows(IllegalArgumentException.class, () -> hesap.paraYatir(0));
    }

    @Test
    @DisplayName("Döviz karşılığı çekimde servis stub'lanır ve çağrı doğrulanır")
    void dovizKarsiligiCekMockTesti() {
        when(dovizServisi.kurGetir("USD")).thenReturn(35.0);
        BankaHesabi hesap = new BankaHesabi(5000, true, dovizServisi);

        double tutarUsd = hesap.dovizKarsiligiCek(1050, false, "USD");

        assertEquals(1071.0 / 35.0, tutarUsd, 0.0001);
        verify(dovizServisi, times(1)).kurGetir("USD");
        verifyNoMoreInteractions(dovizServisi);
    }

    @Test
    @DisplayName("Geçersiz kur (0 veya negatif) hata fırlatır")
    void gecersizKurHataVerir() {
        when(dovizServisi.kurGetir("EUR")).thenReturn(0.0);
        BankaHesabi hesap = new BankaHesabi(5000, false, dovizServisi);

        assertThrows(IllegalArgumentException.class,
                () -> hesap.dovizKarsiligiCek(100, false, "EUR"));
    }

    @Test
    @DisplayName("MC/DC (durum kolu): Hesap BLOKE iken pozitif tutarla paraCek hata fırlatır")
    void mcdcParaCekDurumAktifDegil() {
        BankaHesabi hesap = new BankaHesabi(2000, false, dovizServisi);
        hesap.blokeEt();

        assertThrows(IllegalArgumentException.class,
                () -> hesap.paraCek(500, false));
    }

    @Test
    @DisplayName("MC/DC (tutar kolu): Hesap AKTIF iken negatif tutarla paraCek hata fırlatır")
    void mcdcParaCekNegatifTutar() {
        BankaHesabi hesap = new BankaHesabi(2000, false, dovizServisi);

        assertThrows(IllegalArgumentException.class,
                () -> hesap.paraCek(-50, false));
    }

    @Test
    @DisplayName("Mockito (thenThrow): Dış döviz servisi istisna fırlatırsa yukarı yayılır")
    void dovizServisiIstisnaFirlatirsaYayilir() {
        when(dovizServisi.kurGetir("USD"))
                .thenThrow(new RuntimeException("Kur servisi yanıt vermedi"));
        BankaHesabi hesap = new BankaHesabi(5000, false, dovizServisi);

        RuntimeException hata = assertThrows(RuntimeException.class,
                () -> hesap.dovizKarsiligiCek(100, false, "USD"));
        assertEquals("Kur servisi yanıt vermedi", hata.getMessage());
        verify(dovizServisi, times(1)).kurGetir("USD");
    }
}