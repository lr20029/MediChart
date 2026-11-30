package sv.edu.ues.medichart.data.remote.dto;

/** Orden de laboratorio devuelta por GET lab-orders/recent. */
public class LabOrderDto {
    public long id;
    public long patientId;
    public long orderedById;
    public String patientName;
    public String examName;
    public String status;
    public String note;
    public String orderedByName;
    public String labName;
    public long createdAt;
    public boolean authorized;
    public long updatedAt;
    public java.util.List<LabResultItemDto> results;
}
