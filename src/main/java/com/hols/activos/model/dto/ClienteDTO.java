package com.hols.activos.model.dto;

import com.hols.activos.model.Colaborador;
import com.hols.activos.model.EmpresaCliente;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class ClienteDTO {

    private static final String RUC = "^\\d{11}$";
    private static final String DOCUMENTO = "^[A-Za-z0-9]{8,15}$";

    private ClienteDTO() {
    }

    public record Registro(
            @NotBlank @Pattern(regexp = RUC, message = "debe tener 11 dígitos") String ruc,
            @NotBlank @Size(max = 150) String razonSocial,
            @Size(max = 120) String contactoNombre,
            @Email @Size(max = 150) String contactoEmail,
            @Size(max = 20) String telefono,
            @Size(max = 200) String direccion) {
    }

    /** PATCH: los clientes no se borran, se desactivan con activo = false. */
    public record Edicion(
            @Pattern(regexp = RUC, message = "debe tener 11 dígitos") String ruc,
            @Size(max = 150) String razonSocial,
            @Size(max = 120) String contactoNombre,
            @Email @Size(max = 150) String contactoEmail,
            @Size(max = 20) String telefono,
            @Size(max = 200) String direccion,
            Boolean activo) {
    }

    public record Item(
            Integer idCliente,
            String ruc,
            String razonSocial,
            String contactoNombre,
            String contactoEmail,
            String telefono,
            String direccion,
            boolean activo) {

        public static Item desde(EmpresaCliente c) {
            return new Item(c.getIdCliente(), c.getRuc(), c.getRazonSocial(), c.getContactoNombre(),
                    c.getContactoEmail(), c.getTelefono(), c.getDireccion(), c.isActivo());
        }
    }

    public record ColaboradorRegistro(
            @NotBlank @Pattern(regexp = DOCUMENTO, message = "DNI o CE de 8 a 15 caracteres") String numeroDocumento,
            @NotBlank @Size(max = 80) String nombres,
            @NotBlank @Size(max = 80) String apellidos,
            @Size(max = 80) String cargo,
            @Size(max = 80) String area,
            @Email @Size(max = 150) String email) {
    }

    public record ColaboradorItem(
            Integer idColaborador,
            Integer idCliente,
            String numeroDocumento,
            String nombres,
            String apellidos,
            String cargo,
            String area,
            String email,
            boolean activo) {

        public static ColaboradorItem desde(Colaborador c) {
            return new ColaboradorItem(c.getIdColaborador(), c.getCliente().getIdCliente(), c.getNumeroDocumento(),
                    c.getNombres(), c.getApellidos(), c.getCargo(), c.getArea(), c.getEmail(), c.isActivo());
        }
    }
}
