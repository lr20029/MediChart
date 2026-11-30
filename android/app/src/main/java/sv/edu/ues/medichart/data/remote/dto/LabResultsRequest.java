package sv.edu.ues.medichart.data.remote.dto;

import java.util.List;

/** Lista de resultados clave-valor enviada por PUT lab-orders/{id}/results. */
public class LabResultsRequest {
    public List<LabResultItemDto> results;

    public LabResultsRequest() {
    }

    public LabResultsRequest(List<LabResultItemDto> results) {
        this.results = results;
    }
}
