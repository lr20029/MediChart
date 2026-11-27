package sv.edu.ues.medichart.data.remote.dto;

/** Orden de laboratorio devuelta por GET lab-orders/recent. */
public class LabOrderDto {
    public long id;
    public String patientName;
    public String examName;
    public String status;
    public String note;
    public String orderedByName;
    public String labName;
    public long createdAt;
    public boolean authorized;
}
