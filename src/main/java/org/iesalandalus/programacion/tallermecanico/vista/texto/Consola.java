package org.iesalandalus.programacion.tallermecanico.vista.texto;

import org.iesalandalus.programacion.tallermecanico.vista.eventos.Evento;
import org.iesalandalus.programacion.utilidades.Entrada;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public class Consola {

    private static final String CADENA_FORMATO_FECHA = "dd/MM/yyyy";
    private static final String CADENA_PARSEO_FECHA = "dd/MM/uuuu";

    private Consola() {}

    static void mostrarCabecera(String mensaje) {
        System.out.printf("%n%s%n", mensaje);
        String formatoStr = "%0" + mensaje.length() + "d%n";
        System.out.println(String.format(formatoStr, 0).replace("0", "-"));
    }

    static void mostrarMenu() {
        mostrarCabecera("Gestión de un taller mecánico.");
        for (Evento opcion : Evento.values()) {
            System.out.printf("%d.- %s%n", opcion.getCodigo(), opcion);
        }
    }

    static Evento elegirOpcion() {
        Evento opcion = null;
        do {
            try {
                opcion = Evento.get(leerEntero("\nElige una opción: "));
            } catch (IllegalArgumentException e) {
                System.out.printf("ERROR: %s%n", e.getMessage());
            }
        } while (opcion == null);
        return opcion;
    }

    static int leerEntero(String mensaje) {
        System.out.print(mensaje);
        return Entrada.entero();
    }

    static float leerReal(String mensaje) {
        System.out.print(mensaje);
        return Entrada.real();
    }

    static String leerCadena(String mensaje) {
        System.out.print(mensaje);
        return Entrada.cadena();
    }

    static LocalDate leerFecha(String mensaje) {
        DateTimeFormatter formatoFecha = DateTimeFormatter.ofPattern(CADENA_PARSEO_FECHA).withResolverStyle(ResolverStyle.STRICT);
        mensaje = String.format("%s (%s): ", mensaje, CADENA_FORMATO_FECHA);
        try {
            return LocalDate.parse(leerCadena(mensaje), formatoFecha);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("La fecha no existe o no tiene el formato dd/MM/yyyy.");
        }
    }

}