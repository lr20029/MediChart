package sv.edu.ues.medichart.data.remote.dto;

/** Par clave-valor de un resultado de laboratorio, por ejemplo HgA1C -> 7%. */
public class LabResultItemDto {
    public String key;
    public String value;

    public LabResultItemDto() {
    }

    public LabResultItemDto(String key, String value) {
        this.key = key;
        this.value = value;
    }
}
