package mx.unam.fi.rapidmex.principal.web;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mx.unam.fi.rapidmex.principal.modelo.Direccion;

public class FormDireccion {

    @NotBlank(message = "Escribe una etiqueta")
    @Size(max = 30)
    private String etiqueta;

    @NotBlank(message = "Escribe la dirección")
    @Size(max = 150)
    private String direccion;

    @NotNull @DecimalMin("-90") @DecimalMax("90")
    private Double latitud = 19.4326;

    @NotNull @DecimalMin("-180") @DecimalMax("180")
    private Double longitud = -99.1332;

    public Direccion aDireccion() {
        return new Direccion(etiqueta.trim(), direccion.trim(), latitud, longitud);
    }

    public String getEtiqueta() { return etiqueta; }
    public void setEtiqueta(String etiqueta) { this.etiqueta = etiqueta; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public Double getLatitud() { return latitud; }
    public void setLatitud(Double latitud) { this.latitud = latitud; }
    public Double getLongitud() { return longitud; }
    public void setLongitud(Double longitud) { this.longitud = longitud; }
}
