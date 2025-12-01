package ua.stetsenkoinna.CourseProject;

import ua.stetsenkoinna.LibNet.NetLibraryB8;
import ua.stetsenkoinna.PetriObj.*;

import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Locale;

public class ExperimentSeriesRunner {

    public static void main(String[] args) {
        // Налаштування експерименту
        int NUM_RUNS = 10;
        double SIM_TIME = 10000.0;
        double WARMUP_TIME = 1000.0; // Час прогріву, який ми відкинемо

        String csvFile = "experiment_results.csv";

        System.out.println("=== ЗАПУСК СЕРІЇ ЕКСПЕРИМЕНТІВ (PURE STRUCTURAL) ===");
        System.out.println("Кількість прогонів: " + NUM_RUNS);
        System.out.println("Час моделювання: " + SIM_TIME + " мс");
        System.out.println("Час прогріву: " + WARMUP_TIME + " мс");

        try (PrintWriter writer = new PrintWriter(new FileWriter(csvFile))) {
            // Заголовки CSV
            writer.println("RunID,PLoss,SwitchFreq,TotalProcessed");

            double sumPLoss = 0;
            double sumSwitchFreq = 0;

            for (int run = 1; run <= NUM_RUNS; run++) {
                System.out.print("Прогін #" + run + "... ");

                // 1. Створення моделі
                PetriNet net = NetLibraryB8.CreateNetB8();
                PetriSim model = new PetriSim(net);
                ArrayList<PetriSim> list = new ArrayList<>();
                list.add(model);
                PetriObjModel objModel = new PetriObjModel(list);
                objModel.setIsProtokol(false);

                // 2. Отримання доступ до переходів для статистики
                // Нам потрібні ті переходи, що генерують події "Втрата", "Доставка" і "Перемикання"
                PetriT tLost = getTransitionByName(net, "T_lost_check");
                PetriT tOk = getTransitionByName(net, "T_ok_check");
                PetriT tSwitchFast = getTransitionByName(net, "Switch_to_Fast");

                // Вмикаємо запис моментів часу (історії) для цих переходів
                tLost.setMoments(true);
                tOk.setMoments(true);
                tSwitchFast.setMoments(true);

                // 3. Запуск симуляції (Один виклик, без циклів!)
                objModel.go(SIM_TIME);

                // 4. Обробка результатів з урахуванням прогріву
                // Ми рахуємо тільки ті події, час яких > WARMUP_TIME

                int lostCount = countEventsAfter(tLost, WARMUP_TIME);
                int deliveredCount = countEventsAfter(tOk, WARMUP_TIME);
                int switchCount = countEventsAfter(tSwitchFast, WARMUP_TIME);

                int totalProcessed = lostCount + deliveredCount;

                // 5. Розрахунок показників
                double pLoss = 0.0;
                if (totalProcessed > 0) {
                    pLoss = (double) lostCount / totalProcessed;
                }

                // Частота = Кількість подій / Ефективний час (Загальний - Прогрів)
                double effectiveTime = SIM_TIME - WARMUP_TIME;
                double switchFreq = (double) switchCount / effectiveTime;

                // Вивід у консоль
                System.out.printf(Locale.US, "Done. PLoss: %.4f, Freq: %.5f%n", pLoss, switchFreq);

                // Запис у файл
                writer.printf(Locale.US, "%d,%.5f,%.5f,%d%n", run, pLoss, switchFreq, totalProcessed);

                sumPLoss += pLoss;
                sumSwitchFreq += switchFreq;
            }

            // Фінальна статистика
            System.out.println("------------------------------------------------");
            System.out.printf(Locale.US, "СЕРЕДНЄ ПО %d ПРОГОНАХ:%n", NUM_RUNS);
            System.out.printf(Locale.US, "P_Loss: %.4f (%.2f%%)%n", sumPLoss/NUM_RUNS, (sumPLoss/NUM_RUNS)*100);
            System.out.printf(Locale.US, "Switch_Freq: %.5f switches/ms%n", sumSwitchFreq/NUM_RUNS);
            System.out.println("Результати збережено у " + csvFile);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // Допоміжний метод для підрахунку подій після часу розігріву
    private static int countEventsAfter(PetriT transition, double timeThreshold) {
        int count = 0;
        // getOutMoments повертає список часів, коли перехід спрацював
        for (Double time : transition.getOutMoments()) {
            if (time > timeThreshold) {
                count++;
            }
        }
        return count;
    }

    private static PetriT getTransitionByName(PetriNet net, String name) {
        for (PetriT t : net.getListT()) if (t.getName().equals(name)) return t;
        throw new RuntimeException("Transition not found: " + name);
    }
}