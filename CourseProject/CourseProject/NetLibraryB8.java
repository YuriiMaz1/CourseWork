//NetLibraryB8.java
package ua.stetsenkoinna.LibNet;

import ua.stetsenkoinna.PetriObj.*;
import java.util.ArrayList;

public class NetLibraryB8 {

    /**
     * Створює мережу Петрі для Курсової роботи (Варіант B8).
     * Модель включає: Генератор, Два канали (кожен з двома режимами),
     * Керуючі позиції та Вихідні переходи для статистики.
     */
    public static PetriNet CreateNetB8() throws ExceptionInvalidNetStructure, ExceptionInvalidTimeDelay {
        ArrayList<PetriP> d_P = new ArrayList<>();
        ArrayList<PetriT> d_T = new ArrayList<>();
        ArrayList<ArcIn> d_In = new ArrayList<>();
        ArrayList<ArcOut> d_Out = new ArrayList<>();

        // ================= ПОЗИЦІЇ (PLACES) =================

        // --- Блок Генерації ---
        d_P.add(new PetriP("P_Gen", 1));        // 0: Генератор (початковий маркер)

        // --- Канал 1 ---
        d_P.add(new PetriP("P_Buf1", 0));       // 1: Буфер перед Каналом 1
        d_P.add(new PetriP("P_Ch1_Free", 1));   // 2: Ресурс Канал 1 вільний

        // --- Канал 2 ---
        d_P.add(new PetriP("P_Buf2", 0));       // 3: Буфер перед Каналом 2
        d_P.add(new PetriP("P_Ch2_Free", 1));   // 4: Ресурс Канал 2 вільний

        // --- Вихід і Статистика ---
        d_P.add(new PetriP("P_Check", 0));      // 5: Місце для перевірки часу (вихід з каналів)
        d_P.add(new PetriP("P_Delivered", 0));  // 6: Успішно доставлені
        d_P.add(new PetriP("P_Lost", 0));       // 7: Втрачені (тайм-аут)

        // --- Керування Режимами (Контролер) ---
        d_P.add(new PetriP("P_Mode_Norm", 1));  // 8: Маркер тут = Нормальний режим (5мс)
        d_P.add(new PetriP("P_Mode_Fast", 0));  // 9: Маркер тут = Прискорений режим (4мс)

        // ================= ПЕРЕХОДИ (TRANSITIONS) =================

        // 0: T_Arrival (Надходження) -- 6 +/- 3 мс (Unif)
        PetriT t_Arr = new PetriT("T_Arrival", 6.0);
        t_Arr.setDistribution("unif", 6.0);
        t_Arr.setParamDeviation(3.0);
        d_T.add(t_Arr);

        // --- КАНАЛ 1 (Нормальний і Прискорений) ---

        // 1: T_Start_C1_Norm (5 мс)
        PetriT t_C1_N = new PetriT("T_Start_C1_Norm", 5.0);
        d_T.add(t_C1_N);

        // 2: T_Start_C1_Fast (4 мс)
        PetriT t_C1_F = new PetriT("T_Start_C1_Fast", 4.0);
        d_T.add(t_C1_F);

        // --- КАНАЛ 2 (Нормальний і Прискорений) ---

        // 3: T_Start_C2_Norm (5 мс)
        PetriT t_C2_N = new PetriT("T_Start_C2_Norm", 5.0);
        d_T.add(t_C2_N);

        // 4: T_Start_C2_Fast (4 мс)
        PetriT t_C2_F = new PetriT("T_Start_C2_Fast", 4.0);
        d_T.add(t_C2_F);

        // --- ФІНАЛЬНА ПЕРЕВІРКА (Миттєві переходи) ---

        // 5: T_Deliver (Доставити) - умова t <= 10 (перевіряється в коді)
        PetriT t_Del = new PetriT("T_Deliver", 0.0);
        t_Del.setPriority(1);
        t_Del.setProbability(0.0); // <--- Спочатку вимкнено
        d_T.add(t_Del);

        // 6: T_Drop
        PetriT t_Drop = new PetriT("T_Drop", 0.0);
        t_Drop.setPriority(1);
        t_Drop.setProbability(0.0); // <--- Спочатку вимкнено
        d_T.add(t_Drop);

        // --- ПЕРЕМИКАННЯ РЕЖИМІВ (Керуються ззовні кодом) ---

        // 7: Switch_to_Fast
        PetriT t_Sw_Fast = new PetriT("Switch_to_Fast", 0.0);
        t_Sw_Fast.setPriority(100);
        t_Sw_Fast.setProbability(0.0); // <--- ДОДАЙ ЦЕ! (Вимкнено за замовчуванням)
        d_T.add(t_Sw_Fast);

        // 8: Switch_to_Norm
        PetriT t_Sw_Norm = new PetriT("Switch_to_Norm", 0.0);
        t_Sw_Norm.setPriority(100);
        t_Sw_Norm.setProbability(0.0); // <--- ДОДАЙ ЦЕ! (Вимкнено за замовчуванням)
        d_T.add(t_Sw_Norm);

        // ================= ДУГИ (ARCS) =================

        // --- Генерація ---
        d_In.add(new ArcIn(d_P.get(0), d_T.get(0), 1)); // P_Gen -> T_Arrival
        d_Out.add(new ArcOut(d_T.get(0), d_P.get(0), 1)); // T_Arrival -> P_Gen (петля)
        d_Out.add(new ArcOut(d_T.get(0), d_P.get(1), 1)); // T_Arrival -> P_Buf1 (створення)

        // --- Канал 1 (Нормальний) ---
        d_In.add(new ArcIn(d_P.get(1), d_T.get(1), 1)); // Buf1 -> T_C1_N
        d_In.add(new ArcIn(d_P.get(2), d_T.get(1), 1)); // Free1 -> T_C1_N
        d_In.add(new ArcIn(d_P.get(8), d_T.get(1), 1)); // Mode_Norm -> T_C1_N (Інформаційний зв'язок*)
        d_In.get(d_In.size()-1).setInf(true); // Робимо дугу інформаційною!

        d_Out.add(new ArcOut(d_T.get(1), d_P.get(2), 1)); // T_C1_N -> Free1 (повертаємо ресурс)
        d_Out.add(new ArcOut(d_T.get(1), d_P.get(3), 1)); // T_C1_N -> Buf2 (пакет далі)

        // --- Канал 1 (Прискорений) ---
        d_In.add(new ArcIn(d_P.get(1), d_T.get(2), 1)); // Buf1 -> T_C1_F
        d_In.add(new ArcIn(d_P.get(2), d_T.get(2), 1)); // Free1 -> T_C1_F
        d_In.add(new ArcIn(d_P.get(9), d_T.get(2), 1)); // Mode_Fast -> T_C1_F (Інфо)
        d_In.get(d_In.size()-1).setInf(true);

        d_Out.add(new ArcOut(d_T.get(2), d_P.get(2), 1));
        d_Out.add(new ArcOut(d_T.get(2), d_P.get(3), 1));

        // --- Канал 2 (Нормальний) ---
        d_In.add(new ArcIn(d_P.get(3), d_T.get(3), 1)); // Buf2 -> T_C2_N
        d_In.add(new ArcIn(d_P.get(4), d_T.get(3), 1)); // Free2 -> T_C2_N
        d_In.add(new ArcIn(d_P.get(8), d_T.get(3), 1)); // Mode_Norm -> T_C2_N (Інфо)
        d_In.get(d_In.size()-1).setInf(true);

        d_Out.add(new ArcOut(d_T.get(3), d_P.get(4), 1));
        d_Out.add(new ArcOut(d_T.get(3), d_P.get(5), 1)); // T_C2_N -> P_Check

        // --- Канал 2 (Прискорений) ---
        d_In.add(new ArcIn(d_P.get(3), d_T.get(4), 1)); // Buf2 -> T_C2_F
        d_In.add(new ArcIn(d_P.get(4), d_T.get(4), 1)); // Free2 -> T_C2_F
        d_In.add(new ArcIn(d_P.get(9), d_T.get(4), 1)); // Mode_Fast -> T_C2_F (Інфо)
        d_In.get(d_In.size()-1).setInf(true);

        d_Out.add(new ArcOut(d_T.get(4), d_P.get(4), 1));
        d_Out.add(new ArcOut(d_T.get(4), d_P.get(5), 1)); // T_C2_F -> P_Check

        // --- Фінальна перевірка ---
        d_In.add(new ArcIn(d_P.get(5), d_T.get(5), 1)); // P_Check -> T_Deliver
        d_Out.add(new ArcOut(d_T.get(5), d_P.get(6), 1)); // -> P_Delivered

        d_In.add(new ArcIn(d_P.get(5), d_T.get(6), 1)); // P_Check -> T_Drop
        d_Out.add(new ArcOut(d_T.get(6), d_P.get(7), 1)); // -> P_Lost

        // --- Перемикання режимів ---
        // Norm -> Fast
        d_In.add(new ArcIn(d_P.get(8), d_T.get(7), 1)); // Mode_Norm -> Switch_Fast
        d_Out.add(new ArcOut(d_T.get(7), d_P.get(9), 1)); // Switch_Fast -> Mode_Fast

        // Fast -> Norm
        d_In.add(new ArcIn(d_P.get(9), d_T.get(8), 1)); // Mode_Fast -> Switch_Norm
        d_Out.add(new ArcOut(d_T.get(8), d_P.get(8), 1)); // Switch_Norm -> Mode_Norm

        PetriNet d_Net = new PetriNet("Model_B8", d_P, d_T, d_In, d_Out);
        PetriP.initNext();
        PetriT.initNext();
        ArcIn.initNext();
        ArcOut.initNext();

        return d_Net;
    }
}