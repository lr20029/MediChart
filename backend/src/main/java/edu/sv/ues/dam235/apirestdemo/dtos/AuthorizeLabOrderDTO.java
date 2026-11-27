package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Body of PUT /lab-orders/{id}/authorize. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthorizeLabOrderDTO {
    private String labName;
    private Boolean authorized;
}
