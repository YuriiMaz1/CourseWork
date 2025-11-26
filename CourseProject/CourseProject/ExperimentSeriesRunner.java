//ExperimentSeriesRunner.java
package ua.stetsenkoinna.CourseProject;

import ua.stetsenkoinna.LibNet.NetLibraryB8;
import ua.stetsenkoinna.PetriObj.*;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.Locale;
import java.util.Queue;

public class ExperimentSeriesRunner {

    public static void main(String[] args) {
        // Налаштування експерименту
        int NUM_RUNS = 10;
        double SIM_TIME = 10000.0;
        double WARMUP_TIME = 1000.0; // Перехідний період
        double dt = 1.0;

        String csvFile = "experiment_results.csv";

        System.out.println("=== ЗАПУСК СЕРІЇ ЕКСПЕРИМЕНТІВ (" + NUM_RUNS + " прогонів) ===");

        try (PrintWriter writer = new PrintWriter(new FileWriter(csvFile))) {
            // Заголовки CSV
            writer.println("RunID,PLoss,SwitchFreq,TotalProcessed");

            // Змінні для усереднення результатів
            double sumPLoss = 0;
            double sumSwitchFreq = 0;

            for (int run = 1; run <= NUM_RUNS; run++) {
                System.out.print("Прогін #" + run + "... ");

                // --- ІНІЦІАЛІЗАЦІЯ МОДЕЛІ ---
                PetriNet net = NetLibraryB8.CreateNetB8();
                PetriSim model = new PetriSim(net);
                ArrayList<PetriSim> list = new ArrayList<>();
                list.add(model);
                PetriObjModel objModel = new PetriObjModel(list);
                objModel.setIsProtokol(false);

                // Елементи
                PetriT t_Arrival = getTransitionByName(net, "T_Arrival");
                PetriT t_Deliver = getTransitionByName(net, "T_Deliver");
                PetriT t_Drop = getTransitionByName(net, "T_Drop");
                t_Arrival.setMoments(true);

                PetriP p_Check = getPlaceByName(net, "P_Check");
                PetriP p_Mode_Norm = getPlaceByName(net, "P_Mode_Norm");
                PetriP p_Mode_Fast = getPlaceByName(net, "P_Mode_Fast");
                PetriP p_Delivered = getPlaceByName(net, "P_Delivered");
                PetriP p_Lost = getPlaceByName(net, "P_Lost");

                // Змінні симуляції
                double currentTime = 0.0;
                Queue<Double> packetBirthTimes = new LinkedList<>();
                int prevArrivalCount = 0;
                int prevExitedCount = 0;
                int switchCount = 0;

                // Статистика ПІСЛЯ розігріву
                int lostAfterWarmup = 0;
                int deliveredAfterWarmup = 0;
                int switchesAfterWarmup = 0;

                objModel.go(0.0);

                // --- ЦИКЛ СИМУЛЯЦІЇ ---
                while (currentTime < SIM_TIME) {
                    currentTime += dt;
                    objModel.go(currentTime);

                    // 1. Реєстрація нових пакетів
                    int currentArrivals = t_Arrival.getOutMoments().size();
                    if (currentArrivals > prevArrivalCount) {
                        int newPackets = currentArrivals - prevArrivalCount;
                        for (int i = 0; i < newPackets; i++) {
                            int index = t_Arrival.getOutMoments().size() - newPackets + i;
                            packetBirthTimes.add(t_Arrival.getOutMoments().get(index));
                        }
                        prevArrivalCount = currentArrivals;
                    }

                    // 2. Обробка виходу (синхронізація)
                    int currentExited = p_Delivered.getMark() + p_Lost.getMark();
                    if (currentExited > prevExitedCount) {
                        int processedNow = currentExited - prevExitedCount;

                        // Перевіряємо, куди потрапили пакети (це не ідеально точно в моменті,
                        // але для статистики достатньо різниці маркерів)
                        // Припустимо, що змінилися маркери пропорційно (або перевіримо поточний стан)
                        // Для спрощення: ми просто фіксуємо факт проходження.
                        // Але нам треба знати, чи це сталося ПІСЛЯ розігріву.

                        boolean isWarmupOver = currentTime > WARMUP_TIME;

                        for (int i = 0; i < processedNow; i++) {
                            if (!packetBirthTimes.isEmpty()) packetBirthTimes.poll();
                        }
                        prevExitedCount = currentExited;
                    }

                    // 3. Прийняття рішення
                    if (p_Check.getMark() > 0) {
                        if (!packetBirthTimes.isEmpty()) {
                            double birthTime = packetBirthTimes.peek();
                            double timeInSystem = currentTime - birthTime;
                            double timeLimit = 10.0 + dt + 0.001; // з урахуванням похибки

                            if (timeInSystem > timeLimit) {
                                t_Drop.setProbability(1.0); t_Deliver.setProbability(0.0);
                                if (currentTime > WARMUP_TIME) lostAfterWarmup++; // Лічильник для статистики
                            } else {
                                t_Drop.setProbability(0.0); t_Deliver.setProbability(1.0);
                                if (currentTime > WARMUP_TIME) deliveredAfterWarmup++; // Лічильник для статистики
                            }
                        } else {
                            t_Drop.setProbability(0.0); t_Deliver.setProbability(1.0);
                        }
                    } else {
                        t_Drop.setProbability(0.0); t_Deliver.setProbability(0.0);
                    }

                    // 4. Контролер (30%)
                    int lostTotal = p_Lost.getMark();
                    int deliveredTotal = p_Delivered.getMark();
                    int totalProcessed = lostTotal + deliveredTotal;

                    if (totalProcessed > 10) {
                        double lossRate = (double) lostTotal / totalProcessed;
                        if (lossRate > 0.30) {
                            if (p_Mode_Norm.getMark() > 0) {
                                p_Mode_Norm.setMark(0); p_Mode_Fast.setMark(1);
                                switchCount++;
                                if (currentTime > WARMUP_TIME) switchesAfterWarmup++;
                            }
                        } else {
                            if (p_Mode_Fast.getMark() > 0) {
                                p_Mode_Fast.setMark(0); p_Mode_Norm.setMark(1);
                            }
                        }
                    }
                } // кінець while

                // --- РОЗРАХУНОК РЕЗУЛЬТАТІВ ПРОГОНУ ---
                int totalAfterWarmup = lostAfterWarmup + deliveredAfterWarmup;
                double pLoss = 0;
                if (totalAfterWarmup > 0) {
                    pLoss = (double) lostAfterWarmup / totalAfterWarmup;
                }

                double effectiveTime = SIM_TIME - WARMUP_TIME;
                double switchFreq = (double) switchesAfterWarmup / effectiveTime;

                // Вивід у консоль
                System.out.printf(Locale.US, "Done. PLoss: %.4f, Freq: %.5f%n", pLoss, switchFreq);

                // Запис у файл
                writer.printf(Locale.US, "%d,%.5f,%.5f,%d%n", run, pLoss, switchFreq, totalAfterWarmup);

                sumPLoss += pLoss;
                sumSwitchFreq += switchFreq;

            } // кінець for (runs)

            System.out.println("------------------------------------------------");
            System.out.printf(Locale.US, "СЕРЕДНЄ ПО %d ПРОГОНАХ:%n", NUM_RUNS);
            System.out.printf(Locale.US, "P_Loss: %.4f (%.2f%%)%n", sumPLoss/NUM_RUNS, (sumPLoss/NUM_RUNS)*100);
            System.out.printf(Locale.US, "Switch_Freq: %.5f%n", sumSwitchFreq/NUM_RUNS);
            System.out.println("Результати збережено у " + csvFile);

        } catch (IOException e) {
            e.printStackTrace();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static PetriT getTransitionByName(PetriNet net, String name) {
        for (PetriT t : net.getListT()) if (t.getName().equals(name)) return t;
        throw new RuntimeException("Transition not found: " + name);
    }

    private static PetriP getPlaceByName(PetriNet net, String name) {
        for (PetriP p : net.getListP()) if (p.getName().equals(name)) return p;
        throw new RuntimeException("Place not found: " + name);
    }
}




