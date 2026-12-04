package org.iesalandalus.programacion.tallermecanico.modelo.negocio.mysql;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class MySQL {
    private static final String HOST = "ec2-54-226-141-221.compute-1.amazonaws.com";
    private static final String ESQUEMA = "tallermecanico";
    private static final String USUARIO = "taller";
    private static final String CONTRASENA = "rootdam2";
    private static Connection conexion;

    public static Connection getConexion() {
        if (conexion == null) {
            try {
                String url = String.format("jdbc:mysql://%s:3306/%s?useSSL=true&serverTimezone=Europe/Madrid", HOST, ESQUEMA);
                conexion = DriverManager.getConnection(url, USUARIO, CONTRASENA);
            } catch (SQLException e) {
                System.out.printf("ERROR: No se ha podido conectar con la base de datos: %s%n", e.getMessage());
            }
        }
        return conexion;
    }

    public static void cerrarConexion() {
        if (conexion != null) {
            try {
                conexion.close();
            } catch (SQLException e) {
                System.out.printf("ERROR: No se ha podido cerrar la conexión: %s%n", e.getMessage());
            } finally {
                conexion = null;
            }

        }
    }
}
