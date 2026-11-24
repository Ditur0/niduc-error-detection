package pl.edu.pwr.niduc.simulation;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zbiera statystyki wielowatkowo, zapisuje wyniki pod wykresy do CSV
 * oraz wyswietla zbiorcze podsumowanie w terminalu.
 */
public class Raport {

    private record KluczStatystyk(String algorytm, String modelBledu, int dlugoscSlowa) {}

    // ConcurrentHashMap jest wymagana przy uzyciu .parallel() w SilnikSymulacji
    private final Map<KluczStatystyk, StatystykiAlgorytmu> statystykiMap = new ConcurrentHashMap<>();
    private PrintWriter csvWriter;

    public Raport(String nazwaPlikuSzczegolowegoCsv, boolean zapisujSzczegoly) {
        if (zapisujSzczegoly) {
            try {
                csvWriter = new PrintWriter(new FileWriter(nazwaPlikuSzczegolowegoCsv));
                csvWriter.println("Algorytm;ModelBledu;DlugoscSlowa;IdProbki;NarzuconeBledy;CzyWykryto;CzyKolizja;BityZakodowane;BityOdebrane");
            } catch (IOException e) {
                System.err.println("Nie udalo sie otworzyc pliku szczegolowego: " + e.getMessage());
            }
        }
    }

    public void zarejestrujWynik(String nazwaAlgorytmu, String nazwaModeluBledu, int dlugoscSlowa, int idProbki,
                                 int faktyczneBledy, boolean wykrytoBlad,
                                 boolean[] bityZakodowane, boolean[] bityOdebrane) {

        KluczStatystyk klucz = new KluczStatystyk(nazwaAlgorytmu, nazwaModeluBledu, dlugoscSlowa);
        StatystykiAlgorytmu statystyki = statystykiMap.computeIfAbsent(klucz, k -> new StatystykiAlgorytmu());

        boolean kolizja = false;

        synchronized (statystyki) {
            statystyki.wyslaneOgolem++;
            if (faktyczneBledy > 0) {
                statystyki.ramkiUszkodzone++;
                if (wykrytoBlad) {
                    statystyki.bledyWykryte++;
                } else {
                    statystyki.kolizje++;
                    kolizja = true;
                }
            }
        }

        if (csvWriter != null && faktyczneBledy > 0) {
            String bityWysl = bityNaString(bityZakodowane);
            String bityOdeb = bityNaString(bityOdebrane);
            synchronized (csvWriter) {
                csvWriter.printf("%s;%s;%d;%d;%d;%b;%b;%s;%s%n",
                        nazwaAlgorytmu, nazwaModeluBledu, dlugoscSlowa, idProbki,
                        faktyczneBledy, wykrytoBlad, kolizja, bityWysl, bityOdeb);
            }
        }
    }

    public void zapiszPodsumowanieDoCsv(String nazwaPliku) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(nazwaPliku))) {
            pw.println("Algorytm;ModelBledu;DlugoscSlowa;WyslaneOgolem;Uszkodzone;Wykryte;Kolizje;ProcentNiewykrytychWszystkie;ProcentNiewykrytychUszkodzone");

            statystykiMap.entrySet().stream()
                    .sorted(Comparator
                            .comparing((Map.Entry<KluczStatystyk, StatystykiAlgorytmu> e) -> e.getKey().algorytm())
                            .thenComparing(e -> e.getKey().modelBledu())
                            .thenComparingInt(e -> e.getKey().dlugoscSlowa()))
                    .forEach(entry -> {
                        KluczStatystyk klucz = entry.getKey();
                        StatystykiAlgorytmu stat = entry.getValue();

                        double procNiewykrytychWszystkie = stat.wyslaneOgolem > 0
                                ? ((double) stat.kolizje / stat.wyslaneOgolem) * 100.0 : 0.0;
                        double procNiewykrytychUszkodzone = stat.ramkiUszkodzone > 0
                                ? ((double) stat.kolizje / stat.ramkiUszkodzone) * 100.0 : 0.0;

                        pw.printf("%s;%s;%d;%d;%d;%d;%d;%.6f;%.6f%n",
                                klucz.algorytm(), klucz.modelBledu(), klucz.dlugoscSlowa(),
                                stat.wyslaneOgolem, stat.ramkiUszkodzone, stat.bledyWykryte,
                                stat.kolizje, procNiewykrytychWszystkie, procNiewykrytychUszkodzone);
                    });

            System.out.println("Zapisano dane pod wykresy do pliku: " + nazwaPliku);
        } catch (IOException e) {
            System.err.println("Blad zapisu podsumowania: " + e.getMessage());
        }
    }

    public void wyswietlPodsumowanieWTerminalu(ParametrySymulacji parametry) {
        System.out.println("\n=========================================");
        System.out.println("    ZBIORCZY RAPORT Z SYMULACJI (KONSOLA)");
        System.out.println("=========================================");
        System.out.println("Probek na dlugosc slowa: " + parametry.iloscProbek);
        System.out.printf("Zakres dlugosci slowa:   %d - %d bitow (krok: %d)%n",
                parametry.minDlugoscSlowa, parametry.maxDlugoscSlowa, parametry.krokDlugosci);
        System.out.println("-----------------------------------------");

        // Agregujemy wyniki ze wszystkich dlugosci dla pary (Algorytm, ModelBledu)
        Map<String, StatystykiAlgorytmu> zbiorcze = new LinkedHashMap<>();
        statystykiMap.entrySet().stream()
                .sorted(Comparator
                        .comparing((Map.Entry<KluczStatystyk, StatystykiAlgorytmu> e) -> e.getKey().algorytm())
                        .thenComparing(e -> e.getKey().modelBledu()))
                .forEach(entry -> {
                    String kluczZbiorczy = String.format("%-24s | %s",
                            entry.getKey().algorytm(), entry.getKey().modelBledu());
                    StatystykiAlgorytmu suma = zbiorcze.computeIfAbsent(kluczZbiorczy, k -> new StatystykiAlgorytmu());
                    StatystykiAlgorytmu czastkowe = entry.getValue();
                    suma.wyslaneOgolem += czastkowe.wyslaneOgolem;
                    suma.ramkiUszkodzone += czastkowe.ramkiUszkodzone;
                    suma.bledyWykryte += czastkowe.bledyWykryte;
                    suma.kolizje += czastkowe.kolizje;
                });

        for (Map.Entry<String, StatystykiAlgorytmu> entry : zbiorcze.entrySet()) {
            StatystykiAlgorytmu stat = entry.getValue();
            System.out.println("Test: " + entry.getKey());
            System.out.println(" - Ramki uszkodzone:        " + stat.ramkiUszkodzone);
            System.out.println(" - Wykryte:                 " + stat.bledyWykryte);
            System.out.println(" - Niewykryte (KOLIZJE):    " + stat.kolizje);

            if (stat.ramkiUszkodzone > 0) {
                double skutecznosc = ((double) stat.bledyWykryte / stat.ramkiUszkodzone) * 100.0;
                System.out.printf(" - Srednia skutecznosc:     %.4f%%%n", skutecznosc);
            }
            System.out.println("-----------------------------------------");
        }
    }

    public void zamknij() {
        if (csvWriter != null) {
            csvWriter.close();
            System.out.println("Zamknieto szczegolowy plik CSV.");
        }
    }

    private static class StatystykiAlgorytmu {
        int wyslaneOgolem = 0;
        int ramkiUszkodzone = 0;
        int bledyWykryte = 0;
        int kolizje = 0;
    }

    private String bityNaString(boolean[] bity) {
        if (bity == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(bity.length);
        for (boolean b : bity) {
            sb.append(b ? "1" : "0");
        }
        return sb.toString();
    }
}