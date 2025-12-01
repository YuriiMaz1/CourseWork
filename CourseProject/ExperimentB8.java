package ua.stetsenkoinna.CourseProject;

import ua.stetsenkoinna.LibNet.NetLibraryB8;
import ua.stetsenkoinna.PetriObj.*;

import java.util.ArrayList;

public class ExperimentB8 {

    // --- КОНСТАНТИ ---
    private static final double SIM_TIME = 10000.0;

    // --- ЗМІННІ ---
    private PetriObjModel objModel;

    // Елементи для статистики
    private PetriT tArrival, tSwitchFast;
    private PetriP pDelivered, pLostStat, pBuf1, pBuf2;

    public static void main(String[] args) {
        new ExperimentB8().run();
    }

    public void run() {
        try {
            System.out.println("--- STARTING EXPERIMENT (PURE EVENT-DRIVEN) ---");

            setupModel();

            System.out.println("Running simulation for " + SIM_TIME + " ms...");

            objModel.go(SIM_TIME);

            printReport();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void setupModel() throws Exception {
        PetriNet net = NetLibraryB8.CreateNetB8();
        PetriSim model = new PetriSim(net);
        ArrayList<PetriSim> list = new ArrayList<>();
        list.add(model);

        objModel = new PetriObjModel(list);
        objModel.setIsProtokol(false);

        // Отримуємо елементи для збору статистики
        tArrival = getTransitionByName(net, "T_Arrival");
        tSwitchFast = getTransitionByName(net, "Switch_to_Fast");

        tArrival.setMoments(true);
        tSwitchFast.setMoments(true);

        pDelivered = getPlaceByName(net, "P_ok_stat");
        pLostStat = getPlaceByName(net, "P_lost_stat");
        pBuf1 = getPlaceByName(net, "P_Buf1");
        pBuf2 = getPlaceByName(net, "P_Buf2");

        System.out.println("Model initialized.");
    }

    private void printReport() {
        System.out.println("\n=======================================");
        System.out.println("END OF EXPERIMENT (t=" + SIM_TIME + " ms)");
        System.out.println("=======================================");

        // Отримуємо кількість спрацювань переходів
        int generated = tArrival.getOutMoments().size();
        int switchCount = tSwitchFast.getOutMoments().size();

        // Отримуємо стан позицій
        int delivered = pDelivered.getMark();
        int lost = pLostStat.getMark();
        int totalExited = delivered + lost;

        System.out.println("Total Generated:   " + generated);
        System.out.println("Delivered:         " + delivered);
        System.out.println("Lost (Timeout):    " + lost);
        System.out.println("Total Processed:   " + totalExited);

        int leftInBuffers = pBuf1.getMark() + pBuf2.getMark();
        System.out.println("Left in buffers:   " + leftInBuffers);

        System.out.println("---------------------------------------");

        if (totalExited > 0) {
            double finalLossRate = (double) lost / totalExited;
            System.out.printf("1. Frequency of packet destruction (P_Loss): %.4f (%.2f%%)%n",
                    finalLossRate, finalLossRate * 100);
        }

        double resourceFreq = (double) switchCount / SIM_TIME;
        System.out.println("2. Frequency of resource connection: " + resourceFreq + " switches/ms");
        System.out.println("   (Total switches: " + switchCount + ")");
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


