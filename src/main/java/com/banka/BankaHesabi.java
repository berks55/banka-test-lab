package com.banka;

public class BankaHesabi {

    private HesapDurumu durum = HesapDurumu.AKTIF;
    private int bakiye;
    private final boolean vip;
    private final DovizServisi dovizServisi;

    public BankaHesabi(int baslangicBakiye, boolean vip, DovizServisi dovizServisi) {
        if (baslangicBakiye < 0) {
            throw new IllegalArgumentException("Başlangıç bakiyesi negatif olamaz");
        }
        this.bakiye = baslangicBakiye;
        this.vip = vip;
        this.dovizServisi = dovizServisi;
    }

    public HesapDurumu getDurum() { return durum; }
    public int getBakiye() { return bakiye; }

    public void blokeEt() {
        if (durum == HesapDurumu.KAPALI) {
            throw new IllegalStateException("Kapalı hesap bloke edilemez");
        }
        this.durum = HesapDurumu.BLOKE;
    }

    public void kapat() { this.durum = HesapDurumu.KAPALI; }

    public void paraYatir(int tutar) {
        if (durum != HesapDurumu.AKTIF) {
            throw new IllegalStateException("Hesap aktif değil");
        }
        if (tutar <= 0) {
            throw new IllegalArgumentException("Tutar pozitif olmalı");
        }
        this.bakiye += tutar;
    }

    public int paraCek(int tutar, boolean acilOnay) {
        if (durum != HesapDurumu.AKTIF || tutar <= 0) {
            throw new IllegalArgumentException("Geçersiz işlem");
        }
        int komisyonOrani;
        if (vip && acilOnay) {
            komisyonOrani = 0;
        } else if (vip || acilOnay) {
            komisyonOrani = 2;
        } else {
            komisyonOrani = 5;
        }
        int toplam = tutar + (tutar * komisyonOrani) / 100;
        if (toplam > bakiye) {
            throw new IllegalStateException("Yetersiz bakiye");
        }
        this.bakiye -= toplam;
        return toplam;
    }

    public double dovizKarsiligiCek(int tutar, boolean acilOnay, String hedefParaBirimi) {
        int cekilenTl = paraCek(tutar, acilOnay);
        double kur = dovizServisi.kurGetir(hedefParaBirimi);
        if (kur <= 0) {
            throw new IllegalArgumentException("Geçersiz kur");
        }
        return cekilenTl / kur;
    }
}
