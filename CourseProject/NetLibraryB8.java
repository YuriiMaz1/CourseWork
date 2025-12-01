package ua.stetsenkoinna.LibNet;

import ua.stetsenkoinna.PetriObj.*;
import java.util.ArrayList;

public class NetLibraryB8 {

    public static PetriNet CreateNetB8() throws ExceptionInvalidNetStructure, ExceptionInvalidTimeDelay {
        ArrayList<PetriP> d_P = new ArrayList<>();
        ArrayList<PetriT> d_T = new ArrayList<>();
        ArrayList<ArcIn> d_In = new ArrayList<>();
        ArrayList<ArcOut> d_Out = new ArrayList<>();

        // ================= ПОЗИЦІЇ (PLACES) =================

        d_P.add(new PetriP("P_Gen", 1));        // 0
        d_P.add(new PetriP("P_Timer_Start", 0));// 1
        d_P.add(new PetriP("P_Buf1", 0));       // 2
        d_P.add(new PetriP("P_Ch1_Free", 1));   // 3
        d_P.add(new PetriP("P_Buf2", 0));       // 4
        d_P.add(new PetriP("P_Ch2_Free", 1));   // 5
        d_P.add(new PetriP("P_Out", 0));        // 6
        d_P.add(new PetriP("P_Time_Up", 0));    // 7

        // --- Статистика та Контроль ---
        d_P.add(new PetriP("P_ok_stat", 0));    // 8
        d_P.add(new PetriP("P_lost_stat", 0));  // 9
        d_P.add(new PetriP("P_lost", 0));       // 10
        d_P.add(new PetriP("P_Count_Total", 0));// 11

        // --- Режими ---
        d_P.add(new PetriP("P_Mode_Norm", 1));  // 12
        d_P.add(new PetriP("P_Mode_Fast", 0));  // 13

        // --- Скидання (Reset) ---
        d_P.add(new PetriP("P_Reset_Norm", 0)); // 14
        d_P.add(new PetriP("P_Reset_Fast", 0)); // 15

        // --- !!! НОВЕ: Смітник для технічних маркерів !!! ---
        d_P.add(new PetriP("P_Trash", 0));      // 16

        // ================= ПЕРЕХОДИ (TRANSITIONS) =================

        // 0: T_Arrival
        PetriT t_Arr = new PetriT("T_Arrival", 6.0);
        t_Arr.setDistribution("unif", 6.0);
        t_Arr.setParamDeviation(3.0);
        d_T.add(t_Arr);

        // 1-4: Канали
        d_T.add(new PetriT("T_Start_C1_Norm", 5.0)); // 1
        d_T.add(new PetriT("T_Start_C1_Fast", 4.0)); // 2
        d_T.add(new PetriT("T_Start_C2_Norm", 5.0)); // 3
        d_T.add(new PetriT("T_Start_C2_Fast", 4.0)); // 4

        // 5: Таймер
        d_T.add(new PetriT("T_Timer", 10.0));

        // 6: T_lost_check (Знищення) - Високий пріоритет
        PetriT t_Lost = new PetriT("T_lost_check", 0.0);
        t_Lost.setPriority(100);
        d_T.add(t_Lost);

        // 7: T_ok_check (Доставка) - Низький пріоритет
        PetriT t_OK = new PetriT("T_ok_check", 0.0);
        t_OK.setPriority(1);
        d_T.add(t_OK);

        // 8: Очищення старого таймера (щоб не накопичувались)
        PetriT t_Clear = new PetriT("T_Clear_Old_Timer", 0.0);
        t_Clear.setPriority(1);
        d_T.add(t_Clear);

        // --- Контролер ---
        // 9: Switch_to_Fast
        PetriT t_Sw_Fast = new PetriT("Switch_to_Fast", 0.0);
        t_Sw_Fast.setPriority(10);
        d_T.add(t_Sw_Fast);

        // 10: Switch_to_Norm
        PetriT t_Sw_Norm = new PetriT("Switch_to_Norm", 0.0);
        t_Sw_Norm.setPriority(1);
        d_T.add(t_Sw_Norm);

        // --- Скидання ---
        // 11: Clean_Fast
        PetriT t_Clean_F = new PetriT("T_Clean_Fast", 0.0);
        t_Clean_F.setPriority(100);
        d_T.add(t_Clean_F);

        // 12: Go_Fast
        PetriT t_Go_F = new PetriT("T_Go_Fast", 0.0);
        t_Go_F.setPriority(1);
        d_T.add(t_Go_F);

        // 13: Clean_Norm
        PetriT t_Clean_N = new PetriT("T_Clean_Norm", 0.0);
        t_Clean_N.setPriority(100);
        d_T.add(t_Clean_N);

        // 14: Go_Norm
        PetriT t_Go_N = new PetriT("T_Go_Norm", 0.0);
        t_Go_N.setPriority(1);
        d_T.add(t_Go_N);

        // ================= ДУГИ =================

        // Генерація
        d_In.add(new ArcIn(d_P.get(0), d_T.get(0), 1));
        d_Out.add(new ArcOut(d_T.get(0), d_P.get(0), 1));
        d_Out.add(new ArcOut(d_T.get(0), d_P.get(2), 1)); // -> P_Buf1
        d_Out.add(new ArcOut(d_T.get(0), d_P.get(1), 1)); // -> P_Timer_Start

        // Таймер
        d_In.add(new ArcIn(d_P.get(1), d_T.get(5), 1));
        d_Out.add(new ArcOut(d_T.get(5), d_P.get(7), 1)); // -> P_Time_Up

        // Канали (Norm/Fast)
        // C1 Norm
        d_In.add(new ArcIn(d_P.get(2), d_T.get(1), 1));
        d_In.add(new ArcIn(d_P.get(3), d_T.get(1), 1));
        d_In.add(new ArcIn(d_P.get(12), d_T.get(1), 1)); // Інфо Mode_Norm
        d_In.get(d_In.size()-1).setInf(true);
        d_Out.add(new ArcOut(d_T.get(1), d_P.get(3), 1));
        d_Out.add(new ArcOut(d_T.get(1), d_P.get(4), 1));

        // C1 Fast
        d_In.add(new ArcIn(d_P.get(2), d_T.get(2), 1));
        d_In.add(new ArcIn(d_P.get(3), d_T.get(2), 1));
        d_In.add(new ArcIn(d_P.get(13), d_T.get(2), 1)); // Інфо Mode_Fast
        d_In.get(d_In.size()-1).setInf(true);
        d_Out.add(new ArcOut(d_T.get(2), d_P.get(3), 1));
        d_Out.add(new ArcOut(d_T.get(2), d_P.get(4), 1));

        // C2 Norm
        d_In.add(new ArcIn(d_P.get(4), d_T.get(3), 1));
        d_In.add(new ArcIn(d_P.get(5), d_T.get(3), 1));
        d_In.add(new ArcIn(d_P.get(12), d_T.get(3), 1)); // Інфо Mode_Norm
        d_In.get(d_In.size()-1).setInf(true);
        d_Out.add(new ArcOut(d_T.get(3), d_P.get(5), 1));
        d_Out.add(new ArcOut(d_T.get(3), d_P.get(6), 1)); // -> P_Out

        // C2 Fast
        d_In.add(new ArcIn(d_P.get(4), d_T.get(4), 1));
        d_In.add(new ArcIn(d_P.get(5), d_T.get(4), 1));
        d_In.add(new ArcIn(d_P.get(13), d_T.get(4), 1)); // Інфо Mode_Fast
        d_In.get(d_In.size()-1).setInf(true);
        d_Out.add(new ArcOut(d_T.get(4), d_P.get(5), 1));
        d_Out.add(new ArcOut(d_T.get(4), d_P.get(6), 1)); // -> P_Out

        // --- ВИХІДНА ЛОГІКА ---

        // 1. T_lost_check (Втрата)
        // Вхід: пакет + сигнал таймера
        d_In.add(new ArcIn(d_P.get(6), d_T.get(6), 1)); // P_Out
        d_In.add(new ArcIn(d_P.get(7), d_T.get(6), 1)); // P_Time_Up

        d_Out.add(new ArcOut(d_T.get(6), d_P.get(9), 1));  // -> P_lost_stat (Статистика)
        d_Out.add(new ArcOut(d_T.get(6), d_P.get(10), 1)); // -> P_lost (Для контролера)
        d_Out.add(new ArcOut(d_T.get(6), d_P.get(11), 1)); // -> P_Count_Total

        // 2. T_ok_check (Успіх)
        d_In.add(new ArcIn(d_P.get(6), d_T.get(7), 1)); // P_Out

        d_Out.add(new ArcOut(d_T.get(7), d_P.get(8), 1));  // -> P_ok_stat (Статистика)
        d_Out.add(new ArcOut(d_T.get(7), d_P.get(11), 1)); // -> P_Count_Total

        // 3. Очищення старого таймера (T_Clear_Old_Timer)
        // Якщо пакет пройшов успішно (T_ok_check), його таймер все ще "тікає" і прийде в P_Time_Up пізніше.
        // Його треба прибрати, бо він не знайде пару в P_Out і буде лежати вічно.
        d_In.add(new ArcIn(d_P.get(7), d_T.get(8), 1)); // P_Time_Up -> Clear

        // !!! ВИПРАВЛЕННЯ: Додаємо вихід у "Смітник" !!!
        d_Out.add(new ArcOut(d_T.get(8), d_P.get(16), 1)); // Clear -> P_Trash

        // --- КОНТРОЛЕР ---

        // Switch to Fast (Total=10, Lost>=3)
        d_In.add(new ArcIn(d_P.get(11), d_T.get(9), 10)); // Total -> Sw_Fast
        d_In.add(new ArcIn(d_P.get(10), d_T.get(9), 3));  // P_lost -> Sw_Fast
        d_In.add(new ArcIn(d_P.get(12), d_T.get(9), 1));  // Mode_Norm -> Sw_Fast
        d_Out.add(new ArcOut(d_T.get(9), d_P.get(15), 1));// -> P_Reset_Fast

        // Switch to Norm (Total=10, Lost<3 - через пріоритет)
        d_In.add(new ArcIn(d_P.get(11), d_T.get(10), 10)); // Total -> Sw_Norm
        d_In.add(new ArcIn(d_P.get(13), d_T.get(10), 1));  // Mode_Fast -> Sw_Norm
        d_Out.add(new ArcOut(d_T.get(10), d_P.get(14), 1));// -> P_Reset_Norm

        // --- СКИДАННЯ (RESET) ---

        // Гілка FAST
        // 1. Очищення P_Lost
        d_In.add(new ArcIn(d_P.get(15), d_T.get(11), 1)); // P_Reset_Fast (Інфо)
        d_In.get(d_In.size()-1).setInf(true);
        d_In.add(new ArcIn(d_P.get(10), d_T.get(11), 1)); // P_lost -> Clean

        // !!! ВИПРАВЛЕННЯ: T_Clean теж мусить мати вихід !!!
        d_Out.add(new ArcOut(d_T.get(11), d_P.get(16), 1)); // Clean -> P_Trash

        // 2. Активація режиму
        d_In.add(new ArcIn(d_P.get(15), d_T.get(12), 1)); // P_Reset_Fast -> Go
        d_Out.add(new ArcOut(d_T.get(12), d_P.get(13), 1)); // -> P_Mode_Fast

        // Гілка NORM
        // 1. Очищення P_Lost
        d_In.add(new ArcIn(d_P.get(14), d_T.get(13), 1)); // P_Reset_Norm (Інфо)
        d_In.get(d_In.size()-1).setInf(true);
        d_In.add(new ArcIn(d_P.get(10), d_T.get(13), 1)); // P_lost -> Clean

        // !!! ВИПРАВЛЕННЯ: T_Clean теж мусить мати вихід !!!
        d_Out.add(new ArcOut(d_T.get(13), d_P.get(16), 1)); // Clean -> P_Trash

        // 2. Активація режиму
        d_In.add(new ArcIn(d_P.get(14), d_T.get(14), 1)); // P_Reset_Norm -> Go
        d_Out.add(new ArcOut(d_T.get(14), d_P.get(12), 1)); // -> P_Mode_Norm

        PetriNet d_Net = new PetriNet("Model_B8_Full_Structural", d_P, d_T, d_In, d_Out);
        PetriP.initNext();
        PetriT.initNext();
        ArcIn.initNext();
        ArcOut.initNext();

        return d_Net;
    }
}