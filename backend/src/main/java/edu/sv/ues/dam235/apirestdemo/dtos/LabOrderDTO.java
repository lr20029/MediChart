package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LabOrderDTO {
    private Integer id;
    private String patientName;
    private String examName;
    private String status;
    private String note;
    private String orderedByName;
    private String labName;
    private long createdAt;
    private boolean authorized;
    private Integer patientId;
    private Integer orderedById;
    private long updatedAt;
    private List<LabResultItemDTO> results;
}
