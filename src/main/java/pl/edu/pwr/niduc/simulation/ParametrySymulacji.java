package pl.edu.pwr.niduc.simulation;

public class ParametrySymulacji {
    public final int iloscProbek;
    public final int minDlugoscSlowa;
    public final int maxDlugoscSlowa;
    public final int krokDlugosci;
    public final long bazaSeed;
    public final boolean zapisujSzczegolyBitow;

    public ParametrySymulacji(int iloscProbek, int minDlugoscSlowa, int maxDlugoscSlowa,
                              int krokDlugosci, long bazaSeed, boolean zapisujSzczegolyBitow) {
        this.iloscProbek = iloscProbek;
        this.minDlugoscSlowa = minDlugoscSlowa;
        this.maxDlugoscSlowa = maxDlugoscSlowa;
        this.krokDlugosci = krokDlugosci;
        this.bazaSeed = bazaSeed;
        this.zapisujSzczegolyBitow = zapisujSzczegolyBitow;
    }
}
