package sv.edu.ues.medichart;

import static org.junit.Assert.assertNotNull;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.appcompat.view.ContextThemeWrapper;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Infla todas las pantallas y componentes con el tema de la app.
 * Sirve para detectar recursos, atributos o estilos inválidos sin emulador.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ScreenInflationTest {

    private static final int[] SCREENS = {
            R.layout.activity_login,
            R.layout.activity_register,
            R.layout.activity_datos_adicionales,
            R.layout.activity_patient_dashboard,
            R.layout.activity_doctor_dashboard,
            R.layout.activity_nurse_dashboard,
            R.layout.activity_lab_dashboard,
            R.layout.activity_profile,
            R.layout.activity_placeholder,
            R.layout.activity_historial_medico,
            R.layout.activity_medical_record_form,
            R.layout.activity_agenda,
            R.layout.activity_agendar_cita,
            R.layout.activity_reschedule,
            R.layout.activity_patient_detail,
            R.layout.activity_schedule,
            R.layout.activity_lab_orders,
            R.layout.activity_lab_order_detail,
            R.layout.activity_select_lab,
            R.layout.activity_sync_status,
            R.layout.view_dashboard_header,
            R.layout.view_bottom_nav,
            R.layout.view_toolbar,
            R.layout.item_stat_card,
            R.layout.item_quick_action,
            R.layout.item_list_row,
            R.layout.item_agenda_slot,
            R.layout.item_lab_order,
            R.layout.item_appointment,
            R.layout.item_info_card,
            R.layout.item_user_summary,
            R.layout.item_medical_record,
            R.layout.item_schedule_slot,
            R.layout.item_lab_order_full,
            R.layout.item_sync_operation,
            R.layout.view_appointment_actions
    };

    @Test
    public void allScreensInflateWithAppTheme() {
        Context context = new ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.Theme_MediChart);
        LayoutInflater inflater = LayoutInflater.from(context);

        for (int layout : SCREENS) {
            View view = inflater.inflate(layout, null);
            assertNotNull("No se pudo inflar el layout " + layout, view);
        }
    }
}
