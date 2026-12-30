package mx.unam.fi.rapidmex.principal.web;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Formulario de registro de cliente (la primera dirección es obligatoria). */
public class FormRegistro {

    @NotBlank(message = "Escribe tu nombre")
    @Size(max = 80)
    private String nombre;

    @NotBlank(message = "Escribe tu correo")
    @Email(message = "Correo inválido")
    private String correo;

    @Pattern(regexp = "^$|\\d{10}", message = "El teléfono debe tener 10 dígitos")
    private String telefono;

    @NotBlank(message = "Escribe una contraseña")
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
    private String contrasena;

    @NotBlank(message = "Escribe una etiqueta, por ejemplo casa")
    @Size(max = 30)
    private String etiqueta = "casa";

    @NotBlank(message = "Escribe la dirección")
    @Size(max = 150)
    private String direccion;

    @NotNull(message = "Falta la latitud")
    @DecimalMin("-90") @DecimalMax("90")
    private Double latitud = 19.4326;

    @NotNull(message = "Falta la longitud")
    @DecimalMin("-180") @DecimalMax("180")
    private Double longitud = -99.1332;

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public String getContrasena() { return contrasena; }
    public void setContrasena(String contrasena) { this.contrasena = contrasena; }
    public String getEtiqueta() { return etiqueta; }
    public void setEtiqueta(String etiqueta) { this.etiqueta = etiqueta; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public Double getLatitud() { return latitud; }
    public void setLatitud(Double latitud) { this.latitud = latitud; }
    public Double getLongitud() { return longitud; }
    public void setLongitud(Double longitud) { this.longitud = longitud; }
}
