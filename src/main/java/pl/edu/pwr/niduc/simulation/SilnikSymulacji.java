package pl.edu.pwr.niduc.simulation;

import pl.edu.pwr.niduc.algorithms.AlgorytmDetekcji;
import pl.edu.pwr.niduc.channel.GeneratorBledow;
import pl.edu.pwr.niduc.channel.GeneratorProbek;
import pl.edu.pwr.niduc.channel.ModelBledu;
import pl.edu.pwr.niduc.core.Blad;
import pl.edu.pwr.niduc.core.Wynik;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Wykonawca calej symulacji dla wielu algorytmow i modeli bledow
 */
public class SilnikSymulacji {

    private final ParametrySymulacji parametry;
    private final List<AlgorytmDetekcji> algorytmyDoSprawdzenia;
    private final List<ModelBledu> modeleBledow;

    public SilnikSymulacji(ParametrySymulacji parametry,
                           List<AlgorytmDetekcji> algorytmy,
                           List<ModelBledu> modeleBledow) {
        this.parametry = parametry;
        this.algorytmyDoSprawdzenia = algorytmy;
        this.modeleBledow = modeleBledow;
    }

    public void uruchom(Raport raport) {
        System.out.printf("Start symulacji dla dlugosci slowa od %d do %d bitow (krok: %d, probek na dlugosc: %d)...%n",
                parametry.minDlugoscSlowa, parametry.maxDlugoscSlowa, parametry.krokDlugosci, parametry.iloscProbek);

        IntStream.iterate(parametry.minDlugoscSlowa,
                        dlugosc -> dlugosc <= parametry.maxDlugoscSlowa,
                        dlugosc -> dlugosc + parametry.krokDlugosci)
                .parallel()
                .forEach(dlugosc -> {
                    // Lokalny generator dla danej dlugosci
                    GeneratorProbek generator = new GeneratorProbek(parametry.bazaSeed + dlugosc * 100_000L);
                    List<boolean[]> listaProbek = generator.generujProbki(parametry.iloscProbek, dlugosc);

                    for (ModelBledu model : modeleBledow) {
                        System.out.println("=== Model bledu: " + model.getNazwa() + " ===");

                        for (AlgorytmDetekcji algorytm : algorytmyDoSprawdzenia) {
                            for (int i = 0; i < listaProbek.size(); i++) {

                                // Kodowanie
                                Wynik zakodowane = algorytm.koduj(listaProbek.get(i));

                                // Kanal transmisyjny (nakladanie bledow z zachowanie seeda)
                                long seedDlaRamki = parametry.bazaSeed + (dlugosc * 100_000L) + i;
                                Blad odebrane = model.zaszum(zakodowane, seedDlaRamki);

                                // Odbior i weryfikacja
                                boolean wykrytoBlad = !algorytm.sprawdz(odebrane.getWynikZBledami());

                                // Przekazanie danych do raportu
                                raport.zarejestrujWynik(
                                        algorytm.getNazwa(),
                                        model.getNazwa(),
                                        dlugosc,
                                        i,
                                        odebrane.getIloscBledowNalozonych(),
                                        wykrytoBlad,
                                        parametry.zapisujSzczegolyBitow ? zakodowane.getRamkaTransmisyjna() : null,
                                        parametry.zapisujSzczegolyBitow ? odebrane.getWynikZBledami().getRamkaTransmisyjna() : null
                                );
                            }
                        }
                    }
                });
        System.out.println("Koniec symulacji");
    }
}
