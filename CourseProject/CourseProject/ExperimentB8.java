//ExperimentB8.java
package ua.stetsenkoinna.CourseProject;

import ua.stetsenkoinna.LibNet.NetLibraryB8;
import ua.stetsenkoinna.PetriObj.*;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.Queue;

public class ExperimentB8 {

    // --- КОНСТАНТИ ЕКСПЕРИМЕНТУ (Налаштування) ---
    private static final double SIM_TIME = 10000.0; // Час моделювання
    private static final double DT = 1.0;           // Крок дискретизації
    private static final double TIME_LIMIT = 10.0;  // Тайм-аут для пакета
    private static final double LOSS_THRESHOLD = 0.30; // Поріг для перемикання режиму
    private static final int WARMUP_PACKETS = 20;   // Скільки пакетів пропустити перед вмиканням контролера

    // --- ЗМІННІ СТАНУ МОДЕЛІ ---
    private PetriObjModel objModel;
    private double currentTime = 0.0;

    // Елементи мережі Петрі
    private PetriT tArrival, tDeliver, tDrop;
    private PetriP pCheck, pModeNorm, pModeFast, pDelivered, pLost, pBuf1, pBuf2;

    // Логічні змінні (Супервізор)
    private Queue<Double> packetBirthTimes;
    private int prevArrivalCount = 0;
    private int prevExitedCount = 0;
    private int switchCount = 0;

    public static void main(String[] args) {
        // Запуск став дуже простим
        new ExperimentB8().run();
    }

    /**
     * Головний метод запуску
     */
    public void run() {
        try {
            System.out.println("--- STARTING EXPERIMENT (REFACTORED) ---");

            setupModel();   // 1. Створення та налаштування
            runSimulationLoop(); // 2. Цикл симуляції
            printReport();  // 3. Звіт

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Ініціалізація мережі, отримання доступу до елементів
     */
    private void setupModel() throws Exception {
        PetriNet net = NetLibraryB8.CreateNetB8();
        PetriSim model = new PetriSim(net);
        ArrayList<PetriSim> list = new ArrayList<>();
        list.add(model);

        objModel = new PetriObjModel(list);
        objModel.setIsProtokol(false);

        // Прив'язка елементів до змінних класу
        tArrival = getTransitionByName(net, "T_Arrival");
        tDeliver = getTransitionByName(net, "T_Deliver");
        tDrop = getTransitionByName(net, "T_Drop");

        // Важливо: вмикаємо статистику для генератора
        tArrival.setMoments(true);

        pCheck = getPlaceByName(net, "P_Check");
        pModeNorm = getPlaceByName(net, "P_Mode_Norm");
        pModeFast = getPlaceByName(net, "P_Mode_Fast");
        pDelivered = getPlaceByName(net, "P_Delivered");
        pLost = getPlaceByName(net, "P_Lost");
        pBuf1 = getPlaceByName(net, "P_Buf1");
        pBuf2 = getPlaceByName(net, "P_Buf2");

        // Ініціалізація черги
        packetBirthTimes = new LinkedList<>();

        System.out.println("Model initialized successfully.");
    }

    /**
     * Головний цикл просування часу
     */
    private void runSimulationLoop() {
        objModel.go(0.0);

        while (currentTime < SIM_TIME) {
            currentTime += DT;
            objModel.go(currentTime);

            // Виклик логічних блоків
            handleNewPackets();         // А. Реєстрація
            handleExitingPackets();     // В. Синхронізація виходу
            makeTimeoutDecision();      // С. Рішення (Drop/Deliver)
            controlFeedbackLoop();      // D. Контролер (30%)
            logProgress();              // Е. Логування в консоль
        }
    }

    // --- БЛОК А: Реєстрація нових пакетів ---
    private void handleNewPackets() {
        int currentArrivals = tArrival.getOutMoments().size();
        if (currentArrivals > prevArrivalCount) {
            int newPackets = currentArrivals - prevArrivalCount;
            for (int i = 0; i < newPackets; i++) {
                // Беремо час народження конкретного пакету
                int index = tArrival.getOutMoments().size() - newPackets + i;
                double birthTime = tArrival.getOutMoments().get(index);
                packetBirthTimes.add(birthTime);
            }
            prevArrivalCount = currentArrivals;
        }
    }

    // --- БЛОК В: Обробка виходу (очищення черги часу) ---
    private void handleExitingPackets() {
        int currentExited = pDelivered.getMark() + pLost.getMark();
        if (currentExited > prevExitedCount) {
            int processedNow = currentExited - prevExitedCount;
            for (int i = 0; i < processedNow; i++) {
                if (!packetBirthTimes.isEmpty()) {
                    packetBirthTimes.poll();
                }
            }
            prevExitedCount = currentExited;
        }
    }

    // --- БЛОК С: Прийняття рішення про тайм-аут ---
    private void makeTimeoutDecision() {
        if (pCheck.getMark() > 0) {
            if (!packetBirthTimes.isEmpty()) {
                double birthTime = packetBirthTimes.peek();
                double timeInSystem = currentTime - birthTime;

                // Додаємо DT та маленький епсілон для компенсації дискретності
                double effectiveLimit = TIME_LIMIT + DT + 0.001;

                if (timeInSystem > effectiveLimit) {
                    // Час вийшов -> ЗНИЩИТИ
                    setRouting(1.0, 0.0);
                } else {
                    // Час ОК -> ДОСТАВИТИ
                    setRouting(0.0, 1.0);
                }
            } else {
                // Запобіжник: якщо черга пуста, але пакет є -> доставити
                setRouting(0.0, 1.0);
            }
        } else {
            // Закриваємо виходи, щоб не було випадкових спрацьовувань
            setRouting(0.0, 0.0);
        }
    }

    // Допоміжний метод для перемикання ймовірностей виходу
    private void setRouting(double dropProb, double deliverProb) {
        tDrop.setProbability(dropProb);
        tDeliver.setProbability(deliverProb);
    }

    // --- БЛОК D: Контролер (Зворотний зв'язок) ---
    private void controlFeedbackLoop() {
        int lost = pLost.getMark();
        int delivered = pDelivered.getMark();
        int totalProcessed = lost + delivered;

        // Даємо системі "розігрітися"
        if (totalProcessed > WARMUP_PACKETS) {
            double lossRate = (double) lost / totalProcessed;

            if (lossRate > LOSS_THRESHOLD) {
                switchToFastMode();
            } else {
                switchToNormalMode();
            }
        }
    }

    private void switchToFastMode() {
        if (pModeNorm.getMark() > 0) {
            pModeNorm.setMark(0);
            pModeFast.setMark(1);
            switchCount++;
        }
    }

    private void switchToNormalMode() {
        if (pModeFast.getMark() > 0) {
            pModeFast.setMark(0);
            pModeNorm.setMark(1);
        }
    }

    // --- БЛОК Е: Візуалізація ---
    private void logProgress() {
        if (Math.round(currentTime) % 1000 == 0) { // Раз на 1000 мс
            int lost = pLost.getMark();
            int total = pDelivered.getMark() + lost;
            double rate = (total > 0) ? (double) lost / total * 100 : 0;
            String mode = (pModeNorm.getMark() > 0) ? "NORM" : "FAST";

            System.out.printf("Time: %5.0f ms | Total: %4d | Lost: %5.1f%% | Mode: %s%n",
                    currentTime, total, rate, mode);
        }
    }

    // --- Фінальний звіт ---
    private void printReport() {
        System.out.println("\n=======================================");
        System.out.println("END OF EXPERIMENT (t=" + SIM_TIME + " ms)");
        System.out.println("=======================================");

        int generated = tArrival.getOutMoments().size();
        int delivered = pDelivered.getMark();
        int lost = pLost.getMark();
        int totalExited = delivered + lost;
        int leftInBuffers = pBuf1.getMark() + pBuf2.getMark() + pCheck.getMark();

        System.out.println("Total Generated:   " + generated);
        System.out.println("Delivered:         " + delivered);
        System.out.println("Lost (Timeout):    " + lost);
        System.out.println("Total Processed:   " + totalExited);
        System.out.println("Left in buffers:   " + leftInBuffers);

        System.out.println("---------------------------------------");

        if (totalExited > 0) {
            double finalLossRate = (double) lost / totalExited;
            System.out.printf("1. Frequency of packet destruction (P_Loss): %.4f (%.2f%%)%n",
                    finalLossRate, finalLossRate * 100);

            if (finalLossRate <= LOSS_THRESHOLD) {
                System.out.println("CONCLUSION: System is STABLE (Loss <= " + (LOSS_THRESHOLD*100) + "%)");
            } else {
                System.out.println("CONCLUSION: System is OVERLOADED (Loss > " + (LOSS_THRESHOLD*100) + "%)");
            }
        }

        double resourceFreq = (double) switchCount / SIM_TIME;
        System.out.println("2. Frequency of resource connection: " + resourceFreq + " switches/ms");
        System.out.println("   (Total switches: " + switchCount + ")");
    }

    // --- Службові методи ---
    private static PetriT getTransitionByName(PetriNet net, String name) {
        for (PetriT t : net.getListT()) if (t.getName().equals(name)) return t;
        throw new RuntimeException("Transition not found: " + name);
    }

    private static PetriP getPlaceByName(PetriNet net, String name) {
        for (PetriP p : net.getListP()) if (p.getName().equals(name)) return p;
        throw new RuntimeException("Place not found: " + name);
    }
}